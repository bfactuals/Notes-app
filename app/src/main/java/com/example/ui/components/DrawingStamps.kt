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
import androidx.compose.ui.graphics.luminance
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
  CROWN("crown", "Crown"),
  SPARKLE_STAR("sparkle_star", "Sparkle"),
  GIFT("gift", "Gift"),
  COFFEE_CUP("coffee_cup", "Coffee"),
  CRESCENT_MOON("crescent_moon", "Moon");

  companion object {
    fun fromId(id: String): DrawingStampType? = when (id.lowercase()) {
      "cake" -> CAKE
      "crown" -> CROWN
      "sparkle_star", "fireworks", "confetti" -> SPARKLE_STAR
      "gift", "heart_ribbon" -> GIFT
      "coffee_cup" -> COFFEE_CUP
      "crescent_moon", "balloons" -> CRESCENT_MOON
      else -> entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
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
        // Pedestal plate + delicate stem shadow
        drawLine(color, Offset(-r * 0.88f, r * 0.72f), Offset(r * 0.88f, r * 0.72f), sw, StrokeCap.Round)
        drawLine(color, Offset(-r * 0.34f, r * 0.84f), Offset(r * 0.34f, r * 0.84f), sw * 0.85f, StrokeCap.Round)
        // Cake base tier + diagonal velvet sash detail
        drawRoundRect(softFill, Offset(-r * 0.74f, r * 0.14f), Size(r * 1.48f, r * 0.56f), CornerRadius(r * 0.12f))
        drawRoundRect(color, Offset(-r * 0.74f, r * 0.14f), Size(r * 1.48f, r * 0.56f), CornerRadius(r * 0.12f), style = stroke)
        drawLine(color.copy(alpha = color.alpha * 0.55f), Offset(-r * 0.54f, r * 0.68f), Offset(-r * 0.36f, r * 0.16f), sw * 0.72f, StrokeCap.Round)
        drawLine(color.copy(alpha = color.alpha * 0.55f), Offset(-r * 0.08f, r * 0.68f), Offset(r * 0.10f, r * 0.16f), sw * 0.72f, StrokeCap.Round)
        drawLine(color.copy(alpha = color.alpha * 0.55f), Offset(r * 0.38f, r * 0.68f), Offset(r * 0.56f, r * 0.16f), sw * 0.72f, StrokeCap.Round)
        // Upper celebration tier
        drawRoundRect(softFill, Offset(-r * 0.54f, -r * 0.30f), Size(r * 1.08f, r * 0.44f), CornerRadius(r * 0.10f))
        drawRoundRect(color, Offset(-r * 0.54f, -r * 0.30f), Size(r * 1.08f, r * 0.44f), CornerRadius(r * 0.10f), style = stroke)
        // Scalloped cream piping drip + pearl dots along seam
        val drip = Path().apply {
          moveTo(-r * 0.54f, -r * 0.08f)
          quadraticTo(-r * 0.36f, r * 0.09f, -r * 0.18f, -r * 0.06f)
          quadraticTo(0f, r * 0.09f, r * 0.18f, -r * 0.06f)
          quadraticTo(r * 0.36f, r * 0.09f, r * 0.54f, -r * 0.08f)
        }
        drawPath(drip, color, style = stroke)
        for (px in listOf(-r * 0.44f, 0f, r * 0.44f)) {
          drawCircle(color, r * 0.038f, Offset(px, r * 0.14f))
        }
        // 3 tapered candles + luminous layered flames + side sparkle flecks
        for (cx in listOf(-r * 0.28f, 0f, r * 0.28f)) {
          drawLine(color, Offset(cx, -r * 0.30f), Offset(cx, -r * 0.62f), sw * 1.05f, StrokeCap.Round)
          val flame = Path().apply {
            moveTo(cx, -r * 0.67f)
            cubicTo(cx - r * 0.11f, -r * 0.78f, cx - r * 0.06f, -r * 0.90f, cx, -r * 0.97f)
            cubicTo(cx + r * 0.06f, -r * 0.90f, cx + r * 0.11f, -r * 0.78f, cx, -r * 0.67f)
            close()
          }
          drawPath(flame, softFill)
          drawPath(flame, color, style = stroke)
        }
        drawCircle(color, r * 0.036f, Offset(-r * 0.68f, -r * 0.54f))
        drawCircle(color, r * 0.036f, Offset(r * 0.68f, -r * 0.54f))
      }

      DrawingStampType.GIFT -> {
        // Crisp ground base
        drawLine(color, Offset(-r * 0.84f, r * 0.78f), Offset(r * 0.84f, r * 0.78f), sw * 0.9f, StrokeCap.Round)
        // Boutique box body + recessed interior pleat lines
        drawRoundRect(softFill, Offset(-r * 0.64f, -r * 0.08f), Size(r * 1.28f, r * 0.84f), CornerRadius(r * 0.13f))
        drawRoundRect(color, Offset(-r * 0.64f, -r * 0.08f), Size(r * 1.28f, r * 0.84f), CornerRadius(r * 0.13f), style = stroke)
        // Horizontal cross-sash + vertical satin ribbon
        drawLine(color.copy(alpha = color.alpha * 0.52f), Offset(-r * 0.64f, r * 0.34f), Offset(r * 0.64f, r * 0.34f), sw * 0.8f, StrokeCap.Round)
        drawRoundRect(softFill, Offset(-r * 0.13f, -r * 0.34f), Size(r * 0.26f, r * 1.10f), CornerRadius(r * 0.04f))
        drawRoundRect(color, Offset(-r * 0.13f, -r * 0.34f), Size(r * 0.26f, r * 1.10f), CornerRadius(r * 0.04f), style = stroke)
        // Fitted beveled lid
        drawRoundRect(softFill, Offset(-r * 0.74f, -r * 0.34f), Size(r * 1.48f, r * 0.26f), CornerRadius(r * 0.10f))
        drawRoundRect(color, Offset(-r * 0.74f, -r * 0.34f), Size(r * 1.48f, r * 0.26f), CornerRadius(r * 0.10f), style = stroke)
        // Couture multi-loop bow + trailing notched ribbon tails
        for (dir in listOf(-1f, 1f)) {
          val outerLoop = Path().apply {
            moveTo(0f, -r * 0.34f)
            cubicTo(dir * r * 0.14f, -r * 0.90f, dir * r * 0.72f, -r * 0.82f, dir * r * 0.50f, -r * 0.44f)
            quadraticTo(dir * r * 0.28f, -r * 0.32f, 0f, -r * 0.34f)
            close()
          }
          drawPath(outerLoop, softFill)
          drawPath(outerLoop, color, style = stroke)
          val innerFold = Path().apply {
            moveTo(dir * r * 0.08f, -r * 0.40f)
            quadraticTo(dir * r * 0.34f, -r * 0.64f, dir * r * 0.38f, -r * 0.46f)
          }
          drawPath(innerFold, color.copy(alpha = color.alpha * 0.65f), style = stroke)
          // Trailing ribbon tail
          drawLine(color.copy(alpha = color.alpha * 0.78f), Offset(0f, -r * 0.32f), Offset(dir * r * 0.36f, r * 0.06f), sw * 0.85f, StrokeCap.Round)
        }
        drawCircle(softFill, r * 0.11f, Offset(0f, -r * 0.35f))
        drawCircle(color, r * 0.11f, Offset(0f, -r * 0.35f), style = stroke)
        // Corner celebration glint
        drawPath(fourPointStarPath(r * 0.68f, -r * 0.64f, r * 0.15f), color, style = stroke)
      }

      DrawingStampType.SPARKLE_STAR -> {
        // Luxury editorial constellation: layered centerpiece star + diagonal starburst rays + orbiting glints
        val diagArm = r * 0.32f
        drawLine(color.copy(alpha = color.alpha * 0.45f), Offset(-diagArm, -diagArm), Offset(diagArm, diagArm), sw * 0.7f, StrokeCap.Round)
        drawLine(color.copy(alpha = color.alpha * 0.45f), Offset(diagArm, -diagArm), Offset(-diagArm, diagArm), sw * 0.7f, StrokeCap.Round)
        val mainStar = fourPointStarPath(0f, -r * 0.02f, r * 0.74f)
        drawPath(mainStar, softFill)
        drawPath(mainStar, color, style = stroke)
        // Nested inner diamond halo
        val innerStar = fourPointStarPath(0f, -r * 0.02f, r * 0.28f)
        drawPath(innerStar, color.copy(alpha = color.alpha * 0.78f), style = stroke)
        drawCircle(color, r * 0.048f, Offset(0f, -r * 0.02f))
        // Orbiting companion stars & bokeh pearls
        val topRight = fourPointStarPath(r * 0.64f, -r * 0.56f, r * 0.24f)
        drawPath(topRight, softFill)
        drawPath(topRight, color, style = stroke)
        val bottomLeft = fourPointStarPath(-r * 0.60f, r * 0.52f, r * 0.19f)
        drawPath(bottomLeft, softFill)
        drawPath(bottomLeft, color, style = stroke)
        drawCircle(color, r * 0.055f, Offset(-r * 0.58f, -r * 0.46f))
        drawCircle(color, r * 0.05f, Offset(r * 0.58f, r * 0.48f))
        drawCircle(color.copy(alpha = color.alpha * 0.65f), r * 0.036f, Offset(-r * 0.30f, -r * 0.68f))
      }

      DrawingStampType.COFFEE_CUP -> {
        // Fine porcelain espresso cup on scalloped saucer + heart crema motif + aroma curls
        drawLine(color, Offset(-r * 0.80f, r * 0.68f), Offset(r * 0.68f, r * 0.68f), sw, StrokeCap.Round)
        drawLine(color.copy(alpha = color.alpha * 0.55f), Offset(-r * 0.48f, r * 0.78f), Offset(r * 0.36f, r * 0.78f), sw * 0.78f, StrokeCap.Round)
        val cup = Path().apply {
          moveTo(-r * 0.60f, -r * 0.14f)
          lineTo(r * 0.46f, -r * 0.14f)
          lineTo(r * 0.36f, r * 0.42f)
          quadraticTo(r * 0.28f, r * 0.66f, -r * 0.07f, r * 0.66f)
          quadraticTo(-r * 0.42f, r * 0.66f, -r * 0.50f, r * 0.42f)
          close()
        }
        drawPath(cup, softFill)
        drawPath(cup, color, style = stroke)
        // Subtle porcelain reflection arc + rim
        drawLine(color, Offset(-r * 0.64f, -r * 0.14f), Offset(r * 0.50f, -r * 0.14f), sw, StrokeCap.Round)
        drawLine(color.copy(alpha = color.alpha * 0.5f), Offset(-r * 0.44f, r * 0.02f), Offset(-r * 0.37f, r * 0.40f), sw * 0.72f, StrokeCap.Round)
        // Sculpted ear handle
        val handle = Path().apply {
          moveTo(r * 0.44f, 0f)
          cubicTo(r * 0.86f, -r * 0.02f, r * 0.86f, r * 0.44f, r * 0.38f, r * 0.42f)
        }
        drawPath(handle, color, style = stroke)
        // Delicate tiny heart emblem centered on cup
        val heart = Path().apply {
          val hx = -r * 0.07f
          val hy = r * 0.22f
          val hs = r * 0.13f
          moveTo(hx, hy + hs * 0.75f)
          cubicTo(hx - hs * 1.1f, hy + hs * 0.1f, hx - hs, hy - hs * 0.85f, hx, hy - hs * 0.22f)
          cubicTo(hx + hs, hy - hs * 0.85f, hx + hs * 1.1f, hy + hs * 0.1f, hx, hy + hs * 0.75f)
          close()
        }
        drawPath(heart, color.copy(alpha = color.alpha * 0.72f), style = stroke)
        // Dual rising aroma curls
        val steam1 = Path().apply {
          moveTo(-r * 0.24f, -r * 0.30f)
          cubicTo(-r * 0.36f, -r * 0.48f, -r * 0.10f, -r * 0.60f, -r * 0.22f, -r * 0.80f)
        }
        val steam2 = Path().apply {
          moveTo(r * 0.10f, -r * 0.30f)
          cubicTo(-r * 0.02f, -r * 0.48f, r * 0.24f, -r * 0.60f, r * 0.12f, -r * 0.80f)
        }
        drawPath(steam1, color, style = stroke)
        drawPath(steam2, color, style = stroke)
      }

      DrawingStampType.CRESCENT_MOON -> {
        // Sculpted celestial crescent with delicate inner rim arc, suspended star chime, and star cluster
        val moon = Path().apply {
          moveTo(r * 0.24f, -r * 0.78f)
          cubicTo(-r * 0.60f, -r * 0.74f, -r * 0.88f, r * 0.14f, -r * 0.34f, r * 0.66f)
          cubicTo(r * 0.12f, r * 0.98f, r * 0.76f, r * 0.64f, r * 0.80f, r * 0.22f)
          cubicTo(r * 0.32f, r * 0.48f, -r * 0.18f, r * 0.22f, -r * 0.20f, -r * 0.22f)
          cubicTo(-r * 0.22f, -r * 0.52f, -r * 0.02f, -r * 0.72f, r * 0.24f, -r * 0.78f)
          close()
        }
        drawPath(moon, softFill)
        drawPath(moon, color, style = stroke)
        // Delicate inner crescent filigree arc & lunar ringlet
        val innerHighlight = Path().apply {
          moveTo(-r * 0.26f, -r * 0.48f)
          cubicTo(-r * 0.58f, -r * 0.12f, -r * 0.46f, r * 0.42f, r * 0.04f, r * 0.62f)
        }
        drawPath(innerHighlight, color.copy(alpha = color.alpha * 0.48f), style = stroke)
        drawCircle(color.copy(alpha = color.alpha * 0.45f), r * 0.075f, Offset(-r * 0.42f, r * 0.10f), style = stroke)
        // Fine hanging thread from upper horn to companion star charm
        drawLine(color.copy(alpha = color.alpha * 0.55f), Offset(r * 0.22f, -r * 0.70f), Offset(r * 0.22f, -r * 0.26f), sw * 0.65f, StrokeCap.Round)
        val charm = fourPointStarPath(r * 0.22f, -r * 0.14f, r * 0.14f)
        drawPath(charm, softFill)
        drawPath(charm, color, style = stroke)
        // Primary celestial companion star + constellation dots
        val s1 = fourPointStarPath(r * 0.56f, -r * 0.42f, r * 0.23f)
        drawPath(s1, softFill)
        drawPath(s1, color, style = stroke)
        drawCircle(color, r * 0.052f, Offset(r * 0.68f, -r * 0.06f))
        drawCircle(color.copy(alpha = color.alpha * 0.72f), r * 0.036f, Offset(r * 0.36f, -r * 0.68f))
      }

      DrawingStampType.CROWN -> {
        // Regal 5-spire heirloom crown with sculpted arches, crest diamond, cabochon pearls & filigree band
        val crown = Path().apply {
          moveTo(-r * 0.68f, r * 0.40f)
          lineTo(-r * 0.84f, -r * 0.28f)
          quadraticTo(-r * 0.54f, r * 0.02f, -r * 0.40f, -r * 0.42f)
          quadraticTo(-r * 0.22f, r * 0.02f, 0f, -r * 0.62f)
          quadraticTo(r * 0.22f, r * 0.02f, r * 0.40f, -r * 0.42f)
          quadraticTo(r * 0.54f, r * 0.02f, r * 0.84f, -r * 0.28f)
          lineTo(r * 0.68f, r * 0.40f)
          close()
        }
        drawPath(crown, softFill)
        drawPath(crown, color, style = stroke)
        // Rounded velvet filigree band at base with pearl rivets
        drawRoundRect(softFill, Offset(-r * 0.70f, r * 0.42f), Size(r * 1.40f, r * 0.24f), CornerRadius(r * 0.11f))
        drawRoundRect(color, Offset(-r * 0.70f, r * 0.42f), Size(r * 1.40f, r * 0.24f), CornerRadius(r * 0.11f), style = stroke)
        for (bx in listOf(-r * 0.42f, 0f, r * 0.42f)) {
          drawCircle(color, r * 0.042f, Offset(bx, r * 0.54f))
        }
        // Center royal diamond crest + flanking gems
        val gem = fourPointStarPath(0f, r * 0.12f, r * 0.17f)
        drawPath(gem, softFill)
        drawPath(gem, color, style = stroke)
        drawCircle(color.copy(alpha = color.alpha * 0.68f), r * 0.055f, Offset(-r * 0.36f, r * 0.16f))
        drawCircle(color.copy(alpha = color.alpha * 0.68f), r * 0.055f, Offset(r * 0.36f, r * 0.16f))
        // Orb finials crowning each spire
        for ((px, py, pr) in listOf(
          Triple(-r * 0.84f, -r * 0.37f, r * 0.075f),
          Triple(-r * 0.40f, -r * 0.51f, r * 0.085f),
          Triple(0f, -r * 0.74f, r * 0.105f),
          Triple(r * 0.40f, -r * 0.51f, r * 0.085f),
          Triple(r * 0.84f, -r * 0.37f, r * 0.075f)
        )) {
          drawCircle(softFill, pr, Offset(px, py))
          drawCircle(color, pr, Offset(px, py), style = stroke)
        }
      }
    }
  }
}

