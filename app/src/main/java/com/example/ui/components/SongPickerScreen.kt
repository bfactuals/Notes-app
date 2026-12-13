package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NoteMusicData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch

/**
 * Full-screen Song Picker & <=30s Trimmer harmoniously themed to the note's active colors.
 * Auto-launches the system audio picker when no song is selected yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongPickerScreen(
  screenBg: Color,
  tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  isColoredNote: Boolean,
  hasAttachedSong: Boolean,
  onDone: (NoteMusicData) -> Unit,
  onRemoveFromNote: () -> Unit,
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val state by NoteMusicEngine.state.collectAsState()
  var isBusy by remember { mutableStateOf(false) }
  var didAutoLaunchPicker by remember { mutableStateOf(false) }

  val primaryFill = if (isColoredNote) contentInk else colors.accent
  val onPrimaryFill = if (isColoredNote) {
    if (contentInk.luminance() > 0.45f) Color(0xFF141420) else Color.White
  } else {
    colors.onAccent
  }
  val subtleBorder = contentInk.copy(alpha = if (colors.isDark) 0.14f else 0.10f)

  val audioPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      isBusy = true
      scope.launch {
        val ok = NoteMusicEngine.importUserSong(context, uri)
        isBusy = false
        if (!ok) onMessage("Could not load song (max 16 MB).")
      }
    }
  }

  LaunchedEffect(Unit) {
    NoteMusicEngine.selectMode(MusicSourceMode.MY_SONG)
    if (state.songPath.isBlank() && !didAutoLaunchPicker) {
      didAutoLaunchPicker = true
      runCatching { audioPickerLauncher.launch(arrayOf("audio/*")) }
    }
  }

  Dialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(screenBg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .testTag("song_picker_screen")
    ) {
      // Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(tonalSurfaceColor)
            .tactilePress(scaleDown = 0.92f, hapticOnClick = true, enabled = !isBusy, role = Role.Button) {
              onDismiss()
            }
            .testTag("song_picker_close"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = contentInk, size = 20.dp)
        }

        Text(
          text = "Song",
          style = VeilTextStyles.editorTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
          color = contentInk
        )

        val canSave = state.songPath.isNotBlank() && !isBusy
        Box(
          modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (canSave) primaryFill else tonalSurfaceColor)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, enabled = canSave, role = Role.Button) {
              isBusy = true
              scope.launch {
                val trimmed = NoteMusicEngine.trimCurrentSongIfSupported(context)
                isBusy = false
                onDone(trimmed)
                onDismiss()
              }
            }
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("song_picker_done"),
          contentAlignment = Alignment.Center
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = onPrimaryFill)
          } else {
            Text(
              text = "Done",
              style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
              color = if (canSave) onPrimaryFill else mutedInk
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        if (state.songPath.isBlank()) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(tonalSurfaceColor)
              .border(1.dp, subtleBorder, RoundedCornerShape(22.dp))
              .padding(horizontal = 22.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(primaryFill.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center
            ) {
              SongDiscOutlineIcon(tint = contentInk, size = 26.dp)
            }
            Text(
              text = "Choose a song from your phone",
              style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
              color = contentInk
            )
            Text(
              text = "Pick any MP3, M4A, or WAV track and trim up to 30 seconds to loop with this note.",
              style = VeilTextStyles.meta.copy(fontSize = 13.sp, lineHeight = 18.sp),
              color = mutedInk
            )
            Box(
              modifier = Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(primaryFill)
                .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                  runCatching { audioPickerLauncher.launch(arrayOf("audio/*")) }
                    .onFailure { onMessage("No audio picker found.") }
                }
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("song_choose_button")
            ) {
              Text(
                text = "Browse Audio",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = onPrimaryFill
              )
            }
          }
        } else {
          // Editable Song Name + Preview Play Button
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(tonalSurfaceColor)
              .border(1.dp, subtleBorder, RoundedCornerShape(20.dp))
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(primaryFill)
                .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
                  NoteMusicEngine.togglePlay()
                }
                .testTag("song_preview_play_button"),
              contentAlignment = Alignment.Center
            ) {
              if (state.isPlaying && state.mode == MusicSourceMode.MY_SONG) {
                VeilIcons.PauseFill(tint = onPrimaryFill, size = 20.dp)
              } else {
                VeilIcons.PlayFill(tint = onPrimaryFill, size = 20.dp)
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                BasicTextField(
                  value = state.songName,
                  onValueChange = { NoteMusicEngine.renameUserSong(it) },
                  singleLine = true,
                  textStyle = VeilTextStyles.cardTitle.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentInk
                  ),
                  cursorBrush = SolidColor(contentInk),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("song_name_input")
                )
                Text(
                  text = "✎",
                  style = VeilTextStyles.meta.copy(fontSize = 13.sp),
                  color = mutedInk
                )
              }
              Text(
                text = "Total ${formatClipTime(state.songDurationMs)} · Tap title to rename",
                style = VeilTextStyles.meta.copy(fontSize = 12.sp),
                color = mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // <= 30s Clip Trimmer
          val durSec = (state.songDurationMs / 1000f).coerceAtLeast(1f)
          val startSec = (state.trimStartMs / 1000f).coerceIn(0f, (durSec - 1f).coerceAtLeast(0f))
          val endSec = (state.trimEndMs / 1000f).coerceIn(startSec + 1f, durSec)
          val clipLen = (endSec - startSec).toInt().coerceIn(1, 30)

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(tonalSurfaceColor)
              .border(1.dp, subtleBorder, RoundedCornerShape(20.dp))
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Clip Trimmer (max 30s)",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = contentInk
              )
              Text(
                text = "${formatClipTime(state.trimStartMs)} – ${formatClipTime(state.trimEndMs)} (${clipLen}s)",
                style = VeilTextStyles.meta.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = contentInk
              )
            }

            if (durSec > 1.5f) {
              RangeSlider(
                value = startSec..endSec,
                onValueChange = { range ->
                  val s = range.start.coerceIn(0f, (durSec - 1f).coerceAtLeast(0f))
                  var e = range.endInclusive.coerceIn(s + 1f, durSec)
                  if (e - s > 30f) e = (s + 30f).coerceAtMost(durSec)
                  NoteMusicEngine.setTrimRange((s * 1000L).toLong(), (e * 1000L).toLong())
                },
                valueRange = 0f..durSec,
                colors = SliderDefaults.colors(
                  thumbColor = primaryFill,
                  activeTrackColor = primaryFill,
                  inactiveTrackColor = contentInk.copy(alpha = 0.14f)
                ),
                modifier = Modifier.testTag("song_trim_slider")
              )
            }
          }

          // Quality Toggle (Standard / High)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(tonalSurfaceColor)
              .border(1.dp, subtleBorder, RoundedCornerShape(18.dp))
              .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Export Quality",
              style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
              color = contentInk
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              AudioQuality.entries.forEach { q ->
                val selected = state.quality == q
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) primaryFill else screenBg.copy(alpha = 0.7f))
                    .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                      NoteMusicEngine.setQuality(q)
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("song_quality_${q.id}")
                ) {
                  Text(
                    text = q.label,
                    style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = if (selected) onPrimaryFill else mutedInk
                  )
                }
              }
            }
          }

          // Slim 4dp Volume Slider
          SlimVolumeSliderCard(
            volume = state.volume,
            tonalSurfaceColor = tonalSurfaceColor,
            subtleBorder = subtleBorder,
            primaryFill = primaryFill,
            contentInk = contentInk,
            mutedInk = mutedInk,
            onVolumeChange = { NoteMusicEngine.setVolume(it) }
          )

          // Change Song / Remove actions
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tonalSurfaceColor)
                .border(1.dp, subtleBorder, RoundedCornerShape(14.dp))
                .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                  runCatching { audioPickerLauncher.launch(arrayOf("audio/*")) }
                    .onFailure { onMessage("No audio picker found.") }
                }
                .testTag("song_change_button"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Change Song",
                style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp),
                color = contentInk
              )
            }

            if (hasAttachedSong || state.songPath.isNotBlank()) {
              Box(
                modifier = Modifier
                  .heightIn(min = 46.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(colors.doodlePink.copy(alpha = 0.14f))
                  .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                    NoteMusicEngine.stop()
                    NoteMusicEngine.clearUserSong()
                    onRemoveFromNote()
                    onDismiss()
                  }
                  .padding(horizontal = 18.dp)
                  .testTag("song_remove_button"),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = "Remove",
                  style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.doodlePink
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SlimVolumeSliderCard(
  volume: Float,
  tonalSurfaceColor: Color,
  subtleBorder: Color,
  primaryFill: Color,
  contentInk: Color,
  mutedInk: Color,
  onVolumeChange: (Float) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(tonalSurfaceColor)
      .border(1.dp, subtleBorder, RoundedCornerShape(18.dp))
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Volume",
        style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
        color = contentInk
      )
      Text(
        text = "${(volume * 100).toInt()}%",
        style = VeilTextStyles.meta.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        color = mutedInk
      )
    }
    Slider(
      value = volume,
      onValueChange = onVolumeChange,
      valueRange = 0.05f..1f,
      track = { sliderState ->
        val fraction = ((sliderState.value - 0.05f) / 0.95f).coerceIn(0f, 1f)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(contentInk.copy(alpha = 0.14f))
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(fraction)
              .fillMaxHeight()
              .clip(CircleShape)
              .background(primaryFill)
          )
        }
      },
      thumb = {
        Box(
          modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(primaryFill)
        )
      },
      modifier = Modifier
        .fillMaxWidth()
        .testTag("music_volume_slider")
    )
  }
}

private fun formatClipTime(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
}
