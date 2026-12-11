package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DrawingStampType(val id: String, val label: String) {
  CAKE("cake", "Cake"),
  GIFT("gift", "Gift"),
  BALLOONS("balloons", "Balloons"),
  CONFETTI("confetti", "Popper"),
  FIREWORKS("fireworks", "Fireworks"),
  CROWN("crown", "Crown"),
  HEART_RIBBON("heart_ribbon", "Ribbon");

  companion object {
    fun fromId(id: String): DrawingStampType? =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
  }
}

/**
 * Draws any Birthday & New Year vector stamp on Compose Canvas tinted with the active ink color.
 * Supports Solid (0), Dashed (1), and luminous dual-pass Glow (2) stroke styles.
 */
fun DrawScope.drawVectorStamp(
  stampId: String,
  center: Offset,
  radiusPx: Float,
  tint: Color,
  strokeWidthPx: Float,
  strokeStyle: Int = 0,
  rotationDeg: Float = 0f
) {
  val type = DrawingStampType.fromId(stampId) ?: return
  val r = radiusPx.coerceAtLeast(10f)
  val sw = strokeWidthPx.coerceIn(1.2f, r * 0.14f)

  if (strokeStyle == 2) {
    // Dual-pass luminous Glow aura + bright core
    drawStampGeometry(type, center, r, tint.copy(alpha = 0.24f), sw * 2.9f, null, rotationDeg)
    drawStampGeometry(type, center, r, tint.copy(alpha = 0.48f), sw * 1.75f, null, rotationDeg)
    val brightCore = lerp(tint, Color.White, 0.52f)
    drawStampGeometry(type, center, r, brightCore, sw * 0.92f, null, rotationDeg)
  } else {
    val effect = if (strokeStyle == 1) {
      PathEffect.dashPathEffect(floatArrayOf(sw * 2.8f, sw * 2.0f), 0f)
    } else null
    drawStampGeometry(type, center, r, tint, sw, effect, rotationDeg)
  }
}

