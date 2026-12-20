package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the 7 Sky, Nature & Celebration single large corner focal illustrations
 * (Moon & Stars, Mountains, Cloudscape, Raindrops, Origami, Fireworks, Confetti)
 * plus the 3 full-page geometric stationery patterns (Iso Dots, Cornell, Honeycomb).
 */
internal fun DrawScope.drawNatureAndCraftBackground(
  pattern: String,
  isMini: Boolean,
  strokeColor: Color,
  softFill: Color,
  focalStroke: Stroke,
  isFullEditor: Boolean = false
) {
  val r = when {
    isMini -> minOf(size.width, size.height) * 0.40f
    isFullEditor -> (minOf(size.width, size.height) * 0.48f).coerceAtLeast(110.dp.toPx()).coerceAtMost(size.width * 0.58f)
    else -> (minOf(size.width, size.height) * 0.34f).coerceIn(48.dp.toPx(), 138.dp.toPx())
  }
  val cx = if (isMini) size.width * 0.54f else size.width - r * 0.78f
  val cy = if (isMini) size.height * 0.56f else size.height - r * 0.74f

  when (pattern.lowercase()) {
    "moon_stars" -> drawCornerMoonAndStars(cx, cy, r, strokeColor, softFill, focalStroke)
    "mountains" -> drawCornerMountains(isMini, cx, cy, r, strokeColor, softFill, focalStroke)
    "cloudscape" -> drawCornerCloudscape(cx, cy, r, strokeColor, softFill, focalStroke)
    "raindrops" -> drawCornerRaindrops(cx, cy, r, strokeColor, softFill, focalStroke)
    "origami" -> drawCornerOrigami(cx, cy, r, strokeColor, softFill, focalStroke)
    "fireworks" -> drawCornerFireworks(cx, cy, r, strokeColor, softFill, focalStroke)
    "confetti" -> drawCornerConfetti(cx, cy, r, strokeColor, softFill, focalStroke)
    "iso_dots" -> drawIsometricDotsPattern(isMini, strokeColor)
    "cornell" -> drawCornellPattern(isMini, strokeColor, focalStroke)
    "honeycomb" -> drawHoneycombPattern(isMini, strokeColor, focalStroke)
  }
}

private fun DrawScope.drawCornerMoonAndStars(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    withTransform({ rotate(-16f) }) {
      val crescent = Path().apply {
        moveTo(r * 0.24f, -r * 0.68f)
        cubicTo(-r * 0.56f, -r * 0.54f, -r * 0.66f, r * 0.56f, r * 0.26f, r * 0.74f)
        cubicTo(-r * 0.14f, r * 0.46f, -r * 0.16f, -r * 0.40f, r * 0.24f, -r * 0.68f)
        close()
      }
      drawPath(crescent, fillColor); drawPath(crescent, strokeColor, style = stroke)
    }

    // Constellation stars & fine dashed connectors
    val s1 = Offset(r * 0.44f, -r * 0.34f)
    val s2 = Offset(-r * 0.42f, -r * 0.66f)
    val s3 = Offset(r * 0.62f, r * 0.26f)
    val dash = Stroke(
      width = stroke.width * 0.65f,
      cap = StrokeCap.Round,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke.width * 2f, stroke.width * 3f), 0f)
    )
    drawPath(Path().apply { moveTo(s2.x, s2.y); lineTo(s1.x, s1.y); lineTo(s3.x, s3.y) }, strokeColor.copy(alpha = strokeColor.alpha * 0.75f), style = dash)
    drawPath(fourPointStarPath(s1.x, s1.y, r * 0.28f), fillColor)
    drawPath(fourPointStarPath(s1.x, s1.y, r * 0.28f), strokeColor, style = stroke)
    drawPath(fourPointStarPath(s2.x, s2.y, r * 0.20f), strokeColor, style = stroke)
    drawPath(fourPointStarPath(s3.x, s3.y, r * 0.18f), strokeColor, style = stroke)
    drawCircle(strokeColor, radius = r * 0.05f, center = Offset(r * 0.14f, r * 0.08f))
  }
}

