package com.example.ui.components

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils

/**
 * Matching Android Canvas renderer for 1080x1350 PNG export across all 11 Share Card frame styles.
 */
fun drawShareCardFrameOnCanvas(
  canvas: Canvas,
  rect: RectF,
  frameStyle: ShareCardFrameStyle,
  inkArgb: Int,
  accentArgb: Int,
  bgArgb: Int
) {
  val w = rect.width()
  val h = rect.height()
  val pad = w * 0.048f
  val strokeW = (w * 0.0036f).coerceIn(2.6f, 4.5f)
  val isDark = ColorUtils.calculateLuminance(bgArgb) < 0.42

  val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 72)
    style = Paint.Style.STROKE
    strokeWidth = strokeW
    strokeCap = Paint.Cap.ROUND
  }
  val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 40)
    style = Paint.Style.STROKE
    strokeWidth = strokeW * 0.85f
    strokeCap = Paint.Cap.ROUND
  }

  when (frameStyle) {
    ShareCardFrameStyle.CLASSIC_INSET,
    ShareCardFrameStyle.CLEAN_INSET -> {
      val r = w * 0.028f
      canvas.drawRoundRect(
        RectF(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad),
        r, r, primaryPaint
      )
    }

    ShareCardFrameStyle.DOUBLE_LINE -> {
      val r1 = w * 0.024f
      val r2 = w * 0.016f
      val pad2 = pad + w * 0.018f
      canvas.drawRoundRect(
        RectF(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad),
        r1, r1, primaryPaint
      )
      canvas.drawRoundRect(
        RectF(rect.left + pad2, rect.top + pad2, rect.right - pad2, rect.bottom - pad2),
        r2, r2, softPaint
      )
    }

    ShareCardFrameStyle.TILTED_LAYERED -> {
      val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDark) ColorUtils.setAlphaComponent(0xFFFFFF, 42) else ColorUtils.setAlphaComponent(0x000000, 24)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 1.1f
      }
      val r = w * 0.040f
      canvas.drawRoundRect(rect.left + 2f, rect.top + 2f, rect.right - 2f, rect.bottom - 2f, r, r, rimPaint)
      val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 62)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 0.85f
      }
      canvas.drawRoundRect(
        rect.left + pad * 0.72f,
        rect.top + pad * 0.72f,
        rect.right - pad * 0.72f,
        rect.bottom - pad * 0.72f,
        w * 0.026f, w * 0.026f, innerPaint
      )
    }

    ShareCardFrameStyle.MAGAZINE_PULL_QUOTE -> {
      val y = rect.top + h * 0.056f
      val startX = rect.left + w * 0.094f
      val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 210)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 2.1f
        strokeCap = Paint.Cap.ROUND
      }
      val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(inkArgb, 40)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 0.8f
        strokeCap = Paint.Cap.ROUND
      }
      canvas.drawLine(startX, y, startX + w * 0.12f, y, barPaint)
      canvas.drawLine(startX + w * 0.15f, y, rect.right - w * 0.094f, y, rulePaint)
    }

    ShareCardFrameStyle.MINIMALIST_BOOKMARK -> {
      val rx = rect.left + w * 0.094f
      val rw = w * 0.054f
      val rh = w * 0.088f
      val notch = w * 0.020f
      val ribbon = Path().apply {
        moveTo(rx, rect.top)
        lineTo(rx + rw, rect.top)
        lineTo(rx + rw, rect.top + rh)
        lineTo(rx + rw * 0.5f, rect.top + rh - notch)
        lineTo(rx, rect.top + rh)
        close()
      }
      val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 224)
        style = Paint.Style.FILL
      }
      canvas.drawPath(ribbon, paint)
    }

    ShareCardFrameStyle.SOFT_FLOATING_SHEET -> {
      val topColor = if (isDark) ColorUtils.setAlphaComponent(0xFFFFFF, 36) else ColorUtils.setAlphaComponent(0xFFFFFF, 184)
      val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 1.6f
        strokeCap = Paint.Cap.ROUND
        shader = LinearGradient(
          rect.left + w * 0.06f, rect.top + strokeW, rect.right - w * 0.06f, rect.top + strokeW,
          intArrayOf(ColorUtils.setAlphaComponent(topColor, 12), topColor, ColorUtils.setAlphaComponent(topColor, 12)),
          null, Shader.TileMode.CLAMP
        )
      }
      canvas.drawLine(rect.left + w * 0.06f, rect.top + strokeW, rect.right - w * 0.06f, rect.top + strokeW, sheenPaint)
      val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDark) ColorUtils.setAlphaComponent(0x000000, 66) else ColorUtils.setAlphaComponent(0x000000, 16)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 0.95f
      }
      val r = w * 0.042f
      canvas.drawRoundRect(
        RectF(rect.left + strokeW * 0.5f, rect.top + strokeW * 0.5f, rect.right - strokeW * 0.5f, rect.bottom - strokeW * 0.5f),
        r, r, edgePaint
      )
    }

    ShareCardFrameStyle.BOTANICAL_CORNER -> {
      drawCanvasBotanicalCorner(canvas, rect, strokeW, inkArgb, accentArgb, flip = false)
      drawCanvasBotanicalCorner(canvas, rect, strokeW, inkArgb, accentArgb, flip = true)
    }

    ShareCardFrameStyle.TYPOGRAPHY_POSTER -> {
      val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 216)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 2.2f
        strokeCap = Paint.Cap.ROUND
      }
      val barX = rect.left + w * 0.096f
      val barY = rect.top + h * 0.052f
      canvas.drawLine(barX, barY, barX + w * 0.09f, barY, barPaint)
    }

    ShareCardFrameStyle.SPLIT_ACCENT -> {
      val barW = (w * 0.012f).coerceAtLeast(10f)
      val barX = rect.left + w * 0.056f
      val barTop = rect.top + h * 0.086f
      val barBottom = rect.top + h * 0.922f
      val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 224)
        style = Paint.Style.FILL
      }
      canvas.drawRoundRect(RectF(barX, barTop, barX + barW, barBottom), barW * 0.5f, barW * 0.5f, barPaint)
    }

    ShareCardFrameStyle.GALLERY_MATTE -> {
      val matteW = w * 0.104f
      val mattePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDark) ColorUtils.setAlphaComponent(0xFFFFFF, 12) else ColorUtils.setAlphaComponent(0x000000, 9)
        style = Paint.Style.FILL
      }
      canvas.drawRect(rect.left, rect.top, rect.right, rect.top + matteW, mattePaint)
      canvas.drawRect(rect.left, rect.bottom - matteW, rect.right, rect.bottom, mattePaint)
      canvas.drawRect(rect.left, rect.top + matteW, rect.left + matteW, rect.bottom - matteW, mattePaint)
      canvas.drawRect(rect.right - matteW, rect.top + matteW, rect.right, rect.bottom - matteW, mattePaint)
      val innerLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(inkArgb, 24)
        style = Paint.Style.STROKE
        strokeWidth = strokeW * 0.65f
      }
      canvas.drawRect(rect.left + matteW, rect.top + matteW, rect.right - matteW, rect.bottom - matteW, innerLine)
    }
  }
}

