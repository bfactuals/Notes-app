package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilThemeTokens

private data class SkeletonCardSpec(
  val height: Dp,
  val hasChip: Boolean,
  val lineCount: Int
)

private val HOME_SKELETON_SPECS = listOf(
  SkeletonCardSpec(height = 148.dp, hasChip = true, lineCount = 3),
  SkeletonCardSpec(height = 118.dp, hasChip = false, lineCount = 2),
  SkeletonCardSpec(height = 166.dp, hasChip = true, lineCount = 4),
  SkeletonCardSpec(height = 132.dp, hasChip = false, lineCount = 3),
  SkeletonCardSpec(height = 154.dp, hasChip = true, lineCount = 3),
  SkeletonCardSpec(height = 124.dp, hasChip = false, lineCount = 2)
)

/**
 * 6 clean Shimmer Skeleton placeholder cards with smooth horizontal light-sweep animation
 * shown while Room loads notes on launch or during a theme switch.
 */
@Composable
fun HomeShimmerSkeletonGrid(
  isGridView: Boolean,
  reduceMotion: Boolean,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  val shimmerProgress = if (reduceMotion) {
    0.5f
  } else {
    val transition = rememberInfiniteTransition(label = "home_shimmer_sweep")
    val animated by transition.animateFloat(
      initialValue = -0.5f,
      targetValue = 1.5f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1150, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "home_shimmer_progress"
    )
    animated
  }

  val baseCard = colors.surface
  val baseLine = if (colors.isDark) {
    colors.muted.copy(alpha = 0.14f)
  } else {
    colors.muted.copy(alpha = 0.11f)
  }
  val highlightLine = if (colors.isDark) {
    colors.text.copy(alpha = 0.14f)
  } else {
    colors.surface.copy(alpha = 0.92f)
  }

  val sweepOffset = shimmerProgress * 900f
  val barBrush = Brush.linearGradient(
    colors = listOf(baseLine, highlightLine, baseLine),
    start = Offset(sweepOffset - 260f, 0f),
    end = Offset(sweepOffset + 260f, 180f)
  )

  LazyVerticalStaggeredGrid(
    columns = StaggeredGridCells.Fixed(if (isGridView) 2 else 1),
    userScrollEnabled = false,
    modifier = modifier
      .fillMaxSize()
      .testTag("home_shimmer_skeleton_grid"),
    contentPadding = PaddingValues(
      start = 16.dp,
      end = 16.dp,
      top = 8.dp,
      bottom = 116.dp + navBottom
    ),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalItemSpacing = 12.dp
  ) {
    itemsIndexed(HOME_SKELETON_SPECS) { index, spec ->
      val cardShape = RoundedCornerShape(16.dp)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (isGridView) spec.height else (spec.height - 16.dp).coerceAtLeast(104.dp))
          .clip(cardShape)
          .background(baseCard)
          .padding(14.dp)
          .testTag("home_shimmer_card_$index"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Title placeholder
        Box(
          modifier = Modifier
            .fillMaxWidth(0.68f)
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(barBrush)
        )

        // Body lines
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
          repeat(spec.lineCount) { lineIdx ->
            val fraction = when (lineIdx) {
              0 -> 0.96f
              1 -> 0.84f
              2 -> 0.72f
              else -> 0.56f
            }
            Box(
              modifier = Modifier
                .fillMaxWidth(fraction)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(barBrush)
            )
          }
        }

        if (spec.hasChip) {
          Spacer(modifier = Modifier.weight(1f, fill = true))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
              modifier = Modifier
                .width(54.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(barBrush)
            )
            Box(
              modifier = Modifier
                .width(42.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(barBrush)
            )
          }
        }
      }
    }
  }
}