private fun DrawScope.drawCornerMountains(
  isMini: Boolean, cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  val w = size.width
  val h = size.height
  val baseY = if (isMini) h * 0.90f else h
  val leftX = if (isMini) w * 0.05f else (w - r * 2.15f).coerceAtLeast(w * 0.18f)
  val spanW = w - leftX
  val peakH = if (isMini) h * 0.72f else r * 1.45f

  // Rising sun behind mountain saddle + delicate rays
  val sunCenter = Offset(leftX + spanW * 0.56f, baseY - peakH * 0.66f)
  val sunR = peakH * 0.19f
  drawCircle(fillColor, radius = sunR, center = sunCenter)
  drawCircle(strokeColor, radius = sunR, center = sunCenter, style = stroke)
  for (i in 0 until 7) {
    val a = (-165f + i * 25f) * PI.toFloat() / 180f
    drawLine(
      strokeColor,
      Offset(sunCenter.x + cos(a) * sunR * 1.32f, sunCenter.y + sin(a) * sunR * 1.32f),
      Offset(sunCenter.x + cos(a) * sunR * 1.78f, sunCenter.y + sin(a) * sunR * 1.78f),
      strokeWidth = stroke.width * 0.8f,
      cap = StrokeCap.Round
    )
  }

  // Back ridge
  val backRidge = Path().apply {
    moveTo(leftX, baseY)
    lineTo(leftX + spanW * 0.34f, baseY - peakH * 0.78f)
    lineTo(leftX + spanW * 0.60f, baseY - peakH * 0.42f)
    lineTo(leftX + spanW * 0.84f, baseY - peakH * 0.94f)
    lineTo(w + stroke.width, baseY - peakH * 0.36f)
  }
  drawPath(backRidge, strokeColor, style = stroke)

  // Front ridge
  val frontRidge = Path().apply {
    moveTo(leftX + spanW * 0.18f, baseY)
    lineTo(leftX + spanW * 0.52f, baseY - peakH * 0.58f)
    lineTo(leftX + spanW * 0.76f, baseY - peakH * 0.28f)
    lineTo(leftX + spanW * 0.96f, baseY - peakH * 0.62f)
    lineTo(w + stroke.width, baseY)
    close()
  }
  drawPath(frontRidge, fillColor)
  drawPath(frontRidge, strokeColor, style = stroke)
}

private fun DrawScope.drawCornerCloudscape(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun cloud(ox: Float, oy: Float, s: Float, filled: Boolean) {
    val cw = s * 1.25f
    val ch = s * 0.64f
    val p = Path().apply {
      moveTo(ox - cw * 0.68f, oy + ch * 0.45f)
      cubicTo(ox - cw * 1.04f, oy + ch * 0.45f, ox - cw * 1.00f, oy - ch * 0.24f, ox - cw * 0.50f, oy - ch * 0.22f)
      cubicTo(ox - cw * 0.44f, oy - ch * 0.90f, ox + cw * 0.24f, oy - ch * 0.96f, ox + cw * 0.38f, oy - ch * 0.28f)
      cubicTo(ox + cw * 0.92f, oy - ch * 0.34f, ox + cw * 1.04f, oy + ch * 0.45f, ox + cw * 0.58f, oy + ch * 0.45f)
      close()
    }
    if (filled) drawPath(p, fillColor)
    drawPath(p, strokeColor, style = stroke)
  }
  withTransform({ translate(cx, cy) }) {
    cloud(-r * 0.24f, -r * 0.38f, r * 0.50f, filled = false)
    cloud(r * 0.14f, r * 0.22f, r * 0.72f, filled = true)
    // Graceful breeze ribbon beneath
    val breeze = Path().apply {
      moveTo(-r * 0.74f, r * 0.68f)
      cubicTo(-r * 0.22f, r * 0.52f, r * 0.24f, r * 0.84f, r * 0.76f, r * 0.66f)
    }
    drawPath(breeze, strokeColor, style = stroke)
  }
}

private fun DrawScope.drawCornerRaindrops(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun drop(dx: Float, dy: Float, s: Float, filled: Boolean) {
    withTransform({ translate(dx, dy); rotate(12f) }) {
      val p = Path().apply {
        moveTo(0f, -s * 0.86f)
        cubicTo(s * 0.50f, -s * 0.14f, s * 0.58f, s * 0.56f, 0f, s * 0.74f)
        cubicTo(-s * 0.58f, s * 0.56f, -s * 0.50f, -s * 0.14f, 0f, -s * 0.86f)
        close()
      }
      if (filled) drawPath(p, fillColor)
      drawPath(p, strokeColor, style = stroke)
      val glint = Path().apply {
        moveTo(-s * 0.18f, s * 0.10f)
        quadraticTo(-s * 0.22f, s * 0.36f, -s * 0.06f, s * 0.48f)
      }
      drawPath(glint, strokeColor, style = stroke)
    }
  }
  withTransform({ translate(cx, cy) }) {
    drop(r * 0.14f, r * 0.04f, r * 0.56f, filled = true)
    drop(-r * 0.46f, -r * 0.34f, r * 0.34f, filled = false)
    drop(r * 0.52f, -r * 0.48f, r * 0.26f, filled = true)
    // Splash ripple below large drop
    val ripple = Path().apply {
      moveTo(-r * 0.52f, r * 0.76f)
      quadraticTo(r * 0.12f, r * 0.94f, r * 0.76f, r * 0.76f)
    }
    drawPath(ripple, strokeColor, style = stroke)
  }
}

