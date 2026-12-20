package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.backup.CryptoVaultManager
import com.example.data.NoteMusicData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class MusicSourceMode { CALM_SOUNDS, MY_SONG }

enum class CalmSoundTrack(val id: String, val label: String, val subtitle: String) {
  LOFI("lofi", "Lo-Fi", "Warm chords & vinyl haze"),
  PIANO("piano", "Piano", "Soft keys & gentle reverb"),
  GUITAR("guitar", "Guitar", "Warm acoustic fingerpicking"),
  FLUTE("flute", "Flute", "Airy bamboo wind melody");

  companion object {
    fun fromId(id: String): CalmSoundTrack {
      if (id.equals("rain", ignoreCase = true)) return LOFI
      return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LOFI
    }
  }
}

enum class AudioQuality(val id: String, val label: String) {
  STANDARD("standard", "Standard"),
  HIGH("high", "High");

  companion object {
    fun fromId(id: String): AudioQuality =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STANDARD
  }
}

data class NoteMusicState(
  val isPlaying: Boolean = false,
  val mode: MusicSourceMode = MusicSourceMode.CALM_SOUNDS,
  val activeCalmTrack: CalmSoundTrack = CalmSoundTrack.LOFI,
  val songName: String = "",
  val songPath: String = "",
  val songDurationMs: Long = 0L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 30_000L,
  val quality: AudioQuality = AudioQuality.STANDARD,
  val volume: Float = 0.55f,
  val isVoiceDucked: Boolean = false
)

/**
 * Dual-mode Music engine supporting 4 offline synthesized tracks (Lo-Fi, Piano, Guitar, Flute)
 * and user-selected Song with <=30s MediaExtractor+MediaMuxer clip trimming and 15% voice ducking.
 */
object NoteMusicEngine {
  const val MAX_TRIM_MS = 30_000L
  private const val VOICE_DUCK_MULTIPLIER = 0.15f
  private const val SAMPLE_RATE = 22050
  private const val MAX_SONG_IMPORT_BYTES = 16 * 1024 * 1024L

  private val _state = MutableStateFlow(NoteMusicState())
  val state: StateFlow<NoteMusicState> = _state.asStateFlow()

  @Volatile private var calmRunning = false
  @Volatile private var currentCalmTrack = CalmSoundTrack.LOFI
  @Volatile private var userVolume = 0.55f
  @Volatile private var voiceDucked = false
  @Volatile private var currentDuckMultiplier = 1f
  @Volatile private var duckRampSeq = 0L
  @Volatile private var trimStart = 0L
  @Volatile private var trimEnd = MAX_TRIM_MS
  @Volatile private var songLoopActive = false

  private var calmThread: Thread? = null
  private var songPlayer: MediaPlayer? = null
  private var loopWatcherThread: Thread? = null

  private fun effectiveVolume(): Float =
    (userVolume * currentDuckMultiplier).coerceIn(0.01f, 1f)

  @Synchronized
  fun setVoiceDucking(ducked: Boolean) {
    if (voiceDucked == ducked) return
    voiceDucked = ducked
    _state.value = _state.value.copy(isVoiceDucked = ducked)
    val startMult = currentDuckMultiplier
    val targetMult = if (ducked) VOICE_DUCK_MULTIPLIER else 1f
    val seq = ++duckRampSeq
    val steps = if (ducked) 12 else 16
    val stepDelayMs = 20L
    Thread({
      for (i in 1..steps) {
        if (duckRampSeq != seq) return@Thread
        val t = i.toFloat() / steps.toFloat()
        // Smooth ease-out curve
        val eased = 1f - (1f - t) * (1f - t)
        currentDuckMultiplier = startMult + (targetMult - startMult) * eased
        val v = effectiveVolume()
        runCatching { songPlayer?.setVolume(v, v) }
        try {
          Thread.sleep(stepDelayMs)
        } catch (_: InterruptedException) {
          return@Thread
        }
      }
      if (duckRampSeq == seq) {
        currentDuckMultiplier = targetMult
        val v = effectiveVolume()
        runCatching { songPlayer?.setVolume(v, v) }
      }
    }, "VeilDuckRamp").apply { isDaemon = true; start() }
  }

