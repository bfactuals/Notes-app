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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Ultra-slim Drawing Toolbar:
 * - Single compact icon row: Pen, Fine, Mark, Erase, Stamps, Undo, Redo, Close ×.
 * - Brush popover: Stroke Size slider, Solid / Dashed / Glow stroke styles,
 *   and DrawingColorPaletteRow (existing presets -> Rainbow Wheel -> 4 dynamic recent slots).
 * - Stamp popover: Birthday & New Year pure Compose Canvas vector stamps.
 */
@Composable
fun FloatingDrawingToolbar(
  strokePalette: List<Color>,
  selectedColorIndex: Int,
  customColorArgb: Int = 0,
  recentWheelColors: List<Int> = emptyList(),
  selectedTool: EditorDrawTool,
  selectedStrokeStyle: EditorStrokeStyle = EditorStrokeStyle.SOLID,
  strokeSizeDp: Float,
  activeStamp: DrawingStampType? = null,
  stampSizeNorm: Float = 0.16f,
  isPopoverExpanded: Boolean,
  isStampPickerExpanded: Boolean = false,
  showStampsButton: Boolean = true,
  containerBg: Color = VeilThemeTokens.colors.surface,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  onTogglePopover: (Boolean) -> Unit,
  onToggleStampPicker: (Boolean) -> Unit = {},
  onSelectStrokeStyle: (EditorStrokeStyle) -> Unit = {},
  onSelectStamp: (DrawingStampType?) -> Unit = {},
  onStampSizeChange: (Float) -> Unit = {},
  onStrokeSizeChange: (Float) -> Unit,
  canUndo: Boolean,
  canRedo: Boolean,
  onSelectColor: (Int) -> Unit,
  onSelectCustomColor: (Int) -> Unit = {},
  onRecordWheelColor: (Int) -> Unit = {},
  onSelectTool: (EditorDrawTool) -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onClose: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val toolbarShape = RoundedCornerShape(26.dp)
  val popoverShape = RoundedCornerShape(22.dp)
  var showColorWheel by remember { mutableStateOf(false) }

  val isDarkDock = containerBg.luminance() < 0.45f
  val dockBorder = if (isDarkDock) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
  val inactivePillBg = if (isDarkDock) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

  val activeInkColor = if (customColorArgb != 0) {
    Color(customColorArgb)
  } else {
    strokePalette.getOrElse(selectedColorIndex) { colors.accent }
  }
  val previewDotColor = if (selectedTool == EditorDrawTool.ERASER) mutedInk else activeInkColor

  if (showColorWheel) {
    RainbowColorWheelDialog(
      initialColor = activeInkColor,
      title = "Ink Color",
      showAlpha = false,
      containerColor = containerBg,
      contentColor = contentInk,
      onSelectColor = { picked ->
        showColorWheel = false
        val argb = picked.toArgb()
        onRecordWheelColor(argb)
        onSelectCustomColor(argb)
      },
      onDismiss = { showColorWheel = false }
    )
  }

  fun onBrushToolTap(tool: EditorDrawTool) {
    onToggleStampPicker(false)
    if (selectedTool == tool && activeStamp == null) {
      onTogglePopover(!isPopoverExpanded)
    } else {
      onSelectStamp(null)
      onSelectTool(tool)
      onTogglePopover(false)
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Stamp Picker Popover
    AnimatedVisibility(
      visible = showStampsButton && isStampPickerExpanded,
      enter = fadeIn(tween(if (reduceMotion) 0 else 160)) + slideInVertically(
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
      ) { 20 },
      exit = fadeOut(tween(if (reduceMotion) 0 else 120)) + slideOutVertically { 16 }
    ) {
      DrawingStampPickerPopover(
        activeStamp = activeStamp,
        stampSizeNorm = stampSizeNorm,
        inkColor = activeInkColor,
        containerBg = containerBg,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onSelectStamp = onSelectStamp,
        onStampSizeChange = onStampSizeChange
      )
    }

    // Floating On-Tap Brush Popover (hidden by default!)
    AnimatedVisibility(
      visible = isPopoverExpanded && !isStampPickerExpanded,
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
          .background(containerBg.copy(alpha = 0.96f))
          .border(1.dp, dockBorder, popoverShape)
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
                    Modifier.border(1.5.dp, contentInk, CircleShape)
                  } else Modifier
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
            color = mutedInk
          )
        }

        // Stroke Style Selector: Solid, Dashed, Glow (hidden when Eraser selected)
        if (selectedTool != EditorDrawTool.ERASER) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            EditorStrokeStyle.entries.forEach { style ->
              val isStyleSelected = selectedStrokeStyle == style
              val pillShape = RoundedCornerShape(12.dp)
              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(pillShape)
                  .background(if (isStyleSelected) colors.accentContainer else inactivePillBg)
                  .border(
                    width = if (isStyleSelected) 1.4.dp else 1.dp,
                    color = if (isStyleSelected) colors.accent else dockBorder,
                    shape = pillShape
                  )
                  .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.RadioButton) {
                    onSelectStrokeStyle(style)
                  }
                  .padding(horizontal = 8.dp, vertical = 7.dp)
                  .testTag("stroke_style_${style.label.lowercase()}"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Canvas(modifier = Modifier.size(width = 18.dp, height = 10.dp)) {
                  val y = size.height * 0.5f
                  val lineTint = if (isStyleSelected) colors.onAccentContainer else contentInk
                  when (style) {
                    EditorStrokeStyle.SOLID -> drawLine(
                      color = lineTint,
                      start = Offset(1f, y),
                      end = Offset(size.width - 1f, y),
                      strokeWidth = 2.dp.toPx(),
                      cap = StrokeCap.Round
                    )
                    EditorStrokeStyle.DASHED -> drawLine(
                      color = lineTint,
                      start = Offset(1f, y),
                      end = Offset(size.width - 1f, y),
                      strokeWidth = 2.dp.toPx(),
                      cap = StrokeCap.Round,
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
                    )
                    EditorStrokeStyle.GLOW -> {
                      val glowPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(2f, y)
                        lineTo(size.width - 2f, y)
                      }
                      DrawingEffectsHelper.drawLuminousNeonPath(
                        drawScope = this,
                        path = glowPath,
                        baseColor = activeInkColor,
                        strokeAlpha = 1f,
                        basePx = 2.2.dp.toPx(),
                        isDarkCanvas = isDarkDock
                      )
                    }
                  }
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = style.label,
                  style = VeilTextStyles.labelChip,
                  color = if (isStyleSelected) colors.onAccentContainer else contentInk
                )
              }
            }
          }

          // Existing presets -> Rainbow Color Wheel -> 4 dynamic recent wheel slots
          DrawingColorPaletteRow(
            strokePalette = strokePalette,
            selectedColorIndex = selectedColorIndex,
            customColorArgb = customColorArgb,
            recentWheelColors = recentWheelColors,
            onSelectPresetIndex = onSelectColor,
            onSelectRecentColor = onSelectCustomColor,
            onOpenColorWheel = { showColorWheel = true }
          )
        }
      }
    }

    // Ultra-Compact Single Icon Row: Pen, Fine, Mark, Erase, Stamps, Undo, Redo, Close ×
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
        .background(containerBg.copy(alpha = 0.96f))
        .border(1.dp, dockBorder, toolbarShape)
        .padding(horizontal = 6.dp, vertical = 6.dp)
        .testTag("slim_drawing_toolbar"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      SlimDrawToolIcon(
        description = "Pen",
        selected = activeStamp == null && selectedTool == EditorDrawTool.PEN,
        indicatorDot = if (activeStamp == null && selectedTool == EditorDrawTool.PEN) activeInkColor else null,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onClick = { onBrushToolTap(EditorDrawTool.PEN) },
        tag = "draw_tool_pen"
      ) { tint -> VeilIcons.Pen(tint = tint, size = 18.dp) }

      SlimDrawToolIcon(
        description = "Fine pen",
        selected = activeStamp == null && selectedTool == EditorDrawTool.FOUNTAIN_PEN,
        indicatorDot = if (activeStamp == null && selectedTool == EditorDrawTool.FOUNTAIN_PEN) activeInkColor else null,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onClick = { onBrushToolTap(EditorDrawTool.FOUNTAIN_PEN) },
        tag = "draw_tool_fine"
      ) { tint -> VeilIcons.FountainPen(tint = tint, size = 18.dp) }

      SlimDrawToolIcon(
        description = "Highlighter",
        selected = activeStamp == null && selectedTool == EditorDrawTool.HIGHLIGHTER,
        indicatorDot = if (activeStamp == null && selectedTool == EditorDrawTool.HIGHLIGHTER) activeInkColor else null,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onClick = { onBrushToolTap(EditorDrawTool.HIGHLIGHTER) },
        tag = "draw_tool_mark"
      ) { tint -> VeilIcons.Highlighter(tint = tint, size = 18.dp) }

      SlimDrawToolIcon(
        description = "Eraser",
        selected = activeStamp == null && selectedTool == EditorDrawTool.ERASER,
        indicatorDot = null,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onClick = { onBrushToolTap(EditorDrawTool.ERASER) },
        tag = "draw_tool_erase"
      ) { tint -> VeilIcons.Eraser(tint = tint, size = 18.dp) }

      if (showStampsButton) {
        SlimDrawToolIcon(
          description = "Stamps",
          selected = activeStamp != null || isStampPickerExpanded,
          indicatorDot = if (activeStamp != null) activeInkColor else null,
          contentInk = contentInk,
          mutedInk = mutedInk,
          onClick = {
            onTogglePopover(false)
            onToggleStampPicker(!isStampPickerExpanded)
          },
          tag = "draw_tool_stamps"
        ) { tint ->
          Canvas(modifier = Modifier.size(18.dp)) {
            drawVectorStamp(
              stampId = activeStamp?.id ?: DrawingStampType.GIFT.id,
              center = Offset(size.width * 0.5f, size.height * 0.54f),
              radiusPx = size.minDimension * 0.44f,
              tint = tint,
              strokeWidthPx = 1.4.dp.toPx(),
              strokeStyle = 0
            )
          }
        }
      }

      SlimDrawToolIcon(
        description = "Undo stroke",
        selected = false,
        enabled = canUndo,
        indicatorDot = null,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onClick = {
          onTogglePopover(false)
          onToggleStampPicker(false)
          onUndo()
        },
        tag = "draw_tool_undo"
      ) { tint -> VeilIcons.Undo(tint = tint, size = 18.dp) }

      SlimDrawToolIcon(
        description = "Redo stroke",
        selected = false,
        enabled = canRedo,
        indicatorDot = null,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onClick = {
          onTogglePopover(false)
          onToggleStampPicker(false)
          onRedo()
        },
        tag = "draw_tool_redo"
      ) { tint -> VeilIcons.Redo(tint = tint, size = 18.dp) }

      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(colors.accentContainer)
          .tactilePress(scaleDown = 0.88f, hapticOnClick = true) {
            onTogglePopover(false)
            onToggleStampPicker(false)
            onSelectStamp(null)
            onClose()
          }
          .semantics { contentDescription = "Close drawing toolbar" }
          .testTag("close_draw_toolbar_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Close(tint = colors.onAccentContainer, size = 15.dp)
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
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  onClick: () -> Unit,
  tag: String,
  icon: @Composable (Color) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val tint = when {
    !enabled -> mutedInk.copy(alpha = 0.38f)
    selected -> colors.onAccentContainer
    else -> contentInk
  }

  Box(
    modifier = Modifier
      .size(38.dp)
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
