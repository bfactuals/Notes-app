package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import com.example.data.DoodleStrokeData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class RecognizedShapeKind(val label: String) {
  LINE("Line"),
  ARROW("Arrow"),
  SQUARE("Square"),
  RECTANGLE("Rectangle"),
  CIRCLE("Circle"),
  OVAL("Oval"),
  TRIANGLE("Triangle"),
  HEART("Heart")
}

data class RecognizedShape(
  val kind: RecognizedShapeKind,
  val snappedPoints: List<Pair<Float, Float>>,
  val anchorStartPx: Offset,
  val anchorEndPx: Offset,
  val centerPx: Offset,
  val halfW: Float,
  val halfH: Float,
  val verticesPx: List<Offset> = emptyList(),
  val committedVerticesPx: List<Offset> = emptyList(),
  val isAbsoluteDp: Boolean = false,
  val canvasWidthPx: Float = 1f,
  val canvasHeightPx: Float = 1f
) {
  val shapeName: String get() = kind.label
  val isClosed: Boolean get() = kind != RecognizedShapeKind.LINE && kind != RecognizedShapeKind.ARROW

  val siblingKind: RecognizedShapeKind?
    get() = when (kind) {
      RecognizedShapeKind.RECTANGLE -> RecognizedShapeKind.SQUARE
      RecognizedShapeKind.SQUARE -> RecognizedShapeKind.RECTANGLE
      RecognizedShapeKind.CIRCLE -> RecognizedShapeKind.OVAL
      RecognizedShapeKind.OVAL -> RecognizedShapeKind.CIRCLE
      else -> null
    }

  val siblingToggleText: String?
    get() = siblingKind?.let { sib -> "${kind.label} ↔ ${sib.label}" }
}

/**
 * Geometric shape recognizer with:
 * - Accurate Line, Arrow, Square, Rectangle, Circle, Oval, Triangle, and symmetrical Heart snapping
 * - Live endpoint drag/rotate/resize while holding finger down after snap
 * - Single-stroke hold-and-bend corner locking for connected polylines & bent arrows
 * - 1-tap sibling shape toggle (Rectangle <-> Square, Circle <-> Oval)
 * - Magnetic corner snap within 16dp to existing line/shape vertices
 */
object ShapeRecognizer {

  fun findMagneticVertexSnap(
    downPx: Offset,
    existingStrokes: List<DoodleStrokeData>,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    snapRadiusPx: Float,
    densityPxPerDp: Float = 1f
  ): Offset? {
    if (existingStrokes.isEmpty() || snapRadiusPx <= 0f) return null
    var bestPt: Offset? = null
    var bestDist = snapRadiusPx

    for (s in existingStrokes) {
      if (s.colorIndex < 0 || s.stampType.isNotEmpty() || s.isFilled || s.points.size < 2) continue
      fun toPx(p: Pair<Float, Float>): Offset =
        if (s.isAbsoluteDp) Offset(p.first * densityPxPerDp, p.second * densityPxPerDp)
        else Offset(p.first * canvasWidthPx, p.second * canvasHeightPx)

      // Check stroke endpoints and polygon vertices
      val candidates = if (s.points.size <= 10) {
        s.points.map(::toPx)
      } else {
        listOf(toPx(s.points.first()), toPx(s.points.last()))
      }
      for (pt in candidates) {
        val d = dist(downPx, pt)
        if (d < bestDist) {
          bestDist = d
          bestPt = pt
        }
      }
    }
    return bestPt
  }