private fun DrawScope.drawCornerOrigami(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun crane(ox: Float, oy: Float, s: Float, rot: Float) {
    withTransform({ translate(ox, oy); rotate(rot) }) {
      val wingL = Path().apply {
        moveTo(0f, s * 0.14f); lineTo(-s * 0.96f, -s * 0.36f); lineTo(-s * 0.18f, -s * 0.42f); close()
      }
      val wingR = Path().apply {
        moveTo(0f, s * 0.14f); lineTo(s * 0.98f, -s * 0.44f); lineTo(s * 0.24f, s * 0.28f); close()
      }
      val body = Path().apply {
        moveTo(-s * 0.56f, s * 0.48f); lineTo(0f, -s * 0.12f); lineTo(s * 0.58f, s * 0.52f); lineTo(0f, s * 0.78f); close()
      }
      val head = Path().apply {
        moveTo(s * 0.24f, s * 0.28f); lineTo(s * 0.58f, -s * 0.76f); lineTo(s * 0.90f, -s * 0.58f); lineTo(s * 0.46f, -s * 0.36f); close()
      }
      drawPath(body, fillColor); drawPath(wingL, fillColor)
      drawPath(wingL, strokeColor, style = stroke); drawPath(wingR, strokeColor, style = stroke)
      drawPath(body, strokeColor, style = stroke); drawPath(head, strokeColor, style = stroke)
      drawLine(strokeColor, Offset(0f, -s * 0.12f), Offset(0f, s * 0.78f), strokeWidth = stroke.width * 0.8f, cap = StrokeCap.Round)
    }
  }
  withTransform({ translate(cx, cy) }) {
    crane(r * 0.08f, r * 0.12f, r * 0.72f, -14f)
    crane(-r * 0.58f, -r * 0.56f, r * 0.32f, -24f)
  }
}

private fun DrawScope.drawCornerFireworks(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun burst(bx: Float, by: Float, rad: Float, rays: Int) {
    drawCircle(fillColor, radius = rad * 0.14f, center = Offset(bx, by))
    for (i in 0 until rays) {
      val a = (i * (360f / rays) - 12f) * PI.toFloat() / 180f
      val isLong = i % 2 == 0
      val inner = rad * if (isLong) 0.22f else 0.30f
      val outer = rad * if (isLong) 1.0f else 0.68f
      val p0 = Offset(bx + cos(a) * inner, by + sin(a) * inner)
      val p1 = Offset(bx + cos(a) * outer, by + sin(a) * outer)
      drawLine(strokeColor, p0, p1, strokeWidth = stroke.width * if (isLong) 1f else 0.8f, cap = StrokeCap.Round)
      if (isLong) {
        drawCircle(strokeColor, radius = stroke.width * 1.25f, center = p1)
      }
    }
    drawPath(fourPointStarPath(bx, by, rad * 0.18f), strokeColor, style = stroke)
  }
  withTransform({ translate(cx, cy) }) {
    burst(r * 0.12f, r * 0.08f, r * 0.78f, 12)
    burst(-r * 0.58f, -r * 0.52f, r * 0.38f, 8)
    drawPath(fourPointStarPath(r * 0.62f, -r * 0.60f, r * 0.18f), fillColor)
    drawPath(fourPointStarPath(r * 0.62f, -r * 0.60f, r * 0.18f), strokeColor, style = stroke)
  }
}

