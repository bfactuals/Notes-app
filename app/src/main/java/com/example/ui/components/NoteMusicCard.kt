package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteMusicData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Standalone inline Music / Song card shown inside the note editor.
 * Harmoniously themed to the note's active colors. Tapping X dismisses ONLY this card
 * while keeping audio playing and the 40dp Top-Bar Pill active.
 */
@Composable
fun NoteMusicCard(
  attachedMusic: NoteMusicData,
  isPlaying: Boolean,
  tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  isColoredNote: Boolean,
  onTogglePlay: () -> Unit,
  onOpenPicker: () -> Unit,
  onDismissCard: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val isSong = attachedMusic.mode == "my_song"
  val title = if (isSong) {
    attachedMusic.songName.ifBlank { "My Song" }
  } else {
    CalmSoundTrack.fromId(attachedMusic.calmTrackId).label
  }
  val subtitle = if (isSong) {
    val spanSec = ((attachedMusic.trimEndMs - attachedMusic.trimStartMs) / 1000L).coerceIn(1L, 30L)
    if (isPlaying) "Playing · ${spanSec}s loop" else "Song · ${spanSec}s loop"
  } else {
    if (isPlaying) "Playing · Background music" else "Music · Tap to play"
  }

  val playButtonBg = if (isColoredNote) contentInk else colors.accent
  val playIconTint = if (isColoredNote) {
    if (contentInk.luminance() > 0.45f) Color(0xFF141420) else Color.White
  } else {
    colors.onAccent
  }
  val borderColor = contentInk.copy(alpha = if (colors.isDark) 0.14f else 0.10f)
  val cardShape = RoundedCornerShape(18.dp)

  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(cardShape)
      .background(tonalSurfaceColor)
      .border(1.dp, borderColor, cardShape)
      .tactilePress(scaleDown = 0.99f, hapticOnClick = true, role = Role.Button) {
        onOpenPicker()
      }
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("inline_music_player_card"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(playButtonBg)
        .tactilePress(scaleDown = 0.90f, hapticOnClick = true, role = Role.Button) {
          onTogglePlay()
        }
        .semantics { contentDescription = if (isPlaying) "Pause music" else "Play music" }
        .testTag("inline_music_play_toggle"),
      contentAlignment = Alignment.Center
    ) {
      if (isPlaying) {
        VeilIcons.PauseFill(tint = playIconTint, size = 18.dp)
      } else {
        VeilIcons.PlayFill(tint = playIconTint, size = 18.dp)
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Text(
          text = title,
          style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
          color = contentInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false)
        )
        if (isPlaying) {
          AnimatedEqualizerBars(tint = contentInk, isPlaying = true)
        }
      }
      Text(
        text = subtitle,
        style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
        color = mutedInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(CircleShape)
        .background(contentInk.copy(alpha = 0.08f))
        .tactilePress(scaleDown = 0.90f, hapticOnClick = true, role = Role.Button) {
          onDismissCard()
        }
        .semantics { contentDescription = "Dismiss music card" }
        .testTag("inline_music_dismiss"),
      contentAlignment = Alignment.Center
    ) {
      VeilIcons.Close(tint = mutedInk, size = 15.dp)
    }
  }
}

@Composable
fun AnimatedEqualizerBars(
  tint: Color,
  isPlaying: Boolean,
  modifier: Modifier = Modifier
) {
  if (!isPlaying) {
    Canvas(modifier = modifier.size(width = 16.dp, height = 14.dp)) {
      val barW = size.width / 7f
      val heights = floatArrayOf(0.35f, 0.65f, 0.45f, 0.55f)
      heights.forEachIndexed { idx, hFrac ->
        val bh = size.height * hFrac
        drawRoundRect(
          color = tint.copy(alpha = 0.72f),
          topLeft = Offset(idx * barW * 1.85f, size.height - bh),
          size = Size(barW, bh),
          cornerRadius = CornerRadius(barW / 2f, barW / 2f)
        )
      }
    }
    return
  }

  val transition = rememberInfiniteTransition(label = "eq_wave")
  val p0 by transition.animateFloat(
    initialValue = 0.25f, targetValue = 0.95f,
    animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
    label = "b0"
  )
  val p1 by transition.animateFloat(
    initialValue = 0.90f, targetValue = 0.30f,
    animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
    label = "b1"
  )
  val p2 by transition.animateFloat(
    initialValue = 0.35f, targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
    label = "b2"
  )
  val p3 by transition.animateFloat(
    initialValue = 0.75f, targetValue = 0.22f,
    animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
    label = "b3"
  )

  Canvas(modifier = modifier.size(width = 16.dp, height = 14.dp)) {
    val barW = size.width / 7f
    val fracs = floatArrayOf(p0, p1, p2, p3)
    fracs.forEachIndexed { idx, hFrac ->
      val bh = (size.height * hFrac).coerceAtLeast(2.dp.toPx())
      drawRoundRect(
        color = tint,
        topLeft = Offset(idx * barW * 1.85f, size.height - bh),
        size = Size(barW, bh),
        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
      )
    }
  }
}
