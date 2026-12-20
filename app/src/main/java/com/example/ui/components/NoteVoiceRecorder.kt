package com.example.ui.components

import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.backup.CryptoVaultManager
import com.example.data.VoiceNoteData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class VoicePlaybackState(
  val playingPath: String? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L
)

/**
 * Plays saved AAC (.m4a) Voice Notes and ducks Music to 15% while active.
 */
object NoteVoicePlayer {
  private val _state = MutableStateFlow(VoicePlaybackState())
  val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

  private var player: MediaPlayer? = null
  @Volatile private var progressActive = false

  @Synchronized
  fun togglePlay(filePath: String, fallbackDurationMs: Long) {
    if (_state.value.playingPath == filePath && _state.value.isPlaying) {
      stop()
      return
    }
    stop()
    val f = CryptoVaultManager.resolveReadableFile(null, filePath)
    if (!f.exists() || f.length() < 256L) return

    val mp = runCatching {
      MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )
        setDataSource(f.absolutePath)
        prepare()
        setVolume(1f, 1f)
        start()
      }
    }.getOrNull() ?: return

    player = mp
    progressActive = true
    NoteMusicEngine.setVoiceDucking(true)
    val dur = mp.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(1_000L)
    _state.value = VoicePlaybackState(playingPath = filePath, isPlaying = true, positionMs = 0L, durationMs = dur)

    mp.setOnCompletionListener { stop() }
    mp.setOnErrorListener { _, _, _ -> stop(); true }

    Thread({
      while (progressActive) {
        try {
          Thread.sleep(90L)
          val active = player ?: break
          if (!progressActive || !active.isPlaying) break
          _state.value = _state.value.copy(positionMs = active.currentPosition.toLong())
        } catch (_: Throwable) {
          break
        }
      }
    }, "VeilVoicePlayer").apply { isDaemon = true; start() }
  }

  @Synchronized
  fun stop() {
    progressActive = false
    runCatching { player?.stop() }
    runCatching { player?.reset() }
    runCatching { player?.release() }
    player = null
    NoteMusicEngine.setVoiceDucking(false)
    _state.value = VoicePlaybackState()
  }
}

private fun probeVoiceDurationMs(path: String, fallbackMs: Long): Long {
  val retriever = MediaMetadataRetriever()
  return try {
    retriever.setDataSource(CryptoVaultManager.resolveReadablePath(path))
    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
      ?.takeIf { it > 0L } ?: fallbackMs.coerceAtLeast(1_000L)
  } catch (_: Throwable) {
    fallbackMs.coerceAtLeast(1_000L)
  } finally {
    runCatching { retriever.release() }
  }
}

