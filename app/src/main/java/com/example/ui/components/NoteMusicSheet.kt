package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch

/**
 * Clean, non-technical Music sheet with two tabs: "Calm Sounds" and "My Song" (with 30s trimmer).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteMusicSheet(
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val musicState by NoteMusicEngine.state.collectAsState()
  var isImporting by remember { mutableStateOf(false) }
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

  val pickSongLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      isImporting = true
      scope.launch {
        val ok = NoteMusicEngine.importUserSong(context, uri)
        isImporting = false
        if (!ok) onMessage("Could not load that song.")
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 12.dp, bottom = 6.dp)
          .width(36.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.muted.copy(alpha = 0.3f))
      )
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .testTag("note_music_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Music",
          style = VeilTextStyles.cardTitle.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text
        )
        Box(
          modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (musicState.isPlaying) colors.accent else colors.accentContainer)
            .clickable(role = Role.Button) { NoteMusicEngine.togglePlay() }
            .padding(horizontal = 18.dp)
            .semantics { contentDescription = if (musicState.isPlaying) "Pause music" else "Play music" }
            .testTag("music_play_toggle"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = if (musicState.isPlaying) "Pause" else "Play",
            style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = if (musicState.isPlaying) colors.onAccent else colors.onAccentContainer
          )
        }
      }

      // 2-Tab Switch: Calm Sounds | My Song
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(14.dp))
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        MusicModeTab(
          label = "Calm Sounds",
          selected = musicState.mode == MusicSourceMode.CALM_SOUNDS,
          onClick = { NoteMusicEngine.selectMode(MusicSourceMode.CALM_SOUNDS) },
          tag = "music_tab_calm",
          modifier = Modifier.weight(1f)
        )
        MusicModeTab(
          label = "My Song",
          selected = musicState.mode == MusicSourceMode.MY_SONG,
          onClick = { NoteMusicEngine.selectMode(MusicSourceMode.MY_SONG) },
          tag = "music_tab_song",
          modifier = Modifier.weight(1f)
        )
      }

      if (musicState.mode == MusicSourceMode.CALM_SOUNDS) {
        CalmSoundTrack.entries.chunked(2).forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            pair.forEach { track ->
              val selected = musicState.activeCalmTrack == track
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (selected) colors.accentContainer else colors.bg)
                  .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else borderColor, RoundedCornerShape(14.dp))
                  .clickable(role = Role.Button) { NoteMusicEngine.selectCalmTrack(track) }
                  .testTag("calm_track_${track.id}"),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = track.label,
                  style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                  color = if (selected) colors.onAccentContainer else colors.text
                )
              }
            }
          }
        }
      } else {
        // My Song Tab + 30s Trimmer
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (musicState.songPath.isBlank()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accent)
                .clickable(enabled = !isImporting, role = Role.Button) {
                  pickSongLauncher.launch(arrayOf("audio/*"))
                }
                .testTag("music_choose_song_button"),
              contentAlignment = Alignment.Center
            ) {
              if (isImporting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.onAccent, strokeWidth = 2.dp)
              } else {
                Text(
                  text = "Choose Song",
                  style = VeilTextStyles.labelChip.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.onAccent
                )
              }
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = musicState.songName.ifBlank { "My Song" },
                  style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.text,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                val clipLenSec = ((musicState.trimEndMs - musicState.trimStartMs) / 1000L).coerceAtLeast(1L)
                Text(
                  text = "${formatAudioMs(musicState.trimStartMs)} – ${formatAudioMs(musicState.trimEndMs)} (${clipLenSec}s loop)",
                  style = VeilTextStyles.meta.copy(fontSize = 12.sp),
                  color = colors.muted
                )
              }
              TextButton(
                onClick = { pickSongLauncher.launch(arrayOf("audio/*")) },
                enabled = !isImporting,
                modifier = Modifier.testTag("music_change_song_button")
              ) {
                Text("Change", color = colors.accent, fontWeight = FontWeight.SemiBold)
              }
              TextButton(
                onClick = { NoteMusicEngine.clearUserSong() },
                modifier = Modifier.testTag("music_remove_song_button")
              ) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
              }
            }

            // 30-Second Clip Trimmer
            val totalDur = musicState.songDurationMs.coerceAtLeast(1_000L).toFloat()
            val curRange = musicState.trimStartMs.toFloat().coerceIn(0f, totalDur)..
              musicState.trimEndMs.toFloat().coerceIn(0f, totalDur)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text("Trim (up to 30s)", style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
                Text(formatAudioMs(musicState.songDurationMs), style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
              }
              RangeSlider(
                value = curRange,
                onValueChange = { next ->
                  var s = next.start.toLong()
                  var e = next.endInclusive.toLong()
                  if (e - s > NoteMusicEngine.MAX_TRIM_MS) {
                    if (kotlin.math.abs(s - musicState.trimStartMs) > kotlin.math.abs(e - musicState.trimEndMs)) {
                      e = (s + NoteMusicEngine.MAX_TRIM_MS).coerceAtMost(musicState.songDurationMs)
                    } else {
                      s = (e - NoteMusicEngine.MAX_TRIM_MS).coerceAtLeast(0L)
                    }
                  }
                  NoteMusicEngine.setTrimRange(s, e)
                },
                valueRange = 0f..totalDur,
                colors = SliderDefaults.colors(
                  thumbColor = colors.accent,
                  activeTrackColor = colors.accent,
                  inactiveTrackColor = colors.muted.copy(alpha = 0.25f)
                ),
                modifier = Modifier.testTag("music_trim_slider")
              )
            }
          }
        }
      }

      // Volume Slider
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = "Volume", style = VeilTextStyles.meta.copy(fontSize = 12.sp), color = colors.muted)
        Slider(
          value = musicState.volume,
          onValueChange = { NoteMusicEngine.setVolume(it) },
          valueRange = 0.05f..1f,
          colors = SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.muted.copy(alpha = 0.25f)
          ),
          modifier = Modifier.testTag("music_volume_slider")
        )
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
private fun MusicModeTab(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  Box(
    modifier = modifier
      .height(40.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) colors.accent else Color.Transparent)
      .clickable(role = Role.Button, onClick = onClick)
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
      color = if (selected) colors.onAccent else colors.text
    )
  }
}

fun formatAudioMs(ms: Long): String {
  val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
  val m = totalSec / 60
  val s = totalSec % 60
  return "%d:%02d".format(m, s)
}
