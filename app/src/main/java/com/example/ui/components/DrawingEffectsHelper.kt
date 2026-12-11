package com.example.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint as NativePaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.data.DoodleStrokeData
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class AutoFillMatch(
  val enclosingStrokeIndex: Int,
  val boundaryPoints: List<Pair<Float, Float>>,
  val isAbsoluteDp: Boolean
)

/**
 * Modular drawing visual effects & interior auto-fill engine:
 * 1. True Luminous Neon Glow via Android Paint BlurMaskFilter (outer soft aura + mid glow + bright core).
 * 2. Scribble-and-Hold Auto-Fill detection inside closed shapes (Heart, Square, Rectangle, Circle, Oval, Triangle, closed loops).
 * 3. Sharp polygon vs. smooth curve path building so snapped geometric corners stay razor-sharp.
 */
object DrawingEffectsHelper {

  /**
   * Renders true multi-pass luminous neon glow using BlurMaskFilter on native Canvas.
   * Works cleanly on both dark/OLED and light/tinted canvases.
   */
  fun drawLuminousNeonPath(
    drawScope: DrawScope,
    path: Path,
    baseColor: Color,
    strokeAlpha: Float,
    basePx: Float,
    isDarkCanvas: Boolean = true
  ) {
    val androidPath = path.asAndroidPath()
    val safeBasePx = basePx.coerceAtLeast(1.5f)
    val outerBlur = (safeBasePx * 2.6f).coerceIn(4f, 44f)
    val midBlur = (safeBasePx * 1.05f).coerceIn(2f, 22f)
    val coreMix = if (isDarkCanvas) 0.74f else 0.56f
    val coreColor = lerp(baseColor, Color.White, coreMix).copy(alpha = strokeAlpha.coerceIn(0.2f, 1f))
    val outerAlpha = (if (isDarkCanvas) 0.62f else 0.50f) * strokeAlpha
    val midAlpha = (if (isDarkCanvas) 0.86f else 0.78f) * strokeAlpha

    drawScope.drawIntoCanvas { canvas ->
      val nc = canvas.nativeCanvas
      val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        style = NativePaint.Style.STROKE
        strokeCap = NativePaint.Cap.ROUND
        strokeJoin = NativePaint.Join.ROUND
      }

      // Pass 1: Soft outer neon aura
      paint.color = baseColor.copy(alpha = outerAlpha.coerceIn(0.12f, 0.78f)).toArgb()
      paint.strokeWidth = safeBasePx * 2.55f
      paint.maskFilter = BlurMaskFilter(outerBlur, BlurMaskFilter.Blur.NORMAL)
      nc.drawPath(androidPath, paint)

      // Pass 2: Luminous mid-glow bloom
      paint.color = baseColor.copy(alpha = midAlpha.coerceIn(0.24f, 0.94f)).toArgb()
      paint.strokeWidth = safeBasePx * 1.45f
      paint.maskFilter = BlurMaskFilter(midBlur, BlurMaskFilter.Blur.NORMAL)
      nc.drawPath(androidPath, paint)

      // Pass 3: Crisp luminous inner core
      paint.maskFilter = null
      paint.color = coreColor.toArgb()
      paint.strokeWidth = (safeBasePx * 0.72f).coerceAtLeast(1.3f)
      nc.drawPath(androidPath, paint)
    }
  }

  fun drawLuminousNeonDot(
    drawScope: DrawScope,
    center: Offset,
    baseColor: Color,
    strokeAlpha: Float,
    basePx: Float,
    isDarkCanvas: Boolean = true
  ) {
    val safeBasePx = basePx.coerceAtLeast(1.5f)
    val outerBlur = (safeBasePx * 2.2f).coerceIn(4f, 38f)
    val coreMix = if (isDarkCanvas) 0.74f else 0.56f
    val coreColor = lerp(baseColor, Color.White, coreMix).copy(alpha = strokeAlpha.coerceIn(0.2f, 1f))

    drawScope.drawIntoCanvas { canvas ->
      val nc = canvas.nativeCanvas
      val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        style = NativePaint.Style.FILL
      }

      paint.color = baseColor.copy(alpha = (0.68f * strokeAlpha).coerceIn(0.15f, 0.85f)).toArgb()
      paint.maskFilter = BlurMaskFilter(outerBlur, BlurMaskFilter.Blur.NORMAL)
      nc.drawCircle(center.x, center.y, safeBasePx * 1.15f, paint)

      paint.maskFilter = null
      paint.color = coreColor.toArgb()
      nc.drawCircle(center.x, center.y, safeBasePx * 0.48f, paint)
    }
  }

  /**
   * Builds a Compose Path that keeps polygon/straight shapes (Line, Arrow, Square, Rectangle, Triangle)
   * razor-sharp with crisp 90° corners while smoothing organic freehand & curved shapes.
   */
  fun buildVectorStrokePath(
    points: List<Pair<Float, Float>>,
    toOffset: (Pair<Float, Float>) -> Offset,
    closePath: Boolean = false
  ): Path = Path().apply {
    if (points.isEmpty()) return@apply
    val first = toOffset(points[0])
    moveTo(first.x, first.y)
    if (points.size == 2) {
      val second = toOffset(points[1])
      lineTo(second.x, second.y)
    } else if (points.size <= 8) {
      // Crisp straight-edge geometry (Triangle, Square, Rectangle, Arrow) — zero corner rounding!
      for (i in 1 until points.size) {
        val pt = toOffset(points[i])
        lineTo(pt.x, pt.y)
      }
    } else {
      var prev = first
      for (i in 1 until points.size - 1) {
        val curr = toOffset(points[i])
        val midX = (prev.x + curr.x) * 0.5f
        val midY = (prev.y + curr.y) * 0.5f
        if (i == 1) lineTo(midX, midY) else quadraticTo(prev.x, prev.y, midX, midY)
        prev = curr
      }
      val last = toOffset(points.last())
      quadraticTo(prev.x, prev.y, last.x, last.y)
    }
    if (closePath) close()
  }

  /**
   * Detects if the user scribbled inside any existing closed shape (Heart, Square, Rectangle,
   * Circle, Oval, Triangle, or freehand closed loop) and held still (~400ms).
   * Returns the exact boundary polygon so the interior fills cleanly with zero spill outside.
   */
  fun detectEnclosingShapeForAutoFill(
    scribblePoints: List<Pair<Float, Float>>,
    existingStrokes: List<DoodleStrokeData>,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isAbsoluteDp: Boolean = false,
    densityPxPerDp: Float = 1f
  ): AutoFillMatch? {
    if (scribblePoints.size < 8 || existingStrokes.isEmpty() || canvasWidthPx <= 1f || canvasHeightPx <= 1f) {
      return null
    }
    val scribblePx = scribblePoints.map { (x, y) ->
      if (isAbsoluteDp) Offset(x * densityPxPerDp, y * densityPxPerDp)
      else Offset(x * canvasWidthPx, y * canvasHeightPx)
    }
    val scribbleLen = (1 until scribblePx.size).sumOf { dist(scribblePx[it - 1], scribblePx[it]).toDouble() }.toFloat()
    if (scribbleLen < 24f) return null

    // Pick the smallest (tightest) enclosing closed shape that contains >= 65% of the scribble
    var bestMatch: AutoFillMatch? = null
    var bestArea = Float.MAX_VALUE

    for (idx in existingStrokes.indices.reversed()) {
      val s = existingStrokes[idx]
      if (s.colorIndex < 0 || s.stampType.isNotEmpty() || s.isFilled || s.points.size < 4) continue

      val poly = s.points.map { (x, y) ->
        if (s.isAbsoluteDp) Offset(x * densityPxPerDp, y * densityPxPerDp)
        else Offset(x * canvasWidthPx, y * canvasHeightPx)
      }

      var minX = Float.MAX_VALUE
      var maxX = -Float.MAX_VALUE
      var minY = Float.MAX_VALUE
      var maxY = -Float.MAX_VALUE
      for (p in poly) {
        if (p.x < minX) minX = p.x
        if (p.x > maxX) maxX = p.x
        if (p.y < minY) minY = p.y
        if (p.y > maxY) maxY = p.y
      }
      val bw = (maxX - minX).coerceAtLeast(1f)
      val bh = (maxY - minY).coerceAtLeast(1f)
      val diag = hypot(bw.toDouble(), bh.toDouble()).toFloat()
      if (diag < 32f) continue

      // Must be a closed boundary (Heart, Square, Rectangle, Circle, Oval, Triangle, or closed loop)
      val closureDist = dist(poly.first(), poly.last())
      if (closureDist > max(diag * 0.28f, 34f)) continue

      val area = polygonArea(poly)
      if (area < 450f || area >= bestArea) continue

      // End hold point must lie inside the boundary
      val holdPt = scribblePx.last()
      if (!isPointInPolygon(holdPt, poly)) continue

      // Majority of scribble points must lie strictly inside this enclosing shape
      val step = (scribblePx.size / 24).coerceAtLeast(1)
      var sampledCount = 0
      var insideCount = 0
      var i = 0
      while (i < scribblePx.size) {
        sampledCount++
        if (isPointInPolygon(scribblePx[i], poly)) insideCount++
        i += step
      }
      val insideRatio = insideCount.toFloat() / sampledCount.coerceAtLeast(1)
      if (insideRatio >= 0.65f) {
        bestArea = area
        bestMatch = AutoFillMatch(
          enclosingStrokeIndex = idx,
          boundaryPoints = s.points,
          isAbsoluteDp = s.isAbsoluteDp
        )
      }
    }
    return bestMatch
  }

  private fun isPointInPolygon(pt: Offset, poly: List<Offset>): Boolean {
    var inside = false
    var j = poly.lastIndex
    for (i in poly.indices) {
      val pi = poly[i]
      val pj = poly[j]
      val intersects = ((pi.y > pt.y) != (pj.y > pt.y)) &&
        (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / ((pj.y - pi.y).takeIf { abs(it) > 1e-5f } ?: 1e-5f) + pi.x)
      if (intersects) inside = !inside
      j = i
    }
    return inside
  }

  private fun polygonArea(pts: List<Offset>): Float {
    var sum = 0.0
    for (i in pts.indices) {
      val a = pts[i]
      val b = pts[(i + 1) % pts.size]
      sum += a.x.toDouble() * b.y.toDouble() - b.x.toDouble() * a.y.toDouble()
    }
    return abs(sum * 0.5).toFloat()
  }

  private fun dist(a: Offset, b: Offset): Float =
    hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
}
