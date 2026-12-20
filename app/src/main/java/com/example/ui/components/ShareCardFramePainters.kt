package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils

data class ShareCardInsetRatios(
  val left: Float,
  val right: Float,
  val top: Float,
  val bottom: Float
)

fun shareCardInsetRatios(frameStyle: ShareCardFrameStyle): ShareCardInsetRatios = when (frameStyle) {
  ShareCardFrameStyle.TILTED_LAYERED -> ShareCardInsetRatios(0.088f, 0.088f, 0.078f, 0.074f)
  ShareCardFrameStyle.SPLIT_ACCENT -> ShareCardInsetRatios(0.118f, 0.088f, 0.086f, 0.078f)
  ShareCardFrameStyle.GALLERY_MATTE -> ShareCardInsetRatios(0.148f, 0.148f, 0.128f, 0.118f)
  ShareCardFrameStyle.MINIMALIST_BOOKMARK -> ShareCardInsetRatios(0.094f, 0.094f, 0.106f, 0.080f)
  ShareCardFrameStyle.MAGAZINE_PULL_QUOTE -> ShareCardInsetRatios(0.094f, 0.094f, 0.104f, 0.080f)
  ShareCardFrameStyle.BOTANICAL_CORNER -> ShareCardInsetRatios(0.106f, 0.106f, 0.098f, 0.088f)
  else -> ShareCardInsetRatios(0.096f, 0.096f, 0.086f, 0.078f)
}

/**
 * Crisp 0 KB vector frames drawn inside the Compose 4:5 Share Card preview.
 * Classic Inset keeps its bottom divider line (drawn in layout); Clean Inset omits it.
 */
fun Modifier.drawShareCardFrame(
  frameStyle: ShareCardFrameStyle,
  lineColor: Color,
  accentColor: Color,
  cardBg: Color = Color.White
): Modifier = this.drawWithContent {
  drawContent()
  val w = size.width
  val h = size.height
  val pad = w * 0.048f
  val strokePx = (w * 0.0036f).coerceIn(1.2f, 3f)
  val primaryStroke = lineColor.copy(alpha = 0.28f)
  val softStroke = lineColor.copy(alpha = 0.16f)
  val isDark = cardBg.luminance() < 0.45f

  when (frameStyle) {
    ShareCardFrameStyle.CLASSIC_INSET,
    ShareCardFrameStyle.CLEAN_INSET -> {
      drawRoundRect(
        color = primaryStroke,
        topLeft = Offset(pad, pad),
        size = Size(w - pad * 2f, h - pad * 2f),
        cornerRadius = CornerRadius(w * 0.028f, w * 0.028f),
        style = Stroke(width = strokePx)
      )
    }

    ShareCardFrameStyle.DOUBLE_LINE -> {
      drawRoundRect(
        color = primaryStroke,
        topLeft = Offset(pad, pad),
        size = Size(w - pad * 2f, h - pad * 2f),
        cornerRadius = CornerRadius(w * 0.024f, w * 0.024f),
        style = Stroke(width = strokePx)
      )
      val pad2 = pad + w * 0.018f
      drawRoundRect(
        color = softStroke,
        topLeft = Offset(pad2, pad2),
        size = Size(w - pad2 * 2f, h - pad2 * 2f),
        cornerRadius = CornerRadius(w * 0.016f, w * 0.016f),
        style = Stroke(width = strokePx * 0.85f)
      )
    }

    ShareCardFrameStyle.TILTED_LAYERED -> {
      val r = w * 0.040f
      drawRoundRect(
        color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.09f),
        topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
        size = Size(w - strokePx, h - strokePx),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = strokePx * 1.1f)
      )
      drawRoundRect(
        color = accentColor.copy(alpha = 0.24f),
        topLeft = Offset(pad * 0.72f, pad * 0.72f),
        size = Size(w - pad * 1.44f, h - pad * 1.44f),
        cornerRadius = CornerRadius(w * 0.026f, w * 0.026f),
        style = Stroke(width = strokePx * 0.85f)
      )
    }

    ShareCardFrameStyle.MAGAZINE_PULL_QUOTE -> {
      val y = h * 0.056f
      val startX = w * 0.094f
      drawLine(
        color = accentColor.copy(alpha = 0.82f),
        start = Offset(startX, y),
        end = Offset(startX + w * 0.12f, y),
        strokeWidth = strokePx * 2.1f,
        cap = StrokeCap.Round
      )
      drawLine(
        color = lineColor.copy(alpha = 0.16f),
        start = Offset(startX + w * 0.15f, y),
        end = Offset(w - w * 0.094f, y),
        strokeWidth = strokePx * 0.8f,
        cap = StrokeCap.Round
      )
    }

    ShareCardFrameStyle.MINIMALIST_BOOKMARK -> {
      val rx = w * 0.094f
      val rw = w * 0.054f
      val rh = w * 0.088f
      val notch = w * 0.020f
      val ribbon = Path().apply {
        moveTo(rx, 0f)
        lineTo(rx + rw, 0f)
        lineTo(rx + rw, rh)
        lineTo(rx + rw * 0.5f, rh - notch)
        lineTo(rx, rh)
        close()
      }
      drawPath(ribbon, color = accentColor.copy(alpha = 0.88f))
    }

    ShareCardFrameStyle.SOFT_FLOATING_SHEET -> {
      val topSheen = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f)
      val edgeShade = if (isDark) Color.Black.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.06f)
      drawLine(
        brush = Brush.horizontalGradient(listOf(topSheen.copy(alpha = 0.05f), topSheen, topSheen.copy(alpha = 0.05f))),
        start = Offset(w * 0.06f, strokePx),
        end = Offset(w * 0.94f, strokePx),
        strokeWidth = strokePx * 1.6f,
        cap = StrokeCap.Round
      )
      drawRoundRect(
        color = edgeShade,
        topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
        size = Size(w - strokePx, h - strokePx),
        cornerRadius = CornerRadius(w * 0.042f, w * 0.042f),
        style = Stroke(width = strokePx * 0.95f)
      )
    }

    ShareCardFrameStyle.BOTANICAL_CORNER -> {
      drawComposeBotanicalCorner(w, h, strokePx, lineColor.copy(alpha = 0.34f), accentColor.copy(alpha = 0.68f), flip = false)
      drawComposeBotanicalCorner(w, h, strokePx, lineColor.copy(alpha = 0.34f), accentColor.copy(alpha = 0.68f), flip = true)
    }

    ShareCardFrameStyle.TYPOGRAPHY_POSTER -> {
      val barW = w * 0.09f
      val barX = w * 0.096f
      val barY = h * 0.052f
      drawLine(
        color = accentColor.copy(alpha = 0.85f),
        start = Offset(barX, barY),
        end = Offset(barX + barW, barY),
        strokeWidth = strokePx * 2.2f,
        cap = StrokeCap.Round
      )
    }

    ShareCardFrameStyle.SPLIT_ACCENT -> {
      val barW = (w * 0.012f).coerceAtLeast(3.5f)
      val barX = w * 0.056f
      val barTop = h * 0.086f
      val barBottom = h * 0.922f
      drawRoundRect(
        color = accentColor.copy(alpha = 0.88f),
        topLeft = Offset(barX, barTop),
        size = Size(barW, barBottom - barTop),
        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
      )
    }

    ShareCardFrameStyle.GALLERY_MATTE -> {
      val matteW = w * 0.104f
      val matteTint = if (isDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.032f)
      drawRect(matteTint, topLeft = Offset.Zero, size = Size(w, matteW))
      drawRect(matteTint, topLeft = Offset(0f, h - matteW), size = Size(w, matteW))
      drawRect(matteTint, topLeft = Offset(0f, matteW), size = Size(matteW, h - matteW * 2f))
      drawRect(matteTint, topLeft = Offset(w - matteW, matteW), size = Size(matteW, h - matteW * 2f))
      drawRect(
        color = lineColor.copy(alpha = 0.09f),
        topLeft = Offset(matteW, matteW),
        size = Size(w - matteW * 2f, h - matteW * 2f),
        style = Stroke(width = strokePx * 0.65f)
      )
    }
  }
}