  fun recognize(
    rawPoints: List<Pair<Float, Float>>,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isAbsoluteDp: Boolean = false
  ): RecognizedShape? {
    if (rawPoints.size < 5 || canvasWidthPx <= 1f || canvasHeightPx <= 1f) return null
    val pts = rawPoints.map { (x, y) ->
      if (isAbsoluteDp) Offset(x, y) else Offset(x * canvasWidthPx, y * canvasHeightPx)
    }

    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var pathLen = 0f
    for (i in pts.indices) {
      val p = pts[i]
      if (p.x < minX) minX = p.x
      if (p.x > maxX) maxX = p.x
      if (p.y < minY) minY = p.y
      if (p.y > maxY) maxY = p.y
      if (i > 0) pathLen += dist(pts[i - 1], p)
    }

    val bw = (maxX - minX).coerceAtLeast(1f)
    val bh = (maxY - minY).coerceAtLeast(1f)
    val diag = hypot(bw.toDouble(), bh.toDouble()).toFloat()
    if (diag < 24f || pathLen < 24f) return null

    fun toStored(list: List<Offset>): List<Pair<Float, Float>> =
      encodeOffsets(list, canvasWidthPx, canvasHeightPx, isAbsoluteDp)

    val start = pts.first()
    val end = pts.last()
    val startEndDist = dist(start, end)
    val isClosed = startEndDist <= max(diag * 0.36f, 40f) && pathLen >= diag * 1.45f
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val center = Offset(cx, cy)

    // 1. Open strokes: Straight Line or Arrow
    if (!isClosed) {
      val maxDev = maxPerpDev(pts, start, end)
      if (startEndDist >= 22f && maxDev <= max(startEndDist * 0.095f, 11f) && pathLen <= startEndDist * 1.22f) {
        val snappedEnd = snapLineAngle(start, end, 8f)
        return RecognizedShape(
          kind = RecognizedShapeKind.LINE,
          snappedPoints = toStored(listOf(start, snappedEnd)),
          anchorStartPx = start,
          anchorEndPx = snappedEnd,
          centerPx = Offset((start.x + snappedEnd.x) * 0.5f, (start.y + snappedEnd.y) * 0.5f),
          halfW = abs(snappedEnd.x - start.x) * 0.5f,
          halfH = abs(snappedEnd.y - start.y) * 0.5f,
          committedVerticesPx = listOf(start),
          isAbsoluteDp = isAbsoluteDp,
          canvasWidthPx = canvasWidthPx,
          canvasHeightPx = canvasHeightPx
        )
      }

      detectArrowShaft(pts, diag, pathLen)?.let { (shaftStart, shaftEnd) ->
        val snappedEnd = snapLineAngle(shaftStart, shaftEnd, 8f)
        val arrowPts = buildArrow(shaftStart, snappedEnd)
        return RecognizedShape(
          kind = RecognizedShapeKind.ARROW,
          snappedPoints = toStored(arrowPts),
          anchorStartPx = shaftStart,
          anchorEndPx = snappedEnd,
          centerPx = Offset((shaftStart.x + snappedEnd.x) * 0.5f, (shaftStart.y + snappedEnd.y) * 0.5f),
          halfW = abs(snappedEnd.x - shaftStart.x) * 0.5f,
          halfH = abs(snappedEnd.y - shaftStart.y) * 0.5f,
          committedVerticesPx = listOf(shaftStart),
          isAbsoluteDp = isAbsoluteDp,
          canvasWidthPx = canvasWidthPx,
          canvasHeightPx = canvasHeightPx
        )
      }
      return null
    }

    val resampled = resample(pts, 48)
    val aspect = bw / bh

    // 2. Symmetrical Heart (top cleft dip + pointed lower apex)
    if (isHeart(resampled, minX, maxX, minY, maxY, bw, bh)) {
      val hw = bw * 0.5f
      val hh = bh * 0.5f
      return RecognizedShape(
        kind = RecognizedShapeKind.HEART,
        snappedPoints = toStored(buildHeart(cx, cy, hw, hh)),
        anchorStartPx = start,
        anchorEndPx = end,
        centerPx = center,
        halfW = hw,
        halfH = hh,
        isAbsoluteDp = isAbsoluteDp,
        canvasWidthPx = canvasWidthPx,
        canvasHeightPx = canvasHeightPx
      )
    }

    // 3. Polygon simplification & area-based shape discrimination
    val area = polygonArea(resampled)
    val boxArea = (bw * bh).coerceAtLeast(1f)
    val fillRatio = (area / boxArea).coerceIn(0f, 1.2f)
    val corners = simplifyClosed(pts, diag * 0.088f)
    val rectEdgeScore = rectangularityScore(resampled, minX, maxX, minY, maxY, bw, bh)
    val ovalErr = ellipseRadialError(resampled, cx, cy, bw * 0.5f, bh * 0.5f)

    // 3a. Triangle (3 dominant corners OR low fill ratio ~0.35..0.63 with 3 clear vertices)
    if (corners.size == 3 && fillRatio in 0.28f..0.68f) {
      val triVerts = normalizeTriangle(corners)
      return RecognizedShape(
        kind = RecognizedShapeKind.TRIANGLE,
        snappedPoints = toStored(triVerts + triVerts.first()),
        anchorStartPx = start,
        anchorEndPx = end,
        centerPx = center,
        halfW = bw * 0.5f,
        halfH = bh * 0.5f,
        verticesPx = triVerts,
        isAbsoluteDp = isAbsoluteDp,
        canvasWidthPx = canvasWidthPx,
        canvasHeightPx = canvasHeightPx
      )
    }

    // 3b. Square / Rectangle (axis-aligned OR slightly tilted/soft-cornered quads)
    val mergedQuad = mergeCloseCorners(corners, diag * 0.14f)
    val sharpCornerCount = findSharpCorners(pts, 44f).size
    val rotMetrics = computeOrientedRectMetrics(resampled, mergedQuad, cx, cy)
    val bestEdgeScore = max(rectEdgeScore, rotMetrics.edgeScore)
    val bestFillRatio = max(fillRatio, rotMetrics.fillRatio)
    val bestAspect = if (rotMetrics.edgeScore > rectEdgeScore + 0.04f) rotMetrics.aspect else aspect
    val bestBw = if (rotMetrics.edgeScore > rectEdgeScore + 0.04f) rotMetrics.bw else bw
    val bestBh = if (rotMetrics.edgeScore > rectEdgeScore + 0.04f) rotMetrics.bh else bh
    val hasQuadCorners = (mergedQuad.size in 4..5 || corners.size in 4..5) &&
      (sharpCornerCount >= 3 || hasRightishAngles(mergedQuad))
    val looksRectangular = (hasQuadCorners && bestEdgeScore >= 0.58f && bestFillRatio >= 0.62f) ||
      (bestEdgeScore >= 0.72f && bestFillRatio >= 0.66f && ovalErr >= 0.07f)
    if (looksRectangular) {
      val isSquare = bestAspect in 0.76f..1.30f
      val hw = if (isSquare) (bestBw + bestBh) * 0.25f else bestBw * 0.5f
      val hh = if (isSquare) hw else bestBh * 0.5f
      val kind = if (isSquare) RecognizedShapeKind.SQUARE else RecognizedShapeKind.RECTANGLE
      return RecognizedShape(
        kind = kind,
        snappedPoints = toStored(buildRectangle(cx, cy, hw, hh)),
        anchorStartPx = Offset(cx - hw, cy - hh),
        anchorEndPx = Offset(cx + hw, cy + hh),
        centerPx = center,
        halfW = hw,
        halfH = hh,
        isAbsoluteDp = isAbsoluteDp,
        canvasWidthPx = canvasWidthPx,
        canvasHeightPx = canvasHeightPx
      )
    }

    // 3c. Circle / Oval
    if (ovalErr <= 0.25f && fillRatio in 0.56f..0.92f) {
      val isCircle = aspect in 0.80f..1.25f
      val rx = if (isCircle) (bw + bh) * 0.25f else bw * 0.5f
      val ry = if (isCircle) rx else bh * 0.5f
      val kind = if (isCircle) RecognizedShapeKind.CIRCLE else RecognizedShapeKind.OVAL
      return RecognizedShape(
        kind = kind,
        snappedPoints = toStored(buildEllipse(cx, cy, rx, ry)),
        anchorStartPx = start,
        anchorEndPx = Offset(cx + rx, cy),
        centerPx = center,
        halfW = rx,
        halfH = ry,
        isAbsoluteDp = isAbsoluteDp,
        canvasWidthPx = canvasWidthPx,
        canvasHeightPx = canvasHeightPx
      )
    }

    // 3d. Fallback Triangle (hand-drawn triangles with slightly rounded base)
    if (corners.size == 3) {
      val triVerts = normalizeTriangle(corners)
      return RecognizedShape(
        kind = RecognizedShapeKind.TRIANGLE,
        snappedPoints = toStored(triVerts + triVerts.first()),
        anchorStartPx = start,
        anchorEndPx = end,
        centerPx = center,
        halfW = bw * 0.5f,
        halfH = bh * 0.5f,
        verticesPx = triVerts,
        isAbsoluteDp = isAbsoluteDp,
        canvasWidthPx = canvasWidthPx,
        canvasHeightPx = canvasHeightPx
      )
    }

    return null
  }