private fun DrawScope.drawStampGeometry(
  type: DrawingStampType,
  center: Offset,
  r: Float,
  color: Color,
  sw: Float,
  pathEffect: PathEffect?,
  rotationDeg: Float = 0f
) {
  val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = pathEffect)
  val softFill = color.copy(alpha = (color.alpha * 0.16f).coerceIn(0.03f, 0.22f))

  withTransform({
    translate(center.x, center.y)
    if (rotationDeg != 0f) rotate(degrees = rotationDeg, pivot = Offset.Zero)
  }) {
    when (type) {
      DrawingStampType.CAKE -> {
        // Plate line
        drawLine(color, Offset(-r * 0.88f, r * 0.72f), Offset(r * 0.88f, r * 0.72f), sw, StrokeCap.Round)
        // Cake base tier
        drawRoundRect(softFill, Offset(-r * 0.72f, r * 0.12f), Size(r * 1.44f, r * 0.58f), CornerRadius(r * 0.12f))
        drawRoundRect(color, Offset(-r * 0.72f, r * 0.12f), Size(r * 1.44f, r * 0.58f), CornerRadius(r * 0.12f), style = stroke)
        // Cake top tier
        drawRoundRect(color, Offset(-r * 0.52f, -r * 0.30f), Size(r * 1.04f, r * 0.42f), CornerRadius(r * 0.10f), style = stroke)
        // Frosting wave drip
        val drip = Path().apply {
          moveTo(-r * 0.52f, -r * 0.08f)
          quadraticTo(-r * 0.26f, r * 0.06f, 0f, -r * 0.08f)
          quadraticTo(r * 0.26f, r * 0.06f, r * 0.52f, -r * 0.08f)
        }
        drawPath(drip, color, style = stroke)
        // 3 lit candles + flames
        for (cx in listOf(-r * 0.28f, 0f, r * 0.28f)) {
          drawLine(color, Offset(cx, -r * 0.30f), Offset(cx, -r * 0.62f), sw * 1.05f, StrokeCap.Round)
          val flame = Path().apply {
            moveTo(cx, -r * 0.68f)
            quadraticTo(cx - r * 0.09f, -r * 0.80f, cx, -r * 0.94f)
            quadraticTo(cx + r * 0.09f, -r * 0.80f, cx, -r * 0.68f)
            close()
          }
          drawPath(flame, softFill)
          drawPath(flame, color, style = stroke)
        }
      }

      DrawingStampType.GIFT -> {
        // Ground shadow line matching Cake's clean base
        drawLine(color, Offset(-r * 0.84f, r * 0.76f), Offset(r * 0.84f, r * 0.76f), sw * 0.9f, StrokeCap.Round)
        // Gift body with soft tint fill
        drawRoundRect(softFill, Offset(-r * 0.64f, -r * 0.10f), Size(r * 1.28f, r * 0.84f), CornerRadius(r * 0.13f))
        drawRoundRect(color, Offset(-r * 0.64f, -r * 0.10f), Size(r * 1.28f, r * 0.84f), CornerRadius(r * 0.13f), style = stroke)
        // Fitted lid
        drawRoundRect(softFill, Offset(-r * 0.74f, -r * 0.36f), Size(r * 1.48f, r * 0.26f), CornerRadius(r * 0.10f))
        drawRoundRect(color, Offset(-r * 0.74f, -r * 0.36f), Size(r * 1.48f, r * 0.26f), CornerRadius(r * 0.10f), style = stroke)
        // Balanced double vertical ribbon band
        drawRoundRect(color, Offset(-r * 0.13f, -r * 0.36f), Size(r * 0.26f, r * 1.10f), CornerRadius(r * 0.04f), style = stroke)
        // Sculpted symmetric bow loops + center knot
        for (dir in listOf(-1f, 1f)) {
          val bow = Path().apply {
            moveTo(0f, -r * 0.36f)
            cubicTo(dir * r * 0.12f, -r * 0.86f, dir * r * 0.64f, -r * 0.80f, dir * r * 0.46f, -r * 0.46f)
            quadraticTo(dir * r * 0.28f, -r * 0.34f, 0f, -r * 0.36f)
            close()
          }
          drawPath(bow, softFill)
          drawPath(bow, color, style = stroke)
        }
        drawCircle(softFill, r * 0.10f, Offset(0f, -r * 0.36f))
        drawCircle(color, r * 0.10f, Offset(0f, -r * 0.36f), style = stroke)
      }

      DrawingStampType.BALLOONS -> {
        val balloons = listOf(
          Triple(Offset(-r * 0.40f, -r * 0.20f), r * 0.33f, -11f),
          Triple(Offset(r * 0.40f, -r * 0.16f), r * 0.31f, 11f),
          Triple(Offset(0f, -r * 0.40f), r * 0.37f, 0f)
        )
        balloons.forEach { (pos, br, tilt) ->
          withTransform({ translate(pos.x, pos.y); rotate(tilt) }) {
            val oval = Path().apply {
              moveTo(0f, -br * 1.12f)
              cubicTo(br * 0.96f, -br * 1.12f, br * 0.96f, br * 0.82f, 0f, br * 1.05f)
              cubicTo(-br * 0.96f, br * 0.82f, -br * 0.96f, -br * 1.12f, 0f, -br * 1.12f)
              close()
            }
            drawPath(oval, softFill)
            drawPath(oval, color, style = stroke)
            // Delicate specular highlight arc inside balloon
            val shine = Path().apply {
              moveTo(-br * 0.42f, -br * 0.54f)
              quadraticTo(-br * 0.52f, -br * 0.18f, -br * 0.34f, br * 0.06f)
            }
            drawPath(shine, color.copy(alpha = color.alpha * 0.65f), style = stroke)
          }
          val stringPath = Path().apply {
            moveTo(pos.x, pos.y + br * 1.06f)
            quadraticTo(pos.x * 0.42f, r * 0.50f, 0f, r * 0.92f)
          }
          drawPath(stringPath, color, style = stroke)
        }
      }

      DrawingStampType.CONFETTI -> {
        // Balanced rounded party popper cone pointing up-right
        val cone = Path().apply {
          moveTo(-r * 0.76f, r * 0.74f)
          lineTo(-r * 0.36f, -r * 0.16f)
          quadraticTo(-r * 0.06f, r * 0.02f, r * 0.18f, r * 0.36f)
          close()
        }
        drawPath(cone, softFill)
        drawPath(cone, color, style = stroke)
        // Decorative diagonal cone stripes
        drawLine(color, Offset(-r * 0.54f, r * 0.24f), Offset(-r * 0.16f, r * 0.56f), sw * 0.9f, StrokeCap.Round)
        drawLine(color, Offset(-r * 0.44f, r * 0.04f), Offset(r * 0.02f, r * 0.44f), sw * 0.85f, StrokeCap.Round)
        // Graceful S-curve ribbons
        val s1 = Path().apply {
          moveTo(-r * 0.06f, r * 0.02f)
          cubicTo(r * 0.04f, -r * 0.38f, r * 0.34f, -r * 0.32f, r * 0.52f, -r * 0.68f)
        }
        val s2 = Path().apply {
          moveTo(r * 0.12f, r * 0.16f)
          cubicTo(r * 0.42f, r * 0.16f, r * 0.54f, -r * 0.08f, r * 0.82f, -r * 0.16f)
        }
        val s3 = Path().apply {
          moveTo(-r * 0.20f, -r * 0.18f)
          cubicTo(-r * 0.28f, -r * 0.50f, -r * 0.04f, -r * 0.62f, -r * 0.08f, -r * 0.88f)
        }
        drawPath(s1, color, style = stroke)
        drawPath(s2, color, style = stroke)
        drawPath(s3, color, style = stroke)
        val star = fourPointStarPath(r * 0.66f, -r * 0.56f, r * 0.18f)
        drawPath(star, softFill)
        drawPath(star, color, style = stroke)
        drawCircle(softFill, r * 0.08f, Offset(r * 0.32f, -r * 0.24f))
        drawCircle(color, r * 0.08f, Offset(r * 0.32f, -r * 0.24f), style = stroke)
        drawCircle(color, r * 0.055f, Offset(r * 0.76f, r * 0.20f))
        drawCircle(color, r * 0.055f, Offset(r * 0.18f, -r * 0.74f))
      }

      DrawingStampType.FIREWORKS -> {
        // Editorial double-ring starburst with soft glowing core
        drawCircle(softFill, r * 0.28f, Offset.Zero)
        drawCircle(color, r * 0.16f, Offset.Zero, style = stroke)
        val rays = 12
        for (i in 0 until rays) {
          val a = (i * (360.0 / rays)) * PI / 180.0
          val isMajor = i % 2 == 0
          val inner = if (isMajor) r * 0.24f else r * 0.34f
          val outer = if (isMajor) r * 0.80f else r * 0.56f
          val p0 = Offset((cos(a) * inner).toFloat(), (sin(a) * inner).toFloat())
          val p1 = Offset((cos(a) * outer).toFloat(), (sin(a) * outer).toFloat())
          drawLine(color, p0, p1, if (isMajor) sw else sw * 0.85f, StrokeCap.Round)
          if (isMajor) {
            val tipDist = outer + r * 0.14f
            val tip = Offset((cos(a) * tipDist).toFloat(), (sin(a) * tipDist).toFloat())
            val star = fourPointStarPath(tip.x, tip.y, r * 0.085f)
            drawPath(star, softFill)
            drawPath(star, color, style = stroke)
          }
        }
      }

      DrawingStampType.CROWN -> {
        // Balanced royal crown with curved base band & jewel pearls
        val crown = Path().apply {
          moveTo(-r * 0.68f, r * 0.44f)
          lineTo(-r * 0.82f, -r * 0.32f)
          quadraticTo(-r * 0.48f, r * 0.06f, -r * 0.30f, -r * 0.02f)
          lineTo(0f, -r * 0.62f)
          lineTo(r * 0.30f, -r * 0.02f)
          quadraticTo(r * 0.48f, r * 0.06f, r * 0.82f, -r * 0.32f)
          lineTo(r * 0.68f, r * 0.44f)
          close()
        }
        drawPath(crown, softFill)
        drawPath(crown, color, style = stroke)
        // Rounded band at base
        drawRoundRect(softFill, Offset(-r * 0.70f, r * 0.44f), Size(r * 1.40f, r * 0.24f), CornerRadius(r * 0.11f))
        drawRoundRect(color, Offset(-r * 0.70f, r * 0.44f), Size(r * 1.40f, r * 0.24f), CornerRadius(r * 0.11f), style = stroke)
        // Center diamond jewel + top pearls
        val gem = fourPointStarPath(0f, r * 0.16f, r * 0.14f)
        drawPath(gem, softFill)
        drawPath(gem, color, style = stroke)
        for ((px, py, pr) in listOf(
          Triple(-r * 0.82f, -r * 0.42f, r * 0.085f),
          Triple(0f, -r * 0.74f, r * 0.105f),
          Triple(r * 0.82f, -r * 0.42f, r * 0.085f)
        )) {
          drawCircle(softFill, pr, Offset(px, py))
          drawCircle(color, pr, Offset(px, py), style = stroke)
        }
      }

      DrawingStampType.HEART_RIBBON -> {
        val heart = Path().apply {
          moveTo(0f, r * 0.76f)
          cubicTo(-r * 1.04f, r * 0.20f, -r * 0.94f, -r * 0.74f, 0f, -r * 0.22f)
          cubicTo(r * 0.94f, -r * 0.74f, r * 1.04f, r * 0.20f, 0f, r * 0.76f)
          close()
        }
        drawPath(heart, softFill)
        drawPath(heart, color, style = stroke)
        // Diagonal ribbon sash + neat bow
        drawLine(color, Offset(-r * 0.60f, r * 0.24f), Offset(r * 0.60f, -r * 0.30f), sw * 1.15f, StrokeCap.Round)
        val bowL = Path().apply {
          moveTo(r * 0.12f, -r * 0.08f)
          cubicTo(-r * 0.14f, -r * 0.44f, -r * 0.36f, -r * 0.14f, r * 0.12f, -r * 0.08f)
          close()
        }
        val bowR = Path().apply {
          moveTo(r * 0.12f, -r * 0.08f)
          cubicTo(r * 0.26f, -r * 0.50f, r * 0.56f, -r * 0.32f, r * 0.12f, -r * 0.08f)
          close()
        }
        drawPath(bowL, softFill)
        drawPath(bowR, softFill)
        drawPath(bowL, color, style = stroke)
        drawPath(bowR, color, style = stroke)
        drawCircle(color, r * 0.075f, Offset(r * 0.12f, -r * 0.08f))
      }
    }
  }
}

