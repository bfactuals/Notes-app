package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dispatcher for all 20 single large corner/edge focal vector illustrations
 * (plus geometric delegate for iso_dots, cornell, honeycomb).
 * Renders ONE graceful artwork anchored to the bottom-right corner/side with crisp 1.8dp strokes
 * at 0.20f–0.24f visibility so the center writing area stays completely open and clean.
 */
internal fun DrawScope.drawCornerArtBackground(
  pattern: String,
  tint: Color,
  alphaScale: Float,
  isFullEditor: Boolean = false
) {
  val key = pattern.lowercase()
  val isMini = minOf(size.width, size.height) < 76.dp.toPx()

  // Geometric full-page patterns keep light stationery opacity
  if (key == "iso_dots" || key == "cornell" || key == "honeycomb") {
    val geoAlpha = ((if (isMini) 0.24f else 0.12f) * alphaScale).coerceIn(0.06f, 0.34f)
    val geoStroke = Stroke(width = (if (isMini) 1.0.dp else 1.15.dp).toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawNatureAndCraftBackground(key, isMini, tint.copy(alpha = geoAlpha), Color.Transparent, geoStroke, isFullEditor)
    return
  }

  val strokeAlpha = if (isMini) {
    (0.36f * alphaScale.coerceAtMost(1.4f)).coerceIn(0.28f, 0.56f)
  } else {
    (0.22f * alphaScale).coerceIn(0.18f, 0.26f)
  }
  val strokeColor = tint.copy(alpha = strokeAlpha)
  val softFill = tint.copy(alpha = (strokeAlpha * 0.26f).coerceIn(0.04f, 0.13f))
  val strokeWidthPx = (if (isMini) 1.2.dp else 1.8.dp).toPx()
  val focalStroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)

  // Focal radius & bottom-right anchor: large graceful illustration emerging from bottom-right
  val r = when {
    isMini -> minOf(size.width, size.height) * 0.40f
    isFullEditor -> (minOf(size.width, size.height) * 0.48f).coerceAtLeast(110.dp.toPx()).coerceAtMost(size.width * 0.58f)
    else -> (minOf(size.width, size.height) * 0.34f).coerceIn(48.dp.toPx(), 138.dp.toPx())
  }
  val cx = if (isMini) size.width * 0.54f else size.width - r * 0.78f
  val cy = if (isMini) size.height * 0.56f else size.height - r * 0.74f

  when (key) {
    "lotus" -> drawCornerLotus(cx, cy, r, strokeColor, softFill, focalStroke)
    "rose" -> drawCornerRose(cx, cy, r, strokeColor, softFill, focalStroke)
    "tulip" -> drawCornerTulipTrio(cx, cy, r, strokeColor, softFill, focalStroke)
    "cherry_blossom" -> drawCornerCherryBlossom(cx, cy, r, strokeColor, softFill, focalStroke)
    "sunflower" -> drawCornerSunflower(cx, cy, r, strokeColor, softFill, focalStroke)
    "lavender" -> drawCornerLavender(cx, cy, r, strokeColor, softFill, focalStroke)
    "monstera" -> drawCornerMonstera(cx, cy, r, strokeColor, softFill, focalStroke)
    "fern" -> drawCornerFern(cx, cy, r, strokeColor, softFill, focalStroke)
    "botanical" -> drawCornerBotanicalBranch(cx, cy, r, strokeColor, softFill, focalStroke)
    "hearts" -> drawCornerHearts(cx, cy, r, strokeColor, softFill, focalStroke)
    "butterflies" -> drawCornerButterflies(cx, cy, r, strokeColor, softFill, focalStroke)
    "feathers" -> drawCornerFeather(cx, cy, r, strokeColor, softFill, focalStroke)
    "sparkles" -> drawCornerSparkles(cx, cy, r, strokeColor, softFill, focalStroke)
    else -> drawNatureAndCraftBackground(key, isMini, strokeColor, softFill, focalStroke, isFullEditor)
  }
}

