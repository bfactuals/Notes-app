package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.DoodleStrokeData
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object DrawingStampOverlayHelper {

  fun stampCenterAndRadius(
    stroke: DoodleStrokeData,
    widthPx: Float,
    heightPx: Float,
    minRadiusPx: Float
  ): Triple<Offset, Float, Float> {
    val p0 = stroke.points.firstOrNull() ?: (0.5f to 0.5f)
    val center = Offset(p0.first * widthPx, p0.second * heightPx)
    val sizeNorm = stroke.points.getOrNull(1)?.first ?: 0.16f
    val rotDeg = stroke.points.getOrNull(1)?.second ?: 0f
    val radius = (sizeNorm * minOf(widthPx, heightPx)).coerceAtLeast(minRadiusPx)
    return Triple(center, radius, rotDeg)
  }

  fun stampRotateHandlePos(
    center: Offset,
    radiusPx: Float,
    rotDeg: Float,
    stemExtraPx: Float
  ): Offset {
    val dist = radiusPx + stemExtraPx
    val angleRad = (rotDeg - 90f) * (PI / 180.0)
    return Offset(
      center.x + (cos(angleRad) * dist).toFloat(),
      center.y + (sin(angleRad) * dist).toFloat()
    )
  }

  fun stampDeleteHandlePos(
    center: Offset,
    radiusPx: Float,
    rotDeg: Float,
    ringOffsetPx: Float
  ): Offset {
    val dist = radiusPx + ringOffsetPx
    val angleRad = (rotDeg - 35f) * (PI / 180.0)
    return Offset(
      center.x + (cos(angleRad) * dist).toFloat(),
      center.y + (sin(angleRad) * dist).toFloat()
    )
  }

  fun findHitStampIndex(
    downCanvas: Offset,
    strokes: List<DoodleStrokeData>,
    widthPx: Float,
    heightPx: Float,
    minRadiusPx: Float,
    hitPadPx: Float
  ): Int? {
    return strokes.indices.reversed().firstOrNull { idx ->
      val st = strokes[idx]
      if (st.stampType.isEmpty() || st.points.isEmpty()) {
        false
      } else {
        val (c, rad, _) = stampCenterAndRadius(st, widthPx, heightPx, minRadiusPx)
        val dist = hypot((downCanvas.x - c.x).toDouble(), (downCanvas.y - c.y).toDouble()).toFloat()
        dist <= rad * 1.18f + hitPadPx
      }
    }
  }
}

fun DrawScope.drawStampSelectionOverlay(
  stroke: DoodleStrokeData,
  widthPx: Float,
  heightPx: Float,
  minRadiusPx: Float,
  zoomScale: Float = 1f,
  accentColor: Color,
  surfaceColor: Color,
  dangerColor: Color
) {
  if (stroke.stampType.isEmpty() || stroke.points.isEmpty()) return
  val invZoom = 1f / zoomScale.coerceAtLeast(1f)
  val (c, rad, rotDeg) = DrawingStampOverlayHelper.stampCenterAndRadius(
    stroke = stroke,
    widthPx = widthPx,
    heightPx = heightPx,
    minRadiusPx = minRadiusPx
  )
  val ringPad = 6.dp.toPx() * invZoom
  val ringStroke = Stroke(
    width = 1.5.dp.toPx() * invZoom,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * invZoom, 7f * invZoom), 0f)
  )
  drawCircle(
    color = accentColor.copy(alpha = 0.78f),
    radius = rad + ringPad,
    center = c,
    style = ringStroke
  )

  // Rotation stem & handle
  val rotStemDist = rad + 24.dp.toPx() * invZoom
  val rotAngle = (rotDeg - 90f) * (PI / 180.0)
  val stemStart = Offset(
    c.x + (cos(rotAngle) * (rad + ringPad)).toFloat(),
    c.y + (sin(rotAngle) * (rad + ringPad)).toFloat()
  )
  val rotCenter = DrawingStampOverlayHelper.stampRotateHandlePos(
    center = c,
    radiusPx = rad,
    rotDeg = rotDeg,
    stemExtraPx = 24.dp.toPx() * invZoom
  )
  drawLine(
    color = accentColor.copy(alpha = 0.78f),
    start = stemStart,
    end = rotCenter,
    strokeWidth = 1.5.dp.toPx() * invZoom
  )
  val rotKnobR = 10.5.dp.toPx() * invZoom
  drawCircle(surfaceColor, radius = rotKnobR, center = rotCenter)
  drawCircle(accentColor, radius = rotKnobR, center = rotCenter, style = Stroke(width = 1.9.dp.toPx() * invZoom))
  drawCircle(accentColor, radius = 3.dp.toPx() * invZoom, center = rotCenter)

  // Crisp '×' delete badge outside top-right of dashed selection halo
  val delCenter = DrawingStampOverlayHelper.stampDeleteHandlePos(
    center = c,
    radiusPx = rad,
    rotDeg = rotDeg,
    ringOffsetPx = 10.dp.toPx() * invZoom
  )
  val delKnobR = 10.dp.toPx() * invZoom
  drawCircle(dangerColor, radius = delKnobR, center = delCenter)
  drawCircle(surfaceColor, radius = delKnobR, center = delCenter, style = Stroke(width = 1.6.dp.toPx() * invZoom))
  val crossArm = 3.8.dp.toPx() * invZoom
  val crossStroke = 1.8.dp.toPx() * invZoom
  drawLine(
    color = Color.White,
    start = Offset(delCenter.x - crossArm, delCenter.y - crossArm),
    end = Offset(delCenter.x + crossArm, delCenter.y + crossArm),
    strokeWidth = crossStroke,
    cap = StrokeCap.Round
  )
  drawLine(
    color = Color.White,
    start = Offset(delCenter.x + crossArm, delCenter.y - crossArm),
    end = Offset(delCenter.x - crossArm, delCenter.y + crossArm),
    strokeWidth = crossStroke,
    cap = StrokeCap.Round
  )
}
