package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Ultra-slim Drawing Toolbar:
 * - Default state: ONLY a single compact icon row (Pen, Fine, Mark, Erase, Undo, Redo, Close ×).
 * - Tapping an already-selected brush tool opens a compact floating popover right above the bar
 *   with the Stroke Size Slider (px preview) and Color Swatches (Erase shows only Size Slider).
 * - Auto-collapses when the user draws on canvas or taps outside.
 */
@Composable
fun FloatingDrawingToolbar(
  strokePalette: List<Color>,
  selectedColorIndex: Int,
  selectedTool: EditorDrawTool,
  strokeSizeDp: Float,
  isPopoverExpanded: Boolean,
  onTogglePopover: (Boolean) -> Unit,
  onStrokeSizeChange: (Float) -> Unit,
  canUndo: Boolean,
  canRedo: Boolean,
  onSelectColor: (Int) -> Unit,
  onSelectTool: (EditorDrawTool) -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onClose: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val toolbarShape = RoundedCornerShape(26.dp)
  val popoverShape = RoundedCornerShape(22.dp)
  val activeInkColor = strokePalette.getOrElse(selectedColorIndex) { colors.accent }
  val previewDotColor = if (selectedTool == EditorDrawTool.ERASER) colors.muted else activeInkColor

  fun onBrushToolTap(tool: EditorDrawTool) {
    if (selectedTool == tool) {
      onTogglePopover(!isPopoverExpanded)
    } else {
      onSelectTool(tool)
      onTogglePopover(false)
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Floating On-Tap Popover (hidden by default!)
    AnimatedVisibility(
      visible = isPopoverExpanded,
      enter = fadeIn(tween(if (reduceMotion) 0 else 160)) + slideInVertically(
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
      ) { 22 } + scaleIn(initialScale = 0.96f),
      exit = fadeOut(tween(if (reduceMotion) 0 else 120)) + slideOutVertically { 16 }
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .shadow(12.dp, popoverShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
          .clip(popoverShape)
          .background(colors.surface.copy(alpha = 0.97f))
          .border(1.dp, colors.hiddenBorder.copy(alpha = 0.45f), popoverShape)
          .padding(horizontal = 14.dp, vertical = 12.dp)
          .testTag("drawing_brush_popover"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Stroke Size Slider with live animated px preview
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier.size(26.dp),
            contentAlignment = Alignment.Center
          ) {
            val norm = ((strokeSizeDp - selectedTool.minSize) / (selectedTool.maxSize - selectedTool.minSize)).coerceIn(0f, 1f)
            val dotDp = (5f + norm * 16f).dp
            Box(
              modifier = Modifier
                .size(dotDp)
                .clip(CircleShape)
                .background(previewDotColor.copy(alpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.55f else 1f))
                .then(
                  if (selectedTool == EditorDrawTool.ERASER) {
                    Modifier.border(1.5.dp, colors.text, CircleShape)
                  } else {
                    Modifier
                  }
                )
            )
          }

          Slider(
            value = strokeSizeDp.coerceIn(selectedTool.minSize, selectedTool.maxSize),
            onValueChange = onStrokeSizeChange,
            valueRange = selectedTool.minSize..selectedTool.maxSize,
            colors = SliderDefaults.colors(
              thumbColor = colors.accent,
              activeTrackColor = colors.accent,
              inactiveTrackColor = colors.accentSoft
            ),
            modifier = Modifier
              .weight(1f)
              .height(28.dp)
              .testTag("drawing_stroke_size_slider")
          )

          Text(
            text = "${strokeSizeDp.toInt().coerceAtLeast(1)}px",
            style = VeilTextStyles.labelChip,
            color = colors.muted
          )
        }

        // Color Swatches (hidden when Erase is selected — Erase shows only Size Slider)
        if (selectedTool != EditorDrawTool.ERASER) {
          LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            itemsIndexed(strokePalette) { idx, dotColor ->
              val isSelected = selectedColorIndex == idx
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .then(if (isSelected) Modifier.border(2.5.dp, colors.accent, CircleShape) else Modifier)
                  .tactilePress(scaleDown = 0.86f, hapticOnClick = true) { onSelectColor(idx) },
                contentAlignment = Alignment.Center
              ) {
                Box(
                  modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(0.8.dp, colors.hiddenBorder.copy(alpha = 0.6f), CircleShape)
                )
              }
            }
          }
        }
      }
    }

    // Ultra-Compact Single Icon Row ONLY: Pen, Fine, Mark, Erase, Undo, Redo, Close ×
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .shadow(
          elevation = 10.dp,
          shape = toolbarShape,
          ambientColor = colors.toolbarShadow,
          spotColor = colors.toolbarShadow
        )
        .clip(toolbarShape)
        .background(colors.surface.copy(alpha = 0.97f))
        .border(1.dp, colors.hiddenBorder.copy(alpha = 0.38f), toolbarShape)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag("slim_drawing_toolbar"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      SlimDrawToolIcon(
        description = "Pen",
        selected = selectedTool == EditorDrawTool.PEN,
        indicatorDot = if (selectedTool == EditorDrawTool.PEN) activeInkColor else null,
        onClick = { onBrushToolTap(EditorDrawTool.PEN) },
        tag = "draw_tool_pen"
      ) { tint -> VeilIcons.Pen(tint = tint, size = 19.dp) }

      SlimDrawToolIcon(
        description = "Fine pen",
        selected = selectedTool == EditorDrawTool.FOUNTAIN_PEN,
        indicatorDot = if (selectedTool == EditorDrawTool.FOUNTAIN_PEN) activeInkColor else null,
        onClick = { onBrushToolTap(EditorDrawTool.FOUNTAIN_PEN) },
        tag = "draw_tool_fine"
      ) { tint -> VeilIcons.FountainPen(tint = tint, size = 19.dp) }

      SlimDrawToolIcon(
        description = "Highlighter",
        selected = selectedTool == EditorDrawTool.HIGHLIGHTER,
        indicatorDot = if (selectedTool == EditorDrawTool.HIGHLIGHTER) activeInkColor else null,
        onClick = { onBrushToolTap(EditorDrawTool.HIGHLIGHTER) },
        tag = "draw_tool_mark"
      ) { tint -> VeilIcons.Highlighter(tint = tint, size = 19.dp) }

      SlimDrawToolIcon(
        description = "Eraser",
        selected = selectedTool == EditorDrawTool.ERASER,
        indicatorDot = null,
        onClick = { onBrushToolTap(EditorDrawTool.ERASER) },
        tag = "draw_tool_erase"
      ) { tint -> VeilIcons.Eraser(tint = tint, size = 19.dp) }

      SlimDrawToolIcon(
        description = "Undo stroke",
        selected = false,
        enabled = canUndo,
        indicatorDot = null,
        onClick = {
          onTogglePopover(false)
          onUndo()
        },
        tag = "draw_tool_undo"
      ) { tint -> VeilIcons.Undo(tint = tint, size = 19.dp) }

      SlimDrawToolIcon(
        description = "Redo stroke",
        selected = false,
        enabled = canRedo,
        indicatorDot = null,
        onClick = {
          onTogglePopover(false)
          onRedo()
        },
        tag = "draw_tool_redo"
      ) { tint -> VeilIcons.Redo(tint = tint, size = 19.dp) }

      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(colors.accentContainer)
          .tactilePress(scaleDown = 0.88f, hapticOnClick = true) {
            onTogglePopover(false)
            onClose()
          }
          .semantics { contentDescription = "Close drawing toolbar" }
          .testTag("close_draw_toolbar_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Close(tint = colors.onAccentContainer, size = 16.dp)
      }
    }
  }
}

@Composable
private fun SlimDrawToolIcon(
  description: String,
  selected: Boolean,
  enabled: Boolean = true,
  indicatorDot: Color? = null,
  onClick: () -> Unit,
  tag: String,
  icon: @Composable (Color) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val tint = when {
    !enabled -> colors.muted.copy(alpha = 0.35f)
    selected -> colors.onAccentContainer
    else -> colors.text
  }

  Box(
    modifier = Modifier
      .size(40.dp)
      .clip(CircleShape)
      .background(if (selected) colors.accentContainer else Color.Transparent)
      .tactilePress(scaleDown = 0.88f, enabled = enabled, hapticOnClick = true, onClick = onClick)
      .semantics { contentDescription = description }
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      icon(tint)
      if (indicatorDot != null) {
        Spacer(modifier = Modifier.height(2.dp))
        Box(
          modifier = Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(indicatorDot)
        )
      }
    }
  }
}