private fun DrawScope.drawCornerLotus(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    val center = Path().apply {
      moveTo(0f, r * 0.42f)
      cubicTo(-r * 0.34f, -r * 0.02f, -r * 0.28f, -r * 0.62f, 0f, -r * 0.96f)
      cubicTo(r * 0.28f, -r * 0.62f, r * 0.34f, -r * 0.02f, 0f, r * 0.42f)
      close()
    }
    drawPath(center, fillColor); drawPath(center, strokeColor, style = stroke)

    for (dir in listOf(-1f, 1f)) {
      val mid = Path().apply {
        moveTo(0f, r * 0.42f)
        cubicTo(dir * r * 0.22f, -r * 0.04f, dir * r * 0.56f, -r * 0.52f, dir * r * 0.66f, -r * 0.72f)
        cubicTo(dir * r * 0.74f, -r * 0.22f, dir * r * 0.48f, r * 0.28f, 0f, r * 0.42f)
        close()
      }
      drawPath(mid, fillColor); drawPath(mid, strokeColor, style = stroke)

      val outer = Path().apply {
        moveTo(0f, r * 0.44f)
        cubicTo(dir * r * 0.44f, r * 0.16f, dir * r * 0.88f, -r * 0.14f, dir * r * 1.06f, -r * 0.26f)
        cubicTo(dir * r * 0.96f, r * 0.24f, dir * r * 0.54f, r * 0.52f, 0f, r * 0.44f)
        close()
      }
      drawPath(outer, strokeColor, style = stroke)
    }
    // Concentric water ripples beneath lotus
    listOf(0.64f to 0.86f, 0.82f to 0.58f).forEach { (yF, spanF) ->
      val ripple = Path().apply {
        moveTo(-r * spanF, r * yF)
        quadraticTo(0f, r * (yF + 0.18f), r * spanF, r * yF)
      }
      drawPath(ripple, strokeColor, style = stroke)
    }
  }
}

private fun DrawScope.drawCornerRose(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    // Graceful curved stem descending to bottom-right edge
    val stem = Path().apply {
      moveTo(-r * 0.06f, -r * 0.02f)
      cubicTo(r * 0.08f, r * 0.42f, r * 0.36f, r * 0.68f, r * 0.58f, r * 1.06f)
    }
    drawPath(stem, strokeColor, style = stroke)
    // Two veined botanical leaves along stem
    val leftLeaf = Path().apply {
      moveTo(r * 0.08f, r * 0.40f)
      quadraticTo(-r * 0.42f, r * 0.34f, -r * 0.62f, r * 0.66f)
      quadraticTo(-r * 0.22f, r * 0.78f, r * 0.08f, r * 0.40f)
      close()
    }
    val rightLeaf = Path().apply {
      moveTo(r * 0.26f, r * 0.58f)
      quadraticTo(r * 0.68f, r * 0.28f, r * 0.86f, r * 0.52f)
      quadraticTo(r * 0.62f, r * 0.78f, r * 0.26f, r * 0.58f)
      close()
    }
    drawPath(leftLeaf, fillColor); drawPath(leftLeaf, strokeColor, style = stroke)
    drawPath(rightLeaf, fillColor); drawPath(rightLeaf, strokeColor, style = stroke)
    drawLine(strokeColor, Offset(r * 0.04f, r * 0.42f), Offset(-r * 0.44f, r * 0.58f), strokeWidth = stroke.width * 0.65f, cap = StrokeCap.Round)

    // Ruffled rose bloom + spiral center
    withTransform({ translate(-r * 0.14f, -r * 0.32f) }) {
      val bloomR = r * 0.58f
      val outer = Path()
      for (i in 0 until 5) {
        val a0 = (i * 72f - 18f) * PI.toFloat() / 180f
        val aMid = (i * 72f + 18f) * PI.toFloat() / 180f
        val a1 = ((i + 1) * 72f - 18f) * PI.toFloat() / 180f
        if (i == 0) outer.moveTo(cos(a0) * bloomR * 0.62f, sin(a0) * bloomR * 0.62f)
        outer.quadraticTo(cos(aMid) * bloomR * 1.04f, sin(aMid) * bloomR * 1.04f, cos(a1) * bloomR * 0.62f, sin(a1) * bloomR * 0.62f)
      }
      outer.close()
      drawPath(outer, fillColor); drawPath(outer, strokeColor, style = stroke)

      val spiral = Path()
      for (i in 0..32) {
        val t = i / 32f
        val theta = t * 4.8f * PI.toFloat()
        val rad = t * bloomR * 0.58f
        if (i == 0) spiral.moveTo(0f, 0f) else spiral.lineTo(cos(theta) * rad, sin(theta) * rad)
      }
      drawPath(spiral, strokeColor, style = stroke)
    }
  }
}

