package com.example.ui.components

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.graphics.ColorUtils
import com.example.data.RichSpanData

enum class ShareCardFrameStyle(val id: String, val label: String) {
  CLASSIC_INSET("classic", "Classic Inset"),
  DOUBLE_LINE("double", "Double Line"),
  MINIMAL("minimal", "Minimal"),
  EDITORIAL("editorial", "Editorial"),
  CORNER_FRAME("corner", "Corner Frame")
}

data class RichExcerptResult(
  val text: String,
  val spans: List<RichSpanData>
)

/**
 * Extracts note or selected passage text while keeping RichSpanData character offsets aligned.
 */
fun extractRichExcerpt(
  bodyText: String,
  richSpans: List<RichSpanData>,
  checklistLines: List<String>,
  selectedPassage: String?,
  maxWords: Int = 140
): RichExcerptResult {
  if (!selectedPassage.isNullOrBlank()) {
    val trimmed = selectedPassage.trim()
    val matchStart = bodyText.indexOf(trimmed)
    val mappedSpans = if (matchStart >= 0) {
      val matchEnd = matchStart + trimmed.length
      richSpans.mapNotNull { sp ->
        val s = (sp.start - matchStart).coerceIn(0, trimmed.length)
        val e = (sp.end - matchStart).coerceIn(0, trimmed.length)
        if (e > s) RichSpanData(s, e, sp.style) else null
      }
    } else {
      emptyList()
    }
    return RichExcerptResult(trimmed, mappedSpans)
  }

  val leadingTrim = bodyText.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) 0 else it }
  val trimmedBody = bodyText.trim()
  val shiftedBodySpans = richSpans.mapNotNull { sp ->
    val s = (sp.start - leadingTrim).coerceIn(0, trimmedBody.length)
    val e = (sp.end - leadingTrim).coerceIn(0, trimmedBody.length)
    if (e > s) RichSpanData(s, e, sp.style) else null
  }

  val combined = buildString {
    if (trimmedBody.isNotBlank()) append(trimmedBody)
    if (checklistLines.isNotEmpty()) {
      if (isNotEmpty()) append("\n")
      append(checklistLines.joinToString("\n"))
    }
  }.trim()
  if (combined.isBlank()) return RichExcerptResult("", emptyList())

  val words = combined.split(Regex("\\s+")).filter { it.isNotEmpty() }
  if (words.size <= maxWords) {
    return RichExcerptResult(combined, shiftedBodySpans)
  }

  var count = 0
  val out = StringBuilder()
  val tokens = Regex("\\S+|\\s+").findAll(combined)
  for (m in tokens) {
    val tok = m.value
    if (tok.isBlank()) {
      if (count > 0 && count < maxWords) out.append(tok)
    } else {
      if (count >= maxWords) break
      out.append(tok)
      count++
    }
  }
  val cut = out.toString().trimEnd('.', ',', ';', ':', ' ')
  val finalStr = "$cut…"
  val clippedSpans = shiftedBodySpans.mapNotNull { sp ->
    val s = sp.start.coerceIn(0, cut.length)
    val e = sp.end.coerceIn(0, cut.length)
    if (e > s) RichSpanData(s, e, sp.style) else null
  }
  return RichExcerptResult(finalStr, clippedSpans)
}

fun buildShareCardAnnotatedString(
  text: String,
  spans: List<RichSpanData>,
  showClosingQuote: Boolean,
  highlightBg: Color,
  mutedColor: Color,
  isDarkTheme: Boolean = false
): AnnotatedString = buildAnnotatedString {
  val base = text.ifBlank { "Empty note" }
  append(base)
  val len = base.length
  if (text.isNotBlank()) {
    for (sp in spans) {
      val s = sp.start.coerceIn(0, len)
      val e = sp.end.coerceIn(0, len)
      if (e <= s) continue
      when {
        sp.style == RichStyle.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, e)
        sp.style == RichStyle.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, e)
        sp.style == RichStyle.UNDERLINE -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), s, e)
        sp.style == RichStyle.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = mutedColor), s, e)
        RichStyle.isHighlightStyle(sp.style) -> {
          val fill = HighlightColorOption.resolveFillColor(sp.style, isDarkTheme, highlightBg)
          addStyle(SpanStyle(background = fill), s, e)
        }
      }
    }
    if (showClosingQuote) {
      append(" ”")
    }
  }
}

