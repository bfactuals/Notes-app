package com.example.data

/**
 * Ordered inline block inside a note body so text, images, and drawing boxes
 * interleave seamlessly and persist with full backward compatibility.
 */
sealed class NoteBodyBlock {
  abstract val id: Long

  data class TextBlock(
    override val id: Long,
    val text: String = "",
    val richSpans: List<RichSpanData> = emptyList(),
    val lineHeadings: Map<Int, Int> = emptyMap()
  ) : NoteBodyBlock()

  data class ImageBlock(
    override val id: Long,
    val imagePath: String,
    val heightDp: Float = 190f
  ) : NoteBodyBlock()

  data class DrawBlock(
    override val id: Long,
    val strokes: List<DoodleStrokeData> = emptyList(),
    val heightDp: Float = 180f,
    val widthFraction: Float = 1f,
    val aspectRatio: Float = 0f,
    val isFrameless: Boolean = false
  ) : NoteBodyBlock()

  data class VoiceBlock(
    override val id: Long,
    val voiceNote: VoiceNoteData
  ) : NoteBodyBlock()

  data class CodeBlock(
    override val id: Long,
    val codeBlock: CodeBlockData
  ) : NoteBodyBlock()

  data class ScratchBlock(
    override val id: Long,
    val scratchCard: ScratchCardData
  ) : NoteBodyBlock()
}

object NoteBodyBlockOps {

  fun paragraphEndOffset(text: String, cursor: Int): Int {
    val safeCursor = cursor.coerceIn(0, text.length)
    val nextNewline = text.indexOf('\n', startIndex = safeCursor)
    return if (nextNewline >= 0) nextNewline else text.length
  }

  fun splitTextBlockAtCursor(
    block: NoteBodyBlock.TextBlock,
    cursor: Int,
    afterId: Long
  ): Pair<NoteBodyBlock.TextBlock, NoteBodyBlock.TextBlock> {
    val safeCursor = cursor.coerceIn(0, block.text.length)
    val beforeText = block.text.substring(0, safeCursor)
    val rawAfterText = block.text.substring(safeCursor)
    // If the split occurred right before a single leading newline, drop that extra blank line in afterText
    val trimLeadingNewline = rawAfterText.startsWith("\n") && beforeText.isNotEmpty()
    val afterOffset = if (trimLeadingNewline) safeCursor + 1 else safeCursor
    val afterText = block.text.substring(afterOffset)

    val beforeSpans = mutableListOf<RichSpanData>()
    val afterSpans = mutableListOf<RichSpanData>()
    block.richSpans.forEach { sp ->
      if (sp.end <= safeCursor) {
        beforeSpans.add(sp)
      } else if (sp.start >= afterOffset) {
        afterSpans.add(sp.copy(start = sp.start - afterOffset, end = sp.end - afterOffset))
      } else {
        if (sp.start < safeCursor) {
          beforeSpans.add(sp.copy(end = safeCursor))
        }
        if (sp.end > afterOffset) {
          afterSpans.add(sp.copy(start = 0, end = sp.end - afterOffset))
        }
      }
    }

    val beforeNewlines = beforeText.count { it == '\n' }
    val afterStartLine = if (trimLeadingNewline) beforeNewlines + 1 else beforeNewlines
    val beforeHeadings = mutableMapOf<Int, Int>()
    val afterHeadings = mutableMapOf<Int, Int>()
    block.lineHeadings.forEach { (lineIdx, level) ->
      if (lineIdx < beforeNewlines) {
        beforeHeadings[lineIdx] = level
      } else if (lineIdx == beforeNewlines) {
        if (beforeText.substringAfterLast('\n', beforeText).isNotEmpty()) {
          beforeHeadings[lineIdx] = level
        }
        if (!trimLeadingNewline && afterText.isNotEmpty()) {
          afterHeadings[0] = level
        }
      } else if (lineIdx >= afterStartLine) {
        afterHeadings[lineIdx - afterStartLine] = level
      }
    }

    val first = block.copy(
      text = beforeText,
      richSpans = beforeSpans,
      lineHeadings = beforeHeadings
    )
    val second = NoteBodyBlock.TextBlock(
      id = afterId,
      text = afterText,
      richSpans = afterSpans,
      lineHeadings = afterHeadings
    )
    return first to second
  }

  fun mergeAdjacentTextBlocks(blocks: List<NoteBodyBlock>): List<NoteBodyBlock> {
    if (blocks.size <= 1) return blocks
    val result = mutableListOf<NoteBodyBlock>()
    blocks.forEach { block ->
      val prev = result.lastOrNull()
      if (prev is NoteBodyBlock.TextBlock && block is NoteBodyBlock.TextBlock) {
        result[result.lastIndex] = mergeTwoTextBlocks(prev, block)
      } else {
        result.add(block)
      }
    }
    return result
  }

  private fun mergeTwoTextBlocks(
    first: NoteBodyBlock.TextBlock,
    second: NoteBodyBlock.TextBlock
  ): NoteBodyBlock.TextBlock {
    if (first.text.isEmpty()) {
      return second.copy(id = first.id)
    }
    if (second.text.isEmpty()) {
      return first
    }
    val separator = "\n"
    val offset = first.text.length + separator.length
    val firstLineCount = first.text.count { it == '\n' } + 1
    val mergedSpans = first.richSpans + second.richSpans.map { sp ->
      sp.copy(start = sp.start + offset, end = sp.end + offset)
    }
    val mergedHeadings = first.lineHeadings.toMutableMap()
    second.lineHeadings.forEach { (lineIdx, level) ->
      mergedHeadings[lineIdx + firstLineCount] = level
    }
    return first.copy(
      text = first.text + separator + second.text,
      richSpans = mergedSpans,
      lineHeadings = mergedHeadings
    )
  }

  fun ensureTrailingTextBlock(
    blocks: List<NoteBodyBlock>,
    nextId: () -> Long
  ): List<NoteBodyBlock> {
    if (blocks.isEmpty()) {
      return listOf(NoteBodyBlock.TextBlock(id = nextId()))
    }
    return if (blocks.last() is NoteBodyBlock.TextBlock) {
      blocks
    } else {
      blocks + NoteBodyBlock.TextBlock(id = nextId())
    }
  }

  fun combinedPlainText(blocks: List<NoteBodyBlock>): String {
    return blocks
      .filterIsInstance<NoteBodyBlock.TextBlock>()
      .map { it.text }
      .filter { it.isNotEmpty() }
      .joinToString("\n")
  }

  fun orderedImagePaths(blocks: List<NoteBodyBlock>): List<String> {
    return blocks
      .filterIsInstance<NoteBodyBlock.ImageBlock>()
      .map { it.imagePath }
  }
}