private fun DrawScope.drawCornerTulipTrio(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun drawCup(tx: Float, ty: Float, s: Float, rot: Float) {
    withTransform({ translate(tx, ty); rotate(rot) }) {
      val cup = Path().apply {
        moveTo(0f, s * 0.25f)
        cubicTo(-s * 0.58f, s * 0.20f, -s * 0.60f, -s * 0.54f, -s * 0.34f, -s * 0.86f)
        quadraticTo(-s * 0.14f, -s * 0.52f, 0f, -s * 0.94f)
        quadraticTo(s * 0.14f, -s * 0.52f, s * 0.34f, -s * 0.86f)
        cubicTo(s * 0.60f, -s * 0.54f, s * 0.58f, s * 0.20f, 0f, s * 0.25f)
        close()
      }
      drawPath(cup, fillColor); drawPath(cup, strokeColor, style = stroke)
      drawLine(strokeColor, Offset(0f, s * 0.25f), Offset(0f, s * 1.65f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
  }
  withTransform({ translate(cx, cy) }) {
    drawCup(-r * 0.44f, -r * 0.12f, r * 0.44f, -20f)
    drawCup(r * 0.44f, -r * 0.04f, r * 0.42f, 16f)
    drawCup(0f, -r * 0.34f, r * 0.56f, -3f)
    // Slender arching tulip leaves from base
    val leafL = Path().apply {
      moveTo(r * 0.06f, r * 0.96f)
      quadraticTo(-r * 0.58f, r * 0.48f, -r * 0.88f, r * 0.04f)
      quadraticTo(-r * 0.38f, r * 0.38f, r * 0.06f, r * 0.78f)
    }
    val leafR = Path().apply {
      moveTo(r * 0.14f, r * 0.96f)
      quadraticTo(r * 0.58f, r * 0.56f, r * 0.86f, r * 0.18f)
      quadraticTo(r * 0.46f, r * 0.54f, r * 0.14f, r * 0.82f)
    }
    drawPath(leafL, strokeColor, style = stroke)
    drawPath(leafR, strokeColor, style = stroke)
  }
}

private fun DrawScope.drawCornerCherryBlossom(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun drawSakura(bx: Float, by: Float, rad: Float, rot: Float) {
    withTransform({ translate(bx, by); rotate(rot) }) {
      for (i in 0 until 5) {
        withTransform({ rotate(i * 72f) }) {
          val petal = Path().apply {
            moveTo(0f, -rad * 0.16f)
            cubicTo(-rad * 0.36f, -rad * 0.42f, -rad * 0.36f, -rad * 0.88f, -rad * 0.08f, -rad * 0.94f)
            lineTo(0f, -rad * 0.78f)
            lineTo(rad * 0.08f, -rad * 0.94f)
            cubicTo(rad * 0.36f, -rad * 0.88f, rad * 0.36f, -rad * 0.42f, 0f, -rad * 0.16f)
            close()
          }
          drawPath(petal, fillColor); drawPath(petal, strokeColor, style = stroke)
        }
      }
      drawCircle(strokeColor, radius = rad * 0.12f, center = Offset.Zero, style = stroke)
    }
  }
  withTransform({ translate(cx, cy) }) {
    // Sweeping bonsai branch emerging from right edge
    val branch = Path().apply {
      moveTo(r * 1.10f, r * 0.52f)
      cubicTo(r * 0.44f, r * 0.38f, -r * 0.18f, r * 0.04f, -r * 0.86f, -r * 0.32f)
    }
    val twig = Path().apply {
      moveTo(r * 0.24f, r * 0.22f)
      quadraticTo(r * 0.08f, -r * 0.26f, -r * 0.18f, -r * 0.62f)
    }
    drawPath(branch, strokeColor, style = stroke)
    drawPath(twig, strokeColor, style = stroke)

    drawSakura(-r * 0.32f, -r * 0.08f, r * 0.42f, -12f)
    drawSakura(r * 0.36f, r * 0.24f, r * 0.36f, 22f)
    drawSakura(-r * 0.14f, -r * 0.62f, r * 0.26f, 8f)

    // Drifting loose petals
    listOf(Offset(-r * 0.78f, r * 0.32f) to -28f, Offset(-r * 0.56f, -r * 0.66f) to 36f).forEach { (pos, rot) ->
      withTransform({ translate(pos.x, pos.y); rotate(rot) }) {
        val drift = Path().apply {
          moveTo(0f, -r * 0.11f)
          quadraticTo(r * 0.10f, 0f, 0f, r * 0.12f)
          quadraticTo(-r * 0.10f, 0f, 0f, -r * 0.11f)
          close()
        }
        drawPath(drift, fillColor); drawPath(drift, strokeColor, style = stroke)
      }
    }
  }
}

private fun DrawScope.drawCornerSunflower(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    drawLine(strokeColor, Offset(r * 0.06f, r * 0.34f), Offset(r * 0.32f, r * 1.12f), strokeWidth = stroke.width * 1.1f, cap = StrokeCap.Round)
    val leaf = Path().apply {
      moveTo(r * 0.18f, r * 0.72f)
      quadraticTo(-r * 0.40f, r * 0.50f, -r * 0.56f, r * 0.88f)
      quadraticTo(-r * 0.14f, r * 1.02f, r * 0.18f, r * 0.72f)
      close()
    }
    drawPath(leaf, fillColor); drawPath(leaf, strokeColor, style = stroke)

    withTransform({ translate(-r * 0.06f, -r * 0.16f) }) {
      val petals = 14
      for (i in 0 until petals) {
        withTransform({ rotate(i * (360f / petals)) }) {
          val p = Path().apply {
            moveTo(-r * 0.10f, -r * 0.34f)
            quadraticTo(-r * 0.16f, -r * 0.68f, 0f, -r * 0.90f)
            quadraticTo(r * 0.16f, -r * 0.68f, r * 0.10f, -r * 0.34f)
          }
          if (i % 2 == 0) drawPath(p, fillColor)
          drawPath(p, strokeColor, style = stroke)
        }
      }
      drawCircle(fillColor, radius = r * 0.33f, center = Offset.Zero)
      drawCircle(strokeColor, radius = r * 0.33f, center = Offset.Zero, style = stroke)
      for (k in 0 until 8) {
        val a = (k * 45f) * PI.toFloat() / 180f
        drawCircle(strokeColor, radius = r * 0.032f, center = Offset(cos(a) * r * 0.18f, sin(a) * r * 0.18f))
      }
    }
  }
}

private fun DrawScope.drawCornerLavender(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun drawStalk(tilt: Float, scale: Float, ox: Float) {
    withTransform({ translate(ox, r * 0.88f); rotate(tilt) }) {
      val h = r * 1.72f * scale
      drawLine(strokeColor, Offset.Zero, Offset(0f, -h), strokeWidth = stroke.width * 0.9f, cap = StrokeCap.Round)
      for (i in 0 until 6) {
        val y = -h * (0.42f + i * 0.10f)
        val b = r * (0.19f - i * 0.015f) * scale
        for (dir in listOf(-1f, 1f)) {
          val bud = Path().apply {
            moveTo(0f, y + b * 0.3f)
            quadraticTo(dir * b * 1.15f, y, dir * b * 0.95f, y - b * 0.85f)
            quadraticTo(dir * b * 0.25f, y - b * 0.45f, 0f, y + b * 0.3f)
            close()
          }
          drawPath(bud, fillColor); drawPath(bud, strokeColor, style = stroke)
        }
      }
    }
  }
  withTransform({ translate(cx, cy) }) {
    drawStalk(-24f, 0.88f, r * 0.16f)
    drawStalk(-6f, 1.0f, r * 0.26f)
    drawStalk(14f, 0.84f, r * 0.36f)
  }
}

private fun DrawScope.drawCornerMonstera(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy); rotate(-22f) }) {
    val leaf = Path().apply {
      moveTo(0f, -r * 0.96f)
      cubicTo(r * 0.46f, -r * 0.84f, r * 0.86f, -r * 0.44f, r * 0.88f, -r * 0.08f)
      lineTo(r * 0.34f, -r * 0.06f)
      lineTo(r * 0.88f, r * 0.14f)
      cubicTo(r * 0.82f, r * 0.46f, r * 0.62f, r * 0.66f, r * 0.46f, r * 0.74f)
      lineTo(r * 0.24f, r * 0.38f)
      lineTo(r * 0.32f, r * 0.80f)
      quadraticTo(r * 0.10f, r * 0.84f, 0f, r * 0.62f)
      quadraticTo(-r * 0.10f, r * 0.84f, -r * 0.32f, r * 0.80f)
      lineTo(-r * 0.24f, r * 0.38f)
      lineTo(-r * 0.46f, r * 0.74f)
      cubicTo(-r * 0.62f, r * 0.66f, -r * 0.82f, r * 0.46f, -r * 0.88f, r * 0.14f)
      lineTo(-r * 0.34f, -r * 0.06f)
      lineTo(-r * 0.88f, -r * 0.08f)
      cubicTo(-r * 0.86f, -r * 0.44f, -r * 0.46f, -r * 0.84f, 0f, -r * 0.96f)
      close()
    }
    drawPath(leaf, fillColor); drawPath(leaf, strokeColor, style = stroke)
    drawLine(strokeColor, Offset(0f, -r * 0.84f), Offset(0f, r * 1.12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    listOf(-0.34f to 0.48f, 0.16f to 0.52f).forEach { (yF, span) ->
      drawLine(strokeColor, Offset(0f, r * yF), Offset(r * span, r * (yF - 0.16f)), strokeWidth = stroke.width * 0.75f, cap = StrokeCap.Round)
      drawLine(strokeColor, Offset(0f, r * yF), Offset(-r * span, r * (yF - 0.16f)), strokeWidth = stroke.width * 0.75f, cap = StrokeCap.Round)
    }
  }
}

private fun DrawScope.drawCornerFern(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy); rotate(-26f) }) {
    val rachis = Path().apply {
      moveTo(r * 0.18f, r * 1.06f)
      cubicTo(r * 0.04f, r * 0.30f, -r * 0.08f, -r * 0.38f, -r * 0.24f, -r * 0.98f)
    }
    drawPath(rachis, strokeColor, style = stroke)
    val pairs = 8
    for (i in 0 until pairs) {
      val t = (i + 0.4f) / pairs
      val y = r * (0.82f - t * 1.66f)
      val xBase = r * (0.14f - t * 0.36f)
      val span = r * (0.68f * (1f - t * 0.68f))
      for (dir in listOf(-1f, 1f)) {
        val pinna = Path().apply {
          moveTo(xBase, y)
          quadraticTo(xBase + dir * span * 0.54f, y - r * 0.18f, xBase + dir * span, y - r * 0.06f)
          quadraticTo(xBase + dir * span * 0.52f, y + r * 0.08f, xBase, y)
        }
        if (i % 2 == 0) drawPath(pinna, fillColor)
        drawPath(pinna, strokeColor, style = stroke)
      }
    }
  }
}

