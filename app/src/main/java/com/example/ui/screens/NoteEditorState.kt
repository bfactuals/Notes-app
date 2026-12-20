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
import com.example.data.ImagePanData
import com.example.data.NoteBodyBlock
import com.example.data.NoteBodyBlockOps
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.NoteMusicData
import com.example.data.NotePageData
import com.example.data.NoteVersionSnapshot
import com.example.data.RichSpanData
import com.example.data.SavedLinkData
import com.example.data.ScratchCardData
import com.example.data.VoiceNoteData
import com.example.data.toSavedLinkData
import com.example.ui.components.DrawingStampType
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.EditorStrokeStyle
import com.example.ui.components.RichStyle
import com.example.ui.components.migrateLegacyMarkdownIfNeeded
import com.example.ui.components.stripDoodleMarkers
import com.example.viewmodel.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteEditorState(
  val noteId: Long,
  val initialMode: String,
  val viewModel: VeilViewModel
) {
  private val persistMutex = Mutex()
  private var nextBlockIdCounter = 2L
  fun allocateBlockId(): Long = nextBlockIdCounter++

  var note by mutableStateOf<NoteEntity?>(null)
  var effectiveNoteId by mutableLongStateOf(noteId)
  var hasLoadedExistingNote by mutableStateOf(noteId == 0L)
  var title by mutableStateOf("")

  // Interleaved inline body blocks (TextBlock, ImageBlock, DrawBlock)
  var bodyBlocks by mutableStateOf<List<NoteBodyBlock>>(listOf(NoteBodyBlock.TextBlock(id = 1L)))
  var textFieldValues by mutableStateOf<Map<Long, TextFieldValue>>(mapOf(1L to TextFieldValue("")))
  var activeTextBlockId by mutableLongStateOf(1L)
  var pendingFocusTextBlockId by mutableStateOf<Long?>(null)

  // Multi-page note state (empty = classic 1-page note; size >= 2 = multi-page note)
  var pages by mutableStateOf<List<NotePageData>>(emptyList())
  var currentPageIndex by mutableIntStateOf(0)
  var showPageGridSheet by mutableStateOf(false)
  val hasMultiPages: Boolean get() = pages.size >= 2
  val pageCount: Int get() = pages.size.coerceAtLeast(1)

  // Active text block mirrors for formatting controller / undo-redo / top bar
  var contentField by mutableStateOf(TextFieldValue(""))
  var richSpans by mutableStateOf<List<RichSpanData>>(emptyList())
  var lineHeadings by mutableStateOf<Map<Int, Int>>(emptyMap())
  var pendingInlineStyles by mutableStateOf<Set<String>>(emptySet())
  var activeHighlightStyle by mutableStateOf(RichStyle.HIGHLIGHT)
  var lastNonEmptySelection by mutableStateOf(TextRange.Zero)
  var lastNonEmptySelectionMs by mutableLongStateOf(0L)
  var isBodyFocused by mutableStateOf(false)
  var hadCursorFocusForInsert by mutableStateOf(false)
  var insertAnchorBlockId by mutableLongStateOf(1L)
  var insertAnchorCursor by mutableIntStateOf(0)

  var expiresAt by mutableLongStateOf(0L)
  var nowTick by mutableLongStateOf(System.currentTimeMillis())
  var codeBlocks by mutableStateOf<List<CodeBlockData>>(emptyList())
  var scratchCards by mutableStateOf<List<ScratchCardData>>(emptyList())
  var voiceNotes by mutableStateOf<List<VoiceNoteData>>(emptyList())
  var attachedMusic by mutableStateOf<NoteMusicData?>(null)
  var isMusicCardDismissed by mutableStateOf(false)
  var showVoiceRecorderSheet by mutableStateOf(false)
  var versionHistory by mutableStateOf<List<NoteVersionSnapshot>>(emptyList())
  var showVersionHistoryDialog by mutableStateOf(false)
  var isPinnedNotification by mutableStateOf(false)
  var isBiometricLocked by mutableStateOf(false)
  var isViewOnce by mutableStateOf(false)
  var sharePacketId by mutableStateOf("")
  var preventScreenshot by mutableStateOf(false)
  var isReceivedNote by mutableStateOf(false)
  var receivedAtMs by mutableLongStateOf(0L)
  var signature by mutableStateOf<com.example.data.NoteSignatureData?>(null)
  var showSignatureSheet by mutableStateOf(false)
  var showSignatureDiffDialog by mutableStateOf(false)
  var showInlineSignatureDiff by mutableStateOf(true)
  var savedLink by mutableStateOf<SavedLinkData?>(null)

  val isReceivedProtected: Boolean
    get() = isReceivedNote && (
      isHidden ||
      isBiometricLocked ||
      expiresAt > 0L ||
      preventScreenshot ||
      isViewOnce ||
      scratchCards.any { it.timerSeconds > 0 || it.preventScreenshot }
    )

  val hasScreenshotProtection: Boolean
    get() = preventScreenshot ||
      expiresAt > 0L ||
      isViewOnce ||
      scratchCards.any { it.timerSeconds > 0 || it.preventScreenshot }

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
  var imagePans by mutableStateOf<Map<String, ImagePanData>>(emptyMap())
  var selectedImagePath by mutableStateOf<String?>(null)
  var menuImagePath by mutableStateOf<String?>(null)
  var pendingPreviewImageUris by mutableStateOf<List<android.net.Uri>>(emptyList())
  var croppingExistingImagePath by mutableStateOf<String?>(null)
  var isCropPanActive by mutableStateOf(false)
  var viewingImageIndex by mutableStateOf<Int?>(null)
  var viewingImageAutoOcr by mutableStateOf(false)
  var viewingScratchImagePath by mutableStateOf<String?>(null)
  var viewingScratchImageProtected by mutableStateOf(false)
  var viewingTempDrawImagePath by mutableStateOf<String?>(null)
  var viewingTempDrawBlockId by mutableStateOf<Long?>(null)
  var viewingFullScreenDrawBlockId by mutableStateOf<Long?>(null)
  var isRunningOcr by mutableStateOf(false)
  var extractedOcrText by mutableStateOf<String?>(null)

  var isChecklistMode by mutableStateOf(false)
  var checklistItems by mutableStateOf<List<ChecklistItemData>>(emptyList())

  var isFullPageDraw by mutableStateOf(initialMode == "draw")
  var showFullDrawGrid by mutableStateOf(false)
  var fullPageCanvasAspectRatio by mutableFloatStateOf(0.56f)
  var isAnnotatingOverNote by mutableStateOf(false)
  var overlayStrokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var undoneOverlayStrokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var hasInlineDrawBox by mutableStateOf(false)
  var activeDrawBlockId by mutableStateOf<Long?>(null)
  var fullPageTargetDrawBlockId by mutableStateOf<Long?>(null)
  var activeResizeDrawBlockId by mutableStateOf<Long?>(null)
  var selectedDrawBlockId by mutableStateOf<Long?>(null)
  var menuDrawBlockId by mutableStateOf<Long?>(null)
  var drawUndoneStacks by mutableStateOf<Map<Long, List<DoodleStrokeData>>>(emptyMap())
  var isInlineDrawActive by mutableStateOf(false)
  var showInlineBrushPopover by mutableStateOf(false)
  var showInlineStampPicker by mutableStateOf(false)
  var isResizeMode by mutableStateOf(false)
  var isInlineGestureLocked by mutableStateOf(false)
  var inlineBoxHeightDp by mutableFloatStateOf(180f)
  var inlineBoxWidthFrac by mutableFloatStateOf(1f)
  var strokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var undoneStrokes by mutableStateOf<List<DoodleStrokeData>>(emptyList())
  var selectedTool by mutableStateOf(EditorDrawTool.PEN)
  var selectedStrokeStyle by mutableStateOf(EditorStrokeStyle.SOLID)
  var activeStamp by mutableStateOf<DrawingStampType?>(null)
  var stampSizeNorm by mutableFloatStateOf(0.16f)
  var selectedColorIndex by mutableIntStateOf(0)
  var customDrawColorArgb by mutableIntStateOf(0)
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
  var showShareCardScreen by mutableStateOf(false)
  var shareCardSelectedText by mutableStateOf<String?>(null)
  var showAmbientMusicSheet by mutableStateOf(false)
  var showSongPickerScreen by mutableStateOf(false)
  var showMusicPickerScreen by mutableStateOf(false)
  var showScratchCreatorSheet by mutableStateOf(false)
  var showHighlightColorWheelDialog by mutableStateOf(false)
  var pendingHighlightWheelSelection by mutableStateOf(TextRange.Zero)
  var pendingProEnableFeature by mutableStateOf<String?>(null)

  fun textFieldForBlock(blockId: Long): TextFieldValue {
    val existing = textFieldValues[blockId]
    if (existing != null) return existing
    val block = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().firstOrNull { it.id == blockId }
    val text = block?.text.orEmpty()
    return TextFieldValue(text, selection = TextRange(text.length))
  }

  fun combinedBodyText(): String = NoteBodyBlockOps.combinedPlainText(bodyBlocks)

  fun allPagesPlainText(): String {
    if (pages.size < 2) return combinedBodyText()
    return buildUpdatedPagesSnapshot()
      .map { it.plainText() }
      .filter { it.isNotBlank() }
      .joinToString("\n\n")
  }

  fun pagePlainText(index: Int): String {
    if (pages.size < 2 || index == currentPageIndex) return combinedBodyText()
    return pages.getOrNull(index)?.plainText().orEmpty()
  }

  fun allPagesBodyBlocksForReadMode(): List<NoteBodyBlock> {
    if (pages.size < 2) return bodyBlocks
    return buildUpdatedPagesSnapshot().flatMap { it.bodyBlocks }
  }

  fun allNoteImagePaths(): List<String> {
    if (pages.size < 2) return imagePaths
    return buildUpdatedPagesSnapshot()
      .flatMap { pg ->
        (pg.images + pg.bodyBlocks.filterIsInstance<NoteBodyBlock.ImageBlock>().map { it.imagePath })
      }
      .distinct()
  }

  fun snapshotLiveStateIntoPage(pageId: Long): NotePageData {
    val syncedCodeBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.CodeBlock>().map { it.codeBlock }
    val cleanCodeBlocks = (if (syncedCodeBlocks.isNotEmpty()) syncedCodeBlocks else codeBlocks).filter { it.text.isNotBlank() }
    val syncedVoiceNotes = bodyBlocks.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote }
    val cleanVoiceNotes = (if (syncedVoiceNotes.isNotEmpty()) syncedVoiceNotes else voiceNotes).filter { File(it.filePath).exists() }
    val orderedImgs = NoteBodyBlockOps.orderedImagePaths(bodyBlocks)
    val drawBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    val firstDraw = drawBlocks.firstOrNull()
    val plainText = combinedBodyText()

    val doodleData = when {
      isFullPageDraw && plainText.isBlank() && orderedImgs.isEmpty() && cleanCodeBlocks.isEmpty() -> {
        DoodleBlockData(
          strokes = strokes,
          heightDp = inlineBoxHeightDp.coerceIn(120f, 520f),
          widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f),
          isFullPage = true,
          aspectRatio = fullPageCanvasAspectRatio.takeIf { it > 0.1f } ?: 0.56f
        )
      }
      firstDraw != null -> {
        DoodleBlockData(
          strokes = firstDraw.strokes,
          heightDp = firstDraw.heightDp.coerceIn(120f, 520f),
          widthFraction = firstDraw.widthFraction.coerceIn(0.45f, 1f),
          isFullPage = false,
          aspectRatio = firstDraw.aspectRatio,
          isFrameless = firstDraw.isFrameless
        )
      }
      strokes.isNotEmpty() -> {
        DoodleBlockData(
          strokes = strokes,
          heightDp = inlineBoxHeightDp.coerceIn(120f, 520f),
          widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f),
          isFullPage = false,
          aspectRatio = fullPageCanvasAspectRatio.takeIf { it > 0.1f } ?: 0f
        )
      }
      else -> null
    }
    val singleTextBlock = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().singleOrNull()
    val syncedScratchCards = bodyBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard }
    return NotePageData(
      id = pageId,
      text = plainText,
      richSpans = singleTextBlock?.richSpans ?: richSpans,
      lineHeadings = singleTextBlock?.lineHeadings ?: lineHeadings,
      bodyBlocks = bodyBlocks,
      overlayStrokes = overlayStrokes,
      doodle = doodleData,
      images = orderedImgs,
      imageFitModes = imageFitModes.filter { orderedImgs.contains(it) }.toSet(),
      imageCropBiases = imageCropBiases.filterKeys { orderedImgs.contains(it) },
      imagePans = imagePans.filter { (p, pan) -> orderedImgs.contains(p) && !pan.isDefault },
      codeBlocks = cleanCodeBlocks,
      scratchCards = syncedScratchCards,
      voiceNotes = cleanVoiceNotes
    )
  }

  fun buildUpdatedPagesSnapshot(): List<NotePageData> {
    if (pages.size < 2) return emptyList()
    val safeIdx = currentPageIndex.coerceIn(0, pages.lastIndex)
    return pages.mapIndexed { i, pg ->
      if (i == safeIdx) snapshotLiveStateIntoPage(pg.id) else pg
    }
  }

  private fun applyPageToLiveState(page: NotePageData) {
    val cleanRaw = stripDoodleMarkers(page.text)
    val (migratedText, migratedSpans, migratedHeadings) = migrateLegacyMarkdownIfNeeded(
      rawText = cleanRaw,
      existingSpans = page.richSpans,
      existingHeadings = page.lineHeadings
    )
    val existingImages = page.images.filter { File(it).exists() }
    val existingVoiceNotes = page.voiceNotes.filter { File(it.filePath).exists() }
    overlayStrokes = page.overlayStrokes
    undoneOverlayStrokes = emptyList()
    codeBlocks = page.codeBlocks
    scratchCards = page.scratchCards
    voiceNotes = existingVoiceNotes

    val loadedBlocks: List<NoteBodyBlock> = if (page.bodyBlocks.isNotEmpty()) {
      val filtered = page.bodyBlocks.filter { block ->
        when (block) {
          is NoteBodyBlock.ImageBlock -> File(block.imagePath).exists()
          is NoteBodyBlock.VoiceBlock -> File(block.voiceNote.filePath).exists()
          else -> true
        }
      }.toMutableList()
      NoteBodyBlockOps.ensureTrailingTextBlock(filtered, ::allocateBlockId)
    } else {
      val built = mutableListOf<NoteBodyBlock>()
      existingVoiceNotes.forEach { vn -> built.add(NoteBodyBlock.VoiceBlock(id = allocateBlockId(), voiceNote = vn)) }
      existingImages.forEach { p -> built.add(NoteBodyBlock.ImageBlock(id = allocateBlockId(), imagePath = p)) }
      val d = page.doodle
      val treatAsFull = d != null && d.isFullPage && migratedText.isBlank() &&
        existingImages.isEmpty() && page.codeBlocks.isEmpty() && page.overlayStrokes.isEmpty() && existingVoiceNotes.isEmpty()
      if (d != null && !treatAsFull) {
        built.add(
          NoteBodyBlock.DrawBlock(
            id = allocateBlockId(),
            strokes = d.strokes,
            heightDp = d.heightDp.coerceIn(120f, 520f),
            widthFraction = d.widthFraction.coerceIn(0.45f, 1f),
            aspectRatio = if (d.aspectRatio > 0f) d.aspectRatio else if (d.isFullPage) 0.56f else 0f,
            isFrameless = d.isFrameless
          )
        )
      }
      built.add(
        NoteBodyBlock.TextBlock(
          id = allocateBlockId(),
          text = migratedText,
          richSpans = migratedSpans,
          lineHeadings = migratedHeadings
        )
      )
      page.codeBlocks.filter { it.text.isNotBlank() }.forEach { cb ->
        built.add(NoteBodyBlock.CodeBlock(id = allocateBlockId(), codeBlock = cb))
      }
      page.scratchCards.forEach { sc ->
        built.add(NoteBodyBlock.ScratchBlock(id = allocateBlockId(), scratchCard = sc))
      }
      NoteBodyBlockOps.ensureTrailingTextBlock(built, ::allocateBlockId)
    }

    bodyBlocks = loadedBlocks
    syncDerivedVoiceAndCodeLists()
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
    imageFitModes = page.imageFitModes.filter { p -> imagePaths.contains(p) }.toSet()
    imageCropBiases = page.imageCropBiases.filterKeys { p -> imagePaths.contains(p) }
    imagePans = page.imagePans.filterKeys { p -> imagePaths.contains(p) }
    selectedImagePath = null
    menuImagePath = null
    isCropPanActive = false

    val drawBlocks = loadedBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    hasInlineDrawBox = drawBlocks.isNotEmpty()
    activeDrawBlockId = null
    fullPageTargetDrawBlockId = null
    activeResizeDrawBlockId = null
    selectedDrawBlockId = null
    menuDrawBlockId = null
    drawUndoneStacks = emptyMap()
    isInlineDrawActive = false
    isResizeMode = false
    isAnnotatingOverNote = false

    val d = page.doodle
    if (d != null) {
      strokes = d.strokes
      inlineBoxHeightDp = d.heightDp.coerceIn(120f, 520f)
      inlineBoxWidthFrac = d.widthFraction.coerceIn(0.45f, 1f)
      if (d.aspectRatio > 0.1f) fullPageCanvasAspectRatio = d.aspectRatio
      isFullPageDraw = d.isFullPage && migratedText.isBlank() && imagePaths.isEmpty() &&
        codeBlocks.isEmpty() && overlayStrokes.isEmpty() && drawBlocks.isEmpty()
    } else {
      strokes = emptyList()
      isFullPageDraw = false
    }
  }

  fun addNewPage() {
    if (isReadOnlyMode || isReceivedProtected || isViewOnce) return
    dismissEditorOverlays()
    isAnnotatingOverNote = false
    val currentUpdated = if (pages.size < 2) {
      listOf(snapshotLiveStateIntoPage(allocateBlockId()))
    } else {
      buildUpdatedPagesSnapshot()
    }
    val newPageTextId = allocateBlockId()
    val newPage = NotePageData(
      id = allocateBlockId(),
      bodyBlocks = listOf(NoteBodyBlock.TextBlock(id = newPageTextId))
    )
    pages = currentUpdated + newPage
    currentPageIndex = pages.lastIndex
    applyPageToLiveState(newPage)
    pendingFocusTextBlockId = newPageTextId
    persistNote()
  }

  fun switchToPage(targetIndex: Int) {
    if (pages.size < 2 || targetIndex !in pages.indices || targetIndex == currentPageIndex) return
    dismissEditorOverlays()
    isAnnotatingOverNote = false
    val updated = buildUpdatedPagesSnapshot()
    pages = updated
    currentPageIndex = targetIndex
    applyPageToLiveState(updated[targetIndex])
    persistNote()
  }

  fun reorderPage(fromIndex: Int, toIndex: Int) {
    if (pages.size < 2 || fromIndex !in pages.indices || toIndex !in pages.indices || fromIndex == toIndex) return
    val snapshot = buildUpdatedPagesSnapshot().toMutableList()
    val activeId = snapshot[currentPageIndex].id
    val moved = snapshot.removeAt(fromIndex)
    snapshot.add(toIndex, moved)
    pages = snapshot
    currentPageIndex = snapshot.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
    persistNote()
  }

  fun deletePage(index: Int) {
    if (pages.size < 2 || index !in pages.indices) return
    dismissEditorOverlays()
    isAnnotatingOverNote = false
    val snapshot = buildUpdatedPagesSnapshot().toMutableList()
    val activeId = snapshot[currentPageIndex].id
    val removed = snapshot.removeAt(index)
    if (snapshot.size == 1) {
      val remaining = snapshot.first()
      pages = emptyList()
      currentPageIndex = 0
      applyPageToLiveState(remaining)
    } else {
      val nextIdx = if (removed.id == activeId) {
        index.coerceAtMost(snapshot.lastIndex)
      } else {
        snapshot.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
      }
      pages = snapshot
      currentPageIndex = nextIdx
      applyPageToLiveState(snapshot[nextIdx])
    }
    persistNote()
  }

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

  fun captureCursorContextForInsert() {
    val hasAnyBodyText = combinedBodyText().isNotBlank()
    hadCursorFocusForInsert = isBodyFocused && hasAnyBodyText
    insertAnchorBlockId = activeTextBlockId
    insertAnchorCursor = contentField.selection.end
  }

  private fun syncDerivedVoiceAndCodeLists() {
    voiceNotes = bodyBlocks.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote }
    codeBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.CodeBlock>().map { it.codeBlock }
    scratchCards = bodyBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard }
  }

  private fun insertBlockAfterParagraph(
    block: NoteBodyBlock,
    anchorBlockId: Long,
    anchorCursor: Int,
    focusAfterTextBlock: Boolean
  ) {
    val targetIndex = bodyBlocks.indexOfFirst { it.id == anchorBlockId && it is NoteBodyBlock.TextBlock }
      .takeIf { it >= 0 }
      ?: bodyBlocks.indexOfFirst { it is NoteBodyBlock.TextBlock }
    if (targetIndex < 0) {
      val finalized = NoteBodyBlockOps.ensureTrailingTextBlock(bodyBlocks + block, ::allocateBlockId)
      bodyBlocks = finalized
      rebuildTextFieldsAfterMerge()
      return
    }
    val targetBlock = bodyBlocks[targetIndex] as NoteBodyBlock.TextBlock
    val paragraphEnd = NoteBodyBlockOps.paragraphEndOffset(targetBlock.text, anchorCursor)
    val afterId = allocateBlockId()
    val (beforeBlock, afterBlock) = NoteBodyBlockOps.splitTextBlockAtCursor(targetBlock, paragraphEnd, afterId)

    val replacement = mutableListOf<NoteBodyBlock>()
    val prevBlock = bodyBlocks.getOrNull(targetIndex - 1)
    val keepBefore = beforeBlock.text.isNotEmpty() || (prevBlock == null && afterBlock.text.isNotEmpty())
    if (keepBefore) {
      replacement.add(beforeBlock)
    }
    replacement.add(block)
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

  fun insertVoiceNoteSmart(vn: VoiceNoteData) {
    val voiceBlock = NoteBodyBlock.VoiceBlock(id = allocateBlockId(), voiceNote = vn)
    if (hadCursorFocusForInsert) {
      insertBlockAfterParagraph(
        block = voiceBlock,
        anchorBlockId = insertAnchorBlockId,
        anchorCursor = insertAnchorCursor,
        focusAfterTextBlock = false
      )
    } else {
      // Empty note or no active cursor focus: place Voice Note at top (right below Title) for instant playback
      val updated = listOf(voiceBlock) + bodyBlocks
      bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(updated, ::allocateBlockId)
      rebuildTextFieldsAfterMerge()
    }
    hadCursorFocusForInsert = false
    syncDerivedVoiceAndCodeLists()
  }

  fun insertCodeBlockSmart() {
    val nextCodeId = (codeBlocks.maxOfOrNull { it.id } ?: 0L) + 1L
    val codeBlock = NoteBodyBlock.CodeBlock(
      id = allocateBlockId(),
      codeBlock = CodeBlockData(id = nextCodeId, text = "")
    )
    if (hadCursorFocusForInsert) {
      insertBlockAfterParagraph(
        block = codeBlock,
        anchorBlockId = insertAnchorBlockId,
        anchorCursor = insertAnchorCursor,
        focusAfterTextBlock = false
      )
    } else {
      // No active cursor focus: place Code Block at standard bottom position (before trailing blank TextBlock)
      val last = bodyBlocks.lastOrNull()
      val updated = if (last is NoteBodyBlock.TextBlock && last.text.isEmpty() && bodyBlocks.size > 1) {
        bodyBlocks.dropLast(1) + codeBlock + last
      } else {
        bodyBlocks + codeBlock
      }
      bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(updated, ::allocateBlockId)
      rebuildTextFieldsAfterMerge()
    }
    hadCursorFocusForInsert = false
    syncDerivedVoiceAndCodeLists()
  }

  fun updateCodeBlockText(codeId: Long, newText: String) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.CodeBlock && block.codeBlock.id == codeId) {
        block.copy(codeBlock = block.codeBlock.copy(text = newText))
      } else {
        block
      }
    }
    syncDerivedVoiceAndCodeLists()
  }

  fun deleteCodeBlock(codeId: Long) {
    val withoutCode = bodyBlocks.filterNot { it is NoteBodyBlock.CodeBlock && it.codeBlock.id == codeId }
    bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(
      NoteBodyBlockOps.mergeAdjacentTextBlocks(withoutCode),
      ::allocateBlockId
    )
    rebuildTextFieldsAfterMerge()
    syncDerivedVoiceAndCodeLists()
  }

  fun deleteCodeBlockWithSnapshot(codeId: Long): Pair<Int, NoteBodyBlock.CodeBlock>? {
    val idx = bodyBlocks.indexOfFirst { it is NoteBodyBlock.CodeBlock && it.codeBlock.id == codeId }
    if (idx < 0) return null
    val snapshot = bodyBlocks[idx] as NoteBodyBlock.CodeBlock
    deleteCodeBlock(codeId)
    return idx to snapshot
  }

  fun restoreCodeBlockSnapshot(index: Int, block: NoteBodyBlock.CodeBlock) {
    val safeIdx = index.coerceIn(0, bodyBlocks.size)
    val updated = bodyBlocks.toMutableList().apply { add(safeIdx, block) }
    bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(updated, ::allocateBlockId)
    rebuildTextFieldsAfterMerge()
    syncDerivedVoiceAndCodeLists()
    persistNote()
  }

  fun insertScratchCardSmart() {
    insertConfiguredScratchCard(ScratchCardData(id = 0L, secretText = "", isRevealed = false))
  }

  fun insertConfiguredScratchCard(template: ScratchCardData) {
    val nextScratchId = (scratchCards.maxOfOrNull { it.id } ?: 0L) + 1L
    val scratchBlock = NoteBodyBlock.ScratchBlock(
      id = allocateBlockId(),
      scratchCard = template.copy(id = nextScratchId, isRevealed = false)
    )
    if (hadCursorFocusForInsert) {
      insertBlockAfterParagraph(
        block = scratchBlock,
        anchorBlockId = insertAnchorBlockId,
        anchorCursor = insertAnchorCursor,
        focusAfterTextBlock = false
      )
    } else {
      val last = bodyBlocks.lastOrNull()
      val updated = if (last is NoteBodyBlock.TextBlock && last.text.isEmpty() && bodyBlocks.size > 1) {
        bodyBlocks.dropLast(1) + scratchBlock + last
      } else {
        bodyBlocks + scratchBlock
      }
      bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(updated, ::allocateBlockId)
      rebuildTextFieldsAfterMerge()
    }
    hadCursorFocusForInsert = false
    syncDerivedVoiceAndCodeLists()
    persistNote()
  }

  fun updateScratchCard(updatedCard: ScratchCardData) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.ScratchBlock && block.scratchCard.id == updatedCard.id) {
        block.copy(scratchCard = updatedCard)
      } else block
    }
    syncDerivedVoiceAndCodeLists()
    persistNote()
  }

  fun deleteScratchCard(scratchId: Long) {
    val target = scratchCards.firstOrNull { it.id == scratchId }
    val withoutScratch = bodyBlocks.filterNot { it is NoteBodyBlock.ScratchBlock && it.scratchCard.id == scratchId }
    bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(
      NoteBodyBlockOps.mergeAdjacentTextBlocks(withoutScratch),
      ::allocateBlockId
    )
    rebuildTextFieldsAfterMerge()
    syncDerivedVoiceAndCodeLists()
    if (target != null && target.contentType == "image" && target.imagePath.isNotBlank()) {
      if (!imagePaths.contains(target.imagePath)) {
        com.example.data.NoteImageHelper.deleteImageFile(target.imagePath)
      }
    }
    persistNote()
  }

  fun permanentlyVanishScratchCard(context: android.content.Context, card: ScratchCardData) {
    val targetNoteId = effectiveNoteId
    if (targetNoteId > 0L) {
      com.example.data.CreatorScratchRestoreStore.recordFadedScratch(context, targetNoteId, card)
    }
    deleteScratchCard(card.id)
  }

  fun vanishRevealedTimedScratches(context: android.content.Context) {
    val expired = scratchCards.filter { it.timerSeconds > 0 && it.isRevealed }
    if (expired.isEmpty()) return
    expired.forEach { card ->
      if (effectiveNoteId > 0L) {
        com.example.data.CreatorScratchRestoreStore.recordFadedScratch(context, effectiveNoteId, card)
      }
    }
    val expiredIds = expired.map { it.id }.toSet()
    val withoutExpired = bodyBlocks.filterNot { it is NoteBodyBlock.ScratchBlock && it.scratchCard.id in expiredIds }
    bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(
      NoteBodyBlockOps.mergeAdjacentTextBlocks(withoutExpired),
      ::allocateBlockId
    )
    rebuildTextFieldsAfterMerge()
    syncDerivedVoiceAndCodeLists()
    expired.forEach { card ->
      if (card.contentType == "image" && card.imagePath.isNotBlank() && !imagePaths.contains(card.imagePath)) {
        com.example.data.NoteImageHelper.deleteImageFile(card.imagePath)
      }
    }
  }

  fun insertDateAtCursor(includeTime: Boolean) {
    val pattern = if (includeTime) "d MMM yyyy, h:mm a" else "d MMM yyyy"
    val stamp = SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
    val targetId = if (hadCursorFocusForInsert) insertAnchorBlockId else resolveTargetTextBlockId()
    focusTextBlock(targetId)
    val cur = textFieldForBlock(targetId)
    val pos = if (hadCursorFocusForInsert) {
      insertAnchorCursor.coerceIn(0, cur.text.length)
    } else {
      cur.selection.end.coerceIn(0, cur.text.length)
    }
    val before = cur.text.substring(0, pos)
    val after = cur.text.substring(pos)
    val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace()
    val insertChunk = (if (needsLeadingSpace) " " else "") + stamp
    val nextText = before + insertChunk + after
    val nextCursor = before.length + insertChunk.length
    updateActiveContentField(TextFieldValue(nextText, TextRange(nextCursor)))
    hadCursorFocusForInsert = false
  }

  fun replaceImagePath(oldPath: String, newPath: String) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.ImageBlock && block.imagePath == oldPath) {
        block.copy(imagePath = newPath)
      } else block
    }
    imagePaths = NoteBodyBlockOps.orderedImagePaths(bodyBlocks)
    if (imageFitModes.contains(oldPath)) {
      imageFitModes = (imageFitModes - oldPath) + newPath
    }
    imageCropBiases = imageCropBiases - oldPath
    imagePans = imagePans - oldPath
    if (selectedImagePath == oldPath) selectedImagePath = newPath
    if (menuImagePath == oldPath) menuImagePath = null
    persistNote()
  }

  fun deleteVoiceNote(vn: VoiceNoteData) {
    val withoutVoice = bodyBlocks.filterNot {
      it is NoteBodyBlock.VoiceBlock && (it.voiceNote.id == vn.id || it.voiceNote.filePath == vn.filePath)
    }
    bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(
      NoteBodyBlockOps.mergeAdjacentTextBlocks(withoutVoice),
      ::allocateBlockId
    )
    rebuildTextFieldsAfterMerge()
    syncDerivedVoiceAndCodeLists()
    persistNote()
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
    val targetId = if (hadCursorFocusForInsert) insertAnchorBlockId else resolveTargetTextBlockId()
    val targetIndex = bodyBlocks.indexOfFirst { it.id == targetId && it is NoteBodyBlock.TextBlock }
      .takeIf { it >= 0 }
      ?: bodyBlocks.indexOfFirst { it.id == resolveTargetTextBlockId() && it is NoteBodyBlock.TextBlock }
    if (targetIndex < 0) return
    val targetBlock = bodyBlocks[targetIndex] as NoteBodyBlock.TextBlock
    val tfv = textFieldForBlock(targetBlock.id)
    val rawCursor = if (hadCursorFocusForInsert) insertAnchorCursor else tfv.selection.end
    val cursor = rawCursor.coerceIn(0, targetBlock.text.length)
    hadCursorFocusForInsert = false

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
    imagePans = imagePans - imgPath
    if (selectedImagePath == imgPath) {
      selectedImagePath = null
      isCropPanActive = false
    }
    if (menuImagePath == imgPath) {
      menuImagePath = null
    }
    persistNote()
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
    if (selectedDrawBlockId == drawBlockId) selectedDrawBlockId = null
    if (menuDrawBlockId == drawBlockId) menuDrawBlockId = null
    val remainingDraws = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    hasInlineDrawBox = remainingDraws.isNotEmpty()
    strokes = remainingDraws.firstOrNull()?.strokes.orEmpty()
  }

  fun addStrokeToDrawBlock(drawBlockId: Long, stroke: DoodleStrokeData) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId) {
        block.copy(strokes = block.strokes + stroke, aspectRatio = 0f)
      } else block
    }
    drawUndoneStacks = drawUndoneStacks - drawBlockId
    val active = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == drawBlockId }
    if (active != null) {
      strokes = active.strokes
    }
  }

  fun replaceLastStrokeInDrawBlock(drawBlockId: Long, replacement: DoodleStrokeData) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId && block.strokes.isNotEmpty()) {
        block.copy(strokes = block.strokes.dropLast(1) + replacement)
      } else block
    }
    val active = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == drawBlockId }
    if (active != null) {
      strokes = active.strokes
    }
  }

  fun updateStrokeAtInDrawBlock(drawBlockId: Long, index: Int, updated: DoodleStrokeData) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId && index in block.strokes.indices) {
        val next = block.strokes.toMutableList().apply { this[index] = updated }
        block.copy(strokes = next)
      } else block
    }
    val active = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == drawBlockId }
    if (active != null) {
      strokes = active.strokes
    }
  }

  fun deleteStrokeAtInDrawBlock(drawBlockId: Long, index: Int) {
    var removed: DoodleStrokeData? = null
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId && index in block.strokes.indices) {
        removed = block.strokes[index]
        val next = block.strokes.toMutableList().apply { removeAt(index) }
        block.copy(strokes = next)
      } else block
    }
    removed?.let { popped ->
      val prevUndone = drawUndoneStacks[drawBlockId].orEmpty()
      drawUndoneStacks = drawUndoneStacks + (drawBlockId to (prevUndone + popped))
    }
    val active = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == drawBlockId }
    if (active != null) {
      strokes = active.strokes
    }
    persistNote()
  }

  fun toggleDrawBlockFrameless(drawBlockId: Long) {
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId) {
        block.copy(isFrameless = !block.isFrameless)
      } else block
    }
    persistNote()
  }

  fun resizeImageBlock(imagePath: String, heightDp: Float) {
    val clampedH = heightDp.coerceIn(120f, 520f)
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.ImageBlock && block.imagePath == imagePath) {
        block.copy(heightDp = clampedH)
      } else block
    }
  }

  fun resizeDrawBlock(drawBlockId: Long, heightDp: Float, widthFraction: Float) {
    val clampedH = heightDp.coerceIn(120f, 520f)
    val clampedW = widthFraction.coerceIn(0.45f, 1f)
    bodyBlocks = bodyBlocks.map { block ->
      if (block is NoteBodyBlock.DrawBlock && block.id == drawBlockId) {
        val preservedAr = if (block.aspectRatio > 0.05f) {
          block.aspectRatio
        } else if (block.strokes.isNotEmpty()) {
          ((320f * block.widthFraction) / block.heightDp.coerceAtLeast(120f)).coerceIn(0.45f, 2.5f)
        } else 0f
        block.copy(heightDp = clampedH, widthFraction = clampedW, aspectRatio = preservedAr)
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
    val targetId = fullPageTargetDrawBlockId
    val existingDraw = targetId?.let { id ->
      bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == id }
    }
    val ar = fullPageCanvasAspectRatio.takeIf { it > 0.1f }?.coerceIn(0.40f, 1.8f) ?: 0.56f
    if (existingDraw == null) {
      val naturalHeight = (320f / ar).coerceIn(240f, 440f)
      val block = NoteBodyBlock.DrawBlock(
        id = allocateBlockId(),
        strokes = strokes,
        heightDp = naturalHeight,
        widthFraction = 1f,
        aspectRatio = ar
      )
      if (hadCursorFocusForInsert) {
        insertBlockAfterParagraph(
          block = block,
          anchorBlockId = insertAnchorBlockId,
          anchorCursor = insertAnchorCursor,
          focusAfterTextBlock = false
        )
        hadCursorFocusForInsert = false
      } else {
        val hasExistingContent = bodyBlocks.any {
          (it is NoteBodyBlock.TextBlock && it.text.isNotBlank()) || it !is NoteBodyBlock.TextBlock
        }
        val updated = if (hasExistingContent) {
          val last = bodyBlocks.lastOrNull()
          if (last is NoteBodyBlock.TextBlock && last.text.isEmpty() && bodyBlocks.size > 1) {
            bodyBlocks.dropLast(1) + block + last
          } else {
            bodyBlocks + block
          }
        } else {
          listOf(block) + bodyBlocks
        }
        bodyBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(updated, ::allocateBlockId)
        rebuildTextFieldsAfterMerge()
      }
      fullPageTargetDrawBlockId = block.id
      inlineBoxHeightDp = naturalHeight
      inlineBoxWidthFrac = 1f
      hasInlineDrawBox = true
    } else {
      bodyBlocks = bodyBlocks.map { block ->
        if (block is NoteBodyBlock.DrawBlock && block.id == existingDraw.id) {
          block.copy(strokes = strokes, aspectRatio = ar)
        } else block
      }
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
    hasLoadedExistingNote = true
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

    val nonEmptyChecklist = extras.checklist.filter { it.text.isNotBlank() || it.checked }
    checklistItems = nonEmptyChecklist
    isChecklistMode = nonEmptyChecklist.isNotEmpty()
    val existingImages = extras.images.filter { File(it).exists() }
    overlayStrokes = extras.overlayStrokes
    undoneOverlayStrokes = emptyList()
    backgroundPattern = extras.backgroundPattern
    expiresAt = extras.expiresAt
    codeBlocks = extras.codeBlocks
    scratchCards = extras.scratchCards
    voiceNotes = extras.voiceNotes.filter { File(it.filePath).exists() }
    attachedMusic = extras.attachedMusic?.takeIf { m ->
      m.mode != "my_song" || (m.songPath.isNotBlank() && File(m.songPath).exists())
    }
    isMusicCardDismissed = false
    croppingExistingImagePath = null
    versionHistory = extras.versionHistory
    isPinnedNotification = extras.isPinnedNotification
    isBiometricLocked = extras.isBiometricLocked
    isViewOnce = extras.isViewOnce
    sharePacketId = extras.sharePacketId
    preventScreenshot = extras.preventScreenshot
    isReceivedNote = extras.isReceivedNote
    receivedAtMs = extras.receivedAtMs
    signature = extras.signature
    showInlineSignatureDiff = true
    if (extras.isViewOnce || isReceivedProtected) {
      isReadOnlyMode = true
    }
    savedLink = existing.toSavedLinkData(extras)

    val maxAcrossExtras = maxOf(
      extras.bodyBlocks.maxOfOrNull { it.id } ?: 1L,
      extras.pages.maxOfOrNull { pg -> maxOf(pg.id, pg.bodyBlocks.maxOfOrNull { it.id } ?: 1L) } ?: 1L
    )
    if (extras.pages.size >= 2) {
      nextBlockIdCounter = maxAcrossExtras + 1L
      pages = extras.pages
      val resumeIdx = extras.lastPageIndex.coerceIn(0, extras.pages.lastIndex)
      currentPageIndex = resumeIdx
      applyPageToLiveState(extras.pages[resumeIdx])
    } else {
      pages = emptyList()
      currentPageIndex = 0
      val existingVoiceNotes = extras.voiceNotes.filter { File(it.filePath).exists() }
      val loadedBlocks: List<NoteBodyBlock> = if (extras.bodyBlocks.isNotEmpty()) {
        val filtered = extras.bodyBlocks.filter { block ->
          when (block) {
            is NoteBodyBlock.ImageBlock -> File(block.imagePath).exists()
            is NoteBodyBlock.VoiceBlock -> File(block.voiceNote.filePath).exists()
            else -> true
          }
        }.toMutableList()
        val maxId = filtered.maxOfOrNull { it.id } ?: 1L
        nextBlockIdCounter = maxOf(maxId, maxAcrossExtras) + 1L
        // Migrate any legacy voiceNotes not yet in bodyBlocks to top
        val existingVoicePaths = filtered.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote.filePath }.toSet()
        val missingVoices = existingVoiceNotes.filter { it.filePath !in existingVoicePaths }
        if (missingVoices.isNotEmpty()) {
          val voiceBlocks = missingVoices.map { NoteBodyBlock.VoiceBlock(id = allocateBlockId(), voiceNote = it) }
          filtered.addAll(0, voiceBlocks)
        }
        // Migrate any legacy codeBlocks not yet in bodyBlocks to bottom
        val existingCodeIds = filtered.filterIsInstance<NoteBodyBlock.CodeBlock>().map { it.codeBlock.id }.toSet()
        val missingCodes = extras.codeBlocks.filter { it.text.isNotBlank() && it.id !in existingCodeIds }
        missingCodes.forEach { cb ->
          filtered.add(NoteBodyBlock.CodeBlock(id = allocateBlockId(), codeBlock = cb))
        }
        val existingScratchIds = filtered.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard.id }.toSet()
        val missingScratches = extras.scratchCards.filter { it.id !in existingScratchIds }
        missingScratches.forEach { sc ->
          filtered.add(NoteBodyBlock.ScratchBlock(id = allocateBlockId(), scratchCard = sc))
        }
        NoteBodyBlockOps.ensureTrailingTextBlock(filtered, ::allocateBlockId)
      } else {
        nextBlockIdCounter = 1L
        val legacy = mutableListOf<NoteBodyBlock>()
        existingVoiceNotes.forEach { vn ->
          legacy.add(NoteBodyBlock.VoiceBlock(id = allocateBlockId(), voiceNote = vn))
        }
        existingImages.forEach { path ->
          legacy.add(NoteBodyBlock.ImageBlock(id = allocateBlockId(), imagePath = path))
        }
        val d = extras.doodle
        val treatAsFullPage = d != null && d.isFullPage &&
          migratedText.isBlank() && checklistItems.isEmpty() && existingImages.isEmpty() &&
          codeBlocks.isEmpty() && overlayStrokes.isEmpty() && existingVoiceNotes.isEmpty()
        if (d != null && !treatAsFullPage) {
          legacy.add(
            NoteBodyBlock.DrawBlock(
              id = allocateBlockId(),
              strokes = d.strokes,
              heightDp = d.heightDp.coerceIn(120f, 520f),
              widthFraction = d.widthFraction.coerceIn(0.45f, 1f),
              aspectRatio = if (d.aspectRatio > 0f) d.aspectRatio else if (d.isFullPage) 0.56f else 0f,
              isFrameless = d.isFrameless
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
        extras.codeBlocks.filter { it.text.isNotBlank() }.forEach { cb ->
          legacy.add(NoteBodyBlock.CodeBlock(id = allocateBlockId(), codeBlock = cb))
        }
        extras.scratchCards.forEach { sc ->
          legacy.add(NoteBodyBlock.ScratchBlock(id = allocateBlockId(), scratchCard = sc))
        }
        NoteBodyBlockOps.ensureTrailingTextBlock(legacy, ::allocateBlockId)
      }

      bodyBlocks = loadedBlocks
      syncDerivedVoiceAndCodeLists()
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
      imagePans = extras.imagePans.filterKeys { p -> imagePaths.contains(p) }
      selectedImagePath = null
      isCropPanActive = false

      val drawBlocks = loadedBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
      hasInlineDrawBox = drawBlocks.isNotEmpty()
      activeDrawBlockId = null
      fullPageTargetDrawBlockId = null
      activeResizeDrawBlockId = null
      drawUndoneStacks = emptyMap()
      extras.doodle?.let { d ->
        strokes = d.strokes
        inlineBoxHeightDp = d.heightDp.coerceIn(120f, 520f)
        inlineBoxWidthFrac = d.widthFraction.coerceIn(0.45f, 1f)
        if (d.aspectRatio > 0.1f) {
          fullPageCanvasAspectRatio = d.aspectRatio
        }
        if (d.isFullPage && migratedText.isBlank() && checklistItems.isEmpty() && imagePaths.isEmpty() &&
          codeBlocks.isEmpty() && overlayStrokes.isEmpty() && drawBlocks.isEmpty()
        ) {
          isFullPageDraw = true
        }
      }
    }
  }

  fun buildExtrasJson(): String {
    val cleanChecklist = checklistItems.filter { it.text.isNotBlank() }
    val syncedCodeBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.CodeBlock>().map { it.codeBlock }
    val cleanCodeBlocks = (if (syncedCodeBlocks.isNotEmpty()) syncedCodeBlocks else codeBlocks).filter { it.text.isNotBlank() }
    val syncedVoiceNotes = bodyBlocks.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote }
    val cleanVoiceNotes = (if (syncedVoiceNotes.isNotEmpty()) syncedVoiceNotes else voiceNotes).filter { File(it.filePath).exists() }
    val orderedImgs = NoteBodyBlockOps.orderedImagePaths(bodyBlocks)
    val drawBlocks = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
    val firstDraw = drawBlocks.firstOrNull()
    val plainText = combinedBodyText()

    val doodleData = when {
      isFullPageDraw && plainText.isBlank() && cleanChecklist.isEmpty() && orderedImgs.isEmpty() && cleanCodeBlocks.isEmpty() -> {
        DoodleBlockData(
          strokes = strokes,
          heightDp = inlineBoxHeightDp.coerceIn(120f, 520f),
          widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f),
          isFullPage = true,
          aspectRatio = fullPageCanvasAspectRatio.takeIf { it > 0.1f } ?: 0.56f
        )
      }
      firstDraw != null -> {
        DoodleBlockData(
          strokes = firstDraw.strokes,
          heightDp = firstDraw.heightDp.coerceIn(120f, 520f),
          widthFraction = firstDraw.widthFraction.coerceIn(0.45f, 1f),
          isFullPage = false,
          aspectRatio = firstDraw.aspectRatio,
          isFrameless = firstDraw.isFrameless
        )
      }
      strokes.isNotEmpty() -> {
        DoodleBlockData(
          strokes = strokes,
          heightDp = inlineBoxHeightDp.coerceIn(120f, 520f),
          widthFraction = inlineBoxWidthFrac.coerceIn(0.45f, 1f),
          isFullPage = false,
          aspectRatio = fullPageCanvasAspectRatio.takeIf { it > 0.1f } ?: 0f
        )
      }
      else -> null
    }

    val singleTextBlock = bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().singleOrNull()
    val persistBlocks = bodyBlocks.any { it !is NoteBodyBlock.TextBlock } ||
      bodyBlocks.count { it is NoteBodyBlock.TextBlock } > 1

    val syncedScratchCards = bodyBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard }
    val updatedPages = buildUpdatedPagesSnapshot()
    return NoteExtrasCodec.encode(
      NoteExtrasData(
        isChecklistMode = cleanChecklist.isNotEmpty(),
        checklist = cleanChecklist,
        doodle = doodleData,
        images = orderedImgs,
        backgroundPattern = backgroundPattern,
        richSpans = singleTextBlock?.richSpans ?: richSpans,
        lineHeadings = singleTextBlock?.lineHeadings ?: lineHeadings,
        expiresAt = expiresAt,
        codeBlocks = cleanCodeBlocks,
        scratchCards = syncedScratchCards,
        versionHistory = versionHistory,
        isPinnedNotification = isPinnedNotification,
        isBiometricLocked = isBiometricLocked,
        savedLink = savedLink,
        overlayStrokes = overlayStrokes,
        imageFitModes = imageFitModes.filter { p -> orderedImgs.contains(p) }.toSet(),
        imageCropBiases = imageCropBiases.filterKeys { p -> orderedImgs.contains(p) },
        imagePans = imagePans.filter { (p, pan) -> orderedImgs.contains(p) && !pan.isDefault },
        bodyBlocks = if (persistBlocks) bodyBlocks else emptyList(),
        voiceNotes = cleanVoiceNotes,
        attachedMusic = attachedMusic,
        isViewOnce = isViewOnce,
        sharePacketId = sharePacketId,
        preventScreenshot = preventScreenshot,
        isReceivedNote = isReceivedNote,
        receivedAtMs = receivedAtMs,
        signature = signature,
        pages = if (updatedPages.size >= 2) updatedPages else emptyList(),
        lastPageIndex = if (updatedPages.size >= 2) currentPageIndex.coerceIn(0, updatedPages.lastIndex) else 0
      )
    )
  }

  fun applySignature(strokes: List<DoodleStrokeData>) {
    if (isReceivedNote || isReadOnlyMode || isReceivedProtected || isViewOnce) return
    val clean = strokes.filter { it.points.isNotEmpty() }
    if (clean.isEmpty()) return
    signature = com.example.data.NoteSignatureData(
      strokes = clean,
      signedAtMs = System.currentTimeMillis(),
      signedTitle = title,
      signedContent = allPagesPlainText()
    )
    showInlineSignatureDiff = true
    persistNote()
  }

  fun isCompletelyBlank(): Boolean {
    val hasChecklistText = checklistItems.any { it.text.isNotBlank() || it.checked }
    val hasAttachedMusic = attachedMusic != null
    val hasSignature = signature != null
    val isLink = savedLink != null || note?.isLinkCard == true
    if (hasMultiPages) {
      val updatedPages = buildUpdatedPagesSnapshot()
      val anyPageContent = updatedPages.any { pg ->
        pg.plainText().isNotBlank() ||
          pg.allDrawStrokesCount() > 0 ||
          pg.images.isNotEmpty() ||
          pg.voiceNotes.isNotEmpty() ||
          pg.codeBlocks.any { it.text.isNotBlank() } ||
          pg.scratchCards.isNotEmpty()
      }
      return !isLink && title.isBlank() && !hasChecklistText && !hasAttachedMusic && !hasSignature && !anyPageContent
    }
    val hasCodeBlockText = codeBlocks.any { it.text.isNotBlank() }
    val hasScratchCards = scratchCards.isNotEmpty()
    val hasAnyDrawStrokes = strokes.isNotEmpty() ||
      bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().any { it.strokes.isNotEmpty() }
    val hasAnyImages = bodyBlocks.any { it is NoteBodyBlock.ImageBlock } || imagePaths.isNotEmpty()
    val hasVoiceNotes = voiceNotes.isNotEmpty()
    return !isLink &&
      title.isBlank() &&
      combinedBodyText().isBlank() &&
      !hasChecklistText &&
      !hasCodeBlockText &&
      !hasScratchCards &&
      !hasAnyDrawStrokes &&
      overlayStrokes.isEmpty() &&
      !hasAnyImages &&
      !hasVoiceNotes &&
      !hasAttachedMusic &&
      !hasSignature
  }

  fun dismissInlineDrawFocus() {
    if (isInlineDrawActive || isResizeMode || showInlineBrushPopover || showInlineStampPicker || activeDrawBlockId != null || activeResizeDrawBlockId != null || activeStamp != null) {
      isInlineDrawActive = false
      isResizeMode = false
      showInlineBrushPopover = false
      showInlineStampPicker = false
      activeStamp = null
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
      val wasPanActive = isCropPanActive
      selectedImagePath = null
      isCropPanActive = false
      if (wasPanActive) persistNote()
    }
    if (selectedDrawBlockId != null) {
      selectedDrawBlockId = null
    }
    dismissInlineDrawFocus()
  }

  fun persistNote(overrideHidden: Boolean = isHidden) {
    if (isViewOnce) return
    if (noteId > 0L && !hasLoadedExistingNote) return
    if (noteId > 0L && effectiveNoteId <= 0L) {
      effectiveNoteId = noteId
    }
    val isBlankSnapshot = isCompletelyBlank()
    val titleSnapshot = title
    val bodySnapshot = allPagesPlainText()
    val colorSnapshot = color
    val pinnedSnapshot = isPinned
    val labelsSnapshot = assignedLabels.joinToString(", ")
    val extrasSnapshot = buildExtrasJson()
    val reminderSnapshot = reminderTime
    val existingNoteSnapshot = note

    viewModel.viewModelScope.launch(NonCancellable) {
      persistMutex.withLock {
        val currentId = if (effectiveNoteId > 0L) effectiveNoteId else noteId
        if (!isBlankSnapshot) {
          val savedId = viewModel.saveNoteSuspending(
            id = currentId,
            title = titleSnapshot,
            content = bodySnapshot,
            color = colorSnapshot,
            isPinned = pinnedSnapshot,
            isHidden = overrideHidden,
            labels = labelsSnapshot,
            checklistJson = extrasSnapshot,
            reminderTime = reminderSnapshot
          )
          if (savedId > 0L) {
            effectiveNoteId = savedId
          }
        } else if (currentId != 0L) {
          existingNoteSnapshot?.let { viewModel.deletePermanently(it) }
        }
      }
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
