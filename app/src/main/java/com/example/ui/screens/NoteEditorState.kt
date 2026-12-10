package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.DoodleBlockData
import com.example.data.DoodleStrokeData
import com.example.data.NoteBodyBlock
import com.example.data.NoteBodyBlockOps
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.NoteVersionSnapshot
import com.example.data.RichSpanData
import com.example.data.SavedLinkData
import com.example.data.toSavedLinkData
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.migrateLegacyMarkdownIfNeeded
import com.example.ui.components.stripDoodleMarkers
import com.example.viewmodel.*
import java.io.File

class NoteEditorState(
  val noteId: Long,
  val initialMode: String,
  val viewModel: VeilViewModel
) {
  private var nextBlockIdCounter = 2L
  fun allocateBlockId(): Long = nextBlockIdCounter++

  var note by mutableStateOf<NoteEntity?>(null)
  var effectiveNoteId by mutableLongStateOf(noteId)
  var title by mutableStateOf("")

  // Interleaved inline body blocks (TextBlock, ImageBlock, DrawBlock)
  var bodyBlocks by mutableStateOf<List<NoteBodyBlock>>(listOf(NoteBodyBlock.TextBlock(id = 1L)))
  var textFieldValues by mutableStateOf<Map<Long, TextFieldValue>>(mapOf(1L to TextFieldValue("")))
  var activeTextBlockId by mutableLongStateOf(1L)
  var pendingFocusTextBlockId by mutableStateOf<Long?>(null)

  // Active text block mirrors for formatting controller / undo-redo / top bar
  var contentField by mutableStateOf(TextFieldValue(""))
  var richSpans by mutableStateOf<List<RichSpanData>>(emptyList())
  var lineHeadings by mutableStateOf<Map<Int, Int>>(emptyMap())
  var pendingInlineStyles by mutableStateOf<Set<String>>(emptySet())
  var lastNonEmptySelection by mutableStateOf(TextRange.Zero)
  var lastNonEmptySelectionMs by mutableLongStateOf(0L)
  var isBodyFocused by mutableStateOf(false)

  var expiresAt by mutableLongStateOf(0L)
  var nowTick by mutableLongStateOf(System.currentTimeMillis())
  var codeBlocks by mutableStateOf<List<CodeBlockData>>(emptyList())
  var versionHistory by mutableStateOf<List<NoteVersionSnapshot>>(emptyList())
  var showVersionHistoryDialog by mutableStateOf(false)
  var isPinnedNotification by mutableStateOf(false)
  var isBiometricLocked by mutableStateOf(false)
  var savedLink by mutableStateOf<SavedLinkData?>(null)

  var textUndoStack by mutableStateOf<List<TextHistorySnapshot>>(emptyList())
  var textRedoStack by mutableStateOf<List<TextHistorySnapshot>>(emptyList())
  var lastUndoPushTime by mutableLongStateOf(0L)

  var isReadOnlyMode by mutableStateOf(false)
  var color by mutableStateOf("plain")
  var backgroundPattern by mutableStateOf("none")
  var isPinned by mutableStateOf(false)
  var isHidden by mutableStateOf(false)
  var assignedLabels by mutableStateOf<Set<String>>(emptySet())
  var reminderTime by mutableLongStateOf(0L)

  var imagePaths by mutableStateOf<List<String>>(emptyList())
  var imageFitModes by mutableStateOf<Set<String>>(emptySet())
  var imageCropBiases by mutableStateOf<Map<String, Float>>(emptyMap())
  var selectedImagePath by mutableStateOf<String?>(null)
  var isCropPanActive by mutableStateOf(false)
  var viewingImageIndex by mutableStateOf<Int?>(null)
  var isRunningOcr by mutableStateOf(false)
  var extractedOcrText by mutableStateOf<String?>(null)

  var isChecklistMode by mutableStateOf(initialMode == "checklist")
  var checklistItems by mutableStateOf(
    if (initialMode == "checklist") listOf(ChecklistItemData(1L, "", false)) else emptyList()
  )

  var isFullPageDraw by mutableStateOf(initialMode == "draw")
  var isAnnotatingOverNote by mutableStateOf(false)
  var overlayStrokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var undoneOverlayStrokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var hasInlineDrawBox by mutableStateOf(false)
  var activeDrawBlockId by mutableStateOf<Long?>(null)
  var activeResizeDrawBlockId by mutableStateOf<Long?>(null)
  var drawUndoneStacks by mutableStateOf<Map<Long, List<DoodleStrokeData>>>(emptyMap())
  var isInlineDrawActive by mutableStateOf(false)
  var showInlineBrushPopover by mutableStateOf(false)
  var isResizeMode by mutableStateOf(false)
  var isInlineGestureLocked by mutableStateOf(false)
  var inlineBoxHeightDp by mutableFloatStateOf(180f)
  var inlineBoxWidthFrac by mutableFloatStateOf(1f)
  var strokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var undoneStrokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var selectedTool by mutableStateOf(EditorDrawTool.PEN)
  var selectedColorIndex by mutableIntStateOf(0)
  var toolStrokeSizes by mutableStateOf(
    mapOf(
      EditorDrawTool.PEN to EditorDrawTool.PEN.defaultSize,
      EditorDrawTool.FOUNTAIN_PEN to EditorDrawTool.FOUNTAIN_PEN.defaultSize,
      EditorDrawTool.HIGHLIGHTER to EditorDrawTool.HIGHLIGHTER.defaultSize,
      EditorDrawTool.ERASER to EditorDrawTool.ERASER.defaultSize
    )
  )

  var activePanel by mutableStateOf(ActiveEditorPanel.NONE)
  var showFormatBar by mutableStateOf(false)
  var showFindBar by mutableStateOf(false)
  var findQuery by mutableStateOf("")
  var activeFindIndex by mutableIntStateOf(0)
  var showReminderDialog by mutableStateOf(false)
  var showLabelDialog by mutableStateOf(false)
  var showShareSheet by mutableStateOf(false)

  fun textFieldForBlock(blockId: Long): TextFieldValue {
    val existing = textFieldValues[blockId]
    if (existing != null) return existing
    val block = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().firstOrNull { it.id == blockId }
    val text = block?.text.orEmpty()
    return TextFieldValue(text, selection = TextRange(text.length))
  }

  fun combinedBodyText(): String = NoteBodyBlockOps.combinedPlainText(bodyBlocks)

  fun focusTextBlock(blockId: Long) {
    val target = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().firstOrNull { it.id == blockId } ?: return
    if (activeTextBlockId != blockId) {
      activeTextBlockId = blockId
      val tfv = textFieldForBlock(blockId)
      contentField = if (tfv.text == target.text) tfv else TextFieldValue(target.text, TextRange(target.text.length))
      richSpans = target.richSpans
      lineHeadings = target.lineHeadings
      pendingInlineStyles = emptySet()
    }
  }

  fun updateActiveContentField(newValue: TextFieldValue) {
    contentField = newValue
    val targetId = resolveTargetTextBlockId()
    textFieldValues = textFieldValues + (targetId to newValue)
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.TextBlock && block.id == targetId) {
        block.copy(text = newValue.text)
      } else block
    }
  }

  fun updateActiveRichSpans(spans: List<RichSpanData>) {
    richSpans = spans
    val targetId = resolveTargetTextBlockId()
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.TextBlock && block.id == targetId) {
        block.copy(richSpans = spans)
      } else block
    }
  }

  fun updateActiveLineHeadings(headings: Map<Int, Int>) {
    lineHeadings = headings
    val targetId = resolveTargetTextBlockId()
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.TextBlock && block.id == targetId) {
        block.copy(lineHeadings = headings)
      } else block
    }
  }

  private fun resolveTargetTextBlockId(): Long {
    val match = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().firstOrNull { it.id == activeTextBlockId }
    if (match != null) return match.id
    val lastText = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().lastOrNull()
    if (lastText != null) {
      activeTextBlockId = lastText.id
      return lastText.id
    }
    val fresh = NoteBodyBlock.TextBlock(id = allocateBlockId())
    bodyBlocks = bodyBlocks + fresh
    textFieldValues = textFieldValues + (fresh.id to TextFieldValue(""))
    activeTextBlockId = fresh.id
    return fresh.id
  }

  fun insertImagesAtCursor(paths: List<String>) {
    if (paths.isEmpty()) return
    val newImageBlocks = paths.map { p -> NoteBodyBlock.ImageBlock(id = allocateBlockId(), imagePath = p) }
    insertMediaBlocksAtCursor(newImageBlocks, focusAfterTextBlock = true)
    imagePaths = NoteBodyBlockOps.orderedImagePaths(bodyBlocks)
  }

  fun insertDrawBoxAtCursor() {
    val drawBlock = NoteBodyBlock.DrawBlock(
      id = allocateBlockId(),
      strokes = emptyList(),
      heightDp = 180f,
      widthFraction = 1f
    )
    insertMediaBlocksAtCursor(listOf(drawBlock), focusAfterTextBlock = false)
    hasInlineDrawBox = true
    activeDrawBlockId = drawBlock.id
    activeResizeDrawBlockId = null
    isInlineDrawActive = true
    isResizeMode = false
    showInlineBrushPopover = false
  }

  private fun insertMediaBlocksAtCursor(
    mediaBlocks: List<NoteBodyBlock>,
    focusAfterTextBlock: Boolean
  ) {
    val targetId = resolveTargetTextBlockId()
    val targetIndex = bodyBlocks.indexOfFirst { it.id == targetId && it is NoteBodyBlock.TextBlock }
    if (targetIndex < 0) return
    val targetBlock = bodyBlocks[targetIndex] as NoteBodyBlock.TextBlock
    val tfv = textFieldForBlock(targetId)
    val cursor = tfv.selection.end.coerceIn(0, targetBlock.text.length)

    val afterId = allocateBlockId()
    val (beforeBlock, afterBlock) = NoteBodyBlockOps.splitTextBlockAtCursor(targetBlock, cursor, afterId)

    val replacement = mutableListOf<NoteBodyBlock>()
    val prevBlock = bodyBlocks.getOrNull(targetIndex - 1)
    val keepBefore = beforeBlock.text.isNotEmpty() || (prevBlock == null && afterBlock.text.isNotEmpty())
    if (keepBefore) {
      replacement.add(beforeBlock)
    }
    replacement.addAll(mediaBlocks)
    replacement.add(afterBlock)

    val updated = buildList {
      addAll(bodyBlocks.subList(0, targetIndex))
      addAll(replacement)
      if (targetIndex + 1 < bodyBlocks.size) {
        addAll(bodyBlocks.subList(targetIndex + 1, bodyBlocks.size))
      }
    }
    val finalized = NoteBodyBlockOps.ensureTrailingTextBlock(updated, ::allocateBlockId)
    bodyBlocks = finalized

    val updatedFields = textFieldValues.toMutableMap()
    if (keepBefore) {
      updatedFields[beforeBlock.id] = TextFieldValue(beforeBlock.text, TextRange(beforeBlock.text.length))
    } else {
      updatedFields.remove(beforeBlock.id)
    }
    updatedFields[afterBlock.id] = TextFieldValue(afterBlock.text, TextRange(0))
    finalized.filterIsInstance<NoteBodyBlock.TextBlock>().forEach { tb ->
      if (!updatedFields.containsKey(tb.id)) {
        updatedFields[tb.id] = TextFieldValue(tb.text, TextRange(tb.text.length))
      }
    }
    textFieldValues = updatedFields

    activeTextBlockId = afterBlock.id
    contentField = updatedFields[afterBlock.id] ?: TextFieldValue(afterBlock.text, TextRange(0))
    richSpans = afterBlock.richSpans
    lineHeadings = afterBlock.lineHeadings
    pendingInlineStyles = emptySet()
    if (focusAfterTextBlock) {
      pendingFocusTextBlockId = afterBlock.id
    }
  }

  fun appendTextToActiveBlock(snippet: String, doubleNewline: Boolean = false) {
    if (snippet.isBlank()) return
    val targetId = resolveTargetTextBlockId()
    val cur = textFieldForBlock(targetId)
    val sep = if (cur.text.isBlank()) "" else if (doubleNewline) "\n\n" else " "
    val nextText = cur.text + sep + snippet.trim()
    updateActiveContentField(TextFieldValue(nextText, selection = TextRange(nextText.length)))
  }

  fun deleteImageByPath(imgPath: String) {
    val withoutImage = bodyBlocks.filterNot { it is NoteBodyBlock.ImageBlock && it.imagePath == imgPath }
    val merged = NoteBodyBlockOps.ensureTrailingTextBlock(
      NoteBodyBlockOps.mergeAdjacentTextBlocks(withoutImage),
      ::allocateBlockId
    )
    bodyBlocks = merged
    rebuildTextFieldsAfterMerge()
    imagePaths = NoteBodyBlockOps.orderedImagePaths(bodyBlocks)
    imageFitModes = imageFitModes - imgPath
    imageCropBiases = imageCropBiases - imgPath
    if (selectedImagePath == imgPath) {
      selectedImagePath = null
      isCropPanActive = false
    }
  }

  fun deleteDrawBlock(drawBlockId: Long) {
    val withoutDraw = bodyBlocks.filterNot { it is NoteBodyBlock.DrawBlock && it.id == drawBlockId }
    val merged = NoteBodyBlockOps.ensureTrailingTextBlock(
      NoteBodyBlockOps.mergeAdjacentTextBlocks(withoutDraw),
      ::allocateBlockId
    )
    bodyBlocks = merged
    rebuildTextFieldsAfterMerge()
    drawUndoneStacks = drawUndoneStacks - drawBlockId
    if (activeDrawBlockId == drawBlockId) {
      activeDrawBlockId = null
      isInlineDrawActive = false
      showInlineBrushPopover = false
    }
    if (activeResizeDrawBlockId == drawBlockId) {
      activeResizeDrawBlockId = null
      isResizeMode = false
    }
    val remainingDraws = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    hasInlineDrawBox = remainingDraws.isNotEmpty()
    strokes = remainingDraws.firstOrNull()?.strokes.orEmpty()
  }

  fun addStrokeToDrawBlock(drawBlockId: Long, stroke: DoodleStrokeData) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId) {
        block.copy(strokes = block.strokes + stroke)
      } else block
    }
    drawUndoneStacks = drawUndoneStacks - drawBlockId
    val active = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == drawBlockId }
    if (active != null) {
      strokes = active.strokes
    }
  }

  fun resizeDrawBlock(drawBlockId: Long, heightDp: Float, widthFraction: Float) {
    val clampedH = heightDp.coerceIn(140f, 520f)
    val clampedW = widthFraction.coerceIn(0.45f, 1f)
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId) {
        block.copy(heightDp = clampedH, widthFraction = clampedW)
      } else block
    }
    inlineBoxHeightDp = clampedH
    inlineBoxWidthFrac = clampedW
  }

  fun undoActiveDrawStroke() {
    val targetId = activeDrawBlockId
      ?: bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().lastOrNull()?.id
      ?: return
    val drawBlock = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == targetId } ?: return
    if (drawBlock.strokes.isEmpty()) return
    val popped = drawBlock.strokes.last()
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == targetId) {
        block.copy(strokes = block.strokes.dropLast(1))
      } else block
    }
    val prevUndone = drawUndoneStacks[targetId].orEmpty()
    drawUndoneStacks = drawUndoneStacks + (targetId to (prevUndone + popped))
  }

  fun redoActiveDrawStroke() {
    val targetId = activeDrawBlockId
      ?: bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().lastOrNull()?.id
      ?: return
    val undone = drawUndoneStacks[targetId].orEmpty()
    if (undone.isEmpty()) return
    val restored = undone.last()
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == targetId) {
        block.copy(strokes = block.strokes + restored)
      } else block
    }
    drawUndoneStacks = drawUndoneStacks + (targetId to undone.dropLast(1))
  }

  fun activeDrawStrokeCount(): Int {
    if (isAnnotatingOverNote) return overlayStrokes.size
    val targetId = activeDrawBlockId ?: return strokes.size
    return bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
      .firstOrNull { it.id == targetId }?.strokes?.size ?: 0
  }

  fun canRedoActiveDrawStroke(): Boolean {
    if (isAnnotatingOverNote) return undoneOverlayStrokes.isNotEmpty()
    val targetId = activeDrawBlockId ?: return undoneStrokes.isNotEmpty()
    return drawUndoneStacks[targetId].orEmpty().isNotEmpty()
  }

  fun promoteFullPageStrokesToInlineBlock() {
    if (strokes.isEmpty()) return
    val hasAnyDraw = bodyBlocks.any { it is NoteBodyBlock.DrawBlock }
    if (!hasAnyDraw) {
      val block = NoteBodyBlock.DrawBlock(
        id = allocateBlockId(),
        strokes = strokes,
        heightDp = inlineBoxHeightDp.coerceIn(140f, 520f),
        widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f)
      )
      bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(listOf(block) + bodyBlocks, ::allocateBlockId)
      hasInlineDrawBox = true
    }
  }

  private fun rebuildTextFieldsAfterMerge() {
    val validTextBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>()
    val updatedMap = mutableMapOf<Long, TextFieldValue>()
    validTextBlocks.forEach { tb ->
      val prev = textFieldValues[tb.id]
      updatedMap[tb.id] = if (prev != null && prev.text == tb.text) {
        prev
      } else {
        TextFieldValue(tb.text, TextRange(tb.text.length))
      }
    }
    textFieldValues = updatedMap
    val active = validTextBlocks.firstOrNull { it.id == activeTextBlockId } ?: validTextBlocks.lastOrNull()
    if (active != null) {
      activeTextBlockId = active.id
      contentField = updatedMap[active.id] ?: TextFieldValue(active.text, TextRange(active.text.length))
      richSpans = active.richSpans
      lineHeadings = active.lineHeadings
    }
  }

  fun restoreFromVersionSnapshot(snapshot: NoteVersionSnapshot) {
    title = snapshot.title
    val nonTextBlocks = bodyBlocks.filterNot { it is NoteBodyBlock.TextBlock }
    val restoredText = NoteBodyBlock.TextBlock(
      id = allocateBlockId(),
      text = snapshot.content,
      richSpans = snapshot.richSpans,
      lineHeadings = snapshot.lineHeadings
    )
    bodyBlocks = nonTextBlocks + restoredText
    textFieldValues = mapOf(restoredText.id to TextFieldValue(snapshot.content, TextRange(snapshot.content.length)))
    activeTextBlockId = restoredText.id
    contentField = textFieldValues[restoredText.id]!!
    richSpans = snapshot.richSpans
    lineHeadings = snapshot.lineHeadings
    pendingInlineStyles = emptySet()
    textRedoStack = emptyList()
  }

  fun loadFromNote(existing: NoteEntity) {
    note = existing
    effectiveNoteId = existing.id
    title = existing.title
    color = existing.color
    isPinned = existing.isPinned
    isHidden = existing.isHidden
    assignedLabels = existing.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    reminderTime = existing.reminderTime

    val extras = NoteExtrasCodec.decode(existing.checklistJson)
    val cleanRaw = stripDoodleMarkers(existing.content)
    val (migratedText, migratedSpans, migratedHeadings) = migrateLegacyMarkdownIfNeeded(
      rawText = cleanRaw,
      existingSpans = extras.richSpans,
      existingHeadings = extras.lineHeadings
    )

    isChecklistMode = extras.isChecklistMode || extras.checklist.isNotEmpty()
    checklistItems = extras.checklist
    val existingImages = extras.images.filter { File(it).exists() }
    overlayStrokes = extras.overlayStrokes
    undoneOverlayStrokes = emptyList()
    backgroundPattern = extras.backgroundPattern
    expiresAt = extras.expiresAt
    codeBlocks = extras.codeBlocks
    versionHistory = extras.versionHistory
    isPinnedNotification = extras.isPinnedNotification
    isBiometricLocked = extras.isBiometricLocked
    savedLink = existing.toSavedLinkData(extras)

    val loadedBlocks: List<NoteBodyBlock> = if (extras.bodyBlocks.isNotEmpty()) {
      val filtered = extras.bodyBlocks.filter { block ->
        block !is NoteBodyBlock.ImageBlock || File(block.imagePath).exists()
      }
      val maxId = filtered.maxOfOrNull { it.id } ?: 1L
      nextBlockIdCounter = maxId + 1L
      NoteBodyBlockOps.ensureTrailingTextBlock(filtered, ::allocateBlockId)
    } else {
      nextBlockIdCounter = 1L
      val legacy = mutableListOf<NoteBodyBlock>()
      existingImages.forEach { path ->
        legacy.add(NoteBodyBlock.ImageBlock(id = allocateBlockId(), imagePath = path))
      }
      val d = extras.doodle
      val treatAsFullPage = d != null && d.isFullPage &&
        migratedText.isBlank() && checklistItems.isEmpty() && existingImages.isEmpty() &&
        codeBlocks.isEmpty() && overlayStrokes.isEmpty()
      if (d != null && !treatAsFullPage) {
        legacy.add(
          NoteBodyBlock.DrawBlock(
            id = allocateBlockId(),
            strokes = d.strokes,
            heightDp = d.heightDp.coerceIn(140f, 520f),
            widthFraction = d.widthFraction.coerceIn(0.45f, 1f)
          )
        )
      }
      legacy.add(
        NoteBodyBlock.TextBlock(
          id = allocateBlockId(),
          text = migratedText,
          richSpans = migratedSpans,
          lineHeadings = migratedHeadings
        )
      )
      legacy
    }

    bodyBlocks = loadedBlocks
    val fieldMap = mutableMapOf<Long, TextFieldValue>()
    loadedBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().forEach { tb ->
      fieldMap[tb.id] = TextFieldValue(tb.text, TextRange(tb.text.length))
    }
    textFieldValues = fieldMap
    val firstText = loadedBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().first()
    activeTextBlockId = firstText.id
    contentField = fieldMap[firstText.id] ?: TextFieldValue("")
    richSpans = firstText.richSpans
    lineHeadings = firstText.lineHeadings
    pendingInlineStyles = emptySet()
    textUndoStack = emptyList()
    textRedoStack = emptyList()

    imagePaths = NoteBodyBlockOps.orderedImagePaths(loadedBlocks)
    imageFitModes = extras.imageFitModes.filter { p -> imagePaths.contains(p) }.toSet()
    imageCropBiases = extras.imageCropBiases.filterKeys { p -> imagePaths.contains(p) }
    selectedImagePath = null
    isCropPanActive = false

    val drawBlocks = loadedBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    hasInlineDrawBox = drawBlocks.isNotEmpty()
    activeDrawBlockId = null
    activeResizeDrawBlockId = null
    drawUndoneStacks = emptyMap()
    extras.doodle?.let { d ->
      strokes = d.strokes
      inlineBoxHeightDp = d.heightDp.coerceIn(140f, 520f)
      inlineBoxWidthFrac = d.widthFraction.coerceIn(0.45f, 1f)
      if (d.isFullPage && migratedText.isBlank() && checklistItems.isEmpty() && imagePaths.isEmpty() &&
        codeBlocks.isEmpty() && overlayStrokes.isEmpty() && drawBlocks.isEmpty()
      ) {
        isFullPageDraw = true
      }
    }
  }

  fun buildExtrasJson(): String {
    val cleanChecklist = checklistItems.filter { it.text.isNotBlank() }
    val cleanCodeBlocks = codeBlocks.filter { it.text.isNotBlank() }
    val orderedImgs = NoteBodyBlockOps.orderedImagePaths(bodyBlocks)
    val drawBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    val firstDraw = drawBlocks.firstOrNull()
    val plainText = combinedBodyText()

    val doodleData = when {
      isFullPageDraw && plainText.isBlank() && cleanChecklist.isEmpty() && orderedImgs.isEmpty() && cleanCodeBlocks.isEmpty() -> {
        DoodleBlockData(
          strokes = strokes,
          heightDp = inlineBoxHeightDp.coerceIn(140f, 520f),
          widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f),
          isFullPage = true
        )
      }
      firstDraw != null -> {
        DoodleBlockData(
          strokes = firstDraw.strokes,
          heightDp = firstDraw.heightDp.coerceIn(140f, 520f),
          widthFraction = firstDraw.widthFraction.coerceIn(0.45f, 1f),
          isFullPage = false
        )
      }
      strokes.isNotEmpty() -> {
        DoodleBlockData(
          strokes = strokes,
          heightDp = inlineBoxHeightDp.coerceIn(140f, 520f),
          widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f),
          isFullPage = false
        )
      }
      else -> null
    }

    val singleTextBlock = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().singleOrNull()
    val persistBlocks = bodyBlocks.any { it !is NoteBodyBlock.TextBlock } ||
      bodyBlocks.count { it is NoteBodyBlock.TextBlock } > 1

    return NoteExtrasCodec.encode(
      NoteExtrasData(
        isChecklistMode = isChecklistMode && cleanChecklist.isNotEmpty(),
        checklist = cleanChecklist,
        doodle = doodleData,
        images = orderedImgs,
        backgroundPattern = backgroundPattern,
        richSpans = singleTextBlock?.richSpans ?: richSpans,
        lineHeadings = singleTextBlock?.lineHeadings ?: lineHeadings,
        expiresAt = expiresAt,
        codeBlocks = cleanCodeBlocks,
        versionHistory = versionHistory,
        isPinnedNotification = isPinnedNotification,
        isBiometricLocked = isBiometricLocked,
        savedLink = savedLink,
        overlayStrokes = overlayStrokes,
        imageFitModes = imageFitModes.filter { p -> orderedImgs.contains(p) }.toSet(),
        imageCropBiases = imageCropBiases.filterKeys { p -> orderedImgs.contains(p) },
        bodyBlocks = if (persistBlocks) bodyBlocks else emptyList()
      )
    )
  }

  fun isCompletelyBlank(): Boolean {
    val hasChecklistText = checklistItems.any { it.text.isNotBlank() || it.checked }
    val hasCodeBlockText = codeBlocks.any { it.text.isNotBlank() }
    val hasAnyDrawStrokes = strokes.isNotEmpty() ||
      bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().any { it.strokes.isNotEmpty() }
    val hasAnyImages = bodyBlocks.any { it is NoteBodyBlock.ImageBlock } || imagePaths.isNotEmpty()
    val isLink = savedLink != null || note?.isLinkCard == true
    return !isLink &&
      title.isBlank() &&
      combinedBodyText().isBlank() &&
      !hasChecklistText &&
      !hasCodeBlockText &&
      !hasAnyDrawStrokes &&
      overlayStrokes.isEmpty() &&
      !hasAnyImages
  }

  fun dismissInlineDrawFocus() {
    if (isInlineDrawActive || isResizeMode || showInlineBrushPopover || activeDrawBlockId != null || activeResizeDrawBlockId != null) {
      isInlineDrawActive = false
      isResizeMode = false
      showInlineBrushPopover = false
      activeDrawBlockId = null
      activeResizeDrawBlockId = null
    }
  }

  fun dismissEditorOverlays() {
    if (activePanel != ActiveEditorPanel.NONE) {
      activePanel = ActiveEditorPanel.NONE
    }
    if (showFormatBar) {
      showFormatBar = false
    }
    if (selectedImagePath != null) {
      selectedImagePath = null
      isCropPanActive = false
    }
    dismissInlineDrawFocus()
  }

  fun persistNote(overrideHidden: Boolean = isHidden) {
    if (!isCompletelyBlank()) {
      viewModel.saveNote(
        id = effectiveNoteId,
        title = title,
        content = combinedBodyText(),
        color = color,
        isPinned = isPinned,
        isHidden = overrideHidden,
        labels = assignedLabels.joinToString(", "),
        checklistJson = buildExtrasJson(),
        reminderTime = reminderTime,
        onSaved = { savedId ->
          if (savedId > 0L) {
            effectiveNoteId = savedId
          }
        }
      )
    } else if (effectiveNoteId != 0L) {
      note?.let { viewModel.deletePermanently(it) }
    }
  }
}

@Composable
fun rememberNoteEditorState(
  noteId: Long,
  initialMode: String,
  viewModel: VeilViewModel
): NoteEditorState {
  return remember(noteId, initialMode, viewModel) {
    NoteEditorState(noteId, initialMode, viewModel)
  }
}