private fun DrawScope.drawCornerBotanicalBranch(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    val stem = Path().apply {
      moveTo(r * 0.72f, r * 0.96f)
      cubicTo(r * 0.24f, r * 0.46f, -r * 0.14f, -r * 0.16f, -r * 0.62f, -r * 0.82f)
    }
    drawPath(stem, strokeColor, style = stroke)
    val nodes = listOf(0.22f, 0.44f, 0.66f, 0.86f)
    nodes.forEachIndexed { idx, t ->
      val bx = r * (0.72f - t * 1.32f)
      val by = r * (0.96f - t * 1.76f)
      val side = if (idx % 2 == 0) -1f else 1f
      val leafScale = r * (0.42f - idx * 0.04f)
      withTransform({ translate(bx, by); rotate(if (side < 0) -58f else 24f) }) {
        val leaf = Path().apply {
          moveTo(0f, 0f)
          quadraticTo(leafScale * 0.42f, -leafScale * 0.54f, 0f, -leafScale * 1.15f)
          quadraticTo(-leafScale * 0.42f, -leafScale * 0.54f, 0f, 0f)
          close()
        }
        drawPath(leaf, fillColor); drawPath(leaf, strokeColor, style = stroke)
      }
    }
  }
}

private fun DrawScope.drawCornerHearts(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun heart(hx: Float, hy: Float, s: Float, rot: Float, filled: Boolean) {
    withTransform({ translate(hx, hy); rotate(rot) }) {
      val p = Path().apply {
        moveTo(0f, s * 0.82f)
        cubicTo(-s * 1.14f, s * 0.18f, -s * 0.98f, -s * 0.76f, 0f, -s * 0.22f)
        cubicTo(s * 0.98f, -s * 0.76f, s * 1.14f, s * 0.18f, 0f, s * 0.82f)
        close()
      }
      if (filled) drawPath(p, fillColor)
      drawPath(p, strokeColor, style = stroke)
    }
  }
  withTransform({ translate(cx, cy) }) {
    // Twin-heart corner focal motif + 3 floating mini-hearts
    heart(r * 0.12f, r * 0.18f, r * 0.62f, -12f, filled = true)
    heart(-r * 0.36f, r * 0.36f, r * 0.34f, 14f, filled = false)
    heart(-r * 0.54f, -r * 0.36f, r * 0.24f, -18f, filled = true)
    heart(r * 0.42f, -r * 0.56f, r * 0.20f, 16f, filled = false)
    heart(-r * 0.04f, -r * 0.78f, r * 0.14f, -8f, filled = true)
  }
}