  @Synchronized
  fun setVolume(vol: Float) {
    val clamped = vol.coerceIn(0.05f, 1f)
    userVolume = clamped
    _state.value = _state.value.copy(volume = clamped)
    val v = effectiveVolume()
    runCatching { songPlayer?.setVolume(v, v) }
  }

  @Synchronized
  fun setQuality(quality: AudioQuality) {
    _state.value = _state.value.copy(quality = quality)
  }

  @Synchronized
  fun renameUserSong(newName: String) {
    val clean = newName.replace('\n', ' ').take(60)
    _state.value = _state.value.copy(songName = clean)
  }

  @Synchronized
  fun selectMode(mode: MusicSourceMode) {
    if (_state.value.mode == mode) return
    val wasPlaying = _state.value.isPlaying
    stopAllInternal()
    _state.value = _state.value.copy(mode = mode, isPlaying = false)
    if (wasPlaying) {
      if (mode == MusicSourceMode.CALM_SOUNDS) startCalm(currentCalmTrack)
      else if (_state.value.songPath.isNotBlank()) startSong()
    }
  }

  @Synchronized
  fun selectCalmTrack(track: CalmSoundTrack, autoPlay: Boolean = true) {
    currentCalmTrack = track
    stopSongInternal()
    _state.value = _state.value.copy(mode = MusicSourceMode.CALM_SOUNDS, activeCalmTrack = track)
    if (autoPlay && !calmRunning) startCalm(track)
  }

  @Synchronized
  fun cycleCalmTrack(): CalmSoundTrack {
    val list = CalmSoundTrack.entries
    val next = list[(list.indexOf(currentCalmTrack) + 1) % list.size]
    selectCalmTrack(next)
    return next
  }

  @Synchronized
  fun loadNoteMusic(data: NoteMusicData, autoPlay: Boolean) {
    stopAllInternal()
    val quality = AudioQuality.fromId(data.quality)
    if (data.mode == "my_song" && data.songPath.isNotBlank() && File(data.songPath).exists()) {
      val readablePath = CryptoVaultManager.resolveReadablePath(data.songPath)
      val dur = data.songDurationMs.takeIf { it > 1_000L } ?: probeDurationMs(readablePath).coerceAtLeast(1_000L)
      val s = data.trimStartMs.coerceIn(0L, (dur - 1_000L).coerceAtLeast(0L))
      val e = data.trimEndMs.coerceIn((s + 1_000L).coerceAtMost(dur), (s + MAX_TRIM_MS).coerceAtMost(dur))
      trimStart = s
      trimEnd = e
      _state.value = _state.value.copy(
        mode = MusicSourceMode.MY_SONG,
        songName = data.songName.ifBlank { "My Song" },
        songPath = data.songPath,
        songDurationMs = dur,
        trimStartMs = s,
        trimEndMs = e,
        quality = quality,
        isPlaying = false
      )
      if (autoPlay) startSong()
    } else {
      val track = CalmSoundTrack.fromId(data.calmTrackId)
      currentCalmTrack = track
      _state.value = _state.value.copy(
        mode = MusicSourceMode.CALM_SOUNDS,
        activeCalmTrack = track,
        quality = quality,
        isPlaying = false
      )
      if (autoPlay) startCalm(track)
    }
  }

  @Synchronized
  fun togglePlayForNote(data: NoteMusicData?) {
    if (_state.value.isPlaying) {
      stop()
    } else if (data != null) {
      loadNoteMusic(data, autoPlay = true)
    } else {
      togglePlay()
    }
  }

