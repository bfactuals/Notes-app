package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilThemeTokens

/**
 * Sleek Note-surface shimmer skeleton displayed immediately on frame 1 while `.veil`
 * packages are parsed and decrypted asynchronously on Dispatchers.IO.
 */
@Composable
fun VeilImportShimmerOverlay(
  reduceMotion: Boolean,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topPad = if (statusBarTop > 44.dp) statusBarTop + 8.dp else 48.dp

  val shimmerProgress = if (reduceMotion) {
    0.5f
  } else {
    val transition = rememberInfiniteTransition(label = "veil_import_shimmer")
    val animated by transition.animateFloat(
      initialValue = -0.5f,
      targetValue = 1.5f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1050, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "veil_import_progress"
    )
    animated
  }

  val baseLine = if (colors.isDark) {
    colors.muted.copy(alpha = 0.16f)
  } else {
    colors.muted.copy(alpha = 0.12f)
  }
  val highlightLine = if (colors.isDark) {
    colors.text.copy(alpha = 0.16f)
  } else {
    colors.surface.copy(alpha = 0.96f)
  }
  val sweepOffset = shimmerProgress * 920f
  val shimmerBrush = Brush.linearGradient(
    colors = listOf(baseLine, highlightLine, baseLine),
    start = Offset(sweepOffset - 260f, 0f),
    end = Offset(sweepOffset + 260f, 180f)
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(colors.bg)
      .navigationBarsPadding()
      .padding(top = topPad, start = 18.dp, end = 18.dp, bottom = 20.dp)
      .testTag("veil_import_shimmer_overlay"),
    verticalArrangement = Arrangement.spacedBy(18.dp)
  ) {
    // Top bar skeleton matching NoteEditorTopBar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(shimmerBrush)
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(3) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(shimmerBrush)
          )
        }
      }
    }

    // Title shimmer bar
    Box(
      modifier = Modifier
        .fillMaxWidth(0.64f)
        .height(26.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(shimmerBrush)
    )

    // Meta chip shimmer row
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        modifier = Modifier
          .width(74.dp)
          .height(24.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(shimmerBrush)
      )
      Box(
        modifier = Modifier
          .width(56.dp)
          .height(24.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(shimmerBrush)
      )
    }

    // Body lines skeleton
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      listOf(0.96f, 0.88f, 0.92f, 0.74f, 0.52f).forEach { fraction ->
        Box(
          modifier = Modifier
            .fillMaxWidth(fraction)
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(shimmerBrush)
        )
      }
    }

    // Subtle media / scratch card shimmer skeleton
    val cardShape = RoundedCornerShape(20.dp)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(cardShape)
        .background(colors.surface)
        .border(1.dp, colors.cardBorder, cardShape)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(0.45f)
          .height(14.dp)
          .clip(RoundedCornerShape(7.dp))
          .background(shimmerBrush)
      )
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(72.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(shimmerBrush)
      )
    }

    Spacer(modifier = Modifier.weight(1f))
  }
}
