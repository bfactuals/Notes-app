package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteBodyBlock
import kotlin.math.min

data class WordDiffSpan(
  val start: Int,
  val end: Int,
  val currentWord: String,
  val originalWord: String?
)

private data class WordToken(
  val word: String,
  val start: Int,
  val end: Int
)

private val DIFF_WORD_REGEX = Regex("[\\p{L}\\p{N}]+(?:['’._-][\\p{L}\\p{N}]+)*")

object WordDiffHelper {

  /**
   * Computes changed or added words in [currentText] compared to [signedText],
   * returning exact character ranges in [currentText] paired with the replaced original word (or null if newly added).
   */
  fun computeModifiedWordSpans(signedText: String, currentText: String): List<WordDiffSpan> {
    if (currentText.isEmpty() || signedText == currentText) return emptyList()
    val oldTokens = tokenize(signedText)
    val newTokens = tokenize(currentText)
    if (newTokens.isEmpty()) return emptyList()
    if (oldTokens.isEmpty()) {
      return newTokens.map { WordDiffSpan(it.start, it.end, it.word, originalWord = null) }
    }

    var prefix = 0
    val minSize = min(oldTokens.size, newTokens.size)
    while (prefix < minSize && oldTokens[prefix].word == newTokens[prefix].word) {
      prefix++
    }
    var suffix = 0
    while (
      suffix < (minSize - prefix) &&
      oldTokens[oldTokens.size - 1 - suffix].word == newTokens[newTokens.size - 1 - suffix].word
    ) {
      suffix++
    }

    val oldMid = oldTokens.subList(prefix, oldTokens.size - suffix)
    val newMid = newTokens.subList(prefix, newTokens.size - suffix)
    if (newMid.isEmpty()) return emptyList()
    if (oldMid.isEmpty()) {
      return newMid.map { WordDiffSpan(it.start, it.end, it.word, originalWord = null) }
    }

    // Fallback for huge edits to keep UI thread strictly <1ms
    if (oldMid.size * newMid.size > 40_000) {
      val joinedOld = oldMid.take(6).joinToString(" ") { it.word } + if (oldMid.size > 6) "…" else ""
      return newMid.mapIndexed { idx, tok ->
        WordDiffSpan(tok.start, tok.end, tok.word, originalWord = if (idx == 0) joinedOld else null)
      }
    }

    val m = oldMid.size
    val n = newMid.size
    val dp = Array(m + 1) { IntArray(n + 1) }
    for (i in m - 1 downTo 0) {
      for (j in n - 1 downTo 0) {
        dp[i][j] = if (oldMid[i].word == newMid[j].word) {
          dp[i + 1][j + 1] + 1
        } else {
          maxOf(dp[i + 1][j], dp[i][j + 1])
        }
      }
    }

    val anchors = mutableListOf<Pair<Int, Int>>()
    var i = 0
    var j = 0
    while (i < m && j < n) {
      when {
        oldMid[i].word == newMid[j].word -> {
          anchors.add(i to j)
          i++
          j++
        }
        dp[i + 1][j] >= dp[i][j + 1] -> i++
        else -> j++
      }
    }
    anchors.add(m to n)

    val result = mutableListOf<WordDiffSpan>()
    var prevOld = -1
    var prevNew = -1
    for ((nextOld, nextNew) in anchors) {
      val oldGap = oldMid.subList(prevOld + 1, nextOld)
      val newGap = newMid.subList(prevNew + 1, nextNew)
      if (newGap.isNotEmpty()) {
        for (k in newGap.indices) {
          val tok = newGap[k]
          val orig = when {
            oldGap.isEmpty() -> null
            newGap.size == 1 -> oldGap.joinToString(" ") { it.word }
            k < oldGap.size -> oldGap[k].word
            else -> null
          }
          result.add(WordDiffSpan(tok.start, tok.end, tok.word, orig))
        }
      }
      prevOld = nextOld
      prevNew = nextNew
    }
    return result
  }

