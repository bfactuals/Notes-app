package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
 * Zero-bloat, zero-lag Google Keep-style vector note backgrounds rendered via
 * Modifier.drawWithCache so multi-path illustrations are pre-built once per size.
 */
fun Modifier.noteVectorBackground(
  pattern: String,
  tint: Color,
  alphaScale: Float = 1f,
  isFullEditor: Boolean = false
): Modifier = drawWithCache {
  val key = pattern.trim().lowercase()
  val w = size.width
  val h = size.height
  val strokeAlpha = ((if (isFullEditor) 0.17f else 0.14f) * alphaScale).coerceIn(0.05f, 0.34f)
  val fillAlpha = ((if (isFullEditor) 0.09f else 0.075f) * alphaScale).coerceIn(0.03f, 0.24f)
  val softFillAlpha = ((if (isFullEditor) 0.055f else 0.045f) * alphaScale).coerceIn(0.02f, 0.16f)
  val lineColor = tint.copy(alpha = strokeAlpha)
  val fillColor = tint.copy(alpha = fillAlpha)
  val softFill = tint.copy(alpha = softFillAlpha)
  val unit = minOf(w, h).coerceAtLeast(1f)
  val sw = (unit * 0.0085f).coerceIn(1.1.dp.toPx(), 2.6.dp.toPx())
  val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
  val thinStroke = Stroke(width = sw * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)

  // Pre-build cached vector paths once per (pattern, size)
  val cachedRender: DrawScope.() -> Unit = when (key) {
    "curled_cat" -> buildCurledCatArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "rose" -> buildBloomingRoseArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "tulip" -> buildTulipBouquetArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "cherry_blossom" -> buildCherryBlossomArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "botanical" -> buildBotanicalLeavesArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "mountains" -> buildMountainPeaksArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "moon_stars" -> buildStarryMoonArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "waves" -> buildOceanWavesArt(w, h, unit, isFullEditor, lineColor, fillColor, softFill, stroke, thinStroke)
    "dots" -> {
      val spacing = 20.dp.toPx()
      val r = 1.25.dp.toPx()
      val dotColor = tint.copy(alpha = (0.11f * alphaScale).coerceIn(0.03f, 0.25f))
      ({
        var y = spacing * 0.6f
        while (y < h) {
          var x = spacing * 0.6f
          while (x < w) {
            drawCircle(color = dotColor, radius = r, center = Offset(x, y))
            x += spacing
          }
          y += spacing
        }
      })
    }
    "grid" -> {
      val spacing = 22.dp.toPx()
      val strokeW = 0.85.dp.toPx()
      val gridColor = tint.copy(alpha = (0.11f * alphaScale).coerceIn(0.03f, 0.25f))
      ({
        var x = spacing
        while (x < w) {
          drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = strokeW)
          x += spacing
        }
        var y = spacing
        while (y < h) {
          drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = strokeW)
          y += spacing
        }
      })
    }
    "lines" -> {
      val spacing = 26.dp.toPx()
      val strokeW = 0.9.dp.toPx()
      val ruleColor = tint.copy(alpha = (0.11f * alphaScale).coerceIn(0.03f, 0.25f))
      ({
        var y = spacing
        while (y < h) {
          drawLine(ruleColor, Offset(0f, y), Offset(w, y), strokeWidth = strokeW)
          y += spacing
        }
      })
    }
    "stars" -> {
      val cell = 44.dp.toPx()
      val strokeW = 1.dp.toPx()
      val starColor = tint.copy(alpha = (0.11f * alphaScale).coerceIn(0.03f, 0.25f))
      val bigArm = 4.5.dp.toPx()
      val smallArm = 2.5.dp.toPx()
      ({
        var row = 0
        var y = cell * 0.55f
        while (y < h) {
          var col = 0
          var x = if (row % 2 == 0) cell * 0.45f else cell * 0.95f
          while (x < w) {
            val arm = if ((row + col) % 3 == 0) bigArm else smallArm
            drawLine(starColor, Offset(x - arm, y), Offset(x + arm, y), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(starColor, Offset(x, y - arm), Offset(x, y + arm), strokeWidth = strokeW, cap = StrokeCap.Round)
            x += cell
            col++
          }
          y += cell
          row++
        }
      })
    }
    else -> ({ drawCornerArtBackground(key, tint, alphaScale, isFullEditor) })
  }

  onDrawBehind {
    if (size.width > 0f && size.height > 0f) {
      cachedRender()
    }
  }
}