private fun drawCanvasBotanicalCorner(
  canvas: Canvas,
  rect: RectF,
  strokeW: Float,
  inkArgb: Int,
  accentArgb: Int,
  flip: Boolean
) {
  val w = rect.width()
  val ox = rect.left + w * 0.046f
  val oy = rect.top + w * 0.046f
  val span = w * 0.145f
  canvas.save()
  if (flip) {
    canvas.rotate(180f, rect.centerX(), rect.centerY())
  }
  val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 86)
    style = Paint.Style.STROKE
    strokeWidth = strokeW * 1.15f
    strokeCap = Paint.Cap.ROUND
  }
  val leafStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(accentArgb, 174)
    style = Paint.Style.STROKE
    strokeWidth = strokeW * 0.85f
  }
  val leafFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(accentArgb, 48)
    style = Paint.Style.FILL
  }
  val stem = Path().apply {
    moveTo(ox, oy + span * 0.86f)
    quadTo(ox + span * 0.06f, oy + span * 0.10f, ox + span * 0.92f, oy + span * 0.04f)
  }
  canvas.drawPath(stem, stemPaint)

  val leaf1 = Path().apply {
    moveTo(ox + span * 0.24f, oy + span * 0.28f)
    quadTo(ox + span * 0.44f, oy + span * 0.12f, ox + span * 0.50f, oy + span * 0.34f)
    quadTo(ox + span * 0.30f, oy + span * 0.42f, ox + span * 0.24f, oy + span * 0.28f)
    close()
  }
  canvas.drawPath(leaf1, leafFill)
  canvas.drawPath(leaf1, leafStroke)

  val leaf2 = Path().apply {
    moveTo(ox + span * 0.16f, oy + span * 0.52f)
    quadTo(ox + span * 0.36f, oy + span * 0.48f, ox + span * 0.32f, oy + span * 0.70f)
    quadTo(ox + span * 0.14f, oy + span * 0.68f, ox + span * 0.16f, oy + span * 0.52f)
    close()
  }
  canvas.drawPath(leaf2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 34)
    style = Paint.Style.FILL
  })
  canvas.drawPath(leaf2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 86)
    style = Paint.Style.STROKE
    strokeWidth = strokeW * 0.8f
  })

  canvas.drawCircle(
    ox + span * 0.95f,
    oy + span * 0.045f,
    strokeW * 1.8f,
    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(accentArgb, 174) }
  )
  canvas.restore()
}

