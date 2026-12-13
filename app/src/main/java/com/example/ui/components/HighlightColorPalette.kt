package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.VeilThemeTokens

enum class HighlightColorOption(
  val styleKey: String,
  val label: String,
  val lightFill: Color,
  val darkFill: Color,
  val lightIndicator: Color,
  val darkIndicator: Color
) {
  YELLOW(
    styleKey = RichStyle.HIGHLIGHT,
    label = "Soft Yellow",
    lightFill = Color(0xFFFFF0A3),
    darkFill = Color(0x66F5D742),
    lightIndicator = Color(0xFFE0A800),
    darkIndicator = Color(0xFFF5D742)
  ),
  MINT(
    styleKey = RichStyle.HIGHLIGHT_MINT,
    label = "Mint Green",
    lightFill = Color(0xFFC2F5D0),
    darkFill = Color(0x5C4ADE80),
    lightIndicator = Color(0xFF16A34A),
    darkIndicator = Color(0xFF4ADE80)
  ),
  BLUE(
    styleKey = RichStyle.HIGHLIGHT_BLUE,
    label = "Sky Blue",
    lightFill = Color(0xFFC4E7FF),
    darkFill = Color(0x5C38BDF8),
    lightIndicator = Color(0xFF0284C7),
    darkIndicator = Color(0xFF38BDF8)
  ),
  PINK(
    styleKey = RichStyle.HIGHLIGHT_PINK,
    label = "Rose Pink",
    lightFill = Color(0xFFFCD2E7),
    darkFill = Color(0x5CF472B6),
    lightIndicator = Color(0xFFDB2777),
    darkIndicator = Color(0xFFF472B6)
  ),
  LAVENDER(
    styleKey = RichStyle.HIGHLIGHT_LAVENDER,
    label = "Lavender",
    lightFill = Color(0xFFE8D5FF),
    darkFill = Color(0x5CC084FC),
    lightIndicator = Color(0xFF9333EA),
    darkIndicator = Color(0xFFC084FC)
  );

  fun fillColor(isDark: Boolean): Color = if (isDark) darkFill else lightFill
  fun indicatorColor(isDark: Boolean): Color = if (isDark) darkIndicator else lightIndicator

  companion object {
    val allStyleKeys: List<String> = entries.map { it.styleKey }

    fun fromStyle(style: String): HighlightColorOption {
      return entries.firstOrNull { it.styleKey == style } ?: YELLOW
    }

    fun resolveFillColor(style: String, isDark: Boolean, fallbackYellow: Color): Color {
      RichStyle.parseCustomHighlightArgb(style)?.let { argb ->
        val base = Color(argb)
        return if (isDark) base.copy(alpha = 0.44f) else base.copy(alpha = 0.62f)
      }
      return when (style) {
        RichStyle.HIGHLIGHT -> fallbackYellow
        else -> fromStyle(style).fillColor(isDark)
      }
    }

    fun resolveIndicatorColor(style: String, isDark: Boolean): Color {
      RichStyle.parseCustomHighlightArgb(style)?.let { argb ->
        return Color(argb).copy(alpha = 1f)
      }
      return fromStyle(style).indicatorColor(isDark)
    }

    fun resolveArgb(style: String, isDark: Boolean, fallbackYellowArgb: Int): Int {
      return resolveFillColor(style, isDark, Color(fallbackYellowArgb)).toArgb()
    }
  }
}

private val HL_WHEEL_SWEEP_COLORS = listOf(
  Color(0xFFFF3B30),
  Color(0xFFFFCC00),
  Color(0xFF34C759),
  Color(0xFF00C7BE),
  Color(0xFF007AFF),
  Color(0xFFAF52DE),
  Color(0xFFFF2D55),
  Color(0xFFFF3B30)
)

/**
 * Compact floating 5-swatch pastel marker + Color Wheel + Remove pill anchored above the HL button.
 * Uses pointerInput + focusProperties(canFocus=false) so BasicTextField keeps its active selection intact.
 */
