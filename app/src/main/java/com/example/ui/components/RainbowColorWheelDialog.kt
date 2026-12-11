package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val RAINBOW_SWEEP_COLORS = listOf(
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
 * Direct multi-color rainbow wheel swatch (no '+' symbol) used in Drawing palettes
 * and Note Style Tinted/Solid pickers.
 */
@Composable
fun RainbowColorWheelSwatch(
  selected: Boolean,
  customColor: Color? = null,
  size: Dp = 30.dp,
  fillFullCircle: Boolean = false,
  testTag: String = "rainbow_color_wheel_swatch",
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val innerSize = if (fillFullCircle) size else (size - 8.dp).coerceAtLeast(18.dp)
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .then(if (selected) Modifier.border(2.5.dp, colors.accent, CircleShape) else Modifier)
      .tactilePress(scaleDown = 0.88f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .semantics { contentDescription = "Custom color wheel" }
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.size(innerSize)) {
      val r = this.size.minDimension / 2f
      drawCircle(
        brush = Brush.sweepGradient(RAINBOW_SWEEP_COLORS),
        radius = r
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
          center = center,
          radius = r
        ),
        radius = r
      )
      if (selected && customColor != null) {
        drawCircle(color = Color.White, radius = r * 0.44f)
        drawCircle(color = customColor, radius = r * 0.34f)
      }
      drawCircle(
        color = colors.hiddenBorder.copy(alpha = 0.45f),
        radius = r,
        style = Stroke(width = 1.dp.toPx())
      )
    }
  }
}

/**
 * Shared interactive HSV Color Wheel dialog with live brightness and optional opacity sliders.
 */
@Composable
fun RainbowColorWheelDialog(
  initialColor: Color,
  title: String = "Pick Color",
  showAlpha: Boolean = false,
  containerColor: Color = VeilThemeTokens.colors.surface,
  contentColor: Color = VeilThemeTokens.colors.text,
  onLiveColorChange: ((Color) -> Unit)? = null,
  onSelectColor: (Color) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val mutedInk = contentColor.copy(alpha = 0.72f)
  val initialHsv = remember(initialColor) {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(initialColor.toArgb(), hsv)
    hsv
  }
  var hue by remember(initialColor) { mutableFloatStateOf(initialHsv[0]) }
  var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1].coerceIn(0.15f, 1f)) }
  var brightness by remember(initialColor) { mutableFloatStateOf(initialHsv[2].coerceIn(0.25f, 1f)) }
  var alpha by remember(initialColor) { mutableFloatStateOf(if (showAlpha) initialColor.alpha else 1f) }

  val selectedColor = Color.hsv(hue, saturation, brightness, alpha)
  val hexLabel = String.format("#%06X", 0xFFFFFF and selectedColor.toArgb())

  LaunchedEffect(hue, saturation, brightness, alpha) {
    onLiveColorChange?.invoke(Color.hsv(hue, saturation, brightness, alpha))
  }

  fun updateFromOffset(offset: Offset, width: Float, height: Float) {
    val cx = width / 2f
    val cy = height / 2f
    val radius = (minOf(width, height) / 2f).coerceAtLeast(1f)
    val dx = offset.x - cx
    val dy = offset.y - cy
    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    val angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
    hue = (angleDeg + 360f) % 360f
    saturation = (dist / radius).coerceIn(0f, 1f)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = containerColor,
    titleContentColor = contentColor,
    textContentColor = contentColor,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(title, style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp), color = contentColor)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = hexLabel,
            style = VeilTextStyles.meta.copy(fontWeight = FontWeight.SemiBold),
            color = mutedInk
          )
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .background(selectedColor)
              .border(1.5.dp, contentColor.copy(alpha = 0.28f), CircleShape)
          )
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Canvas(
          modifier = Modifier
            .size(204.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
              detectTapGestures { offset ->
                updateFromOffset(offset, size.width.toFloat(), size.height.toFloat())
              }
            }
            .pointerInput(Unit) {
              detectDragGestures(
                onDragStart = { offset ->
                  updateFromOffset(offset, size.width.toFloat(), size.height.toFloat())
                },
                onDrag = { change, _ ->
                  change.consume()
                  updateFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
                }
              )
            }
            .testTag("hsv_color_wheel_canvas")
        ) {
          val radius = size.minDimension / 2f
          drawCircle(brush = Brush.sweepGradient(RAINBOW_SWEEP_COLORS), radius = radius)
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(Color.White, Color.Transparent),
              center = center,
              radius = radius
            ),
            radius = radius
          )
          if (brightness < 1f) {
            drawCircle(color = Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.85f)), radius = radius)
          }
          val rad = hue * (PI / 180.0)
          val thumbX = center.x + (cos(rad) * saturation * radius).toFloat()
          val thumbY = center.y + (sin(rad) * saturation * radius).toFloat()
          val thumbCenter = Offset(thumbX, thumbY)
          drawCircle(color = Color.White, radius = 11.dp.toPx(), center = thumbCenter)
          drawCircle(color = selectedColor.copy(alpha = 1f), radius = 8.dp.toPx(), center = thumbCenter)
          drawCircle(
            color = Color.Black.copy(alpha = 0.25f),
            radius = 11.dp.toPx(),
            center = thumbCenter,
            style = Stroke(width = 1.dp.toPx())
          )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text("Brightness", style = VeilTextStyles.meta, color = mutedInk)
            Text("${(brightness * 100).toInt()}%", style = VeilTextStyles.meta, color = mutedInk)
          }
          Slider(
            value = brightness,
            onValueChange = { brightness = it },
            valueRange = 0.15f..1f,
            colors = SliderDefaults.colors(
              thumbColor = selectedColor.copy(alpha = 1f),
              activeTrackColor = colors.accent,
              inactiveTrackColor = contentColor.copy(alpha = 0.16f)
            ),
            modifier = Modifier.fillMaxWidth().height(28.dp).testTag("hsv_brightness_slider")
          )
        }

        if (showAlpha) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("Opacity", style = VeilTextStyles.meta, color = mutedInk)
              Text("${(alpha * 100).toInt()}%", style = VeilTextStyles.meta, color = mutedInk)
            }
            Slider(
              value = alpha,
              onValueChange = { alpha = it },
              valueRange = 0.25f..1f,
              colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = contentColor.copy(alpha = 0.16f)
              ),
              modifier = Modifier.fillMaxWidth().height(28.dp)
            )
          }
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", style = VeilTextStyles.cardTitle, color = mutedInk)
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSelectColor(selectedColor) },
        modifier = Modifier.testTag("hsv_color_wheel_apply_button")
      ) {
        Text("Apply", style = VeilTextStyles.cardTitle, color = colors.accent)
      }
    }
  )
}