  /**
   * Smoothly drags/rotates/resizes the snapped shape in real time while the user keeps holding.
   */
  fun updateForLiveDrag(shape: RecognizedShape, currentPx: Offset): RecognizedShape {
    fun enc(list: List<Offset>) =
      encodeOffsets(list, shape.canvasWidthPx, shape.canvasHeightPx, shape.isAbsoluteDp)

    return when (shape.kind) {
      RecognizedShapeKind.LINE -> {
        val end = snapLineAngle(shape.anchorStartPx, currentPx, 6f)
        val polyVerts = buildBentVertices(shape.committedVerticesPx, shape.anchorStartPx, end)
        shape.copy(
          snappedPoints = enc(polyVerts),
          anchorEndPx = end,
          centerPx = Offset((shape.anchorStartPx.x + end.x) * 0.5f, (shape.anchorStartPx.y + end.y) * 0.5f),
          halfW = abs(end.x - shape.anchorStartPx.x) * 0.5f,
          halfH = abs(end.y - shape.anchorStartPx.y) * 0.5f
        )
      }
      RecognizedShapeKind.ARROW -> {
        val end = snapLineAngle(shape.anchorStartPx, currentPx, 6f)
        val polyVerts = buildBentVertices(shape.committedVerticesPx, shape.anchorStartPx, end)
        shape.copy(
          snappedPoints = enc(buildPolylineArrow(polyVerts)),
          anchorEndPx = end,
          centerPx = Offset((shape.anchorStartPx.x + end.x) * 0.5f, (shape.anchorStartPx.y + end.y) * 0.5f),
          halfW = abs(end.x - shape.anchorStartPx.x) * 0.5f,
          halfH = abs(end.y - shape.anchorStartPx.y) * 0.5f
        )
      }
      RecognizedShapeKind.SQUARE -> {
        val side = max(abs(currentPx.x - shape.centerPx.x), abs(currentPx.y - shape.centerPx.y)).coerceAtLeast(16f)
        shape.copy(
          snappedPoints = enc(buildRectangle(shape.centerPx.x, shape.centerPx.y, side, side)),
          halfW = side,
          halfH = side,
          anchorEndPx = currentPx
        )
      }
      RecognizedShapeKind.RECTANGLE -> {
        val hw = abs(currentPx.x - shape.centerPx.x).coerceAtLeast(16f)
        val hh = abs(currentPx.y - shape.centerPx.y).coerceAtLeast(16f)
        shape.copy(
          snappedPoints = enc(buildRectangle(shape.centerPx.x, shape.centerPx.y, hw, hh)),
          halfW = hw,
          halfH = hh,
          anchorEndPx = currentPx
        )
      }
      RecognizedShapeKind.CIRCLE -> {
        val r = dist(shape.centerPx, currentPx).coerceAtLeast(16f)
        shape.copy(
          snappedPoints = enc(buildEllipse(shape.centerPx.x, shape.centerPx.y, r, r)),
          halfW = r,
          halfH = r,
          anchorEndPx = currentPx
        )
      }
      RecognizedShapeKind.OVAL -> {
        val rx = abs(currentPx.x - shape.centerPx.x).coerceAtLeast(16f)
        val ry = abs(currentPx.y - shape.centerPx.y).coerceAtLeast(16f)
        shape.copy(
          snappedPoints = enc(buildEllipse(shape.centerPx.x, shape.centerPx.y, rx, ry)),
          halfW = rx,
          halfH = ry,
          anchorEndPx = currentPx
        )
      }
      RecognizedShapeKind.TRIANGLE -> {
        val baseR = max(shape.halfW, shape.halfH).coerceAtLeast(16f)
        val curR = dist(shape.centerPx, currentPx).coerceAtLeast(16f)
        val scale = (curR / baseR).coerceIn(0.35f, 3.0f)
        val verts = if (shape.verticesPx.size == 3) {
          shape.verticesPx.map { v ->
            Offset(
              shape.centerPx.x + (v.x - shape.centerPx.x) * scale,
              shape.centerPx.y + (v.y - shape.centerPx.y) * scale
            )
          }
        } else {
          buildEquilateralTriangle(shape.centerPx.x, shape.centerPx.y, curR)
        }
        shape.copy(
          snappedPoints = enc(verts + verts.first()),
          anchorEndPx = currentPx
        )
      }
      RecognizedShapeKind.HEART -> {
        val scale = (dist(shape.centerPx, currentPx) / max(shape.halfW, shape.halfH).coerceAtLeast(16f))
          .coerceIn(0.35f, 3.0f)
        val hw = (shape.halfW * scale).coerceAtLeast(16f)
        val hh = (shape.halfH * scale).coerceAtLeast(16f)
        shape.copy(
          snappedPoints = enc(buildHeart(shape.centerPx.x, shape.centerPx.y, hw, hh)),
          anchorEndPx = currentPx
        )
      }
    }
  }

