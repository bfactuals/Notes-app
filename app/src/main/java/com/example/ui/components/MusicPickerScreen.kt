package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NoteMusicData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Full-screen 4-track Music Picker (Lo-Fi, Piano, Guitar, Flute) harmoniously themed
 * to the active note's background color.
 */
@Composable
fun MusicPickerScreen(
  screenBg: Color,
  tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  isColoredNote: Boolean,
  hasAttachedMusic: Boolean,
  onDone: (NoteMusicData) -> Unit,
  onRemoveFromNote: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val state by NoteMusicEngine.state.collectAsState()

  val primaryFill = if (isColoredNote) contentInk else colors.accent
  val onPrimaryFill = if (isColoredNote) {
    if (contentInk.luminance() > 0.45f) Color(0xFF141420) else Color.White
  } else {
    colors.onAccent
  }
  val subtleBorder = contentInk.copy(alpha = if (colors.isDark) 0.14f else 0.10f)

  LaunchedEffect(Unit) {
    NoteMusicEngine.selectMode(MusicSourceMode.CALM_SOUNDS)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(screenBg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("music_picker_screen")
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
            .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
              onDismiss()
            }
            .testTag("music_picker_close"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = contentInk, size = 20.dp)
        }

        Text(
          text = "Music",
          style = VeilTextStyles.editorTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
          color = contentInk
        )

        Box(
          modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(primaryFill)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
              val data = NoteMusicEngine.toNoteMusicData(forceMode = MusicSourceMode.CALM_SOUNDS)
              onDone(data)
              onDismiss()
            }
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("music_picker_done"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Done",
            style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = onPrimaryFill
          )
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "Choose a calm background track",
          style = VeilTextStyles.meta.copy(fontSize = 13.sp),
          color = mutedInk,
          modifier = Modifier.padding(bottom = 2.dp)
        )

        CalmSoundTrack.entries.forEach { track ->
          val isSelected = state.activeCalmTrack == track
          val isThisPlaying = isSelected && state.isPlaying && state.mode == MusicSourceMode.CALM_SOUNDS
          val cardBg = if (isSelected) primaryFill.copy(alpha = 0.14f) else tonalSurfaceColor
          val cardBorder = if (isSelected) primaryFill.copy(alpha = 0.55f) else subtleBorder

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(cardBg)
              .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
              .tactilePress(scaleDown = 0.98f, hapticOnClick = true, role = Role.Button) {
                if (isThisPlaying) {
                  NoteMusicEngine.stop()
                } else {
                  NoteMusicEngine.selectCalmTrack(track, autoPlay = true)
                }
              }
              .padding(horizontal = 14.dp, vertical = 14.dp)
              .testTag("music_track_card_${track.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (isSelected) primaryFill else screenBg.copy(alpha = 0.72f)),
              contentAlignment = Alignment.Center
            ) {
              if (isThisPlaying) {
                VeilIcons.PauseFill(tint = onPrimaryFill, size = 18.dp)
              } else {
                VeilIcons.PlayFill(
                  tint = if (isSelected) onPrimaryFill else contentInk,
                  size = 18.dp
                )
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = track.label,
                style = VeilTextStyles.cardTitle.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = contentInk
              )
              Text(
                text = track.subtitle,
                style = VeilTextStyles.meta.copy(fontSize = 12.sp),
                color = mutedInk
              )
            }

            if (isThisPlaying) {
              AnimatedEqualizerBars(tint = contentInk, isPlaying = true)
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        SlimVolumeSliderCard(
          volume = state.volume,
          tonalSurfaceColor = tonalSurfaceColor,
          subtleBorder = subtleBorder,
          primaryFill = primaryFill,
          contentInk = contentInk,
          mutedInk = mutedInk,
          onVolumeChange = { NoteMusicEngine.setVolume(it) }
        )

        if (hasAttachedMusic) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.doodlePink.copy(alpha = 0.14f))
              .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                NoteMusicEngine.stop()
                onRemoveFromNote()
                onDismiss()
              }
              .testTag("music_remove_button"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Remove Music from Note",
              style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.doodlePink
            )
          }
        }
      }
    }
  }
}
