package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.StyleSpan
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChecklistItemData
import com.example.data.NoteBodyBlock
import com.example.data.NoteSignatureData
import com.example.data.RichSpanData
import com.example.data.VeilPreferences
import com.example.ui.components.DetectedUrl
import com.example.ui.components.RichStyle
import com.example.ui.components.WordDiffSpan

sealed class ReadPageElement {
  data class TextSlice(
    val blockId: Long,
    val text: String,
    val richSpans: List<RichSpanData>,
    val lineHeadings: Map<Int, Int>,
    val diffSpans: List<WordDiffSpan>,
    val isFirstTextSlice: Boolean
  ) : ReadPageElement()

  data class MediaBlock(val block: NoteBodyBlock) : ReadPageElement()
  data class ChecklistSection(val items: List<ChecklistItemData>) : ReadPageElement()
  data class SignatureSection(val signature: NoteSignatureData) : ReadPageElement()
  data class LinksSection(val urls: List<DetectedUrl>) : ReadPageElement()
  data object EmptyNoteFallback : ReadPageElement()
}

data class ReadModePage(
  val showHeader: Boolean,
  val elements: List<ReadPageElement>
)

/**
 * Dynamically splits note content into screen-sized virtual pages using Android StaticLayout
 * based on the live viewport dimensions, padding, and typography scale. Strictly read-only.
 */
object ReadModePaginationHelper {

