package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class MusicSourceMode {
  CALM_SOUNDS,
  MY_SONG
}

enum class CalmSoundTrack(val id: String, val label: String) {
  RAIN("rain", "Soft Rain"),
  PIANO("piano", "Piano"),
  LOFI("lofi", "Lo-Fi"),
  OCEAN("ocean", "Ocean Waves")
}

data class NoteMusicState(
  val isPlaying: Boolean = false,
  val mode: MusicSourceMode = MusicSourceMode.CALM_SOUNDS,
  val activeCalmTrack: CalmSoundTrack = CalmSoundTrack.RAIN,
  val songName: String = "",
  val songPath: String = "",
  val songDurationMs: Long = 0L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 30_000L,
  val volume: Float = 0.55f,
  val isVoiceDucked: Boolean = false
)

/**
 * Dual-mode Music engine supporting offline Calm Sounds and user-selected My Song
 * with a 30-second loop trimmer and automatic 15% volume ducking for Voice Notes.
 */
object NoteMusicEngine {
  const val MAX_TRIM_MS = 30_000L
  private const val VOICE_DUCK_MULTIPLIER = 0.15f
  private const val SAMPLE_RATE = 22050

  private val _state = MutableStateFlow(NoteMusicState())
  val state: StateFlow<NoteMusicState> = _state.asStateFlow()

  @Volatile private var calmRunning = false
  @Volatile private var currentCalmTrack = CalmSoundTrack.RAIN
  @Volatile private var userVolume = 0.55f
  @Volatile private var voiceDucked = false
  @Volatile private var trimStart = 0L
  @Volatile private var trimEnd = MAX_TRIM_MS

  private var calmThread: Thread? = null
  private var songPlayer: MediaPlayer? = null
  private var loopWatcherThread: Thread? = null
  @Volatile private var songLoopActive = false

  private fun effectiveVolume(): Float {
    return (userVolume * if (voiceDucked) VOICE_DUCK_MULTIPLIER else 1f).coerceIn(0.01f, 1f)
  }