private fun DrawScope.drawComposeBotanicalCorner(
  w: Float,
  h: Float,
  strokePx: Float,
  stemColor: Color,
  leafColor: Color,
  flip: Boolean
) {
  val ox = w * 0.046f
  val oy = w * 0.046f
  val span = w * 0.145f
  withTransform({
    if (flip) {
      rotate(180f, pivot = Offset(w * 0.5f, h * 0.5f))
    }
  }) {
    val stem = Path().apply {
      moveTo(ox, oy + span * 0.86f)
      quadraticTo(ox + span * 0.06f, oy + span * 0.10f, ox + span * 0.92f, oy + span * 0.04f)
    }
    drawPath(stem, color = stemColor, style = Stroke(width = strokePx * 1.15f, cap = StrokeCap.Round))

    // Delicate pair of botanical leaves & tiny accent bud
    val leaf1 = Path().apply {
      moveTo(ox + span * 0.24f, oy + span * 0.28f)
      quadraticTo(ox + span * 0.44f, oy + span * 0.12f, ox + span * 0.50f, oy + span * 0.34f)
      quadraticTo(ox + span * 0.30f, oy + span * 0.42f, ox + span * 0.24f, oy + span * 0.28f)
      close()
    }
    drawPath(leaf1, color = leafColor.copy(alpha = 0.28f))
    drawPath(leaf1, color = leafColor, style = Stroke(width = strokePx * 0.85f))

    val leaf2 = Path().apply {
      moveTo(ox + span * 0.16f, oy + span * 0.52f)
      quadraticTo(ox + span * 0.36f, oy + span * 0.48f, ox + span * 0.32f, oy + span * 0.70f)
      quadraticTo(ox + span * 0.14f, oy + span * 0.68f, ox + span * 0.16f, oy + span * 0.52f)
      close()
    }
    drawPath(leaf2, color = stemColor.copy(alpha = 0.20f))
    drawPath(leaf2, color = stemColor, style = Stroke(width = strokePx * 0.8f))

    drawCircle(
      color = leafColor,
      radius = strokePx * 1.8f,
      center = Offset(ox + span * 0.95f, oy + span * 0.045f)
    )
  }
}

fun tiltedLayeredBackdropArgb(cardBgArgb: Int): Int {
  val isDark = ColorUtils.calculateLuminance(cardBgArgb) < 0.42
  return if (isDark) {
    ColorUtils.blendARGB(cardBgArgb, 0xFF06060A.toInt(), 0.42f)
  } else {
    ColorUtils.blendARGB(cardBgArgb, 0xFFDADBE3.toInt(), 0.34f)
  }
}

fun tiltedLayeredBackSheetArgb(cardBgArgb: Int, accentArgb: Int): Int {
  val isDark = ColorUtils.calculateLuminance(cardBgArgb) < 0.42
  return if (isDark) {
    ColorUtils.blendARGB(cardBgArgb, accentArgb, 0.22f)
  } else {
    ColorUtils.blendARGB(cardBgArgb, accentArgb, 0.14f)
  }
}
