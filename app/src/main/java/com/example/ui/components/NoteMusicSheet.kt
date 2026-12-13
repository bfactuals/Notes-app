package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteMusicData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteMusicSheet(
  hasAttachedMusic: Boolean = false,
  onDone: (NoteMusicData) -> Unit = {},
  onRemoveFromNote: () -> Unit = {},
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val state by NoteMusicEngine.state.collectAsState()
  var isImportingSong by remember { mutableStateOf(false) }

  val audioPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      isImportingSong = true
      scope.launch {
        val ok = NoteMusicEngine.importUserSong(context, uri)
        isImportingSong = false
        if (!ok) onMessage("Could not load that audio file.")
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Music",
            style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp),
            color = colors.text
          )
          Text(
            text = if (state.isVoiceDucked) "Lowered while Voice Note plays" else "Calm Sounds or your own song",
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = colors.muted
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(if (state.isPlaying) colors.accentSoft else colors.bg)
              .border(1.dp, if (state.isPlaying) colors.accent else colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
              .clickable(role = Role.Button) { NoteMusicEngine.togglePlay() }
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("music_toggle_play_button")
          ) {
            Text(
              text = if (state.isPlaying) "Pause" else "Play",
              style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
              color = if (state.isPlaying) colors.accent else colors.text
            )
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(colors.accent)
              .clickable(role = Role.Button) {
                onDone(NoteMusicEngine.toNoteMusicData())
                onDismiss()
              }
              .padding(horizontal = 14.dp, vertical = 8.dp)
              .testTag("music_sheet_done_button")
          ) {
            Text(
              text = "Done",
              style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
              color = colors.onAccent
            )
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        MusicModeTab(
          label = "Calm Sounds",
          selected = state.mode == MusicSourceMode.CALM_SOUNDS,
          onClick = { NoteMusicEngine.selectMode(MusicSourceMode.CALM_SOUNDS) },
          modifier = Modifier.weight(1f).testTag("music_tab_calm")
        )
        MusicModeTab(
          label = "My Song",
          selected = state.mode == MusicSourceMode.MY_SONG,
          onClick = { NoteMusicEngine.selectMode(MusicSourceMode.MY_SONG) },
          modifier = Modifier.weight(1f).testTag("music_tab_my_song")
        )
      }

      if (state.mode == MusicSourceMode.CALM_SOUNDS) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Choose a sound",
            style = VeilTextStyles.labelChip,
            color = colors.muted
          )
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(colors.accentSoft)
              .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
              .clickable(role = Role.Button) { NoteMusicEngine.cycleCalmTrack() }
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("music_calm_cycle_chip")
          ) {
            Text(
              text = "Next · ${state.activeCalmTrack.label}",
              style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.accent
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          CalmSoundTrack.entries.forEach { track ->
            val selected = state.activeCalmTrack == track
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) colors.accentSoft else colors.bg)
                .border(1.dp, if (selected) colors.accent else colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { NoteMusicEngine.selectCalmTrack(track) }
                .padding(vertical = 14.dp, horizontal = 8.dp)
                .testTag("music_calm_${track.id}"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = track.label,
                style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                color = if (selected) colors.accent else colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bg)
            .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = state.songName.ifBlank { "No song selected" },
                style = VeilTextStyles.labelChip.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = if (state.songPath.isNotBlank()) "Loops selected 30s clip" else "Pick MP3, M4A, or WAV from your phone",
                style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                color = colors.muted
              )
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accent)
                .clickable(enabled = !isImportingSong, role = Role.Button) {
                  runCatching { audioPickerLauncher.launch(arrayOf("audio/*")) }
                    .onFailure { onMessage("No audio picker found.") }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("music_pick_song_button")
            ) {
              Text(
                text = if (isImportingSong) "Loading…" else if (state.songPath.isNotBlank()) "Change" else "Choose Song",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onAccent
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Audio Quality",
              style = VeilTextStyles.labelChip.copy(fontSize = 12.sp),
              color = colors.muted
            )
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                .padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              AudioQuality.entries.forEach { q ->
                val active = state.quality == q
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) colors.accent else colors.surface)
                    .clickable(role = Role.Button) { NoteMusicEngine.setQuality(q) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("music_quality_${q.id}")
                ) {
                  Text(
                    text = q.label,
                    style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = if (active) colors.onAccent else colors.muted
                  )
                }
              }
            }
          }

          if (state.songPath.isNotBlank() && state.songDurationMs > 0L) {
            val total = state.songDurationMs.coerceAtLeast(1_000L).toFloat()
            val startF = state.trimStartMs.toFloat().coerceIn(0f, total)
            val endF = state.trimEndMs.toFloat().coerceIn(startF, total)
            val clipSec = ((state.trimEndMs - state.trimStartMs) / 1000L).coerceIn(1L, 30L)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                text = "Trim (${clipSec}s max 30s)",
                style = VeilTextStyles.labelChip.copy(fontSize = 12.sp),
                color = colors.accent
              )
              Text(
                text = "${formatAudioMs(state.trimStartMs)} – ${formatAudioMs(state.trimEndMs)}",
                style = VeilTextStyles.meta.copy(fontSize = 12.sp),
                color = colors.muted
              )
            }
            RangeSlider(
              value = startF..endF,
              onValueChange = { range ->
                val rawS = range.start.toLong()
                var rawE = range.endInclusive.toLong()
                if (rawE - rawS > NoteMusicEngine.MAX_TRIM_MS) rawE = rawS + NoteMusicEngine.MAX_TRIM_MS
                if (rawE - rawS < 1_000L) rawE = (rawS + 1_000L).coerceAtMost(state.songDurationMs)
                NoteMusicEngine.setTrimRange(rawS, rawE)
              },
              valueRange = 0f..total,
              colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Volume", style = VeilTextStyles.labelChip, color = colors.muted)
          Text("${(state.volume * 100).toInt()}%", style = VeilTextStyles.meta, color = colors.muted)
        }
        Slider(
          value = state.volume,
          onValueChange = { NoteMusicEngine.setVolume(it) },
          valueRange = 0.05f..1f,
          colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
        )
      }

      if (hasAttachedMusic) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bg)
            .clickable(role = Role.Button) {
              NoteMusicEngine.stop()
              onRemoveFromNote()
              onDismiss()
            }
            .padding(vertical = 10.dp)
            .testTag("music_remove_from_note"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Remove music from this note",
            style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp),
            color = colors.muted
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}

@Composable
private fun MusicModeTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val colors = VeilThemeTokens.colors
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) colors.surface else colors.bg)
      .border(1.dp, if (selected) colors.accent.copy(alpha = 0.5f) else colors.bg, RoundedCornerShape(10.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .padding(vertical = 10.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
      color = if (selected) colors.accent else colors.muted
    )
  }
}

internal fun formatAudioMs(ms: Long): String {
  val sec = (ms.coerceAtLeast(0L) / 1000L).toInt()
  return "%d:%02d".format(sec / 60, sec % 60)
}
