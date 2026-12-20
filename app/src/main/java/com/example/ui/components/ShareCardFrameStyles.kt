package com.example.ui.components

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.data.RichSpanData

enum class ShareCardFrameStyle(val id: String, val label: String) {
  CLASSIC_INSET("classic", "Classic Inset"),
  CLEAN_INSET("clean_inset", "Clean Inset"),
  DOUBLE_LINE("double", "Double Line"),
  TILTED_LAYERED("tilted", "Tilted Layered Card"),
  MAGAZINE_PULL_QUOTE("magazine_quote", "Magazine Pull-Quote"),
  MINIMALIST_BOOKMARK("bookmark", "Minimalist Bookmark"),
  SOFT_FLOATING_SHEET("floating_sheet", "Soft Floating Sheet"),
  BOTANICAL_CORNER("botanical", "Botanical Corner Frame"),
  TYPOGRAPHY_POSTER("typography_poster", "Typography Poster"),
  SPLIT_ACCENT("split_accent", "Split Accent Card"),
  GALLERY_MATTE("gallery_matte", "Gallery Matte")
}

enum class ShareCardTextContrast(val id: String, val label: String) {
  AUTO("auto", "Auto"),
  LIGHT("light", "Light"),
  DARK("dark", "Dark")
}

enum class ShareCardHandlePosition(val id: String, val label: String) {
  BOTTOM_RIGHT("bottom_right", "Bottom-Right"),
  BOTTOM_CENTER("bottom_center", "Bottom-Center"),
  BOTTOM_LEFT("bottom_left", "Bottom-Left"),
  TOP_RIGHT("top_right", "Top-Right");

  fun next(): ShareCardHandlePosition {
    val all = entries
    return all[(ordinal + 1) % all.size]
  }
}

enum class ShareCardHandleSize(val id: String, val label: String) {
  REGULAR("regular", "Regular"),
  COMPACT("compact", "Compact");

  fun next(): ShareCardHandleSize = if (this == REGULAR) COMPACT else REGULAR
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
