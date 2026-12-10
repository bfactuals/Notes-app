package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ChecklistItemData
import com.example.data.NoteImageHelper
import com.example.ui.theme.VeilTextStyles
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.NoteBackgroundPatternOverlay
import com.example.ui.components.detectUrls
import com.example.ui.components.findMatchRanges
import com.example.ui.components.formatCountdownBadge
import com.example.ui.components.formatReminderChip
import com.example.ui.components.isReminderPast
import com.example.ui.components.lineIndicesForSelection
import com.example.ui.components.stylesActiveAtCursor
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(
  viewModel: VeilViewModel,
  noteId: Long,
  initialMode: String = "text",
  onBack: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val textToolbar = LocalTextToolbar.current
  val uriHandler = LocalUriHandler.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val defaultNoteColor by viewModel.defaultNoteColor.collectAsState()
  val allLabels by viewModel.allLabels.collectAsState()
  val enableSharing by viewModel.enableSharing.collectAsState()
  val moveTickedToBottom by viewModel.moveTickedToBottom.collectAsState()
  val proFeatures by viewModel.proFeatures.collectAsState()
  val hdImageEnabled by viewModel.hdImageEnabled.collectAsState()

  val state = rememberNoteEditorState(noteId = noteId, initialMode = initialMode, viewModel = viewModel)

  val formatting = remember(state, haptic, focusManager, keyboardController, textToolbar, proFeatures) {
    NoteEditorFormattingController(
      getContentField = { state.contentField },
      setContentField = { state.updateActiveContentField(it) },
      getRichSpans = { state.richSpans },
      setRichSpans = { state.updateActiveRichSpans(it) },
      getLineHeadings = { state.lineHeadings },
      setLineHeadings = { state.updateActiveLineHeadings(it) },
      getPendingInlineStyles = { state.pendingInlineStyles },
      setPendingInlineStyles = { state.pendingInlineStyles = it },
      getTextUndoStack = { state.textUndoStack },
      setTextUndoStack = { state.textUndoStack = it },
      getTextRedoStack = { state.textRedoStack },
      setTextRedoStack = { state.textRedoStack = it },
      getLastUndoPushTime = { state.lastUndoPushTime },
      setLastUndoPushTime = { state.lastUndoPushTime = it },
      getLastNonEmptySelection = { state.lastNonEmptySelection },
      setLastNonEmptySelection = { state.lastNonEmptySelection = it },
      getLastNonEmptySelectionMs = { state.lastNonEmptySelectionMs },
      setLastNonEmptySelectionMs = { state.lastNonEmptySelectionMs = it },
      haptic = haptic,
      focusManager = focusManager,
      keyboardController = keyboardController,
      textToolbar = textToolbar,
      proFeatures = proFeatures
    )
  }

  LaunchedEffect(state.activePanel) {
    if (state.activePanel != ActiveEditorPanel.NONE) {
      formatting.dismissKeyboardAndSelection()
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  val isSecuredEditor = state.isHidden || state.isBiometricLocked
  LaunchedEffect(isSecuredEditor) {
    viewModel.setStealthEditorOpen(isSecuredEditor)
  }
  DisposableEffect(lifecycleOwner, state) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE) {
        state.persistNote()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      viewModel.setStealthEditorOpen(false)
    }
  }

  val mediaController = rememberNoteEditorMediaController(
    context = context,
    scope = scope,
    snackbarHostState = snackbarHostState,
    isChecklistMode = state.isChecklistMode,
    isHdImage = hdImageEnabled,
    onAppendContentText = { spoken ->
      formatting.pushTextUndoSnapshot(force = true)
      state.appendTextToActiveBlock(spoken, doubleNewline = false)
      state.textRedoStack = emptyList()
    },
    onAddChecklistItem = { spoken ->
      val nextId = (state.checklistItems.maxOfOrNull { it.id } ?: 0L) + 1L
      state.checklistItems = state.checklistItems + ChecklistItemData(nextId, spoken, false)
    },
    onImagesAdded = { added ->
      state.insertImagesAtCursor(added)
    },
    onSetReminderTime = { ts ->
      state.reminderTime = ts
      state.nowTick = System.currentTimeMillis()
    }
  )

  val actions = rememberNoteEditorDockedBarActions(
    state = state,
    formatting = formatting,
    mediaController = mediaController,
    viewModel = viewModel,
    context = context,
    scope = scope,
    snackbarHostState = snackbarHostState,
    onBack = onBack
  )

  LaunchedEffect(state.expiresAt, state.reminderTime) {
    if (state.expiresAt > 0L || state.reminderTime > 0L) {
      while (true) {
        val now = System.currentTimeMillis()
        state.nowTick = now
        if (state.expiresAt > 0L && state.expiresAt <= now) {
          state.note?.let { viewModel.deletePermanently(it) }
          onBack()
          break
        }
        delay(30_000L)
      }
    }
  }

  LaunchedEffect(noteId, initialMode) {
    if (noteId != 0L) {
      viewModel.getNoteById(noteId)?.let { state.loadFromNote(it) }
    } else {
      state.color = defaultNoteColor
      if (initialMode == "voice") mediaController.requestVoiceInput()
    }
  }

  BackHandler {
    when {
      state.extractedOcrText != null -> state.extractedOcrText = null
      state.viewingImageIndex != null -> state.viewingImageIndex = null
      state.selectedImagePath != null -> {
        state.selectedImagePath = null
        state.isCropPanActive = false
      }
      state.showInlineBrushPopover -> state.showInlineBrushPopover = false
      state.activePanel != ActiveEditorPanel.NONE -> state.activePanel = ActiveEditorPanel.NONE
      state.showFindBar -> {
        state.showFindBar = false
        state.findQuery = ""
      }
      state.isAnnotatingOverNote -> {
        state.isAnnotatingOverNote = false
        state.showInlineBrushPopover = false
      }
      state.isResizeMode || state.activeResizeDrawBlockId != null -> {
        state.isResizeMode = false
        state.activeResizeDrawBlockId = null
      }
      state.isInlineDrawActive || state.activeDrawBlockId != null -> {
        state.dismissInlineDrawFocus()
      }
      state.isFullPageDraw && (state.combinedBodyText().isNotBlank() || state.checklistItems.isNotEmpty() || state.imagePaths.isNotEmpty()) -> {
        state.isFullPageDraw = false
        state.promoteFullPageStrokesToInlineBlock()
      }
      else -> {
        state.persistNote()
        onBack()
      }
    }
  }

  if (state.isFullPageDraw) {
    NoteEditorFullPageDrawHost(state = state, onBack = onBack)
    return
  }

  NoteEditorDialogsHandler(
    state = state,
    formatting = formatting,
    mediaController = mediaController,
    viewModel = viewModel,
    allLabels = allLabels,
    enableSharing = enableSharing,
    context = context,
    scope = scope,
    snackbarHostState = snackbarHostState
  )

  val strokePalette = remember(colors) { colors.drawingPalette() }
  val combinedText = remember(state.bodyBlocks) { state.combinedBodyText() }
  val findMatches = remember(combinedText, state.findQuery) {
    findMatchRanges(combinedText, state.findQuery)
  }
  LaunchedEffect(findMatches.size) {
    state.activeFindIndex = if (findMatches.isEmpty()) 0 else state.activeFindIndex.coerceIn(0, findMatches.lastIndex)
  }

  val activeHeadingLevel = remember(state.contentField.text, state.contentField.selection, state.lineHeadings) {
    val lines = lineIndicesForSelection(state.contentField.text, state.contentField.selection)
    val first = state.lineHeadings[lines.first] ?: 0
    if (lines.all { (state.lineHeadings[it] ?: 0) == first }) first else 0
  }
  val activeInlineStyles = remember(state.contentField.text, state.contentField.selection, state.richSpans, state.pendingInlineStyles) {
    if (state.contentField.selection.collapsed) state.pendingInlineStyles
    else stylesActiveAtCursor(state.richSpans, state.contentField.selection, state.contentField.text.length)
  }
  val detectedUrls = remember(combinedText) { detectUrls(combinedText) }

  val isColoredNote = state.color != "plain" && state.color != "white"
  val targetScreenBg = if (!isColoredNote) colors.bg else colors.noteCardColor(state.color)
  val targetTonalSurface = colors.noteTonalColor(state.color)
  val targetSheetSurface = colors.noteSheetColor(state.color)
  val colorAnimSpec = tween<androidx.compose.ui.graphics.Color>(
    durationMillis = if (reduceMotion) 0 else 260,
    easing = FastOutSlowInEasing
  )
  val screenBg by animateColorAsState(targetScreenBg, colorAnimSpec, label = "editor_screen_bg")
  val tonalSurfaceColor by animateColorAsState(targetTonalSurface, colorAnimSpec, label = "editor_tonal_bg")
  val sheetSurfaceColor by animateColorAsState(targetSheetSurface, colorAnimSpec, label = "editor_sheet_bg")
  val density = LocalDensity.current
  val slideOffsetPx = with(density) { 24.dp.roundToPx() }
  val countdownBadge = remember(state.expiresAt, state.nowTick) {
    if (state.expiresAt > state.nowTick) formatCountdownBadge(state.expiresAt, state.nowTick) else ""
  }
  val reminderLabel = remember(state.reminderTime) { formatReminderChip(state.reminderTime) }
  val reminderIsPast = remember(state.reminderTime, state.nowTick) { isReminderPast(state.reminderTime, state.nowTick) }
  val scrollState = rememberScrollState()

  Scaffold(
    containerColor = screenBg,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
          .navigationBarsPadding()
          .imePadding()
          .padding(bottom = 64.dp)
      )
    }
  ) { _ ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(screenBg)
    ) {
      NoteBackgroundPatternOverlay(
        pattern = state.backgroundPattern,
        tint = colors.text,
        modifier = Modifier.fillMaxSize()
      )

      Column(modifier = Modifier.fillMaxSize()) {
        NoteEditorTopBar(
          state = state,
          formatting = formatting,
          screenBg = screenBg,
          tonalSurfaceColor = tonalSurfaceColor,
          isColoredNote = isColoredNote,
          findMatchCount = findMatches.size,
          haptic = haptic,
          onBack = onBack
        )

        NoteEditorBody(
          title = state.title,
          onTitleChange = { state.title = it },
          bodyBlocks = state.bodyBlocks,
          textFieldValues = state.textFieldValues,
          pendingFocusTextBlockId = state.pendingFocusTextBlockId,
          onConsumePendingFocus = { state.pendingFocusTextBlockId = null },
          onFocusTextBlock = { blockId -> state.focusTextBlock(blockId) },
          onTextBlockChange = { blockId, nextVal ->
            state.focusTextBlock(blockId)
            formatting.handleBodyChange(nextVal)
          },
          showFindBar = state.showFindBar,
          findQuery = state.findQuery,
          activeFindIndex = if (findMatches.isNotEmpty()) state.activeFindIndex else -1,
          isReadOnlyMode = state.isReadOnlyMode,
          orderedImagePaths = state.imagePaths,
          imageCropBiases = state.imageCropBiases,
          selectedImagePath = state.selectedImagePath,
          isCropPanActive = state.isCropPanActive,
          onSelectImage = { path ->
            if (path != null) {
              state.activePanel = ActiveEditorPanel.NONE
              state.showFormatBar = false
              state.dismissInlineDrawFocus()
              if (state.selectedImagePath != path) {
                state.isCropPanActive = false
              }
            } else {
              state.isCropPanActive = false
            }
            state.selectedImagePath = path
          },
          onToggleCropPan = {
            state.isCropPanActive = !state.isCropPanActive
          },
          onImageCropBiasChange = { imgPath, bias ->
            state.imageCropBiases = state.imageCropBiases + (imgPath to bias.coerceIn(-1f, 1f))
          },
          onDeleteImage = { imgPath ->
            state.deleteImageByPath(imgPath)
            NoteImageHelper.deleteImageFile(imgPath)
            scope.launch { snackbarHostState.showSnackbar("Image deleted.") }
          },
          onImageClick = { state.viewingImageIndex = it },
          countdownBadge = countdownBadge,
          reminderLabel = reminderLabel,
          reminderIsPast = reminderIsPast,
          isPinnedNotification = state.isPinnedNotification,
          isBiometricLocked = state.isBiometricLocked,
          assignedLabels = state.assignedLabels,
          onCountdownClick = { state.activePanel = ActiveEditorPanel.TIMER },
          onReminderClick = { state.showReminderDialog = true },
          onPinnedNotifClick = actions.onTogglePinNotification,
          onBiometricLockClick = actions.onToggleBiometricLock,
          onLabelClick = { state.showLabelDialog = true },
          activeDrawBlockId = state.activeDrawBlockId,
          activeResizeDrawBlockId = state.activeResizeDrawBlockId,
          isAnnotatingOverNote = state.isAnnotatingOverNote,
          selectedTool = state.selectedTool,
          selectedColorIndex = state.selectedColorIndex,
          toolStrokeSizes = state.toolStrokeSizes,
          overlayStrokes = state.overlayStrokes,
          onInlineGestureLockChanged = { state.isInlineGestureLocked = it },
          onInlineDrawStart = { state.showInlineBrushPopover = false },
          onEnterInlineDrawMode = { drawBlockId ->
            state.selectedImagePath = null
            state.isCropPanActive = false
            state.activePanel = ActiveEditorPanel.NONE
            state.showFormatBar = false
            state.isAnnotatingOverNote = false
            state.isResizeMode = false
            state.activeResizeDrawBlockId = null
            state.activeDrawBlockId = drawBlockId
            state.isInlineDrawActive = true
            state.showInlineBrushPopover = false
          },
          onEnterInlineResizeMode = { drawBlockId ->
            state.selectedImagePath = null
            state.isCropPanActive = false
            state.activePanel = ActiveEditorPanel.NONE
            state.showFormatBar = false
            state.isAnnotatingOverNote = false
            state.isInlineDrawActive = false
            state.activeDrawBlockId = null
            state.showInlineBrushPopover = false
            state.activeResizeDrawBlockId = drawBlockId
            state.isResizeMode = true
          },
          onDismissEditorOverlays = { state.dismissEditorOverlays() },
          onInlineResize = { drawBlockId, h, w -> state.resizeDrawBlock(drawBlockId, h, w) },
          onAddInlineStroke = { drawBlockId, stroke -> state.addStrokeToDrawBlock(drawBlockId, stroke) },
          onAddOverlayStroke = { state.overlayStrokes = state.overlayStrokes + it; state.undoneOverlayStrokes = emptyList() },
          onDeleteInlineDrawBox = { drawBlockId -> state.deleteDrawBlock(drawBlockId) },
          isChecklistMode = state.isChecklistMode,
          checklistItems = state.checklistItems,
          moveTickedToBottom = moveTickedToBottom,
          onToggleChecklistItem = { itemId ->
            state.checklistItems = state.checklistItems.map { if (it.id == itemId) it.copy(checked = !it.checked) else it }
          },
          onUpdateChecklistItem = { itemId, newText ->
            state.checklistItems = state.checklistItems.map { if (it.id == itemId) it.copy(text = newText) else it }
          },
          onDeleteChecklistItem = { itemId ->
            state.checklistItems = state.checklistItems.filterNot { it.id == itemId }
          },
          onAddChecklistItem = {
            val nextId = (state.checklistItems.maxOfOrNull { it.id } ?: 0L) + 1L
            state.checklistItems = state.checklistItems + ChecklistItemData(nextId, "", false)
          },
          codeBlocks = state.codeBlocks,
          onUpdateCodeBlock = { id, text ->
            state.codeBlocks = state.codeBlocks.map { if (it.id == id) it.copy(text = text) else it }
          },
          onDeleteCodeBlock = { id ->
            state.codeBlocks = state.codeBlocks.filterNot { it.id == id }
          },
          detectedUrls = detectedUrls,
          onOpenUrl = { url ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            runCatching { uriHandler.openUri(url) }.onFailure {
              scope.launch { snackbarHostState.showSnackbar("Could not open link.") }
            }
          },
          onCopyUrl = { url ->
            NoteImageHelper.copyTextToClipboard(context, "Link", url)
            scope.launch { snackbarHostState.showSnackbar("Link copied") }
          },
          onBodyFocusChanged = { state.isBodyFocused = it },
          tonalSurfaceColor = tonalSurfaceColor,
          isColoredNote = isColoredNote,
          scrollState = scrollState,
          isInlineGestureLocked = state.isInlineGestureLocked,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        )

        NoteEditorDockedBar(
          screenBg = screenBg,
          sheetSurfaceColor = sheetSurfaceColor,
          tonalSurfaceColor = tonalSurfaceColor,
          isColoredNote = isColoredNote,
          activePanel = state.activePanel,
          showFormatBar = state.showFormatBar,
          isReadOnlyMode = state.isReadOnlyMode,
          isInlineDrawActive = state.isInlineDrawActive,
          isAnnotatingOverNote = state.isAnnotatingOverNote,
          showInlineBrushPopover = state.showInlineBrushPopover,
          showTimerButton = proFeatures.selfDestructEnabled,
          expiresAt = state.expiresAt,
          nowTick = state.nowTick,
          hasReminder = state.reminderTime > 0L,
          hasLabels = state.assignedLabels.isNotEmpty(),
          enableSharing = enableSharing,
          showVersionHistory = proFeatures.versionHistoryEnabled,
          versionCount = state.versionHistory.size,
          showCodeBlockOption = proFeatures.codeBlocksEnabled,
          isHdImageEnabled = hdImageEnabled,
          showPinNotificationOption = proFeatures.pinNotificationEnabled,
          isPinnedNotification = state.isPinnedNotification,
          showBiometricLockOption = proFeatures.biometricLockEnabled,
          isBiometricLocked = state.isBiometricLocked,
          activeHeadingLevel = activeHeadingLevel,
          activeInlineStyles = activeInlineStyles,
          reduceMotion = reduceMotion,
          slideOffsetPx = slideOffsetPx,
          strokePalette = strokePalette,
          selectedColorIndex = state.selectedColorIndex,
          selectedTool = state.selectedTool,
          toolStrokeSizes = state.toolStrokeSizes,
          strokesCount = state.activeDrawStrokeCount(),
          canRedoStroke = state.canRedoActiveDrawStroke(),
          color = state.color,
          backgroundPattern = state.backgroundPattern,
          actions = actions
        )
      }

      if (state.isRunningOcr && state.viewingImageIndex == null) {
        Row(
          modifier = Modifier
            .align(Alignment.Center)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface.copy(alpha = 0.96f))
            .padding(horizontal = 20.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = colors.accent,
            strokeWidth = 2.dp
          )
          Text("Extracting text…", style = VeilTextStyles.cardTitle, color = colors.text)
        }
      }
    }
  }
}