@Composable
fun FloatingHighlightSwatchPopup(
  activeHighlightStyle: String,
  surfaceBg: Color,
  onSelectColor: (String) -> Unit,
  onOpenColorWheel: () -> Unit = {},
  onRemoveHighlight: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val yOffsetPx = with(density) { 46.dp.roundToPx() }
  val pillShape = RoundedCornerShape(24.dp)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.11f)

  Popup(
    alignment = Alignment.BottomEnd,
    offset = IntOffset(0, -yOffsetPx),
    onDismissRequest = onDismiss,
    properties = PopupProperties(
      focusable = false,
      dismissOnBackPress = true,
      dismissOnClickOutside = true
    )
  ) {
    Row(
      modifier = Modifier
        .focusProperties { canFocus = false }
        .shadow(
          elevation = 8.dp,
          shape = pillShape,
          ambientColor = colors.toolbarShadow,
          spotColor = colors.toolbarShadow
        )
        .clip(pillShape)
        .background(surfaceBg)
        .border(1.dp, borderColor, pillShape)
        .padding(horizontal = 10.dp, vertical = 7.dp)
        .testTag("highlight_color_pill"),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      HighlightColorOption.entries.forEach { option ->
        val isSelected = activeHighlightStyle == option.styleKey
        val swatchFill = if (colors.isDark) option.darkIndicator.copy(alpha = 0.85f) else option.lightFill
        val ringColor = if (isSelected) colors.text else option.indicatorColor(colors.isDark).copy(alpha = 0.45f)

        Box(
          modifier = Modifier
            .size(30.dp)
            .focusProperties { canFocus = false }
            .clip(CircleShape)
            .background(swatchFill)
            .border(
              width = if (isSelected) 2.dp else 1.dp,
              color = ringColor,
              shape = CircleShape
            )
            .pointerInput(option.styleKey) {
              detectTapGestures {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectColor(option.styleKey)
                onDismiss()
              }
            }
            .semantics { contentDescription = option.label }
            .testTag("fmt_hl_${option.styleKey}"),
          contentAlignment = Alignment.Center
        ) {
          if (isSelected) {
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) Color.Black.copy(alpha = 0.75f) else colors.text.copy(alpha = 0.78f))
            )
          }
        }
      }

      // Color Wheel swatch for custom highlight color
      val customHighlightArgb = RichStyle.parseCustomHighlightArgb(activeHighlightStyle)
      val isCustomSelected = customHighlightArgb != null
      Box(
        modifier = Modifier
          .size(30.dp)
          .focusProperties { canFocus = false }
          .clip(CircleShape)
          .then(if (isCustomSelected) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier)
          .pointerInput(onOpenColorWheel) {
            detectTapGestures {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onDismiss()
              onOpenColorWheel()
            }
          }
          .semantics { contentDescription = "Custom highlight color wheel" }
          .testTag("fmt_hl_wheel"),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.size(24.dp)) {
          val r = size.minDimension / 2f
          drawCircle(brush = Brush.sweepGradient(HL_WHEEL_SWEEP_COLORS), radius = r)
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
              center = center,
              radius = r
            ),
            radius = r
          )
          if (customHighlightArgb != null) {
            drawCircle(color = Color.White, radius = r * 0.44f)
            drawCircle(color = Color(customHighlightArgb), radius = r * 0.34f)
          }
          drawCircle(
            color = colors.hiddenBorder.copy(alpha = 0.45f),
            radius = r,
            style = Stroke(width = 1.dp.toPx())
          )
        }
      }

      Box(
        modifier = Modifier
          .width(1.dp)
          .height(20.dp)
          .background(colors.muted.copy(alpha = 0.28f))
      )

      Box(
        modifier = Modifier
          .size(30.dp)
          .focusProperties { canFocus = false }
          .clip(CircleShape)
          .background(colors.bg)
          .border(1.dp, colors.muted.copy(alpha = 0.35f), CircleShape)
          .pointerInput(onRemoveHighlight) {
            detectTapGestures {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onRemoveHighlight()
              onDismiss()
            }
          }
          .semantics { contentDescription = "Remove highlight" }
          .testTag("fmt_hl_remove"),
        contentAlignment = Alignment.Center
      ) {
        val slashColor = colors.text.copy(alpha = 0.78f)
        Canvas(modifier = Modifier.size(14.dp)) {
          drawLine(
            color = slashColor,
            start = Offset(2f, size.height - 2f),
            end = Offset(size.width - 2f, 2f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
          )
        }
      }
    }
  }
}