  @Synchronized
  fun toNoteMusicData(forceMode: MusicSourceMode? = null): NoteMusicData {
    val st = _state.value
    val targetMode = forceMode ?: st.mode
    val useSong = targetMode == MusicSourceMode.MY_SONG && st.songPath.isNotBlank() && File(st.songPath).exists()
    return if (useSong) {
      NoteMusicData(
        mode = "my_song",
        calmTrackId = st.activeCalmTrack.id,
        songName = st.songName.trim().ifBlank { "My Song" },
        songPath = st.songPath,
        songDurationMs = st.songDurationMs,
        trimStartMs = st.trimStartMs,
        trimEndMs = st.trimEndMs,
        quality = st.quality.id
      )
    } else {
      NoteMusicData(
        mode = "calm",
        calmTrackId = st.activeCalmTrack.id,
        songName = st.activeCalmTrack.label,
        quality = st.quality.id
      )
    }
  }

  /**
   * Uses MediaExtractor + MediaMuxer when supported to physically trim the selected <=30s
   * segment into a compact clip file; gracefully falls back to loop range for non-muxable codecs.
   */
  suspend fun trimCurrentSongIfSupported(context: Context): NoteMusicData = withContext(Dispatchers.IO) {
    val current = toNoteMusicData(forceMode = MusicSourceMode.MY_SONG)
    if (current.mode != "my_song" || current.songPath.isBlank()) return@withContext current
    val srcFile = CryptoVaultManager.resolveReadableFile(context, current.songPath)
    if (!srcFile.exists()) return@withContext current
    val spanMs = (current.trimEndMs - current.trimStartMs).coerceIn(1_000L, MAX_TRIM_MS)
    val needsTrim = current.songDurationMs > MAX_TRIM_MS + 1_500L || current.trimStartMs > 500L
    if (!needsTrim) return@withContext current

    val trimmedFile = tryMuxAudioTrim(
      context = context,
      srcPath = srcFile.absolutePath,
      startMs = current.trimStartMs,
      endMs = current.trimStartMs + spanMs
    )
    if (trimmedFile != null && trimmedFile.exists() && trimmedFile.length() > 1024L) {
      val trimmedDur = probeDurationMs(trimmedFile.absolutePath).coerceIn(1_000L, MAX_TRIM_MS)
      val updated = current.copy(
        songPath = trimmedFile.absolutePath,
        songDurationMs = trimmedDur,
        trimStartMs = 0L,
        trimEndMs = trimmedDur
      )
      synchronized(this@NoteMusicEngine) {
        val wasPlaying = _state.value.isPlaying
        loadNoteMusic(updated, autoPlay = wasPlaying)
      }
      updated
    } else {
      current
    }
  }

  private fun tryMuxAudioTrim(context: Context, srcPath: String, startMs: Long, endMs: Long): File? {
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    val dir = File(context.filesDir, "note_music").apply { mkdirs() }
    val outFile = File(dir, "clip_${System.currentTimeMillis()}.m4a")
    return try {
      extractor.setDataSource(srcPath)
      var audioTrackIdx = -1
      var audioFormat: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("audio/mp4a") || mime.startsWith("audio/aac")) {
          audioTrackIdx = i
          audioFormat = fmt
          break
        }
      }
      if (audioTrackIdx < 0 || audioFormat == null) return null
      extractor.selectTrack(audioTrackIdx)
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val muxTrackIdx = muxer.addTrack(audioFormat)
      muxer.start()

      val startUs = startMs * 1000L
      val endUs = endMs * 1000L
      extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
      val buf = ByteBuffer.allocate(256 * 1024)
      val info = MediaCodec.BufferInfo()
      var firstPtsUs = -1L