private fun DrawScope.drawCornerConfetti(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    // Graceful curling celebratory ribbons
    val ribbon1 = Path().apply {
      moveTo(r * 0.86f, r * 0.92f)
      cubicTo(r * 0.42f, r * 0.54f, r * 0.74f, r * 0.04f, r * 0.16f, -r * 0.28f)
      cubicTo(-r * 0.22f, -r * 0.48f, -r * 0.04f, -r * 0.82f, -r * 0.46f, -r * 0.88f)
    }
    val ribbon2 = Path().apply {
      moveTo(r * 0.24f, r * 0.96f)
      cubicTo(-r * 0.18f, r * 0.64f, -r * 0.06f, r * 0.26f, -r * 0.62f, r * 0.06f)
    }
    drawPath(ribbon1, strokeColor, style = stroke)
    drawPath(ribbon2, strokeColor, style = stroke)

    // Celebratory stars & tilted diamond confetti pieces
    drawPath(fourPointStarPath(-r * 0.22f, -r * 0.12f, r * 0.24f), fillColor)
    drawPath(fourPointStarPath(-r * 0.22f, -r * 0.12f, r * 0.24f), strokeColor, style = stroke)
    drawPath(fourPointStarPath(r * 0.52f, -r * 0.48f, r * 0.18f), strokeColor, style = stroke)

    listOf(
      Triple(-r * 0.58f, -r * 0.42f, 24f),
      Triple(r * 0.34f, r * 0.26f, -18f),
      Triple(-r * 0.30f, r * 0.58f, 38f)
    ).forEach { (dx, dy, rot) ->
      withTransform({ translate(dx, dy); rotate(rot) }) {
        val d = r * 0.12f
        val diamond = Path().apply {
          moveTo(0f, -d); lineTo(d * 0.65f, 0f); lineTo(0f, d); lineTo(-d * 0.65f, 0f); close()
        }
        drawPath(diamond, fillColor); drawPath(diamond, strokeColor, style = stroke)
      }
    }
    listOf(Offset(r * 0.06f, -r * 0.62f), Offset(-r * 0.68f, r * 0.34f), Offset(r * 0.66f, r * 0.12f)).forEach {
      drawCircle(strokeColor, radius = r * 0.05f, center = it)
    }
  }
}

private fun DrawScope.drawIsometricDotsPattern(isMini: Boolean, strokeColor: Color) {
  val spacing = (if (isMini) 10.dp else 22.dp).toPx()
  val rowH = spacing * (sqrt(3f) / 2f)
  val dotR = (if (isMini) 1.15.dp else 1.35.dp).toPx()
  var row = 0
  var y = rowH * 0.65f
  while (y < size.height) {
    var x = if (row % 2 == 0) spacing * 0.45f else spacing * 0.95f
    while (x < size.width) {
      drawCircle(color = strokeColor, radius = dotR, center = Offset(x, y))
      x += spacing
    }
    y += rowH
    row++
  }
}

private fun DrawScope.drawCornellPattern(isMini: Boolean, strokeColor: Color, stroke: Stroke) {
  val w = size.width
  val h = size.height
  val headerY = if (isMini) h * 0.24f else 54.dp.toPx().coerceAtMost(h * 0.22f)
  val cueX = if (isMini) w * 0.30f else (w * 0.25f).coerceIn(58.dp.toPx(), 104.dp.toPx())
  val summaryY = h - (if (isMini) h * 0.22f else 58.dp.toPx().coerceAtMost(h * 0.22f))
  val accentLine = strokeColor.copy(alpha = (strokeColor.alpha * 1.45f).coerceAtMost(0.36f))

  drawLine(accentLine, Offset(0f, headerY), Offset(w, headerY), strokeWidth = stroke.width * 1.1f)
  drawLine(accentLine, Offset(0f, summaryY), Offset(w, summaryY), strokeWidth = stroke.width * 1.1f)
  drawLine(accentLine, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = stroke.width * 1.1f)

  val lineStep = (if (isMini) 7.dp else 24.dp).toPx()
  var y = headerY + lineStep
  while (y < summaryY - lineStep * 0.35f) {
    drawLine(strokeColor, Offset(cueX + 4.dp.toPx(), y), Offset(w, y), strokeWidth = stroke.width * 0.78f)
    y += lineStep
  }
}

private fun DrawScope.drawHoneycombPattern(isMini: Boolean, strokeColor: Color, stroke: Stroke) {
  val r = (if (isMini) 9.dp else 20.dp).toPx()
  val hexW = sqrt(3f) * r
  val hexH = 2f * r
  val rowStep = hexH * 0.75f
  var row = 0
  var cy = r * 0.5f
  while (cy < size.height + r) {
    var cx = if (row % 2 == 0) hexW * 0.5f else hexW
    while (cx < size.width + hexW) {
      val hex = Path()
      for (i in 0 until 6) {
        val a = (60f * i - 30f) * PI.toFloat() / 180f
        val px = cx + r * cos(a)
        val py = cy + r * sin(a)
        if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
      }
      hex.close()
      drawPath(hex, strokeColor, style = stroke)
      cx += hexW
    }
    cy += rowStep
    row++
  }
}