private fun buildCurledCatArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.48f else 0.34f).coerceAtMost(w * if (isFullEditor) 0.58f else 0.44f)
  val cx = w - r * 0.92f
  val cy = h - r * 0.68f

  val bodyPath = Path().apply {
    moveTo(cx - r * 0.78f, cy + r * 0.36f)
    cubicTo(cx - r * 0.96f, cy - r * 0.34f, cx - r * 0.12f, cy - r * 0.80f, cx + r * 0.56f, cy - r * 0.38f)
    cubicTo(cx + r * 0.98f, cy - r * 0.10f, cx + r * 0.92f, cy + r * 0.48f, cx + r * 0.38f, cy + r * 0.52f)
    lineTo(cx - r * 0.42f, cy + r * 0.52f)
    quadraticTo(cx - r * 0.72f, cy + r * 0.52f, cx - r * 0.78f, cy + r * 0.36f)
    close()
  }
  val headPath = Path().apply {
    moveTo(cx - r * 0.62f, cy + r * 0.10f)
    lineTo(cx - r * 0.72f, cy - r * 0.28f)
    lineTo(cx - r * 0.42f, cy - r * 0.14f)
    quadraticTo(cx - r * 0.26f, cy - r * 0.22f, cx - r * 0.10f, cy - r * 0.14f)
    lineTo(cx + r * 0.12f, cy - r * 0.32f)
    lineTo(cx + r * 0.14f, cy + r * 0.08f)
    cubicTo(cx + r * 0.18f, cy + r * 0.42f, cx - r * 0.58f, cy + r * 0.44f, cx - r * 0.62f, cy + r * 0.10f)
    close()
  }
  val tailPath = Path().apply {
    moveTo(cx + r * 0.46f, cy + r * 0.48f)
    cubicTo(cx + r * 0.84f, cy + r * 0.42f, cx + r * 0.74f, cy + r * 0.04f, cx + r * 0.30f, cy + r * 0.22f)
    quadraticTo(cx + r * 0.08f, cy + r * 0.32f, cx + r * 0.14f, cy + r * 0.48f)
  }
  val leftEye = Path().apply {
    moveTo(cx - r * 0.48f, cy + r * 0.08f)
    quadraticTo(cx - r * 0.38f, cy + r * 0.17f, cx - r * 0.28f, cy + r * 0.08f)
  }
  val rightEye = Path().apply {
    moveTo(cx - r * 0.16f, cy + r * 0.08f)
    quadraticTo(cx - r * 0.06f, cy + r * 0.17f, cx + r * 0.04f, cy + r * 0.08f)
  }
  val stripe1 = Path().apply {
    moveTo(cx + r * 0.06f, cy - r * 0.50f)
    quadraticTo(cx + r * 0.18f, cy - r * 0.28f, cx + r * 0.10f, cy - r * 0.12f)
  }
  val stripe2 = Path().apply {
    moveTo(cx + r * 0.28f, cy - r * 0.46f)
    quadraticTo(cx + r * 0.40f, cy - r * 0.24f, cx + r * 0.34f, cy - r * 0.06f)
  }

  return {
    drawOval(softFill, Offset(cx - r * 0.96f, cy + r * 0.34f), Size(r * 1.90f, r * 0.34f))
    drawPath(bodyPath, fill)
    drawPath(bodyPath, line, style = stroke)
    drawPath(stripe1, line, style = thin)
    drawPath(stripe2, line, style = thin)
    drawPath(tailPath, fill)
    drawPath(tailPath, line, style = stroke)
    drawPath(headPath, fill)
    drawPath(headPath, line, style = stroke)
    drawPath(leftEye, line, style = thin)
    drawPath(rightEye, line, style = thin)
    // Whiskers
    drawLine(line, Offset(cx - r * 0.56f, cy + r * 0.18f), Offset(cx - r * 0.80f, cy + r * 0.14f), strokeWidth = thin.width, cap = StrokeCap.Round)
    drawLine(line, Offset(cx - r * 0.56f, cy + r * 0.24f), Offset(cx - r * 0.78f, cy + r * 0.28f), strokeWidth = thin.width, cap = StrokeCap.Round)
    drawLine(line, Offset(cx + r * 0.06f, cy + r * 0.18f), Offset(cx + r * 0.28f, cy + r * 0.14f), strokeWidth = thin.width, cap = StrokeCap.Round)
    drawLine(line, Offset(cx + r * 0.06f, cy + r * 0.24f), Offset(cx + r * 0.26f, cy + r * 0.28f), strokeWidth = thin.width, cap = StrokeCap.Round)
  }
}