  /**
   * Locks the current endpoint of a snapped Line/Arrow as a fixed corner vertex so continuing
   * to drag without lifting bends into a connected straight segment or arrow.
   */
  fun lockCornerAndBend(shape: RecognizedShape): RecognizedShape? {
    if (shape.kind != RecognizedShapeKind.LINE && shape.kind != RecognizedShapeKind.ARROW) return null
    if (dist(shape.anchorStartPx, shape.anchorEndPx) < 16f) return null
    val base = if (shape.committedVerticesPx.isNotEmpty()) {
      shape.committedVerticesPx
    } else {
      listOf(shape.anchorStartPx)
    }
    if (base.size >= 8) return null
    val corner = shape.anchorEndPx
    val nextCommitted = if (dist(base.last(), corner) >= 12f) base + corner else return null
    val pts = if (shape.kind == RecognizedShapeKind.ARROW) {
      buildPolylineArrow(nextCommitted)
    } else {
      nextCommitted
    }
    return shape.copy(
      snappedPoints = encodeOffsets(pts, shape.canvasWidthPx, shape.canvasHeightPx, shape.isAbsoluteDp),
      anchorStartPx = corner,
      anchorEndPx = corner,
      committedVerticesPx = nextCommitted
    )
  }

  /**
   * 1-tap toggle between sibling shapes (Rectangle <-> Square, Circle <-> Oval).
   */
  fun toggleSibling(shape: RecognizedShape): RecognizedShape? {
    val target = shape.siblingKind ?: return null
    fun enc(list: List<Offset>) =
      encodeOffsets(list, shape.canvasWidthPx, shape.canvasHeightPx, shape.isAbsoluteDp)

    return when (target) {
      RecognizedShapeKind.SQUARE -> {
        val side = ((shape.halfW + shape.halfH) * 0.5f).coerceAtLeast(16f)
        shape.copy(
          kind = target,
          snappedPoints = enc(buildRectangle(shape.centerPx.x, shape.centerPx.y, side, side)),
          halfW = side,
          halfH = side
        )
      }
      RecognizedShapeKind.RECTANGLE -> {
        val hw = (shape.halfW * 1.28f).coerceAtLeast(20f)
        val hh = (shape.halfH * 0.82f).coerceAtLeast(14f)
        shape.copy(
          kind = target,
          snappedPoints = enc(buildRectangle(shape.centerPx.x, shape.centerPx.y, hw, hh)),
          halfW = hw,
          halfH = hh
        )
      }
      RecognizedShapeKind.CIRCLE -> {
        val r = ((shape.halfW + shape.halfH) * 0.5f).coerceAtLeast(16f)
        shape.copy(
          kind = target,
          snappedPoints = enc(buildEllipse(shape.centerPx.x, shape.centerPx.y, r, r)),
          halfW = r,
          halfH = r
        )
      }
      RecognizedShapeKind.OVAL -> {
        val rx = (shape.halfW * 1.28f).coerceAtLeast(20f)
        val ry = (shape.halfH * 0.80f).coerceAtLeast(14f)
        shape.copy(
          kind = target,
          snappedPoints = enc(buildEllipse(shape.centerPx.x, shape.centerPx.y, rx, ry)),
          halfW = rx,
          halfH = ry
        )
      }
      else -> null
    }
  }