  @Synchronized
  fun setVoiceDucking(ducked: Boolean) {
    if (voiceDucked == ducked) return
    voiceDucked = ducked
    _state.value = _state.value.copy(isVoiceDucked = ducked)
    val v = effectiveVolume()
    runCatching { songPlayer?.setVolume(v, v) }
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
  fun selectCalmTrack(track: CalmSoundTrack) {
    currentCalmTrack = track
    stopSongInternal()
    _state.value = _state.value.copy(mode = MusicSourceMode.CALM_SOUNDS, activeCalmTrack = track)
    if (!calmRunning) startCalm(track)
  }

  @Synchronized
  fun togglePlay() {
    if (_state.value.isPlaying) {
      stop()
    } else {
      when (_state.value.mode) {
        MusicSourceMode.CALM_SOUNDS -> startCalm(currentCalmTrack)
        MusicSourceMode.MY_SONG -> {
          if (_state.value.songPath.isNotBlank()) startSong() else startCalm(currentCalmTrack)
        }
      }
    }
  }

  @Synchronized
  fun setTrimRange(startMs: Long, endMs: Long) {
    val dur = _state.value.songDurationMs.coerceAtLeast(1_000L)
    val safeStart = startMs.coerceIn(0L, (dur - 1_000L).coerceAtLeast(0L))
    val maxAllowedEnd = (safeStart + MAX_TRIM_MS).coerceAtMost(dur)
    val safeEnd = endMs.coerceIn((safeStart + 1_000L).coerceAtMost(dur), maxAllowedEnd)
    trimStart = safeStart
    trimEnd = safeEnd
    _state.value = _state.value.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
    runCatching {
      val mp = songPlayer
      if (mp != null && mp.isPlaying) {
        val pos = mp.currentPosition.toLong()
        if (pos < safeStart || pos >= safeEnd) {
          mp.seekTo(safeStart.toInt())
        }
      }
    }
  }

  @Synchronized
  fun clearUserSong() {
    val oldPath = _state.value.songPath
    stopSongInternal()
    if (oldPath.isNotBlank()) runCatching { File(oldPath).delete() }
    _state.value = _state.value.copy(
      songName = "",
      songPath = "",
      songDurationMs = 0L,
      trimStartMs = 0L,
      trimEndMs = MAX_TRIM_MS,
      isPlaying = calmRunning
    )
  }

  /**
   * Copies user-selected audio from OpenDocument Uri into cacheDir/note_music/ before playback,
   * probes its duration, initializes a <=30s trim window, and starts playing.
   */
  suspend fun importUserSong(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val dir = File(context.cacheDir, "note_music").apply { mkdirs() }
      dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

      val rawName = resolveRawDisplayName(context, uri)
      val displayName = rawName.substringBeforeLast(".").ifBlank { "My Song" }
      val ext = resolveAudioExtension(context, uri, rawName)
      val outFile = File(dir, "song_${System.currentTimeMillis()}.$ext")
      val input = context.contentResolver.openInputStream(uri) ?: return@runCatching false
      input.use { src ->
        FileOutputStream(outFile).use { dst ->
          src.copyTo(dst)
        }
      }
      if (!outFile.exists() || outFile.length() <= 0L) return@runCatching false

      val durationMs = probeDurationMs(outFile.absolutePath)
      val safeDur = durationMs.coerceAtLeast(1_000L)
      val initialEnd = safeDur.coerceAtMost(MAX_TRIM_MS)

      synchronized(this@NoteMusicEngine) {
        stopAllInternal()
        trimStart = 0L
        trimEnd = initialEnd
        _state.value = _state.value.copy(
          mode = MusicSourceMode.MY_SONG,
          songName = displayName,
          songPath = outFile.absolutePath,
          songDurationMs = safeDur,
          trimStartMs = 0L,
          trimEndMs = initialEnd,
          isPlaying = false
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
    val path = _state.value.songPath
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
    }.getOrNull()

    if (mp == null) {
      _state.value = _state.value.copy(isPlaying = false)
      return
    }

    songPlayer = mp
    songLoopActive = true
    _state.value = _state.value.copy(isPlaying = true, mode = MusicSourceMode.MY_SONG)

    mp.setOnCompletionListener { player ->
      if (songLoopActive) {
        runCatching {
          player.seekTo(trimStart.toInt().coerceAtLeast(0))
          player.start()
        }
      }
    }

    loopWatcherThread = Thread({
      while (songLoopActive) {
        try {
          Thread.sleep(120L)
          val player = songPlayer ?: break
          if (!songLoopActive) break
          if (player.isPlaying) {
            val pos = player.currentPosition.toLong()
            val end = trimEnd
            val start = trimStart
            if (end > start && pos >= end) {
              player.seekTo(start.toInt().coerceAtLeast(0))
            }
          }
        } catch (_: Throwable) {
          break
        }
      }
    }, "VeilSongLooper").apply {
      isDaemon = true
      start()
    }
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
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(minBuf * 2)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      }.getOrNull()

      if (player == null) {
        calmRunning = false
        _state.value = _state.value.copy(isPlaying = false)
        return@Thread
      }

      val buffer = ShortArray(1024)
      val rng = Random(System.nanoTime())
      var brown = 0.0
      var p0 = 0.0
      var p1 = 0.0
      var p2 = 0.0
      var idx = 0L
      val pianoNotes = doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 523.25, 392.00, 329.63)

      try {
        player.play()
        while (calmRunning) {
          val mode = currentCalmTrack
          val vol = effectiveVolume().toDouble()
          for (i in buffer.indices) {
            val t = idx.toDouble() / SAMPLE_RATE.toDouble()
            val sample = when (mode) {
              CalmSoundTrack.RAIN -> {
                val w = rng.nextDouble(-1.0, 1.0)
                p0 = 0.997 * p0 + w * 0.029
                p1 = 0.985 * p1 + w * 0.032
                p2 = 0.950 * p2 + w * 0.048
                (p0 + p1 + p2 + w * 0.035) * 0.50
              }
              CalmSoundTrack.PIANO -> {
                val beatDur = 1.6
                val noteIdx = ((t / beatDur).toInt()) % pianoNotes.size
                val localT = t % beatDur
                val env = exp(-localT * 2.2) * (1.0 - exp(-localT * 45.0))
                val f = pianoNotes[noteIdx]
                val tone = sin(2.0 * PI * f * t) * 0.55 +
                  sin(2.0 * PI * (f * 2.0) * t) * 0.22 +
                  sin(2.0 * PI * (f * 0.5) * t) * 0.25
                tone * env * 0.55
              }
              CalmSoundTrack.LOFI -> {
                val w = rng.nextDouble(-1.0, 1.0)
                brown = (brown + w * 0.015).coerceIn(-0.55, 0.55) * 0.99
                val chord = sin(2.0 * PI * 130.81 * t) * 0.28 +
                  sin(2.0 * PI * 196.00 * t) * 0.19 +
                  sin(2.0 * PI * 246.94 * t) * 0.14
                val sway = 0.72 + 0.28 * sin(2.0 * PI * 0.25 * t)
                (chord * sway * 0.45) + (brown * 0.30)
              }
              CalmSoundTrack.OCEAN -> {
                val w = rng.nextDouble(-1.0, 1.0)
                brown = (brown + w * 0.03).coerceIn(-1.0, 1.0) * 0.994
                val swell = 0.35 + 0.65 * (0.5 + 0.5 * sin(2.0 * PI * 0.11 * t))
                brown * swell * 1.15
              }
            }
            val scaled = (sample * vol * Short.MAX_VALUE).toInt()
              .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer[i] = scaled.toShort()
            idx++
          }
          player.write(buffer, 0, buffer.size)
        }
      } catch (_: Throwable) {
        // Safe audio teardown
      } finally {
        runCatching { player.stop() }
        runCatching { player.release() }
        calmRunning = false
        if (!songLoopActive) {
          _state.value = _state.value.copy(isPlaying = false)
        }
      }
    }, "VeilCalmSounds").apply {
      isDaemon = true
      start()
    }
  }

  private fun probeDurationMs(path: String): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(path)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: MAX_TRIM_MS
    } catch (_: Throwable) {
      MAX_TRIM_MS
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun resolveRawDisplayName(context: Context, uri: Uri): String {
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val name = cursor.getString(0)?.trim()
          if (!name.isNullOrBlank()) return name
        }
      }
    }
    return "My Song.mp3"
  }

  private fun resolveAudioExtension(context: Context, uri: Uri, rawName: String): String {
    val allowed = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus", "3gp", "amr")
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