private fun buildBloomingRoseArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.46f else 0.32f).coerceAtMost(w * if (isFullEditor) 0.56f else 0.42f)
  val cx = w - r * 0.82f
  val cy = h - r * 0.98f

  val stem = Path().apply {
    moveTo(cx, cy + r * 0.42f)
    cubicTo(cx - r * 0.08f, cy + r * 0.76f, cx - r * 0.24f, cy + r * 1.05f, cx - r * 0.38f, h + r * 0.10f)
  }
  val leftLeaf = Path().apply {
    moveTo(cx - r * 0.12f, cy + r * 0.72f)
    cubicTo(cx - r * 0.62f, cy + r * 0.52f, cx - r * 0.86f, cy + r * 0.78f, cx - r * 0.76f, cy + r * 1.02f)
    cubicTo(cx - r * 0.46f, cy + r * 1.04f, cx - r * 0.22f, cy + r * 0.90f, cx - r * 0.12f, cy + r * 0.72f)
    close()
  }
  val rightLeaf = Path().apply {
    moveTo(cx - r * 0.08f, cy + r * 0.62f)
    cubicTo(cx + r * 0.36f, cy + r * 0.44f, cx + r * 0.62f, cy + r * 0.66f, cx + r * 0.50f, cy + r * 0.90f)
    cubicTo(cx + r * 0.24f, cy + r * 0.90f, cx + r * 0.04f, cy + r * 0.78f, cx - r * 0.08f, cy + r * 0.62f)
    close()
  }
  val spiral = Path().apply {
    var first = true
    for (deg in 0..760 step 14) {
      val rad = deg * PI / 180.0
      val sr = r * (0.06f + (deg / 760f) * 0.46f)
      val px = cx + (cos(rad) * sr).toFloat()
      val py = cy + (sin(rad) * sr * 0.92f).toFloat()
      if (first) { moveTo(px, py); first = false } else lineTo(px, py)
    }
  }
  val outerPetals = (0 until 6).map { i ->
    val ang = (i * 60.0 - 25.0) * PI / 180.0
    val px = cx + (cos(ang) * r * 0.44f).toFloat()
    val py = cy + (sin(ang) * r * 0.40f).toFloat()
    Offset(px, py) to r * 0.38f
  }

  return {
    drawPath(leftLeaf, softFill)
    drawPath(leftLeaf, line, style = thin)
    drawPath(rightLeaf, softFill)
    drawPath(rightLeaf, line, style = thin)
    drawPath(stem, line, style = stroke)
    outerPetals.forEach { (pt, pr) ->
      drawCircle(softFill, pr, pt)
      drawCircle(line, pr, pt, style = thin)
    }
    drawCircle(fill, r * 0.54f, Offset(cx, cy))
    drawCircle(line, r * 0.54f, Offset(cx, cy), style = stroke)
    drawPath(spiral, line, style = stroke)
  }
}