private fun DrawScope.drawCornerButterflies(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  fun butterfly(bx: Float, by: Float, s: Float, rot: Float) {
    withTransform({ translate(bx, by); rotate(rot) }) {
      for (dir in listOf(-1f, 1f)) {
        val upper = Path().apply {
          moveTo(0f, -s * 0.06f)
          cubicTo(dir * s * 0.40f, -s * 0.94f, dir * s * 1.08f, -s * 0.72f, dir * s * 0.92f, -s * 0.04f)
          cubicTo(dir * s * 0.76f, s * 0.18f, dir * s * 0.32f, s * 0.12f, 0f, s * 0.08f)
          close()
        }
        drawPath(upper, fillColor); drawPath(upper, strokeColor, style = stroke)
        val lower = Path().apply {
          moveTo(0f, s * 0.08f)
          cubicTo(dir * s * 0.44f, s * 0.10f, dir * s * 0.82f, s * 0.44f, dir * s * 0.56f, s * 0.80f)
          cubicTo(dir * s * 0.32f, s * 0.92f, dir * s * 0.08f, s * 0.58f, 0f, s * 0.28f)
          close()
        }
        drawPath(lower, strokeColor, style = stroke)
        val ant = Path().apply {
          moveTo(0f, -s * 0.24f)
          quadraticTo(dir * s * 0.14f, -s * 0.62f, dir * s * 0.32f, -s * 0.66f)
        }
        drawPath(ant, strokeColor, style = stroke)
      }
      drawLine(strokeColor, Offset(0f, -s * 0.28f), Offset(0f, s * 0.44f), strokeWidth = stroke.width * 1.15f, cap = StrokeCap.Round)
    }
  }
  withTransform({ translate(cx, cy) }) {
    // Graceful dotted flight trail curving up from bottom-right
    val trail = Path().apply {
      moveTo(r * 0.88f, r * 0.82f)
      cubicTo(r * 0.38f, r * 0.68f, -r * 0.04f, r * 0.22f, -r * 0.48f, -r * 0.48f)
    }
    drawPath(
      trail,
      strokeColor,
      style = Stroke(
        width = stroke.width * 0.85f,
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke.width * 2.2f, stroke.width * 4.0f), 0f)
      )
    )
    butterfly(r * 0.18f, r * 0.06f, r * 0.58f, -24f)
    butterfly(-r * 0.52f, -r * 0.54f, r * 0.32f, -34f)
  }
}