/**
 * Bottom sheet for recording real AAC (.m4a) Voice Notes with proper IO flush/release.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRecorderSheet(
  onSaved: (VoiceNoteData) -> Unit,
  onDismiss: () -> Unit,
  onError: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
  var outputFile by remember { mutableStateOf<File?>(null) }
  var startMs by remember { mutableLongStateOf(0L) }
  var elapsedMs by remember { mutableLongStateOf(0L) }
  var isSaving by remember { mutableStateOf(false) }
  var ampHistory by remember { mutableStateOf(List(22) { 0.14f }) }

  suspend fun stopAndReleaseRecorder(deleteFile: Boolean): File? = withContext(Dispatchers.IO) {
    val r = recorder
    val f = outputFile
    recorder = null
    if (r != null) {
      // Ensure at least ~450ms captured so AAC encoder writes a valid moov atom
      val elapsed = System.currentTimeMillis() - startMs
      if (!deleteFile && elapsed in 1L..450L) {
        runCatching { Thread.sleep(460L - elapsed) }
      }
      runCatching { r.stop() }
      runCatching { r.reset() }
      runCatching { r.release() }
    }
    NoteMusicEngine.setVoiceDucking(false)
    if (deleteFile) {
      f?.let { runCatching { it.delete() } }
      outputFile = null
      null
    } else {
      f
    }
  }

  LaunchedEffect(Unit) {
    NoteVoicePlayer.stop()
    NoteMusicEngine.setVoiceDucking(true)
    val startedPair = withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.filesDir, "note_voice").apply { mkdirs() }
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          MediaRecorder(context)
        } else {
          @Suppress("DEPRECATION")
          MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioChannels(1)
        mr.setAudioEncodingBitRate(128_000)
        mr.setAudioSamplingRate(44_100)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        mr to file
      }.getOrNull()
    }

    if (startedPair == null) {
      NoteMusicEngine.setVoiceDucking(false)
      onError("Could not start microphone recording.")
      onDismiss()
      return@LaunchedEffect
    }

    recorder = startedPair.first
    outputFile = startedPair.second
    startMs = System.currentTimeMillis()

    while (recorder != null && !isSaving) {
      elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
      val amp = runCatching { (recorder?.maxAmplitude ?: 0) / 20000f }.getOrDefault(0.15f).coerceIn(0.12f, 1f)
      ampHistory = ampHistory.drop(1) + amp
      delay(85L)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      val r = recorder
      recorder = null
      if (r != null) {
        runCatching { r.stop() }
        runCatching { r.reset() }
        runCatching { r.release() }
        outputFile?.let { runCatching { it.delete() } }
        NoteMusicEngine.setVoiceDucking(false)
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = {
      if (!isSaving) {
        scope.launch { stopAndReleaseRecorder(deleteFile = true); onDismiss() }
      }
    },
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 14.dp)
        .testTag("voice_recorder_sheet"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
        Text(
          text = if (isSaving) "Saving Voice…" else "Recording Voice",
          style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text
        )
      }

      Text(
        text = formatAudioMs(elapsedMs),
        style = VeilTextStyles.editorTitle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
        color = colors.text
      )

      Row(
        modifier = Modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
      ) {
        ampHistory.forEach { level ->
          Box(
            modifier = Modifier
              .width(5.dp)
              .height((8f + level * 34f).dp)
              .clip(CircleShape)
              .background(colors.accent.copy(alpha = 0.85f))
          )
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .clickable(enabled = !isSaving, role = Role.Button) {
              scope.launch { stopAndReleaseRecorder(deleteFile = true); onDismiss() }
            }
            .testTag("voice_record_cancel"),
          contentAlignment = Alignment.Center
        ) {
          Text("Cancel", style = VeilTextStyles.labelChip.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = colors.text)
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accent)
            .clickable(enabled = !isSaving, role = Role.Button) {
              isSaving = true
              scope.launch {
                val measuredFallback = (System.currentTimeMillis() - startMs).coerceAtLeast(1_000L)
                val savedFile = stopAndReleaseRecorder(deleteFile = false)
                val valid = savedFile != null && savedFile.exists() && savedFile.length() > 512L
                if (valid && savedFile != null) {
                  val actualDur = withContext(Dispatchers.IO) {
                    probeVoiceDurationMs(savedFile.absolutePath, measuredFallback)
                  }
                  onSaved(
                    VoiceNoteData(
                      id = System.currentTimeMillis(),
                      filePath = savedFile.absolutePath,
                      durationMs = actualDur
                    )
                  )
                } else {
                  savedFile?.let { runCatching { it.delete() } }
                  onError("Recording was too short or empty.")
                }
                onDismiss()
              }
            }
            .testTag("voice_record_save"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = if (isSaving) "Saving…" else "Save",
            style = VeilTextStyles.labelChip.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

private val VOICE_WAVEFORM_PATTERN = floatArrayOf(
  0.35f, 0.72f, 0.50f, 0.90f, 0.62f, 0.40f, 0.85f, 1.0f, 0.58f, 0.45f,
  0.78f, 0.65f, 0.92f, 0.48f, 0.70f, 0.82f, 0.38f, 0.66f, 0.54f, 0.32f
)

/**
 * Playable inline Voice Note card with waveform bars and live timer.
 */
@Composable
fun InlineVoiceNotesSection(
  voiceNotes: List<VoiceNoteData>,
  isReadOnlyMode: Boolean,
  tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  onDeleteVoiceNote: (VoiceNoteData) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val playback by NoteVoicePlayer.state.collectAsState()
  val borderColor = contentInk.copy(alpha = 0.12f)

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    voiceNotes.forEach { vn ->
      val isThisPlaying = playback.playingPath == vn.filePath && playback.isPlaying
      val activeDur = if (isThisPlaying && playback.durationMs > 0L) playback.durationMs else vn.durationMs.coerceAtLeast(1_000L)
      val progress = if (isThisPlaying) (playback.positionMs.toFloat() / activeDur.toFloat()).coerceIn(0f, 1f) else 0f

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(tonalSurfaceColor)
          .border(1.dp, borderColor, RoundedCornerShape(16.dp))
          .padding(horizontal = 10.dp, vertical = 9.dp)
          .testTag("voice_note_card_${vn.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable(role = Role.Button) { NoteVoicePlayer.togglePlay(vn.filePath, vn.durationMs) }
            .semantics { contentDescription = if (isThisPlaying) "Pause voice note" else "Play voice note" }
            .testTag("voice_note_play_${vn.id}"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = if (isThisPlaying) "❚❚" else "▶",
            color = colors.onAccent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = "Voice",
              style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
              color = contentInk
            )
            Text(
              text = if (isThisPlaying) "${formatAudioMs(playback.positionMs)} / ${formatAudioMs(activeDur)}" else formatAudioMs(activeDur),
              style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
              color = mutedInk
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth().height(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            val activeCount = (progress * VOICE_WAVEFORM_PATTERN.size).toInt()
            VOICE_WAVEFORM_PATTERN.forEachIndexed { idx, amp ->
              val filled = isThisPlaying && idx <= activeCount
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height((5f + amp * 13f).dp)
                  .clip(CircleShape)
                  .background(if (filled) colors.accent else contentInk.copy(alpha = 0.22f))
              )
            }
          }
        }

        if (!isReadOnlyMode) {
          IconButton(
            onClick = {
              if (playback.playingPath == vn.filePath) NoteVoicePlayer.stop()
              runCatching { File(vn.filePath).delete() }
              onDeleteVoiceNote(vn)
            },
            modifier = Modifier
              .size(42.dp)
              .semantics { contentDescription = "Delete voice note" }
              .testTag("voice_note_delete_${vn.id}")
          ) {
            VeilIcons.Trash(tint = mutedInk, size = 18.dp)
          }
        }
      }
    }
  }
}