fun buildShareCardSpannable(
  text: String,
  spans: List<RichSpanData>,
  showClosingQuote: Boolean,
  highlightBgArgb: Int,
  mutedArgb: Int,
  isDarkTheme: Boolean = false
): SpannableStringBuilder {
  val clean = text.trim()
  val builder = SpannableStringBuilder(clean)
  val len = clean.length
  for (sp in spans) {
    val s = sp.start.coerceIn(0, len)
    val e = sp.end.coerceIn(0, len)
    if (e <= s) continue
    when {
      sp.style == RichStyle.BOLD -> builder.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      sp.style == RichStyle.ITALIC -> builder.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      sp.style == RichStyle.UNDERLINE -> builder.setSpan(UnderlineSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      sp.style == RichStyle.STRIKE -> {
        builder.setSpan(StrikethroughSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        builder.setSpan(ForegroundColorSpan(mutedArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
      RichStyle.isHighlightStyle(sp.style) -> {
        val fillArgb = HighlightColorOption.resolveArgb(sp.style, isDarkTheme, highlightBgArgb)
        builder.setSpan(BackgroundColorSpan(fillArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
    }
  }
  if (showClosingQuote && clean.isNotEmpty()) {
    builder.append(" ”")
  }
  return builder
}

/**
 * Crisp 0 KB vector inset border frame drawn inside the Compose 4:5 Share Card preview.
 */
fun Modifier.drawShareCardFrame(
  frameStyle: ShareCardFrameStyle,
  lineColor: Color,
  accentColor: Color
): Modifier = this.drawWithContent {
  drawContent()
  val w = size.width
  val h = size.height
  val pad = w * 0.048f
  val strokePx = (w * 0.0036f).coerceIn(1.2f, 3f)
  val primaryStroke = lineColor.copy(alpha = 0.28f)
  val softStroke = lineColor.copy(alpha = 0.16f)
  val accentStroke = accentColor.copy(alpha = 0.55f)

  when (frameStyle) {
    ShareCardFrameStyle.CLASSIC_INSET -> {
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
    ShareCardFrameStyle.MINIMAL -> {
      val lineYTop = pad * 1.15f
      val lineYBot = h - pad * 1.15f
      drawLine(primaryStroke, Offset(pad * 1.4f, lineYTop), Offset(w - pad * 1.4f, lineYTop), strokePx)
      drawLine(primaryStroke, Offset(pad * 1.4f, lineYBot), Offset(w - pad * 1.4f, lineYBot), strokePx)
    }
    ShareCardFrameStyle.EDITORIAL -> {
      val barX = pad * 1.15f
      drawLine(
        color = accentStroke,
        start = Offset(barX, pad * 1.4f),
        end = Offset(barX, h - pad * 1.4f),
        strokeWidth = strokePx * 2.4f,
        cap = StrokeCap.Round
      )
      drawRect(
        color = softStroke,
        topLeft = Offset(pad, pad),
        size = Size(w - pad * 2f, h - pad * 2f),
        style = Stroke(width = strokePx * 0.8f)
      )
    }
    ShareCardFrameStyle.CORNER_FRAME -> {
      val arm = w * 0.095f
      val sw = strokePx * 1.5f
      // Top-left
      drawLine(accentStroke, Offset(pad, pad), Offset(pad + arm, pad), sw, cap = StrokeCap.Round)
      drawLine(accentStroke, Offset(pad, pad), Offset(pad, pad + arm), sw, cap = StrokeCap.Round)
      // Top-right
      drawLine(accentStroke, Offset(w - pad, pad), Offset(w - pad - arm, pad), sw, cap = StrokeCap.Round)
      drawLine(accentStroke, Offset(w - pad, pad), Offset(w - pad, pad + arm), sw, cap = StrokeCap.Round)
      // Bottom-left
      drawLine(accentStroke, Offset(pad, h - pad), Offset(pad + arm, h - pad), sw, cap = StrokeCap.Round)
      drawLine(accentStroke, Offset(pad, h - pad), Offset(pad, h - pad - arm), sw, cap = StrokeCap.Round)
      // Bottom-right
      drawLine(accentStroke, Offset(w - pad, h - pad), Offset(w - pad - arm, h - pad), sw, cap = StrokeCap.Round)
      drawLine(accentStroke, Offset(w - pad, h - pad), Offset(w - pad, h - pad - arm), sw, cap = StrokeCap.Round)
    }
  }
}

/**
 * Matching Android Canvas renderer for 1080x1350 PNG export.
 */
fun drawShareCardFrameOnCanvas(
  canvas: Canvas,
  rect: RectF,
  frameStyle: ShareCardFrameStyle,
  inkArgb: Int,
  accentArgb: Int
) {
  val w = rect.width()
  val pad = w * 0.048f
  val strokeW = (w * 0.0032f).coerceIn(2.6f, 4.5f)
  val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 74)
    style = Paint.Style.STROKE
    strokeWidth = strokeW
    strokeCap = Paint.Cap.ROUND
  }
  val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(inkArgb, 42)
    style = Paint.Style.STROKE
    strokeWidth = strokeW * 0.85f
    strokeCap = Paint.Cap.ROUND
  }
  val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = ColorUtils.setAlphaComponent(accentArgb, 145)
    style = Paint.Style.STROKE
    strokeWidth = strokeW * 1.55f
    strokeCap = Paint.Cap.ROUND
  }

  when (frameStyle) {
    ShareCardFrameStyle.CLASSIC_INSET -> {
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
    ShareCardFrameStyle.MINIMAL -> {
      val topY = rect.top + pad * 1.15f
      val botY = rect.bottom - pad * 1.15f
      canvas.drawLine(rect.left + pad * 1.4f, topY, rect.right - pad * 1.4f, topY, primaryPaint)
      canvas.drawLine(rect.left + pad * 1.4f, botY, rect.right - pad * 1.4f, botY, primaryPaint)
    }
    ShareCardFrameStyle.EDITORIAL -> {
      accentPaint.strokeWidth = strokeW * 2.4f
      val barX = rect.left + pad * 1.15f
      canvas.drawLine(barX, rect.top + pad * 1.4f, barX, rect.bottom - pad * 1.4f, accentPaint)
      canvas.drawRect(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad, softPaint)
    }
    ShareCardFrameStyle.CORNER_FRAME -> {
      val arm = w * 0.095f
      val l = rect.left + pad
      val t = rect.top + pad
      val r = rect.right - pad
      val b = rect.bottom - pad
      canvas.drawLine(l, t, l + arm, t, accentPaint)
      canvas.drawLine(l, t, l, t + arm, accentPaint)
      canvas.drawLine(r, t, r - arm, t, accentPaint)
      canvas.drawLine(r, t, r, t + arm, accentPaint)
      canvas.drawLine(l, b, l + arm, b, accentPaint)
      canvas.drawLine(l, b, l, b - arm, accentPaint)
      canvas.drawLine(r, b, r - arm, b, accentPaint)
      canvas.drawLine(r, b, r, b - arm, accentPaint)
    }
  }
}