private fun DrawScope.drawCornerFeather(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy); rotate(-32f) }) {
    val quill = Path().apply {
      moveTo(0f, r * 1.12f)
      quadraticTo(r * 0.10f, 0f, -r * 0.02f, -r * 0.96f)
    }
    drawPath(quill, strokeColor, style = stroke)
    val vane = Path().apply {
      moveTo(-r * 0.02f, -r * 0.96f)
      cubicTo(r * 0.46f, -r * 0.68f, r * 0.48f, -r * 0.12f, r * 0.36f, r * 0.08f)
      lineTo(r * 0.12f, r * 0.10f)
      lineTo(r * 0.32f, r * 0.26f)
      cubicTo(r * 0.26f, r * 0.50f, r * 0.12f, r * 0.68f, -r * 0.02f, r * 0.70f)
      cubicTo(-r * 0.30f, r * 0.62f, -r * 0.42f, r * 0.20f, -r * 0.40f, -r * 0.14f)
      lineTo(-r * 0.14f, -r * 0.20f)
      lineTo(-r * 0.38f, -r * 0.36f)
      cubicTo(-r * 0.34f, -r * 0.68f, -r * 0.16f, -r * 0.86f, -r * 0.02f, -r * 0.96f)
      close()
    }
    drawPath(vane, fillColor); drawPath(vane, strokeColor, style = stroke)
    listOf(-0.62f, -0.34f, -0.02f, 0.26f, 0.48f).forEach { yF ->
      drawLine(strokeColor, Offset(0f, r * yF), Offset(r * 0.24f, r * (yF - 0.16f)), strokeWidth = stroke.width * 0.72f, cap = StrokeCap.Round)
      drawLine(strokeColor, Offset(0f, r * yF), Offset(-r * 0.24f, r * (yF - 0.16f)), strokeWidth = stroke.width * 0.72f, cap = StrokeCap.Round)
    }
  }
}