/**
 * Compact picker popover for Birthday & New Year vector stamps + stamp size slider.
 */
@Composable
fun DrawingStampPickerPopover(
  activeStamp: DrawingStampType?,
  stampSizeNorm: Float,
  inkColor: Color,
  onSelectStamp: (DrawingStampType?) -> Unit,
  onStampSizeChange: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val popoverShape = RoundedCornerShape(22.dp)
  Column(
    modifier = modifier
      .fillMaxWidth()
      .shadow(12.dp, popoverShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
      .clip(popoverShape)
      .background(colors.surface.copy(alpha = 0.97f))
      .border(1.dp, colors.hiddenBorder.copy(alpha = 0.45f), popoverShape)
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .testTag("drawing_stamps_popover"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text("Stamps", style = VeilTextStyles.sectionLabel, color = colors.muted)
      Text(
        text = if (activeStamp != null) "Tap to place · Twist to rotate" else "Pick a stamp",
        style = VeilTextStyles.labelChip,
        color = colors.accent
      )
    }
    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      items(DrawingStampType.entries, key = { it.id }) { stamp ->
        val isSelected = activeStamp == stamp
        val tileShape = RoundedCornerShape(14.dp)
        Column(
          modifier = Modifier
            .clip(tileShape)
            .background(if (isSelected) colors.accentContainer else colors.bg)
            .border(
              width = if (isSelected) 1.6.dp else 1.dp,
              color = if (isSelected) colors.accent else colors.cardBorder.copy(alpha = 0.55f),
              shape = tileShape
            )
            .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
              onSelectStamp(if (isSelected) null else stamp)
            }
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("stamp_tile_${stamp.id}"),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Canvas(modifier = Modifier.size(30.dp)) {
            drawVectorStamp(
              stampId = stamp.id,
              center = Offset(size.width * 0.5f, size.height * 0.52f),
              radiusPx = size.minDimension * 0.44f,
              tint = inkColor,
              strokeWidthPx = 1.6.dp.toPx(),
              strokeStyle = 0
            )
          }
          Text(
            text = stamp.label,
            style = VeilTextStyles.labelChip,
            color = if (isSelected) colors.onAccentContainer else colors.text
          )
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text("Size", style = VeilTextStyles.labelChip, color = colors.muted)
      Slider(
        value = stampSizeNorm.coerceIn(0.08f, 0.30f),
        onValueChange = onStampSizeChange,
        valueRange = 0.08f..0.30f,
        colors = SliderDefaults.colors(
          thumbColor = colors.accent,
          activeTrackColor = colors.accent,
          inactiveTrackColor = colors.accentSoft
        ),
        modifier = Modifier
          .weight(1f)
          .height(26.dp)
          .testTag("stamp_size_slider")
      )
      Text("${(stampSizeNorm * 100).toInt()}%", style = VeilTextStyles.labelChip, color = colors.muted)
    }
  }
}