  private fun encodeOffsets(
    list: List<Offset>,
    canvasW: Float,
    canvasH: Float,
    isAbsoluteDp: Boolean
  ): List<Pair<Float, Float>> = list.map { p ->
    if (isAbsoluteDp) p.x.coerceAtLeast(0f) to p.y.coerceAtLeast(0f)
    else (p.x / canvasW).coerceIn(0f, 1f) to (p.y / canvasH).coerceIn(0f, 1f)
  }

  private fun snapLineAngle(start: Offset, end: Offset, tolDeg: Float): Offset {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (len < 1f) return end
    val deg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
    val snapAngles = floatArrayOf(0f, 45f, 90f, 135f, 180f, -180f, -135f, -90f, -45f)
    val nearest = snapAngles.minByOrNull { abs(deg - it) }
    if (nearest != null && abs(deg - nearest) <= tolDeg) {
      val rad = nearest * PI / 180.0
      return Offset(start.x + (cos(rad) * len).toFloat(), start.y + (sin(rad) * len).toFloat())
    }
    return end
  }

  private fun buildBentVertices(
    committed: List<Offset>,
    activeStart: Offset,
    activeEnd: Offset
  ): List<Offset> {
    val base = if (committed.isNotEmpty()) committed else listOf(activeStart)
    return if (dist(activeStart, activeEnd) >= 4f) base + activeEnd else base
  }

  private fun buildPolylineArrow(vertices: List<Offset>): List<Offset> {
    if (vertices.size < 2) return vertices
    val start = vertices[vertices.lastIndex - 1]
    val end = vertices.last()
    val len = dist(start, end).coerceAtLeast(1f)
    val headLen = (len * 0.22f).coerceIn(16f, 46f)
    val theta = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val spread = 0.54
    val w1 = Offset(end.x - (cos(theta - spread) * headLen).toFloat(), end.y - (sin(theta - spread) * headLen).toFloat())
    val w2 = Offset(end.x - (cos(theta + spread) * headLen).toFloat(), end.y - (sin(theta + spread) * headLen).toFloat())
    return vertices + listOf(w1, end, w2)
  }

  private fun buildArrow(start: Offset, end: Offset): List<Offset> =
    buildPolylineArrow(listOf(start, end))