private fun DrawScope.drawCornerSparkles(
  cx: Float, cy: Float, r: Float, strokeColor: Color, fillColor: Color, stroke: Stroke
) {
  withTransform({ translate(cx, cy) }) {
    val hero = fourPointStarPath(r * 0.08f, r * 0.04f, r * 0.64f)
    drawPath(hero, fillColor); drawPath(hero, strokeColor, style = stroke)

    val second = fourPointStarPath(-r * 0.56f, -r * 0.38f, r * 0.34f)
    drawPath(second, strokeColor, style = stroke)

    val third = fourPointStarPath(r * 0.54f, -r * 0.54f, r * 0.24f)
    drawPath(third, fillColor); drawPath(third, strokeColor, style = stroke)

    val fourth = fourPointStarPath(-r * 0.42f, r * 0.56f, r * 0.20f)
    drawPath(fourth, strokeColor, style = stroke)

    // Scattered stardust dots
    listOf(
      Offset(-r * 0.14f, -r * 0.66f) to 0.055f,
      Offset(r * 0.68f, r * 0.42f) to 0.05f,
      Offset(-r * 0.74f, r * 0.14f) to 0.045f,
      Offset(r * 0.22f, r * 0.68f) to 0.04f
    ).forEach { (pt, radF) ->
      drawCircle(strokeColor, radius = r * radF, center = pt)
    }
  }
}

internal fun fourPointStarPath(cx: Float, cy: Float, rad: Float): Path = Path().apply {
  val inner = rad * 0.22f
  moveTo(cx, cy - rad)
  quadraticTo(cx + inner, cy - inner, cx + rad, cy)
  quadraticTo(cx + inner, cy + inner, cx, cy + rad)
  quadraticTo(cx - inner, cy + inner, cx - rad, cy)
  quadraticTo(cx - inner, cy - inner, cx, cy - rad)
  close()
}