/**
 * Compact picker popover for luxury vector stamps + stamp size slider,
 * synced dynamically with the active note's surface tint and ink palette.
 */
@Composable
fun DrawingStampPickerPopover(
  activeStamp: DrawingStampType?,
  stampSizeNorm: Float,
  inkColor: Color,
  containerBg: Color = VeilThemeTokens.colors.surface,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  onSelectStamp: (DrawingStampType?) -> Unit,
  onStampSizeChange: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val isDarkDock = containerBg.luminance() < 0.45f
  val dockBorder = if (isDarkDock) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
  val inactiveTileBg = if (isDarkDock) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
  val popoverShape = RoundedCornerShape(22.dp)
  Column(
    modifier = modifier
      .fillMaxWidth()
      .shadow(12.dp, popoverShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
      .clip(popoverShape)
      .background(containerBg.copy(alpha = 0.97f))
      .border(1.dp, dockBorder, popoverShape)
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .testTag("drawing_stamps_popover"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text("Stamps", style = VeilTextStyles.sectionLabel, color = mutedInk)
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
            .background(if (isSelected) colors.accentContainer else inactiveTileBg)
            .border(
              width = if (isSelected) 1.6.dp else 1.dp,
              color = if (isSelected) colors.accent else dockBorder,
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
            color = if (isSelected) colors.onAccentContainer else contentInk
          )
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text("Size", style = VeilTextStyles.labelChip, color = mutedInk)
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
      Text("${(stampSizeNorm * 100).toInt()}%", style = VeilTextStyles.labelChip, color = mutedInk)
    }
  }
}