private fun buildTulipBouquetArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.48f else 0.34f).coerceAtMost(w * if (isFullEditor) 0.58f else 0.44f)
  val baseX = w - r * 0.76f
  val baseY = h + r * 0.06f

  data class TulipSpec(val tip: Offset, val tilt: Float, val scale: Float)
  val tulips = listOf(
    TulipSpec(Offset(baseX - r * 0.56f, h - r * 0.92f), -22f, 0.82f),
    TulipSpec(Offset(baseX + r * 0.36f, h - r * 0.86f), 20f, 0.80f),
    TulipSpec(Offset(baseX - r * 0.08f, h - r * 1.18f), -4f, 1.0f)
  )
  val leafL = Path().apply {
    moveTo(baseX - r * 0.14f, baseY)
    cubicTo(baseX - r * 0.76f, h - r * 0.22f, baseX - r * 0.96f, h - r * 0.62f, baseX - r * 0.82f, h - r * 0.96f)
    cubicTo(baseX - r * 0.52f, h - r * 0.64f, baseX - r * 0.30f, h - r * 0.28f, baseX - r * 0.14f, baseY)
    close()
  }
  val leafR = Path().apply {
    moveTo(baseX + r * 0.06f, baseY)
    cubicTo(baseX + r * 0.52f, h - r * 0.22f, baseX + r * 0.74f, h - r * 0.54f, baseX + r * 0.64f, h - r * 0.80f)
    cubicTo(baseX + r * 0.38f, h - r * 0.56f, baseX + r * 0.22f, h - r * 0.24f, baseX + r * 0.06f, baseY)
    close()
  }

  return {
    drawPath(leafL, softFill)
    drawPath(leafL, line, style = thin)
    drawPath(leafR, softFill)
    drawPath(leafR, line, style = thin)

    tulips.forEach { t ->
      val stem = Path().apply {
        moveTo(baseX, baseY)
        quadraticTo((baseX + t.tip.x) * 0.5f, (baseY + t.tip.y) * 0.56f, t.tip.x, t.tip.y + r * 0.18f * t.scale)
      }
      drawPath(stem, line, style = stroke)
      val tr = r * 0.32f * t.scale
      withTransform({ translate(t.tip.x, t.tip.y); rotate(t.tilt) }) {
        val cup = Path().apply {
          moveTo(0f, tr * 0.88f)
          cubicTo(-tr * 1.04f, tr * 0.64f, -tr * 0.98f, -tr * 0.52f, -tr * 0.52f, -tr * 0.94f)
          quadraticTo(-tr * 0.16f, -tr * 0.42f, 0f, -tr * 1.05f)
          quadraticTo(tr * 0.16f, -tr * 0.42f, tr * 0.52f, -tr * 0.94f)
          cubicTo(tr * 0.98f, -tr * 0.52f, tr * 1.04f, tr * 0.64f, 0f, tr * 0.88f)
          close()
        }
        drawPath(cup, fill)
        drawPath(cup, line, style = stroke)
        drawLine(line, Offset(0f, tr * 0.82f), Offset(0f, -tr * 0.52f), strokeWidth = thin.width, cap = StrokeCap.Round)
      }
    }
  }
}

private fun buildCherryBlossomArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.48f else 0.34f).coerceAtMost(w * if (isFullEditor) 0.58f else 0.46f)
  val branch = Path().apply {
    moveTo(w + r * 0.08f, h - r * 0.22f)
    cubicTo(w - r * 0.64f, h - r * 0.42f, w - r * 1.18f, h - r * 0.78f, w - r * 1.62f, h - r * 1.24f)
  }
  val twig = Path().apply {
    moveTo(w - r * 0.62f, h - r * 0.46f)
    quadraticTo(w - r * 0.56f, h - r * 0.88f, w - r * 0.34f, h - r * 1.16f)
  }
  val blooms = listOf(
    Triple(Offset(w - r * 0.48f, h - r * 0.44f), r * 0.30f, 12f),
    Triple(Offset(w - r * 1.06f, h - r * 0.76f), r * 0.26f, -18f),
    Triple(Offset(w - r * 0.42f, h - r * 1.02f), r * 0.22f, 24f),
    Triple(Offset(w - r * 1.48f, h - r * 1.16f), r * 0.18f, -8f)
  )
  val drifting = listOf(
    Offset(w - r * 1.28f, h - r * 0.28f) to 28f,
    Offset(w - r * 0.88f, h - r * 1.26f) to -36f
  )

  return {
    drawPath(branch, line, style = stroke)
    drawPath(twig, line, style = thin)
    blooms.forEach { (center, br, rot) ->
      withTransform({ translate(center.x, center.y); rotate(rot) }) {
        for (i in 0 until 5) {
          withTransform({ rotate(i * 72f) }) {
            val p = Path().apply {
              moveTo(0f, -br * 0.16f)
              cubicTo(-br * 0.46f, -br * 0.40f, -br * 0.42f, -br * 0.96f, -br * 0.10f, -br * 0.96f)
              lineTo(0f, -br * 0.80f)
              lineTo(br * 0.10f, -br * 0.96f)
              cubicTo(br * 0.42f, -br * 0.96f, br * 0.46f, -br * 0.40f, 0f, -br * 0.16f)
              close()
            }
            drawPath(p, fill)
            drawPath(p, line, style = thin)
          }
        }
        drawCircle(line, br * 0.13f, Offset.Zero)
      }
    }
    drifting.forEach { (pt, rot) ->
      withTransform({ translate(pt.x, pt.y); rotate(rot) }) {
        val petal = Path().apply {
          moveTo(0f, -r * 0.10f)
          cubicTo(-r * 0.08f, 0f, -r * 0.06f, r * 0.10f, 0f, r * 0.12f)
          cubicTo(r * 0.06f, r * 0.10f, r * 0.08f, 0f, 0f, -r * 0.10f)
          close()
        }
        drawPath(petal, softFill)
        drawPath(petal, line, style = thin)
      }
    }
  }
}