      while (true) {
        info.offset = 0
        info.size = extractor.readSampleData(buf, 0)
        if (info.size < 0) break
        val sampleTime = extractor.sampleTime
        if (sampleTime < 0L || sampleTime > endUs) break
        if (sampleTime >= startUs) {
          if (firstPtsUs < 0L) firstPtsUs = sampleTime
          info.presentationTimeUs = (sampleTime - firstPtsUs).coerceAtLeast(0L)
          info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            MediaCodec.BUFFER_FLAG_KEY_FRAME
          } else {
            0
          }
          muxer.writeSampleData(muxTrackIdx, buf, info)
        }
        extractor.advance()
      }
      muxer.stop()
      if (outFile.length() > 1024L) outFile else {
        runCatching { outFile.delete() }
        null
      }
    } catch (_: Throwable) {
      runCatching { outFile.delete() }
      null
    } finally {
      runCatching { muxer?.release() }
      runCatching { extractor.release() }
    }
  }

  @Synchronized
  fun togglePlay() {
    if (_state.value.isPlaying) {
      stop()
    } else if (_state.value.mode == MusicSourceMode.MY_SONG && _state.value.songPath.isNotBlank()) {
      startSong()
    } else {
      startCalm(currentCalmTrack)
    }
  }

  @Synchronized
  fun setTrimRange(startMs: Long, endMs: Long) {
    val dur = _state.value.songDurationMs.coerceAtLeast(1_000L)
    val safeStart = startMs.coerceIn(0L, (dur - 1_000L).coerceAtLeast(0L))
    val safeEnd = endMs.coerceIn((safeStart + 1_000L).coerceAtMost(dur), (safeStart + MAX_TRIM_MS).coerceAtMost(dur))
    trimStart = safeStart
    trimEnd = safeEnd
    _state.value = _state.value.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
    runCatching {
      val mp = songPlayer
      if (mp != null && mp.isPlaying) {
        val pos = mp.currentPosition.toLong()
        if (pos < safeStart || pos >= safeEnd) mp.seekTo(safeStart.toInt())
      }
    }
  }

  @Synchronized
  fun clearUserSong() {
    stopSongInternal()
    _state.value = _state.value.copy(
      songName = "", songPath = "", songDurationMs = 0L,
      trimStartMs = 0L, trimEndMs = MAX_TRIM_MS, isPlaying = calmRunning
    )
  }

  suspend fun importUserSong(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val dir = File(context.filesDir, "note_music").apply { mkdirs() }
      val rawName = resolveRawDisplayName(context, uri)
      val displayName = rawName.substringBeforeLast(".").ifBlank { "My Song" }.take(60)
      val ext = resolveAudioExtension(context, uri, rawName)
      val outFile = File(dir, "song_${System.currentTimeMillis()}.$ext")
      val input = context.contentResolver.openInputStream(uri) ?: return@runCatching false
      var total = 0L
      input.use { src ->
        FileOutputStream(outFile).use { dst ->
          val buf = ByteArray(16 * 1024)
          while (true) {
            val r = src.read(buf)
            if (r <= 0) break
            total += r
            if (total > MAX_SONG_IMPORT_BYTES) {
              runCatching { outFile.delete() }
              return@runCatching false
            }
            dst.write(buf, 0, r)
          }
          dst.flush()
        }
      }
      if (!outFile.exists() || outFile.length() <= 0L) return@runCatching false
      val safeDur = probeDurationMs(outFile.absolutePath).coerceAtLeast(1_000L)
      val initialEnd = safeDur.coerceAtMost(MAX_TRIM_MS)
      synchronized(this@NoteMusicEngine) {
        stopAllInternal()
        trimStart = 0L
        trimEnd = initialEnd
        _state.value = _state.value.copy(
          mode = MusicSourceMode.MY_SONG, songName = displayName,
          songPath = outFile.absolutePath, songDurationMs = safeDur,
          trimStartMs = 0L, trimEndMs = initialEnd, isPlaying = false
        )
        startSong()
      }
      true
    }.getOrDefault(false)
  }

  @Synchronized
  fun stop() {
    stopAllInternal()
    _state.value = _state.value.copy(isPlaying = false)
  }

  private fun stopAllInternal() {
    calmRunning = false
    calmThread = null
    stopSongInternal()
  }

  private fun stopSongInternal() {
    songLoopActive = false
    loopWatcherThread = null
    runCatching { songPlayer?.stop() }
    runCatching { songPlayer?.release() }
    songPlayer = null
  }

  private fun startSong() {
    val path = CryptoVaultManager.resolveReadablePath(_state.value.songPath)
    if (path.isBlank() || !File(path).exists()) return
    stopAllInternal()
    val mp = runCatching {
      MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        setDataSource(path)
        isLooping = true
        prepare()
        val actualDur = duration.toLong().coerceAtLeast(1_000L)
        if (_state.value.songDurationMs <= 1_000L && actualDur > 1_000L) {
          trimEnd = actualDur.coerceAtMost(MAX_TRIM_MS)
          _state.value = _state.value.copy(songDurationMs = actualDur, trimEndMs = trimEnd)
        }
        val v = effectiveVolume()
        setVolume(v, v)
        seekTo(trimStart.toInt().coerceAtLeast(0))
        start()
      }
    }.getOrNull() ?: run {
      _state.value = _state.value.copy(isPlaying = false)
      return
    }
    songPlayer = mp
    songLoopActive = true
    _state.value = _state.value.copy(isPlaying = true, mode = MusicSourceMode.MY_SONG)
    mp.setOnCompletionListener { player ->
      if (songLoopActive) runCatching { player.seekTo(trimStart.toInt().coerceAtLeast(0)); player.start() }
    }
    loopWatcherThread = Thread({
      while (songLoopActive) {
        try {
          Thread.sleep(120L)
          val player = songPlayer ?: break
          if (!songLoopActive) break
          if (player.isPlaying) {
            val pos = player.currentPosition.toLong()
            if (trimEnd > trimStart && pos >= trimEnd) player.seekTo(trimStart.toInt().coerceAtLeast(0))
          }
        } catch (_: Throwable) { break }
      }
    }, "VeilSongLooper").apply { isDaemon = true; start() }
  }

  private fun startCalm(track: CalmSoundTrack) {
    currentCalmTrack = track
    stopSongInternal()
    if (calmRunning) {
      _state.value = _state.value.copy(isPlaying = true, mode = MusicSourceMode.CALM_SOUNDS, activeCalmTrack = track)
      return
    }
    calmRunning = true
    _state.value = _state.value.copy(isPlaying = true, mode = MusicSourceMode.CALM_SOUNDS, activeCalmTrack = track)
    calmThread = Thread({
      val minBuf = AudioTrack.getMinBufferSize(
        SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
      ).coerceAtLeast(2048)
      val player = runCatching {
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
          )
          .setAudioFormat(
            AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
          )
          .setBufferSizeInBytes(minBuf * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
      }.getOrNull() ?: run {
        calmRunning = false
        _state.value = _state.value.copy(isPlaying = false)
        return@Thread
      }
      val buffer = ShortArray(1024)
      val rng = Random(System.nanoTime())
      var brown = 0.0
      var breathLp = 0.0
      var idx = 0L

      val pianoNotes = doubleArrayOf(261.63, 329.63, 392.00, 493.88, 440.00, 392.00, 329.63, 293.66)
      val guitarNotes = doubleArrayOf(196.00, 246.94, 293.66, 392.00, 329.63, 293.66, 246.94, 220.00)
      val fluteNotes = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 659.25, 587.33, 523.25, 440.00)
      val lofiChords = arrayOf(
        doubleArrayOf(130.81, 164.81, 196.00, 246.94),
        doubleArrayOf(110.00, 164.81, 196.00, 261.63),
        doubleArrayOf(174.61, 220.00, 261.63, 329.63),
        doubleArrayOf(146.83, 196.00, 246.94, 293.66)
      )

      try {
        player.play()
        while (calmRunning) {
          val mode = currentCalmTrack
          val vol = effectiveVolume().toDouble()
          for (i in buffer.indices) {
            val t = idx.toDouble() / SAMPLE_RATE.toDouble()
            val sample = when (mode) {
              CalmSoundTrack.LOFI -> {
                val w = rng.nextDouble(-1.0, 1.0)
                brown = (brown + w * 0.014).coerceIn(-0.48, 0.48) * 0.992
                val bar = ((t / 3.2).toInt()) % lofiChords.size
                val lt = t % 3.2
                val env = (1.0 - exp(-lt * 10.0)) * exp(-lt * 0.35)
                val chord = lofiChords[bar]
                val warm = sin(2.0 * PI * chord[0] * t) * 0.32 +
                  sin(2.0 * PI * chord[1] * t) * 0.24 +
                  sin(2.0 * PI * chord[2] * t) * 0.20 +
                  sin(2.0 * PI * chord[3] * t) * 0.14
                warm * env * 0.50 + brown * 0.18
              }
              CalmSoundTrack.PIANO -> {
                val beat = 1.5
                val f = pianoNotes[((t / beat).toInt()) % pianoNotes.size]
                val lt = t % beat
                val env = exp(-lt * 2.1) * (1.0 - exp(-lt * 55.0))
                (sin(2.0 * PI * f * t) * 0.56 +
                  sin(2.0 * PI * f * 2.0 * t) * 0.22 +
                  sin(2.0 * PI * f * 3.0 * t) * 0.08 +
                  sin(2.0 * PI * f * 0.5 * t) * 0.22) * env * 0.56
              }
              CalmSoundTrack.GUITAR -> {
                val beat = 0.72
                val step = ((t / beat).toInt()) % guitarNotes.size
                val f = guitarNotes[step]
                val lt = t % beat
                val bodyEnv = exp(-lt * 3.4) * (1.0 - exp(-lt * 95.0))
                val pluckBright = exp(-lt * 11.0)
                val body = sin(2.0 * PI * f * t) * 0.54 +
                  sin(2.0 * PI * f * 2.0 * t) * (0.28 * pluckBright + 0.12) +
                  sin(2.0 * PI * f * 3.0 * t) * (0.16 * pluckBright) +
                  sin(2.0 * PI * f * 4.0 * t) * (0.08 * pluckBright)
                body * bodyEnv * 0.58
              }
              CalmSoundTrack.FLUTE -> {
                val beat = 2.0
                val f = fluteNotes[((t / beat).toInt()) % fluteNotes.size]
                val lt = t % beat
                val env = (1.0 - exp(-lt * 4.2)) * exp(-lt * 0.65)
                val vibrato = 1.0 + 0.006 * sin(2.0 * PI * 4.8 * t)
                val breath = rng.nextDouble(-1.0, 1.0)
                breathLp = 0.90 * breathLp + 0.10 * breath
                val tone = sin(2.0 * PI * f * vibrato * t) * 0.64 +
                  sin(2.0 * PI * f * 2.0 * vibrato * t) * 0.14
                (tone + breathLp * 0.06) * env * 0.46
              }
            }
            buffer[i] = (sample * vol * Short.MAX_VALUE)
              .toInt()
              .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
              .toShort()
            idx++
          }
          player.write(buffer, 0, buffer.size)
        }
      } catch (_: Throwable) {
      } finally {
        runCatching { player.stop() }; runCatching { player.release() }
        calmRunning = false
        if (!songLoopActive) _state.value = _state.value.copy(isPlaying = false)
      }
    }, "VeilCalmSounds").apply { isDaemon = true; start() }
  }

  private fun probeDurationMs(path: String): Long {
    val r = MediaMetadataRetriever()
    return try {
      r.setDataSource(path)
      r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: MAX_TRIM_MS
    } catch (_: Throwable) { MAX_TRIM_MS } finally { runCatching { r.release() } }
  }

  private fun resolveRawDisplayName(context: Context, uri: Uri): String {
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
      }
    }
    return "My Song.mp3"
  }

  private fun resolveAudioExtension(context: Context, uri: Uri, rawName: String): String {
    val allowed = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus")
    val nameExt = rawName.substringAfterLast(".", "").lowercase()
    if (nameExt in allowed) return nameExt
    val mime = runCatching { context.contentResolver.getType(uri)?.lowercase() }.getOrNull().orEmpty()
    return when {
      mime.contains("mp4") || mime.contains("m4a") -> "m4a"
      mime.contains("aac") -> "aac"
      mime.contains("wav") -> "wav"
      mime.contains("ogg") -> "ogg"
      mime.contains("flac") -> "flac"
      mime.contains("opus") -> "opus"
      else -> "mp3"
    }
  }
}