fun drawOriginalPatternOnCanvas(
  canvas: Canvas,
  rect: RectF,
  pattern: String,
  inkArgb: Int
) {
  val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 32)
    style = Paint.Style.STROKE
    strokeWidth = 2.8f
    strokeCap = Paint.Cap.ROUND
  }
  when (pattern.lowercase()) {
    "dots" -> {
      paint.style = Paint.Style.FILL
      var y = rect.top + 48f
      while (y < rect.bottom) {
        var x = rect.left + 48f
        while (x < rect.right) {
          canvas.drawCircle(x, y, 3.2f, paint)
          x += 56f
        }
        y += 56f
      }
    }
    "grid" -> {
      var x = rect.left + 60f
      while (x < rect.right) {
        canvas.drawLine(x, rect.top, x, rect.bottom, paint)
        x += 60f
      }
      var y = rect.top + 60f
      while (y < rect.bottom) {
        canvas.drawLine(rect.left, y, rect.right, y, paint)
        y += 60f
      }
    }
    "lines" -> {
      var y = rect.top + 72f
      while (y < rect.bottom) {
        canvas.drawLine(rect.left, y, rect.right, y, paint)
        y += 72f
      }
    }
    "waves" -> {
      var baseY = rect.top + 96f
      while (baseY < rect.bottom + 80f) {
        val p = Path()
        var x = rect.left
        while (x <= rect.right + 24f) {
          val y = baseY + (kotlin.math.sin(((x - rect.left) / 160f) * kotlin.math.PI).toFloat() * 14f)
          if (x == rect.left) p.moveTo(x, y) else p.lineTo(x, y)
          x += 24f
        }
        canvas.drawPath(p, paint)
        baseY += 98f
      }
    }
    "hearts" -> {
      val cx = rect.right - 170f
      val cy = rect.bottom - 175f
      val s = 128f
      val heart = Path().apply {
        moveTo(cx, cy + s * 0.65f)
        cubicTo(cx - s * 1.05f, cy + s * 0.05f, cx - s * 0.95f, cy - s * 0.85f, cx, cy - s * 0.22f)
        cubicTo(cx + s * 0.95f, cy - s * 0.85f, cx + s * 1.05f, cy + s * 0.05f, cx, cy + s * 0.65f)
        close()
      }
      canvas.drawPath(heart, paint)
    }
    "stars", "sparkles" -> {
      listOf(
        Triple(rect.right - 150f, rect.bottom - 175f, 78f),
        Triple(rect.right - 270f, rect.bottom - 115f, 40f),
        Triple(rect.right - 92f, rect.bottom - 295f, 34f)
      ).forEach { (cx, cy, r) ->
        val star = Path().apply {
          moveTo(cx, cy - r)
          quadTo(cx + r * 0.12f, cy - r * 0.12f, cx + r, cy)
          quadTo(cx + r * 0.12f, cy + r * 0.12f, cx, cy + r)
          quadTo(cx - r * 0.12f, cy + r * 0.12f, cx - r, cy)
          quadTo(cx - r * 0.12f, cy - r * 0.12f, cx, cy - r)
          close()
        }
        canvas.drawPath(star, paint)
      }
    }
    else -> {
      val cx = rect.right - 115f
      val cy = rect.bottom - 140f
      val r = 215f
      for (i in 0 until 7) {
        val angle = (i * (2.0 * kotlin.math.PI / 7.0)).toFloat()
        canvas.drawCircle(
          cx + kotlin.math.cos(angle) * r * 0.52f,
          cy + kotlin.math.sin(angle) * r * 0.52f,
          r * 0.34f,
          paint
        )
      }
      canvas.drawCircle(cx, cy, r * 0.16f, paint)
    }
  }
}