private fun buildBotanicalLeavesArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.50f else 0.36f).coerceAtMost(w * if (isFullEditor) 0.60f else 0.46f)
  val vine = Path().apply {
    moveTo(w - r * 0.22f, h + r * 0.06f)
    cubicTo(w - r * 0.38f, h - r * 0.48f, w - r * 0.88f, h - r * 0.88f, w - r * 1.18f, h - r * 1.44f)
  }
  val leaves = listOf(
    Triple(Offset(w - r * 0.36f, h - r * 0.36f), -44f, r * 0.40f),
    Triple(Offset(w - r * 0.56f, h - r * 0.62f), 32f, r * 0.38f),
    Triple(Offset(w - r * 0.78f, h - r * 0.86f), -52f, r * 0.34f),
    Triple(Offset(w - r * 0.94f, h - r * 1.08f), 26f, r * 0.30f),
    Triple(Offset(w - r * 1.14f, h - r * 1.34f), -18f, r * 0.24f)
  )
  return {
    drawPath(vine, line, style = stroke)
    leaves.forEach { (pt, angle, len) ->
      withTransform({ translate(pt.x, pt.y); rotate(angle) }) {
        val leaf = Path().apply {
          moveTo(0f, 0f)
          cubicTo(-len * 0.46f, -len * 0.24f, -len * 0.42f, -len * 0.82f, 0f, -len)
          cubicTo(len * 0.42f, -len * 0.82f, len * 0.46f, -len * 0.24f, 0f, 0f)
          close()
        }
        drawPath(leaf, if (angle < 0f) fill else softFill)
        drawPath(leaf, line, style = thin)
        drawLine(line, Offset.Zero, Offset(0f, -len * 0.82f), strokeWidth = thin.width, cap = StrokeCap.Round)
      }
    }
  }
}

private fun buildMountainPeaksArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.52f else 0.38f).coerceAtMost(w * if (isFullEditor) 0.62f else 0.52f)
  val backRidge = Path().apply {
    moveTo(w - r * 1.85f, h + 4f)
    lineTo(w - r * 1.24f, h - r * 0.92f)
    lineTo(w - r * 0.78f, h - r * 0.46f)
    lineTo(w - r * 0.30f, h - r * 1.18f)
    lineTo(w + r * 0.14f, h - r * 0.56f)
    lineTo(w + r * 0.14f, h + 4f)
    close()
  }
  val frontRidge = Path().apply {
    moveTo(w - r * 1.46f, h + 4f)
    lineTo(w - r * 0.72f, h - r * 0.78f)
    lineTo(w - r * 0.26f, h - r * 0.32f)
    lineTo(w + r * 0.14f, h - r * 0.64f)
    lineTo(w + r * 0.14f, h + 4f)
    close()
  }
  val snowCap = Path().apply {
    moveTo(w - r * 0.50f, h - r * 0.92f)
    lineTo(w - r * 0.30f, h - r * 1.18f)
    lineTo(w - r * 0.12f, h - r * 0.92f)
    lineTo(w - r * 0.24f, h - r * 0.98f)
    lineTo(w - r * 0.36f, h - r * 0.88f)
    close()
  }
  val mist = Path().apply {
    moveTo(w - r * 1.56f, h - r * 0.26f)
    quadraticTo(w - r * 0.92f, h - r * 0.40f, w - r * 0.24f, h - r * 0.22f)
  }

  return {
    drawCircle(softFill, r * 0.24f, Offset(w - r * 1.10f, h - r * 1.28f))
    drawCircle(line, r * 0.24f, Offset(w - r * 1.10f, h - r * 1.28f), style = thin)
    drawPath(backRidge, softFill)
    drawPath(backRidge, line, style = stroke)
    drawPath(snowCap, fill)
    drawPath(frontRidge, fill)
    drawPath(frontRidge, line, style = stroke)
    drawPath(mist, line, style = thin)
  }
}