  fun paginate(
    title: String,
    bodyBlocks: List<NoteBodyBlock>,
    showChecklist: Boolean,
    checklistItems: List<ChecklistItemData>,
    hasMusicCard: Boolean,
    hasMetaChips: Boolean,
    isReceivedNote: Boolean,
    signature: NoteSignatureData?,
    detectedUrls: List<DetectedUrl>,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    density: Density,
    fontScale: Float,
    fontStyleName: String,
    inlineDiffMap: Map<Long, List<WordDiffSpan>>
  ): List<ReadModePage> {
    val contentWidthPx = with(density) { (viewportWidthDp - 40f).coerceAtLeast(120f).dp.toPx() }.toInt()
    val pageUsableHeightPx = with(density) { (viewportHeightDp - 34f).coerceAtLeast(140f).dp.toPx() }

    val baseTypeface = when (VeilPreferences.normalizeFontStyle(fontStyleName)) {
      VeilPreferences.FONT_STYLE_SERIF -> Typeface.SERIF
      VeilPreferences.FONT_STYLE_MONO -> Typeface.MONOSPACE
      else -> Typeface.SANS_SERIF
    }

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = with(density) { (26f * fontScale).sp.toPx() }
      typeface = Typeface.create(baseTypeface, Typeface.BOLD)
    }
    val titleLinePx = with(density) { (32f * fontScale).sp.toPx() }
    val titleNaturalPx = (titlePaint.fontMetricsInt.descent - titlePaint.fontMetricsInt.ascent)
      .toFloat()
      .coerceAtLeast(titlePaint.textSize)
    val titleSpacingMult = (titleLinePx / titleNaturalPx).coerceIn(1.1f, 1.4f)

    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = with(density) { (16f * fontScale).sp.toPx() }
      typeface = Typeface.create(baseTypeface, Typeface.NORMAL)
    }
    val bodyLinePx = with(density) { (25.6f * fontScale).sp.toPx() }
    val bodyNaturalPx = (bodyPaint.fontMetricsInt.descent - bodyPaint.fontMetricsInt.ascent)
      .toFloat()
      .coerceAtLeast(bodyPaint.textSize)
    val bodySpacingMult = (bodyLinePx / bodyNaturalPx).coerceIn(1.22f, 1.50f)

    val h1Px = with(density) { (24f * fontScale).sp.toPx() }.toInt()
    val h2Px = with(density) { (20f * fontScale).sp.toPx() }.toInt()
    val blockVerticalPadPx = with(density) { 8.dp.toPx() }
    val mediaGapPx = with(density) { 22.dp.toPx() }

    var headerHeightPx = 0f
    if (title.isNotBlank()) {
      val tl = StaticLayout.Builder
        .obtain(title, 0, title.length, titlePaint, contentWidthPx)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, titleSpacingMult)
        .setIncludePad(false)
        .build()
      headerHeightPx += tl.height.toFloat()
    }
    if (isReceivedNote) {
      headerHeightPx += with(density) { 24.dp.toPx() }
    }
    headerHeightPx += with(density) { 14.dp.toPx() }
    if (hasMetaChips) {
      headerHeightPx += with(density) { 44.dp.toPx() }
    }
    if (hasMusicCard) {
      headerHeightPx += with(density) { 84.dp.toPx() }
    }

    val pages = mutableListOf<ReadModePage>()
    var currentElements = mutableListOf<ReadPageElement>()
    var currentShowHeader = true
    var remainingH = (pageUsableHeightPx - headerHeightPx).coerceAtLeast(with(density) { 80.dp.toPx() })

    fun startFreshPage() {
      pages.add(ReadModePage(showHeader = currentShowHeader, elements = currentElements))
      currentElements = mutableListOf()
      currentShowHeader = false
      remainingH = pageUsableHeightPx
    }

    if (showChecklist && checklistItems.isNotEmpty()) {
      val estH = with(density) { (checklistItems.size * 44f + 22f).dp.toPx() }
        .coerceAtMost(pageUsableHeightPx)
      if (estH > remainingH && currentElements.isNotEmpty()) {
        startFreshPage()
      }
      currentElements.add(ReadPageElement.ChecklistSection(checklistItems))
      remainingH = (remainingH - estH).coerceAtLeast(0f)
    }

    var emittedFirstTextSlice = false
    val hasAnyContentOutsideHeader = title.isNotBlank() ||
      (showChecklist && checklistItems.isNotEmpty()) ||
      bodyBlocks.any { block ->
        when (block) {
          is NoteBodyBlock.TextBlock -> block.text.isNotEmpty()
          else -> true
        }
      }

    for (block in bodyBlocks) {
      when (block) {
        is NoteBodyBlock.TextBlock -> {
          if (block.text.isEmpty()) continue
          val spannable = buildMeasureSpannable(block.text, block.richSpans, block.lineHeadings, h1Px, h2Px)
          val layout = StaticLayout.Builder
            .obtain(spannable, 0, spannable.length, bodyPaint, contentWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, bodySpacingMult)
            .setIncludePad(false)
            .build()

          val blockDiffs = inlineDiffMap[block.id].orEmpty()
          var sliceStartLine = 0
          while (sliceStartLine < layout.lineCount) {
            val rawSliceTop = layout.getLineTop(sliceStartLine).toFloat()
            val firstLineH = (layout.getLineBottom(sliceStartLine) - rawSliceTop) + blockVerticalPadPx

            if (firstLineH > remainingH && (currentElements.isNotEmpty() || currentShowHeader)) {
              startFreshPage()
            }

            val availForText = (remainingH - blockVerticalPadPx).coerceAtLeast(firstLineH)
            var sliceEndLine = sliceStartLine
            while (sliceEndLine + 1 < layout.lineCount) {
              val candidateBottom = layout.getLineBottom(sliceEndLine + 1).toFloat()
              if (candidateBottom - rawSliceTop <= availForText) {
                sliceEndLine++
              } else {
                break
              }
            }

            val sliceStartChar = layout.getLineStart(sliceStartLine).coerceIn(0, block.text.length)
            val rawEndChar = layout.getLineEnd(sliceEndLine).coerceIn(sliceStartChar, block.text.length)
            val rawSub = block.text.substring(sliceStartChar, rawEndChar).trimEnd('\n')
            val leadingTrim = if (currentElements.isEmpty()) {
              rawSub.indexOfFirst { it != '\n' }.let { if (it < 0) rawSub.length else it }
            } else {
              0
            }
            val sliceText = rawSub.substring(leadingTrim)

            if (sliceText.isNotEmpty()) {
              val effStart = sliceStartChar + leadingTrim
              val effEnd = effStart + sliceText.length
              val mappedSpans = remapRichSpans(block.richSpans, effStart, effEnd)
              val linesBefore = block.text.substring(0, effStart).count { it == '\n' }
              val sliceLineCount = sliceText.count { it == '\n' } + 1
              val mappedHeadings = remapHeadings(block.lineHeadings, linesBefore, sliceLineCount)
              val mappedDiffs = remapDiffSpans(blockDiffs, effStart, effEnd)

              currentElements.add(
                ReadPageElement.TextSlice(
                  blockId = block.id,
                  text = sliceText,
                  richSpans = mappedSpans,
                  lineHeadings = mappedHeadings,
                  diffSpans = mappedDiffs,
                  isFirstTextSlice = !emittedFirstTextSlice
                )
              )
              emittedFirstTextSlice = true
              val consumedH = (layout.getLineBottom(sliceEndLine) - rawSliceTop) + blockVerticalPadPx
              remainingH = (remainingH - consumedH).coerceAtLeast(0f)
            }

            sliceStartLine = sliceEndLine + 1
            if (sliceStartLine < layout.lineCount) {
              startFreshPage()
            }
          }
        }

        else -> {
          val estH = estimateMediaBlockHeightPx(block, contentWidthPx, bodyPaint, mediaGapPx, density)
            .coerceAtMost(pageUsableHeightPx)
          if (estH > remainingH && (currentElements.isNotEmpty() || currentShowHeader)) {
            startFreshPage()
          }
          currentElements.add(ReadPageElement.MediaBlock(block))
          remainingH = (remainingH - estH).coerceAtLeast(0f)
        }
      }
    }

    if (signature != null) {
      val sigH = with(density) { 96.dp.toPx() }
      if (sigH > remainingH && (currentElements.isNotEmpty() || currentShowHeader)) {
        startFreshPage()
      }
      currentElements.add(ReadPageElement.SignatureSection(signature))
      remainingH = (remainingH - sigH).coerceAtLeast(0f)
    }

    if (detectedUrls.isNotEmpty()) {
      val linksH = with(density) { (44f + detectedUrls.size * 44f).coerceAtMost(220f).dp.toPx() }
      if (linksH > remainingH && (currentElements.isNotEmpty() || currentShowHeader)) {
        startFreshPage()
      }
      currentElements.add(ReadPageElement.LinksSection(detectedUrls))
    }

    if (!hasAnyContentOutsideHeader && currentElements.isEmpty()) {
      currentElements.add(ReadPageElement.EmptyNoteFallback)
    }

    if (currentElements.isNotEmpty() || pages.isEmpty()) {
      pages.add(ReadModePage(showHeader = currentShowHeader, elements = currentElements))
    }

    return pages
  }

  private fun buildMeasureSpannable(
    text: String,
    spans: List<RichSpanData>,
    lineHeadings: Map<Int, Int>,
    h1Px: Int,
    h2Px: Int
  ): SpannableStringBuilder {
    val builder = SpannableStringBuilder(text)
    val len = text.length
    if (lineHeadings.isNotEmpty() && len > 0) {
      var lineIdx = 0
      var lineStart = 0
      for (line in text.split("\n")) {
        val lineEnd = (lineStart + line.length).coerceAtMost(len)
        if (lineEnd > lineStart) {
          when (lineHeadings[lineIdx]) {
            1 -> {
              builder.setSpan(AbsoluteSizeSpan(h1Px, false), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
              builder.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            2 -> {
              builder.setSpan(AbsoluteSizeSpan(h2Px, false), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
              builder.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
          }
        }
        lineStart = lineEnd + 1
        lineIdx++
      }
    }
    for (sp in spans) {
      val s = sp.start.coerceIn(0, len)
      val e = sp.end.coerceIn(0, len)
      if (e <= s) continue
      when (sp.style) {
        RichStyle.BOLD -> builder.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        RichStyle.ITALIC -> builder.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
    }
    return builder
  }

  private fun remapRichSpans(spans: List<RichSpanData>, start: Int, end: Int): List<RichSpanData> {
    if (spans.isEmpty() || end <= start) return emptyList()
    return spans.mapNotNull { sp ->
      val s = maxOf(sp.start, start) - start
      val e = minOf(sp.end, end) - start
      if (e > s) sp.copy(start = s, end = e) else null
    }
  }

  private fun remapHeadings(
    headings: Map<Int, Int>,
    linesBefore: Int,
    sliceLineCount: Int
  ): Map<Int, Int> {
    if (headings.isEmpty()) return emptyMap()
    val out = mutableMapOf<Int, Int>()
    headings.forEach { (idx, level) ->
      val shifted = idx - linesBefore
      if (shifted in 0 until sliceLineCount) {
        out[shifted] = level
      }
    }
    return out
  }

  private fun remapDiffSpans(diffs: List<WordDiffSpan>, start: Int, end: Int): List<WordDiffSpan> {
    if (diffs.isEmpty() || end <= start) return emptyList()
    return diffs.mapNotNull { sp ->
      val s = maxOf(sp.start, start) - start
      val e = minOf(sp.end, end) - start
      if (e > s) sp.copy(start = s, end = e) else null
    }
  }

  private fun estimateMediaBlockHeightPx(
    block: NoteBodyBlock,
    contentWidthPx: Int,
    bodyPaint: TextPaint,
    gapPx: Float,
    density: Density
  ): Float = when (block) {
    is NoteBodyBlock.ImageBlock -> with(density) { block.heightDp.dp.toPx() } + gapPx
    is NoteBodyBlock.DrawBlock -> with(density) { block.heightDp.dp.toPx() } + gapPx
    is NoteBodyBlock.VoiceBlock -> with(density) { 80.dp.toPx() }
    is NoteBodyBlock.ScratchBlock -> with(density) { 172.dp.toPx() }
    is NoteBodyBlock.CodeBlock -> {
      val txt = block.codeBlock.text
      val cl = StaticLayout.Builder
        .obtain(txt, 0, txt.length, bodyPaint, (contentWidthPx - 32).coerceAtLeast(100))
        .build()
      cl.height.toFloat() + with(density) { 64.dp.toPx() }
    }
    is NoteBodyBlock.TextBlock -> 0f
  }
}