  private fun detectArrowShaft(pts: List<Offset>, diag: Float, pathLen: Float): Pair<Offset, Offset>? {
    if (pts.size < 9 || pathLen > diag * 3.1f) return null
    val corners = findSharpCorners(pts, 48f)
    if (corners.isEmpty() || corners.size > 4) return null
    val keyIdx = (listOf(0) + corners + listOf(pts.lastIndex)).distinct().sorted()
    var bestIdx = -1
    var bestLen = 0f
    for (k in 0 until keyIdx.lastIndex) {
      val segLen = dist(pts[keyIdx[k]], pts[keyIdx[k + 1]])
      if (segLen > bestLen) {
        bestLen = segLen
        bestIdx = k
      }
    }
    if (bestIdx < 0 || bestLen < diag * 0.45f) return null
    val s0 = pts[keyIdx[bestIdx]]
    val s1 = pts[keyIdx[bestIdx + 1]]
    val segPts = pts.subList(keyIdx[bestIdx], keyIdx[bestIdx + 1] + 1)
    if (maxPerpDev(segPts, s0, s1) > max(bestLen * 0.15f, 15f)) return null
    val hasEndWing = bestIdx + 1 < keyIdx.lastIndex && dist(s1, pts.last()) < bestLen * 0.6f
    val hasStartWing = bestIdx > 0 && dist(s0, pts.first()) < bestLen * 0.6f
    return when {
      hasEndWing -> s0 to s1
      hasStartWing -> s1 to s0
      else -> null
    }
  }

  private fun isHeart(
    pts: List<Offset>,
    minX: Float, maxX: Float, minY: Float, maxY: Float,
    bw: Float, bh: Float
  ): Boolean {
    val aspect = bw / bh
    if (aspect !in 0.55f..1.75f) return false
    val midX = (minX + maxX) * 0.5f
    val leftTop = pts.filter { it.x < midX - bw * 0.04f && it.y < minY + bh * 0.56f }.minOfOrNull { it.y } ?: return false
    val rightTop = pts.filter { it.x > midX + bw * 0.04f && it.y < minY + bh * 0.56f }.minOfOrNull { it.y } ?: return false
    if (max(leftTop, rightTop) > minY + bh * 0.40f) return false
    val centerUpper = pts.filter { abs(it.x - midX) <= bw * 0.23f && it.y < minY + bh * 0.56f }
    if (centerUpper.isEmpty()) return false
    val sortedCenterY = centerUpper.map { it.y }.sorted()
    val cleftDipY = sortedCenterY[(sortedCenterY.size * 0.65f).toInt().coerceIn(0, sortedCenterY.lastIndex)]
    val lobesTop = (leftTop + rightTop) * 0.5f
    val highestLobe = min(leftTop, rightTop)
    val hasCleft = (cleftDipY - lobesTop) >= bh * 0.045f &&
      (cleftDipY - highestLobe) >= bh * 0.06f &&
      sortedCenterY.first() >= highestLobe + bh * 0.015f
    val bottomPts = pts.filter { it.y >= maxY - bh * 0.20f }
    if (bottomPts.isEmpty()) return false
    val bottomW = bottomPts.maxOf { it.x } - bottomPts.minOf { it.x }
    val bottomCenter = bottomPts.map { it.x }.average().toFloat()
    val hasApex = bottomW <= bw * 0.54f && abs(bottomCenter - midX) <= bw * 0.28f
    val midBandPts = pts.filter { it.y in (minY + bh * 0.18f)..(minY + bh * 0.58f) }
    val midBandW = if (midBandPts.size >= 2) midBandPts.maxOf { it.x } - midBandPts.minOf { it.x } else bw
    val tapersDown = midBandW >= bw * 0.70f && midBandW >= bottomW * 1.40f
    return hasCleft && hasApex && tapersDown
  }

  private fun buildHeart(cx: Float, cy: Float, rx: Float, ry: Float): List<Offset> {
    val raw = (0..52).map { i ->
      val t = (i.toDouble() / 52.0) * 2.0 * PI
      val x = 16.0 * sin(t).pow(3.0)
      val y = -(13.0 * cos(t) - 5.0 * cos(2.0 * t) - 2.0 * cos(3.0 * t) - cos(4.0 * t))
      Offset(x.toFloat(), y.toFloat())
    }
    val rMinX = raw.minOf { it.x }
    val rMaxX = raw.maxOf { it.x }
    val rMinY = raw.minOf { it.y }
    val rMaxY = raw.maxOf { it.y }
    val rcx = (rMinX + rMaxX) * 0.5f
    val rcy = (rMinY + rMaxY) * 0.5f
    val sx = rx / ((rMaxX - rMinX) * 0.5f).coerceAtLeast(1f)
    val sy = ry / ((rMaxY - rMinY) * 0.5f).coerceAtLeast(1f)
    return raw.map { p -> Offset(cx + (p.x - rcx) * sx, cy + (p.y - rcy) * sy) }
  }

  private fun buildRectangle(cx: Float, cy: Float, hw: Float, hh: Float): List<Offset> = listOf(
    Offset(cx - hw, cy - hh),
    Offset(cx + hw, cy - hh),
    Offset(cx + hw, cy + hh),
    Offset(cx - hw, cy + hh),
    Offset(cx - hw, cy - hh)
  )

