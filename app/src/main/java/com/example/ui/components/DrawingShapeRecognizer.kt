package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

data class RecognizedShapeResult(
  val shapeName: String,
  val snappedPoints: List<Pair<Float, Float>>
)

/**
 * Legacy compatibility facade delegating directly to [ShapeRecognizer].
 */
object DrawingShapeRecognizer {
  fun recognize(
    rawPoints: List<Pair<Float, Float>>,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isAbsoluteDp: Boolean = false
  ): RecognizedShapeResult? =
    ShapeRecognizer.recognize(rawPoints, canvasWidthPx, canvasHeightPx, isAbsoluteDp)
      ?.let { RecognizedShapeResult(it.shapeName, it.snappedPoints) }
}

/**
 * Subtle 2-second floating micro-chip shown after Draw & Hold shape snapping:
 * - 1-tap toggle between sibling shapes (e.g. Rectangle <-> Square, Line <-> Arrow)
 * - 1-tap '↩ Freehand' revert
 */
@Composable
fun ShapeRevertPill(
  visible: Boolean,
  shapeLabel: String,
  siblingToggleLabel: String? = null,
  onToggleSibling: (() -> Unit)? = null,
  onRevertToFreehand: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val pillShape = RoundedCornerShape(18.dp)
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + slideInVertically { -12 },
    exit = fadeOut() + slideOutVertically { -12 },
    modifier = modifier
  ) {
    Row(
      modifier = Modifier
        .shadow(6.dp, pillShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
        .clip(pillShape)
        .background(colors.surface.copy(alpha = 0.96f))
        .border(1.dp, colors.accent.copy(alpha = 0.55f), pillShape)
        .padding(horizontal = 10.dp, vertical = 5.dp)
        .testTag("shape_revert_freehand_pill"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (!siblingToggleLabel.isNullOrBlank() && onToggleSibling != null) {
        Text(
          text = siblingToggleLabel,
          style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
          color = colors.text,
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.accentContainer)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onToggleSibling)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("shape_sibling_toggle_chip")
        )
        Box(
          modifier = Modifier
            .width(1.dp)
            .height(14.dp)
            .background(colors.cardBorder)
        )
      } else if (shapeLabel.isNotBlank()) {
        Text(
          text = shapeLabel,
          style = VeilTextStyles.labelChip,
          color = colors.muted
        )
      }
      Text(
        text = "↩ Freehand",
        style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
        color = colors.accent,
        modifier = Modifier
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onRevertToFreehand)
          .padding(horizontal = 2.dp, vertical = 2.dp)
      )
    }
  }
}