  /**
   * Maps combined-body [WordDiffSpan]s onto individual [NoteBodyBlock.TextBlock] ids with local offsets.
   */
  fun mapCombinedSpansToBlocks(
    signedBody: String,
    bodyBlocks: List<NoteBodyBlock>
  ): Map<Long, List<WordDiffSpan>> {
    val textBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>()
    if (textBlocks.isEmpty()) return emptyMap()
    val combined = textBlocks.map { it.text }.filter { it.isNotEmpty() }.joinToString("\n")
    val spans = computeModifiedWordSpans(signedBody, combined)
    if (spans.isEmpty()) return emptyMap()

    val mapped = mutableMapOf<Long, MutableList<WordDiffSpan>>()
    var cursor = 0
    for (tb in textBlocks) {
      if (tb.text.isEmpty()) continue
      if (cursor > 0) cursor += 1 // "\n" separator used by NoteBodyBlockOps.combinedPlainText
      val blockStart = cursor
      val blockEnd = cursor + tb.text.length
      for (sp in spans) {
        if (sp.start >= blockStart && sp.end <= blockEnd) {
          mapped.getOrPut(tb.id) { mutableListOf() }.add(
            sp.copy(start = sp.start - blockStart, end = sp.end - blockStart)
          )
        }
      }
      cursor = blockEnd
    }
    return mapped
  }

  private fun tokenize(text: String): List<WordToken> {
    if (text.isEmpty()) return emptyList()
    return DIFF_WORD_REGEX.findAll(text).map { m ->
      WordToken(word = m.value, start = m.range.first, end = m.range.last + 1)
    }.toList()
  }
}

data class ActiveWordDiffAnchor(
  val blockId: Long,
  val span: WordDiffSpan,
  val windowX: Int,
  val windowY: Int,
  val lineHeightPx: Int
)

@androidx.compose.runtime.Composable
fun WordDiffFloatingPopover(
  anchor: ActiveWordDiffAnchor,
  onDismiss: () -> Unit
) {
  val colors = com.example.ui.theme.VeilThemeTokens.colors
  val density = androidx.compose.ui.platform.LocalDensity.current
  val marginPx = with(density) { 12.dp.roundToPx() }
  val gapPx = with(density) { 8.dp.roundToPx() }
  val borderColor = com.example.ui.theme.DoodleOrange.copy(alpha = 0.45f)
  val pillBg = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF232530) else androidx.compose.ui.graphics.Color(0xFFFFFBF5)
  val textColor = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFFF6F6FA) else androidx.compose.ui.graphics.Color(0xFF1D1E26)

  val provider = androidx.compose.runtime.remember(anchor, marginPx, gapPx) {
    object : androidx.compose.ui.window.PopupPositionProvider {
      override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize
      ): androidx.compose.ui.unit.IntOffset {
        val x = (anchor.windowX - popupContentSize.width / 2)
          .coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))
        val aboveY = anchor.windowY - popupContentSize.height - gapPx
        val y = if (aboveY >= marginPx) {
          aboveY
        } else {
          (anchor.windowY + anchor.lineHeightPx + gapPx)
            .coerceAtMost((windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))
        }
        return androidx.compose.ui.unit.IntOffset(x, y)
      }
    }
  }

  androidx.compose.ui.window.Popup(
    popupPositionProvider = provider,
    onDismissRequest = onDismiss,
    properties = androidx.compose.ui.window.PopupProperties(
      focusable = false,
      dismissOnBackPress = true,
      dismissOnClickOutside = true
    )
  ) {
    androidx.compose.foundation.layout.Row(
      modifier = androidx.compose.ui.Modifier
        .shadow(10.dp, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
        .background(pillBg)
        .border(1.dp, borderColor, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
        .clickable(onClick = onDismiss)
        .padding(horizontal = 12.dp, vertical = 7.dp)
        .testTag("word_diff_floating_popover"),
      verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
      horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
    ) {
      androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
          .size(7.dp)
          .clip(androidx.compose.foundation.shape.CircleShape)
          .background(com.example.ui.theme.DoodleOrange)
      )
      val labelText = if (!anchor.span.originalWord.isNullOrBlank()) {
        "Was: \"${anchor.span.originalWord}\""
      } else {
        "Added after signing"
      }
      androidx.compose.material3.Text(
        text = labelText,
        style = com.example.ui.theme.VeilTextStyles.labelChip.copy(
          fontSize = 12.5.sp,
          fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
        ),
        color = textColor,
        maxLines = 2
      )
    }
  }
}
