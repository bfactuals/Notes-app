package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object VeilProIcons {
  @Composable
  fun PinNotifOutline(tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
      val s = this.size.width / 24f
      val strokePx = 2.dp.toPx()
      val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
      drawRoundRect(
        color = tint,
        topLeft = Offset(4f * s, 5f * s),
        size = Size(16f * s, 12f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s),
        style = stroke
      )
      drawLine(
        color = tint,
        start = Offset(8f * s, 9.5f * s),
        end = Offset(16f * s, 9.5f * s),
        strokeWidth = strokePx,
        cap = StrokeCap.Round
      )
      drawLine(
        color = tint,
        start = Offset(8f * s, 13f * s),
        end = Offset(13.5f * s, 13f * s),
        strokeWidth = strokePx,
        cap = StrokeCap.Round
      )
      drawLine(
        color = tint,
        start = Offset(7.5f * s, 20f * s),
        end = Offset(16.5f * s, 20f * s),
        strokeWidth = strokePx,
        cap = StrokeCap.Round
      )
    }
  }

  @Composable
  fun FingerprintOutline(tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
      val s = this.size.width / 24f
      val strokePx = 1.9.dp.toPx()
      val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val outer = Path().apply {
        moveTo(5.5f * s, 10.5f * s)
        cubicTo(5.5f * s, 6.4f * s, 8.4f * s, 4f * s, 12f * s, 4f * s)
        cubicTo(15.6f * s, 4f * s, 18.5f * s, 6.4f * s, 18.5f * s, 10.5f * s)
        lineTo(18.5f * s, 14.5f * s)
      }
      val mid = Path().apply {
        moveTo(8.5f * s, 17.5f * s)
        lineTo(8.5f * s, 10.8f * s)
        cubicTo(8.5f * s, 8.6f * s, 10.1f * s, 7.2f * s, 12f * s, 7.2f * s)
        cubicTo(13.9f * s, 7.2f * s, 15.5f * s, 8.6f * s, 15.5f * s, 10.8f * s)
        lineTo(15.5f * s, 16.5f * s)
      }
      val inner = Path().apply {
        moveTo(12f * s, 19.5f * s)
        lineTo(12f * s, 11.2f * s)
      }
      val sideLeft = Path().apply {
        moveTo(5.5f * s, 14f * s)
        lineTo(5.5f * s, 17f * s)
      }
      drawPath(outer, tint, style = stroke)
      drawPath(mid, tint, style = stroke)
      drawPath(inner, tint, style = stroke)
      drawPath(sideLeft, tint, style = stroke)
    }
  }

  @Composable
  fun PanArrows(tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
      val s = this.size.width / 24f
      val strokePx = 1.9.dp.toPx()
      val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
      drawLine(tint, Offset(12f * s, 3f * s), Offset(12f * s, 21f * s), strokeWidth = strokePx, cap = StrokeCap.Round)
      drawLine(tint, Offset(3f * s, 12f * s), Offset(21f * s, 12f * s), strokeWidth = strokePx, cap = StrokeCap.Round)
      val heads = Path().apply {
        moveTo(9.2f * s, 5.8f * s); lineTo(12f * s, 3f * s); lineTo(14.8f * s, 5.8f * s)
        moveTo(9.2f * s, 18.2f * s); lineTo(12f * s, 21f * s); lineTo(14.8f * s, 18.2f * s)
        moveTo(5.8f * s, 9.2f * s); lineTo(3f * s, 12f * s); lineTo(5.8f * s, 14.8f * s)
        moveTo(18.2f * s, 9.2f * s); lineTo(21f * s, 12f * s); lineTo(18.2f * s, 14.8f * s)
      }
      drawPath(heads, tint, style = stroke)
    }
  }
}