  private fun buildEllipse(cx: Float, cy: Float, rx: Float, ry: Float): List<Offset> =
    (0..48).map { i ->
      val a = (i.toDouble() / 48.0) * 2.0 * PI
      Offset(cx + (cos(a) * rx).toFloat(), cy + (sin(a) * ry).toFloat())
    }

  private fun buildEquilateralTriangle(cx: Float, cy: Float, r: Float): List<Offset> =
    (0..2).map { i ->
      val a = (-90.0 + i * 120.0) * PI / 180.0
      Offset(cx + (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat())
    }

  private fun normalizeTriangle(verts: List<Offset>): List<Offset> {
    if (verts.size != 3) return verts
    // Snap nearly-horizontal base edges cleanly
    val sortedByY = verts.sortedBy { it.y }
    val pTop = sortedByY[0]
    val pB1 = sortedByY[1]
    val pB2 = sortedByY[2]
    val baseSpan = abs(pB2.x - pB1.x).coerceAtLeast(1f)
    return if (abs(pB2.y - pB1.y) <= baseSpan * 0.14f) {
      val avgY = (pB1.y + pB2.y) * 0.5f
      listOf(pTop, Offset(pB1.x, avgY), Offset(pB2.x, avgY))
    } else verts
  }

  private fun findSharpCorners(pts: List<Offset>, minTurnDeg: Float): List<Int> {
    if (pts.size < 6) return emptyList()
    val count = min(40, pts.size)
    val sampled = (0 until count).map { i ->
      val idx = ((i.toFloat() / (count - 1).coerceAtLeast(1)) * pts.lastIndex).toInt().coerceIn(0, pts.lastIndex)
      pts[idx] to idx
    }
    val corners = mutableListOf<Int>()
    for (i in 2 until sampled.size - 2) {
      val v1 = sampled[i].first - sampled[i - 2].first
      val v2 = sampled[i + 2].first - sampled[i].first
      val l1 = hypot(v1.x.toDouble(), v1.y.toDouble()).toFloat()
      val l2 = hypot(v2.x.toDouble(), v2.y.toDouble()).toFloat()
      if (l1 < 5f || l2 < 5f) continue
      val dot = ((v1.x * v2.x + v1.y * v2.y) / (l1 * l2)).coerceIn(-1f, 1f)
      val turnDeg = (acos(dot.toDouble()) * 180.0 / PI).toFloat()
      if (turnDeg >= minTurnDeg) {
        val orig = sampled[i].second
        if (corners.isEmpty() || abs(orig - corners.last()) > pts.size / 12) corners.add(orig)
      }
    }
    return corners
  }

  private fun simplifyClosed(pts: List<Offset>, eps: Float): List<Offset> {
    val sim = rdp(pts, eps)
    return if (sim.size > 2 && dist(sim.first(), sim.last()) < eps * 1.6f) sim.dropLast(1) else sim
  }

  private fun rdp(pts: List<Offset>, eps: Float): List<Offset> {
    if (pts.size <= 2) return pts
    var maxD = 0f
    var idx = 0
    for (i in 1 until pts.lastIndex) {
      val d = perpDist(pts[i], pts.first(), pts.last())
      if (d > maxD) {
        maxD = d
        idx = i
      }
    }
    return if (maxD > eps) {
      rdp(pts.subList(0, idx + 1), eps).dropLast(1) + rdp(pts.subList(idx, pts.size), eps)
    } else listOf(pts.first(), pts.last())
  }

  private fun polygonArea(pts: List<Offset>): Float {
    if (pts.size < 3) return 0f
    var sum = 0.0
    for (i in pts.indices) {
      val a = pts[i]
      val b = pts[(i + 1) % pts.size]
      sum += a.x.toDouble() * b.y.toDouble() - b.x.toDouble() * a.y.toDouble()
    }
    return abs(sum * 0.5).toFloat()
  }

  private data class OrientedRectMetrics(
    val bw: Float,
    val bh: Float,
    val aspect: Float,
    val edgeScore: Float,
    val fillRatio: Float
  )

  private fun mergeCloseCorners(corners: List<Offset>, minDist: Float): List<Offset> {
    if (corners.size <= 3) return corners
    val out = mutableListOf<Offset>()
    for (pt in corners) {
      if (out.isEmpty() || dist(out.last(), pt) >= minDist) {
        out.add(pt)
      }
    }
    if (out.size > 2 && dist(out.first(), out.last()) < minDist) {
      out.removeAt(out.lastIndex)
    }
    return out
  }

  private fun hasRightishAngles(corners: List<Offset>): Boolean {
    if (corners.size !in 4..5) return false
    var rightish = 0
    for (i in corners.indices) {
      val prev = corners[(i - 1 + corners.size) % corners.size]
      val curr = corners[i]
      val next = corners[(i + 1) % corners.size]
      val v1 = prev - curr
      val v2 = next - curr
      val l1 = hypot(v1.x.toDouble(), v1.y.toDouble()).toFloat()
      val l2 = hypot(v2.x.toDouble(), v2.y.toDouble()).toFloat()
      if (l1 < 4f || l2 < 4f) continue
      val dot = ((v1.x * v2.x + v1.y * v2.y) / (l1 * l2)).coerceIn(-1f, 1f)
      val angleDeg = (acos(dot.toDouble()) * 180.0 / PI).toFloat()
      if (angleDeg in 55f..125f) rightish++
    }
    return rightish >= 3
  }

  private fun computeOrientedRectMetrics(
    pts: List<Offset>,
    corners: List<Offset>,
    cx: Float,
    cy: Float
  ): OrientedRectMetrics {
    if (corners.size < 3) return OrientedRectMetrics(1f, 1f, 1f, 0f, 0f)
    var bestAngleRad = 0.0
    var maxSegLen = 0f
    for (i in corners.indices) {
      val a = corners[i]
      val b = corners[(i + 1) % corners.size]
      val segLen = dist(a, b)
      if (segLen > maxSegLen) {
        maxSegLen = segLen
        bestAngleRad = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
      }
    }
    val cosA = cos(-bestAngleRad).toFloat()
    val sinA = sin(-bestAngleRad).toFloat()
    val rotated = pts.map { p ->
      val dx = p.x - cx
      val dy = p.y - cy
      Offset(dx * cosA - dy * sinA, dx * sinA + dy * cosA)
    }
    val rMinX = rotated.minOf { it.x }
    val rMaxX = rotated.maxOf { it.x }
    val rMinY = rotated.minOf { it.y }
    val rMaxY = rotated.maxOf { it.y }
    val rBw = (rMaxX - rMinX).coerceAtLeast(1f)
    val rBh = (rMaxY - rMinY).coerceAtLeast(1f)
    val rScore = rectangularityScore(rotated, rMinX, rMaxX, rMinY, rMaxY, rBw, rBh)
    val rFill = (polygonArea(rotated) / (rBw * rBh).coerceAtLeast(1f)).coerceIn(0f, 1.2f)
    return OrientedRectMetrics(rBw, rBh, rBw / rBh, rScore, rFill)
  }

  private fun rectangularityScore(
    pts: List<Offset>, minX: Float, maxX: Float, minY: Float, maxY: Float, bw: Float, bh: Float
  ): Float {
    val tol = max(bw, bh) * 0.145f
    val near = pts.count { p ->
      abs(p.x - minX) <= tol || abs(p.x - maxX) <= tol || abs(p.y - minY) <= tol || abs(p.y - maxY) <= tol
    }
    return near.toFloat() / pts.size.coerceAtLeast(1)
  }

  private fun ellipseRadialError(pts: List<Offset>, cx: Float, cy: Float, rx: Float, ry: Float): Float {
    if (rx <= 1f || ry <= 1f) return 1f
    val norms = pts.map { p -> hypot(((p.x - cx) / rx).toDouble(), ((p.y - cy) / ry).toDouble()).toFloat() }
    val avg = norms.average().toFloat().coerceAtLeast(0.1f)
    val variance = norms.map { (it - avg) * (it - avg) }.average().toFloat()
    return sqrt(variance) / avg
  }

  private fun maxPerpDev(pts: List<Offset>, a: Offset, b: Offset): Float =
    pts.maxOfOrNull { perpDist(it, a, b) } ?: 0f

  private fun perpDist(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (len < 0.001f) return dist(p, a)
    return abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / len
  }

  private fun resample(pts: List<Offset>, count: Int): List<Offset> {
    if (pts.size <= 2) return pts
    val total = (1 until pts.size).sumOf { dist(pts[it - 1], pts[it]).toDouble() }.toFloat()
    if (total <= 0.1f) return pts
    val step = total / (count - 1).coerceAtLeast(1)
    val out = mutableListOf(pts.first())
    var acc = 0f
    var prev = pts.first()
    var i = 1
    while (i < pts.size && out.size < count) {
      val curr = pts[i]
      val d = dist(prev, curr)
      if (acc + d >= step) {
        val t = ((step - acc) / d.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
        val np = Offset(prev.x + (curr.x - prev.x) * t, prev.y + (curr.y - prev.y) * t)
        out.add(np)
        prev = np
        acc = 0f
      } else {
        acc += d
        prev = curr
        i++
      }
    }
    if (out.size < count) out.add(pts.last())
    return out
  }

  private fun dist(a: Offset, b: Offset): Float =
    hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
}