private fun buildStarryMoonArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.46f else 0.32f).coerceAtMost(w * if (isFullEditor) 0.56f else 0.42f)
  val cx = w - r * 0.84f
  val cy = h - r * 0.96f

  val moon = Path().apply {
    moveTo(cx + r * 0.22f, cy - r * 0.62f)
    cubicTo(cx - r * 0.58f, cy - r * 0.58f, cx - r * 0.66f, cy + r * 0.56f, cx + r * 0.34f, cy + r * 0.58f)
    cubicTo(cx - r * 0.14f, cy + r * 0.42f, cx - r * 0.18f, cy - r * 0.36f, cx + r * 0.22f, cy - r * 0.62f)
    close()
  }
  val cloud = Path().apply {
    moveTo(cx - r * 0.88f, cy + r * 0.68f)
    cubicTo(cx - r * 0.94f, cy + r * 0.44f, cx - r * 0.58f, cy + r * 0.38f, cx - r * 0.44f, cy + r * 0.48f)
    cubicTo(cx - r * 0.28f, cy + r * 0.28f, cx + r * 0.12f, cy + r * 0.30f, cx + r * 0.18f, cy + r * 0.52f)
    cubicTo(cx + r * 0.44f, cy + r * 0.50f, cx + r * 0.48f, cy + r * 0.72f, cx + r * 0.22f, cy + r * 0.72f)
    lineTo(cx - r * 0.80f, cy + r * 0.72f)
    close()
  }
  val star1 = fourPointStarPath(cx + r * 0.38f, cy - r * 0.16f, r * 0.22f)
  val star2 = fourPointStarPath(cx - r * 0.58f, cy - r * 0.46f, r * 0.16f)
  val star3 = fourPointStarPath(cx + r * 0.08f, cy + r * 0.14f, r * 0.13f)

  return {
    drawPath(moon, fill)
    drawPath(moon, line, style = stroke)
    drawPath(cloud, softFill)
    drawPath(cloud, line, style = thin)
    drawPath(star1, fill)
    drawPath(star1, line, style = thin)
    drawPath(star2, fill)
    drawPath(star2, line, style = thin)
    drawPath(star3, line, style = thin)
    drawCircle(line, r * 0.032f, Offset(cx - r * 0.74f, cy + r * 0.04f))
    drawCircle(line, r * 0.028f, Offset(cx + r * 0.48f, cy + r * 0.26f))
    drawCircle(line, r * 0.026f, Offset(cx - r * 0.12f, cy - r * 0.68f))
  }
}

private fun buildOceanWavesArt(
  w: Float, h: Float, unit: Float, isFullEditor: Boolean,
  line: Color, fill: Color, softFill: Color,
  stroke: Stroke, thin: Stroke
): DrawScope.() -> Unit {
  val r = (unit * if (isFullEditor) 0.50f else 0.36f).coerceAtMost(w * if (isFullEditor) 0.60f else 0.48f)
  val wave1 = Path().apply {
    moveTo(w - r * 1.92f, h + 4f)
    cubicTo(w - r * 1.56f, h - r * 0.64f, w - r * 0.92f, h - r * 0.20f, w - r * 0.50f, h - r * 0.74f)
    cubicTo(w - r * 0.20f, h - r * 1.08f, w + r * 0.08f, h - r * 0.72f, w + r * 0.12f, h - r * 0.42f)
    lineTo(w + r * 0.12f, h + 4f)
    close()
  }
  val wave2 = Path().apply {
    moveTo(w - r * 1.48f, h + 4f)
    cubicTo(w - r * 1.08f, h - r * 0.48f, w - r * 0.56f, h - r * 0.16f, w - r * 0.16f, h - r * 0.46f)
    cubicTo(w, h - r * 0.60f, w + r * 0.10f, h - r * 0.34f, w + r * 0.12f, h - r * 0.18f)
    lineTo(w + r * 0.12f, h + 4f)
    close()
  }
  val curl = Path().apply {
    moveTo(w - r * 0.62f, h - r * 0.68f)
    cubicTo(w - r * 0.36f, h - r * 0.96f, w - r * 0.06f, h - r * 0.80f, w - r * 0.18f, h - r * 0.58f)
    quadraticTo(w - r * 0.28f, h - r * 0.48f, w - r * 0.36f, h - r * 0.60f)
  }

  return {
    drawCircle(softFill, r * 0.24f, Offset(w - r * 0.84f, h - r * 0.94f))
    drawCircle(line, r * 0.24f, Offset(w - r * 0.84f, h - r * 0.94f), style = thin)
    drawPath(wave1, softFill)
    drawPath(wave1, line, style = stroke)
    drawPath(wave2, fill)
    drawPath(wave2, line, style = stroke)
    drawPath(curl, line, style = thin)
  }
}
