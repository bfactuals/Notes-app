package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.data.NoteBodyBlock
import com.example.data.NoteImageHelper
import com.example.ui.theme.VeilTextStyles
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.NoteBackgroundPatternOverlay
import com.example.ui.components.applyAntiOverlayProtection
import com.example.ui.components.detectUrls
import com.example.ui.components.findMatchRanges
import com.example.ui.components.formatCountdownBadge
import com.example.ui.components.formatReminderChip
import com.example.ui.components.isReminderPast
import com.example.ui.components.lineIndicesForSelection
import com.example.ui.components.stylesActiveAtCursor
import com.example.ui.theme.LocalVeilFontFamily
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
  val recentWheelColors by viewModel.recentWheelColors.collectAsState()
  val recentNoteTintColors by viewModel.recentNoteTintColors.collectAsState()
  val allowScreenshotsInVault by viewModel.allowScreenshotsInVault.collectAsState()
  val isReadModePagedPref by viewModel.isReadModePaged.collectAsState()
  var isPagedReadMode by remember(isReadModePagedPref) { mutableStateOf(isReadModePagedPref) }
  var currentReadPage by remember { mutableIntStateOf(0) }
  var totalReadPages by remember { mutableIntStateOf(1) }
  val remoteConfig by viewModel.remoteConfig.collectAsState()
  val remoteControls = remoteConfig.remoteControls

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
      proFeatures = proFeatures,
      onSpansOrHeadingsChanged = { state.persistNote() }
    )
  }

  LaunchedEffect(state.activePanel) {
    if (state.activePanel != ActiveEditorPanel.NONE) {
      formatting.dismissKeyboardAndSelection()
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  val ambientMusicState by com.example.ui.components.NoteMusicEngine.state.collectAsState()
  val resolveFlagSecure: () -> Boolean? = {
    if (!state.hasLoadedExistingNote && noteId != 0L) {
      null
    } else if (state.isReceivedNote) {
      state.isReceivedProtected
    } else {
      (state.isHidden && !allowScreenshotsInVault) || state.hasScreenshotProtection
    }
  }
  LaunchedEffect(
    state.hasLoadedExistingNote,
    state.isReceivedNote,
    state.isReceivedProtected,
    state.isHidden,
    state.hasScreenshotProtection,
    allowScreenshotsInVault
  ) {
    resolveFlagSecure()?.let { viewModel.setEditorFlagSecureOverride(it) }
  }
  DisposableEffect(lifecycleOwner, state, allowScreenshotsInVault) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          resolveFlagSecure()?.let { viewModel.setEditorFlagSecureOverride(it) }
        }
        Lifecycle.Event.ON_PAUSE -> {
          if (!state.isViewOnce) {
            state.vanishRevealedTimedScratches(context)
            state.persistNote()
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      com.example.ui.components.NoteVoicePlayer.stop()
      com.example.ui.components.NoteMusicEngine.stop()
      viewModel.setEditorFlagSecureOverride(null)
    }
  }

  fun exitEditorSafely() {
    if (state.isViewOnce) {
      viewModel.consumeAndPermanentlyDeleteViewOnceNote(
        context = context,
        note = state.note,
        noteId = if (state.effectiveNoteId > 0L) state.effectiveNoteId else noteId,
        sharePacketId = state.sharePacketId,
        imagePaths = state.allNoteImagePaths()
      )
      onBack()
    } else {
      state.vanishRevealedTimedScratches(context)
      state.persistNote()
      onBack()
    }
  }

  val protectedAutoLockTick by viewModel.protectedAutoLockTick.collectAsState()
  LaunchedEffect(protectedAutoLockTick) {
    val isProtected = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
    if (protectedAutoLockTick > 0L && isProtected) {
      exitEditorSafely()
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
    onOpenVoiceRecorder = {
      state.showVoiceRecorderSheet = true
    },
    onImagesAdded = { added ->
      state.insertImagesAtCursor(added)
    },
    onImagesPickedForPreview = { uris ->
      state.pendingPreviewImageUris = uris
    },
    onSetReminderTime = { ts ->
      state.reminderTime = ts
      state.nowTick = System.currentTimeMillis()
    },
    onExternalPickerLaunch = {
      viewModel.setExternalPickerActive(true)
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
        delay(if (state.expiresAt > 0L && (state.expiresAt - now) <= 120_000L) 1_000L else 30_000L)
      }
    }
  }

  LaunchedEffect(noteId, initialMode) {
    if (noteId != 0L) {
      viewModel.getNoteById(noteId)?.let { loaded ->
        state.loadFromNote(loaded)
        state.attachedMusic?.let { noteMusic ->
          com.example.ui.components.NoteMusicEngine.loadNoteMusic(noteMusic, autoPlay = true)
        }
      }
    } else {
      state.isChecklistMode = false
      state.checklistItems = emptyList()
      state.color = defaultNoteColor
      when (initialMode) {
        "voice" -> mediaController.requestVoiceNoteRecording()
        "camera" -> mediaController.requestCameraCapture()
        "text" -> {
          val firstTextId = state.bodyBlocks
            .filterIsInstance<NoteBodyBlock.TextBlock>()
            .firstOrNull()?.id ?: 1L
          state.activeTextBlockId = firstTextId
          state.pendingFocusTextBlockId = firstTextId
        }
      }
    }
  }

  BackHandler {
    when {
      state.showPageGridSheet -> state.showPageGridSheet = false
      state.showScratchCreatorSheet -> state.showScratchCreatorSheet = false
      state.showSongPickerScreen -> state.showSongPickerScreen = false
      state.showMusicPickerScreen || state.showAmbientMusicSheet -> {
        state.showMusicPickerScreen = false
        state.showAmbientMusicSheet = false
      }
      state.croppingExistingImagePath != null -> state.croppingExistingImagePath = null
      state.pendingPreviewImageUris.isNotEmpty() -> state.pendingPreviewImageUris = emptyList()
      state.menuImagePath != null -> state.menuImagePath = null
      state.menuDrawBlockId != null -> state.menuDrawBlockId = null
      state.extractedOcrText != null -> state.extractedOcrText = null
      state.viewingFullScreenDrawBlockId != null -> state.viewingFullScreenDrawBlockId = null
      state.viewingTempDrawImagePath != null -> {
        val tempPath = state.viewingTempDrawImagePath
        state.viewingTempDrawImagePath = null
        state.viewingTempDrawBlockId = null
        state.viewingImageAutoOcr = false
        if (tempPath != null) runCatching { java.io.File(tempPath).delete() }
      }
      state.viewingScratchImagePath != null -> {
        state.viewingScratchImagePath = null
        state.viewingScratchImageProtected = false
      }
      state.viewingImageIndex != null -> {
        state.viewingImageIndex = null
        state.viewingImageAutoOcr = false
      }
      state.selectedImagePath != null -> {
        val wasPanActive = state.isCropPanActive
        state.selectedImagePath = null
        state.isCropPanActive = false
        if (wasPanActive) state.persistNote()
      }
      state.selectedDrawBlockId != null -> state.selectedDrawBlockId = null
      state.showInlineStampPicker -> state.showInlineStampPicker = false
      state.showInlineBrushPopover -> state.showInlineBrushPopover = false
      state.activePanel != ActiveEditorPanel.NONE -> state.activePanel = ActiveEditorPanel.NONE
      state.showFindBar -> {
        state.showFindBar = false
        state.findQuery = ""
      }
      state.isAnnotatingOverNote -> {
        state.isAnnotatingOverNote = false
        state.showInlineBrushPopover = false
        state.showInlineStampPicker = false
        state.persistNote()
      }
      state.isResizeMode || state.activeResizeDrawBlockId != null -> {
        state.isResizeMode = false
        state.activeResizeDrawBlockId = null
      }
      state.isInlineDrawActive || state.activeDrawBlockId != null -> {
        state.dismissInlineDrawFocus()
        state.persistNote()
      }
      state.isFullPageDraw -> {
        state.isFullPageDraw = false
        state.promoteFullPageStrokesToInlineBlock()
        state.persistNote()
      }
      else -> {
        exitEditorSafely()
      }
    }
  }

  val isColoredNote = state.color != "plain" && state.color != "white"
  val targetScreenBg = if (!isColoredNote) colors.bg else colors.noteCardColor(state.color)
  val targetTonalSurface = colors.noteTonalColor(state.color)
  val targetSheetSurface = colors.noteSheetColor(state.color)
  val noteContentInk = colors.noteOnSurfaceColor(state.color)
  val noteMutedInk = colors.noteMutedOnSurfaceColor(state.color)
  val colorAnimSpec = tween<androidx.compose.ui.graphics.Color>(
    durationMillis = if (reduceMotion) 0 else 260,
    easing = FastOutSlowInEasing
  )
  val screenBg by animateColorAsState(targetScreenBg, colorAnimSpec, label = "editor_screen_bg")
  val tonalSurfaceColor by animateColorAsState(targetTonalSurface, colorAnimSpec, label = "editor_tonal_bg")
  val sheetSurfaceColor by animateColorAsState(targetSheetSurface, colorAnimSpec, label = "editor_sheet_bg")

  if (state.isFullPageDraw) {
    NoteEditorFullPageDrawHost(
      state = state,
      ocrEnabled = remoteControls.ocrEnabled,
      recentWheelColors = recentWheelColors,
      canvasBg = screenBg,
      toolbarSurfaceBg = sheetSurfaceColor,
      contentInk = noteContentInk,
      mutedInk = noteMutedInk,
      backgroundPattern = state.backgroundPattern,
      onRecordWheelColor = { viewModel.recordRecentWheelColor(it) },
      onBack = onBack
    )
    return
  }

  NoteEditorDialogsHandler(
    state = state,
    formatting = formatting,
    mediaController = mediaController,
    viewModel = viewModel,
    allLabels = allLabels,
    enableSharing = enableSharing && !state.isViewOnce && !state.isReceivedProtected,
    ocrEnabled = remoteControls.ocrEnabled && !state.isViewOnce && !state.isReceivedProtected,
    imageCardShareEnabled = remoteControls.imageCardShareEnabled && !state.isViewOnce && !state.isReceivedProtected,
    qrScannerEnabled = remoteControls.qrScannerEnabled && !state.isViewOnce && !state.isReceivedProtected,
    appDownloadUrl = remoteConfig.resolvedDownloadUrl(),
    screenBgColor = targetScreenBg,
    surfaceBgColor = tonalSurfaceColor,
    sheetBgColor = sheetSurfaceColor,
    contentInkColor = noteContentInk,
    mutedInkColor = noteMutedInk,
    isColoredNote = isColoredNote,
    context = context,
    scope = scope,
    snackbarHostState = snackbarHostState
  )

  val strokePalette = remember(colors) { colors.drawingPalette() }
  val combinedText = remember(state.bodyBlocks) { state.combinedBodyText() }
  val allPagesCombinedText = remember(state.bodyBlocks, state.pages, state.currentPageIndex) {
    state.allPagesPlainText()
  }
  val perPageFindMatches = remember(
    state.hasMultiPages,
    state.pageCount,
    state.pages,
    state.currentPageIndex,
    combinedText,
    state.findQuery
  ) {
    if (!state.hasMultiPages) {
      listOf(findMatchRanges(combinedText, state.findQuery))
    } else {
      (0 until state.pageCount).map { idx ->
        val txt = if (idx == state.currentPageIndex) combinedText else state.pages.getOrNull(idx)?.plainText().orEmpty()
        findMatchRanges(txt, state.findQuery)
      }
    }
  }
  val totalFindMatchCount = remember(perPageFindMatches) {
    perPageFindMatches.sumOf { it.size }
  }
  LaunchedEffect(totalFindMatchCount) {
    state.activeFindIndex = if (totalFindMatchCount == 0) 0 else state.activeFindIndex.coerceIn(0, totalFindMatchCount - 1)
  }
  val activeFindPageAndLocal = remember(perPageFindMatches, state.activeFindIndex, totalFindMatchCount) {
    if (totalFindMatchCount == 0) {
      0 to -1
    } else {
      var remaining = state.activeFindIndex.coerceIn(0, totalFindMatchCount - 1)
      var foundPage = 0
      var foundLocal = 0
      for (i in perPageFindMatches.indices) {
        val count = perPageFindMatches[i].size
        if (remaining < count) {
          foundPage = i
          foundLocal = remaining
          break
        }
        remaining -= count
      }
      foundPage to foundLocal
    }
  }
  LaunchedEffect(state.hasMultiPages, activeFindPageAndLocal, state.showFindBar, state.findQuery) {
    if (state.hasMultiPages && state.showFindBar && state.findQuery.isNotBlank() && totalFindMatchCount > 0) {
      val targetPage = activeFindPageAndLocal.first
      if (targetPage != state.currentPageIndex) {
        state.switchToPage(targetPage)
      }
    }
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
    val isProtectedEditor = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(screenBg)
        .applyAntiOverlayProtection(isProtectedEditor)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
      ) {
        val topBarMusicLabel = remember(state.attachedMusic, ambientMusicState) {
          val attached = state.attachedMusic
          when {
            attached != null -> {
              if (attached.mode == "my_song") attached.songName.ifBlank { "My Song" }
              else com.example.ui.components.CalmSoundTrack.fromId(attached.calmTrackId).label
            }
            ambientMusicState.isPlaying -> {
              if (ambientMusicState.mode == com.example.ui.components.MusicSourceMode.MY_SONG) {
                ambientMusicState.songName.ifBlank { "My Song" }
              } else {
                ambientMusicState.activeCalmTrack.label
              }
            }
            else -> ""
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        ) {
          NoteBackgroundPatternOverlay(
            pattern = state.backgroundPattern,
            tint = noteContentInk,
            isFullEditor = true,
            modifier = Modifier.fillMaxSize()
          )

          Column(modifier = Modifier.fillMaxSize()) {

        NoteEditorTopBar(
          state = state,
          formatting = formatting,
          screenBg = screenBg,
          tonalSurfaceColor = tonalSurfaceColor,
          isColoredNote = isColoredNote,
          enableSharing = enableSharing && !state.isViewOnce && !state.isReceivedProtected,
          findMatchCount = totalFindMatchCount,
          isPagedReadMode = isPagedReadMode,
          currentReadPage = currentReadPage,
          totalReadPages = totalReadPages,
          onToggleReadViewMode = {
            val next = !isPagedReadMode
            isPagedReadMode = next
            viewModel.setReadModePaged(next)
          },
          notePageIndex = state.currentPageIndex,
          notePageCount = state.pageCount,
          onOpenPageGrid = {
            formatting.dismissKeyboardAndSelection()
            state.activePanel = ActiveEditorPanel.NONE
            state.showPageGridSheet = true
          },
          musicLabel = topBarMusicLabel,
          isMusicPlaying = ambientMusicState.isPlaying,
          onToggleMusicPill = {
            com.example.ui.components.NoteMusicEngine.togglePlayForNote(state.attachedMusic)
          },
          onOpenMusicPicker = {
            if (!state.isViewOnce && !state.isReceivedProtected) {
              if (state.attachedMusic?.mode == "my_song") {
                state.showSongPickerScreen = true
              } else {
                state.showMusicPickerScreen = true
              }
            }
          },
          haptic = haptic,
          onBack = { exitEditorSafely() }
        )

        val effectiveReadOnly = state.isReadOnlyMode || state.isViewOnce || state.isReceivedProtected
        val isPagedReadActive = effectiveReadOnly && isPagedReadMode &&
          !state.isAnnotatingOverNote && !state.isViewOnce && !state.isReceivedProtected
        val isDrawOrGestureLocked = state.isInlineDrawActive ||
          state.activeDrawBlockId != null ||
          state.isAnnotatingOverNote ||
          state.isResizeMode ||
          state.activeResizeDrawBlockId != null ||
          state.isCropPanActive ||
          state.isInlineGestureLocked

        if (!state.hasMultiPages || isPagedReadActive) {
          val readBodyBlocks = remember(
            isPagedReadActive,
            state.hasMultiPages,
            state.bodyBlocks,
            state.pages,
            state.currentPageIndex
          ) {
            if (isPagedReadActive && state.hasMultiPages) {
              state.allPagesBodyBlocksForReadMode()
            } else {
              state.bodyBlocks
            }
          }
          val readOrderedImages = remember(isPagedReadActive, state.hasMultiPages, state.imagePaths, state.pages) {
            if (isPagedReadActive && state.hasMultiPages) state.allNoteImagePaths() else state.imagePaths
          }
          val readTextValues = remember(isPagedReadActive, state.hasMultiPages, readBodyBlocks, state.textFieldValues) {
            if (isPagedReadActive && state.hasMultiPages) {
              readBodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().associate { block ->
                block.id to TextFieldValue(block.text)
              }
            } else {
              state.textFieldValues
            }
          }
          val localFindIdx = if (state.hasMultiPages) {
            if (activeFindPageAndLocal.first == state.currentPageIndex) activeFindPageAndLocal.second else -1
          } else {
            if (totalFindMatchCount > 0) state.activeFindIndex else -1
          }

          NoteEditorBody(
            title = state.title,
            onTitleChange = { state.title = it },
            bodyBlocks = readBodyBlocks,
            textFieldValues = readTextValues,
            pendingFocusTextBlockId = state.pendingFocusTextBlockId,
            onConsumePendingFocus = { state.pendingFocusTextBlockId = null },
            onFocusTextBlock = { blockId -> state.focusTextBlock(blockId) },
            onTextBlockChange = { blockId, nextVal ->
              state.focusTextBlock(blockId)
              formatting.handleBodyChange(nextVal)
            },
            showFindBar = state.showFindBar && !state.isViewOnce && !state.isReceivedProtected,
            findQuery = state.findQuery,
            activeFindIndex = localFindIdx,
            isReadOnlyMode = effectiveReadOnly,
            isPagedReadMode = isPagedReadMode,
            onReadPageStateChanged = { pageIdx, pageCount ->
              currentReadPage = pageIdx
              totalReadPages = pageCount
            },
            isViewOnce = state.isViewOnce,
            isReceivedNote = state.isReceivedNote,
            receivedAtMs = if (state.receivedAtMs > 0L) state.receivedAtMs else (state.note?.createdAt ?: 0L),
            isReceivedProtected = state.isReceivedProtected,
            signature = state.signature,
            signatureCurrentBody = allPagesCombinedText,
            showInlineSignatureDiff = state.showInlineSignatureDiff,
            onOpenSignatureDiff = {
              val sig = state.signature
              if (sig != null && sig.isModifiedAgainst(state.title, allPagesCombinedText)) {
                state.showInlineSignatureDiff = !state.showInlineSignatureDiff
              } else {
                state.showSignatureDiffDialog = true
              }
            },
            orderedImagePaths = readOrderedImages,
            imageCropBiases = state.imageCropBiases,
            imagePans = state.imagePans,
            selectedImagePath = state.selectedImagePath,
            isCropPanActive = state.isCropPanActive,
            onSelectImage = { path ->
              val wasPanActive = state.isCropPanActive
              if (path != null) {
                state.activePanel = ActiveEditorPanel.NONE
                state.showFormatBar = false
                state.selectedDrawBlockId = null
                state.dismissInlineDrawFocus()
                if (state.selectedImagePath != path) {
                  state.isCropPanActive = false
                  if (wasPanActive) state.persistNote()
                }
              } else {
                state.isCropPanActive = false
                if (wasPanActive) state.persistNote()
              }
              state.selectedImagePath = path
            },
            onToggleCropPan = {
              val next = !state.isCropPanActive
              state.isCropPanActive = next
              if (!next) {
                state.persistNote()
              }
            },
            onImageCropBiasChange = { imgPath, bias ->
              state.imageCropBiases = state.imageCropBiases + (imgPath to bias.coerceIn(-1f, 1f))
            },
            onImagePanChange = { imgPath, pan ->
              state.imagePans = state.imagePans + (imgPath to pan)
            },
            onImageResizeHeight = { imgPath, h ->
              state.resizeImageBlock(imgPath, h)
            },
            onOpenImageMenu = { imgPath ->
              state.menuImagePath = imgPath
            },
            onImageClick = {
              state.viewingImageAutoOcr = false
              state.viewingImageIndex = it
            },
            countdownBadge = countdownBadge,
            reminderLabel = reminderLabel,
            reminderIsPast = reminderIsPast,
            isPinnedNotification = state.isPinnedNotification,
            isBiometricLocked = state.isBiometricLocked,
            assignedLabels = state.assignedLabels,
            onCountdownClick = { if (!state.isViewOnce && !state.isReceivedProtected) state.activePanel = ActiveEditorPanel.TIMER },
            onReminderClick = { if (!state.isViewOnce && !state.isReceivedProtected) state.showReminderDialog = true },
            onPinnedNotifClick = { if (!state.isViewOnce && !state.isReceivedProtected) actions.onTogglePinNotification() },
            onBiometricLockClick = { if (!state.isViewOnce && !state.isReceivedProtected) actions.onToggleBiometricLock() },
            onLabelClick = { if (!state.isViewOnce && !state.isReceivedProtected) state.showLabelDialog = true },
            activeDrawBlockId = state.activeDrawBlockId,
            activeResizeDrawBlockId = state.activeResizeDrawBlockId,
            selectedDrawBlockId = state.selectedDrawBlockId,
            isAnnotatingOverNote = state.isAnnotatingOverNote,
            selectedTool = state.selectedTool,
            selectedStrokeStyle = state.selectedStrokeStyle,
            selectedColorIndex = state.selectedColorIndex,
            customColorArgb = state.customDrawColorArgb,
            toolStrokeSizes = state.toolStrokeSizes,
            activeStamp = state.activeStamp,
            stampSizeNorm = state.stampSizeNorm,
            overlayStrokes = if (isPagedReadActive && state.hasMultiPages) emptyList() else state.overlayStrokes,
            onInlineGestureLockChanged = { state.isInlineGestureLocked = it },
            onInlineDrawStart = {
              state.showInlineBrushPopover = false
              state.showInlineStampPicker = false
            },
            onSelectDrawBlock = { drawId ->
              if (drawId != null) {
                state.activePanel = ActiveEditorPanel.NONE
                state.showFormatBar = false
                state.selectedImagePath = null
                state.isCropPanActive = false
              }
              state.selectedDrawBlockId = drawId
            },
            onOpenDrawMenu = { drawId ->
              state.menuDrawBlockId = drawId
            },
            onEnterInlineDrawMode = { drawBlockId ->
              state.selectedImagePath = null
              state.selectedDrawBlockId = null
              state.isCropPanActive = false
              state.activePanel = ActiveEditorPanel.NONE
              state.showFormatBar = false
              state.isAnnotatingOverNote = false
              state.isResizeMode = false
              state.activeResizeDrawBlockId = null
              state.activeDrawBlockId = drawBlockId
              state.isInlineDrawActive = true
              state.showInlineBrushPopover = false
              state.showInlineStampPicker = false
            },
            onEnterInlineResizeMode = { drawBlockId ->
              state.selectedImagePath = null
              state.selectedDrawBlockId = null
              state.isCropPanActive = false
              state.activePanel = ActiveEditorPanel.NONE
              state.showFormatBar = false
              state.isAnnotatingOverNote = false
              state.isInlineDrawActive = false
              state.activeDrawBlockId = null
              state.showInlineBrushPopover = false
              state.showInlineStampPicker = false
              state.activeResizeDrawBlockId = drawBlockId
              state.isResizeMode = true
            },
            onDismissEditorOverlays = { state.dismissEditorOverlays() },
            onInlineResize = { drawBlockId, h, w -> state.resizeDrawBlock(drawBlockId, h, w) },
            onInlineResizeEnd = { state.persistNote() },
            onAddInlineStroke = { drawBlockId, stroke -> state.addStrokeToDrawBlock(drawBlockId, stroke) },
            onReplaceLastInlineStroke = { drawBlockId, raw -> state.replaceLastStrokeInDrawBlock(drawBlockId, raw) },
            onUpdateInlineStrokeAt = { drawBlockId, idx, updated -> state.updateStrokeAtInDrawBlock(drawBlockId, idx, updated) },
            onDeleteInlineStrokeAt = { drawBlockId, idx -> state.deleteStrokeAtInDrawBlock(drawBlockId, idx) },
            onAddOverlayStroke = {
              state.overlayStrokes = state.overlayStrokes + it
              state.undoneOverlayStrokes = emptyList()
              state.persistNote()
            },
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
              val next = state.checklistItems.filterNot { it.id == itemId }
              state.checklistItems = next
              if (next.isEmpty()) {
                state.isChecklistMode = false
              }
            },
            onAddChecklistItem = {
              val nextId = (state.checklistItems.maxOfOrNull { it.id } ?: 0L) + 1L
              state.isChecklistMode = true
              state.checklistItems = state.checklistItems + ChecklistItemData(nextId, "", false)
            },
            codeBlocks = state.codeBlocks,
            onUpdateCodeBlock = { id, text -> state.updateCodeBlockText(id, text) },
            onDeleteCodeBlock = { id ->
              val removed = state.deleteCodeBlockWithSnapshot(id)
              if (removed != null) {
                scope.launch {
                  val res = snackbarHostState.showSnackbar(
                    message = "Code block deleted",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short
                  )
                  if (res == SnackbarResult.ActionPerformed) {
                    state.restoreCodeBlockSnapshot(removed.first, removed.second)
                  }
                }
              }
            },
            onUpdateScratchCard = { updated -> state.updateScratchCard(updated) },
            onDeleteScratchCard = { scratchId -> state.deleteScratchCard(scratchId) },
            onExpiredScratchCard = { card -> state.permanentlyVanishScratchCard(context, card) },
            onOpenScratchImageLightbox = { card ->
              if (card.imagePath.isNotBlank()) {
                state.viewingScratchImagePath = card.imagePath
                state.viewingScratchImageProtected = card.preventScreenshot || card.timerSeconds > 0
              }
            },
            voiceNotes = state.voiceNotes,
            onDeleteVoiceNote = { vn ->
              if (com.example.ui.components.NoteVoicePlayer.state.value.playingPath == vn.filePath) {
                com.example.ui.components.NoteVoicePlayer.stop()
              }
              runCatching { java.io.File(vn.filePath).delete() }
              state.deleteVoiceNote(vn)
            },
            attachedMusic = state.attachedMusic,
            isMusicCardDismissed = state.isMusicCardDismissed,
            isMusicPlaying = ambientMusicState.isPlaying,
            onToggleMusicPlay = { com.example.ui.components.NoteMusicEngine.togglePlayForNote(state.attachedMusic) },
            onOpenMusicPicker = {
              if (!state.isViewOnce && !state.isReceivedProtected) {
                if (state.attachedMusic?.mode == "my_song") {
                  state.showSongPickerScreen = true
                } else {
                  state.showMusicPickerScreen = true
                }
              }
            },
            onDismissMusicCard = {
              if (!state.isViewOnce && !state.isReceivedProtected) {
                state.isMusicCardDismissed = true
              }
            },
            detectedUrls = if (state.isViewOnce) emptyList() else detectedUrls,
            onOpenUrl = { url ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              runCatching { uriHandler.openUri(url) }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("Could not open link.") }
              }
            },
            onCopyUrl = { url ->
              if (!state.isViewOnce && !state.isReceivedProtected) {
                val isSensitiveNote = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
                NoteImageHelper.copyTextToClipboard(context, "Link", url, isSensitive = isSensitiveNote)
                scope.launch { snackbarHostState.showSnackbar("Link copied") }
              }
            },
            onBodyFocusChanged = { state.isBodyFocused = it },
            tonalSurfaceColor = tonalSurfaceColor,
            noteContentInk = noteContentInk,
            noteMutedInk = noteMutedInk,
            isColoredNote = isColoredNote,
            scrollState = scrollState,
            isInlineGestureLocked = state.isInlineGestureLocked,
            isNoteReady = state.hasLoadedExistingNote,
            isExistingOrImportedNote = noteId != 0L,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
          )
        } else {
          val pagerState = rememberPagerState(
            initialPage = state.currentPageIndex.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0)),
            pageCount = { state.pageCount }
          )
          LaunchedEffect(state.currentPageIndex, state.pageCount) {
            val target = state.currentPageIndex.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0))
            if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
              if (reduceMotion) {
                pagerState.scrollToPage(target)
              } else {
                pagerState.animateScrollToPage(target)
              }
            }
          }
          LaunchedEffect(pagerState.settledPage) {
            if (pagerState.settledPage != state.currentPageIndex &&
              pagerState.settledPage in 0 until state.pageCount
            ) {
              formatting.dismissKeyboardAndSelection()
              state.switchToPage(pagerState.settledPage)
            }
          }

          HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isDrawOrGestureLocked,
            beyondViewportPageCount = 1,
            key = { idx -> state.pages.getOrNull(idx)?.id ?: idx.toLong() },
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
          ) { pageIdx ->
            val pageScrollState = rememberScrollState()
            val isActivePage = pageIdx == state.currentPageIndex
            val pageData = state.pages.getOrNull(pageIdx)
            val pageFindIdx = if (activeFindPageAndLocal.first == pageIdx) activeFindPageAndLocal.second else -1

            if (isActivePage || pageData == null) {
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
                showFindBar = state.showFindBar && !state.isViewOnce && !state.isReceivedProtected,
                findQuery = state.findQuery,
                activeFindIndex = pageFindIdx,
                isReadOnlyMode = effectiveReadOnly,
                isPagedReadMode = false,
                isViewOnce = state.isViewOnce,
                isReceivedNote = state.isReceivedNote,
                receivedAtMs = if (state.receivedAtMs > 0L) state.receivedAtMs else (state.note?.createdAt ?: 0L),
                isReceivedProtected = state.isReceivedProtected,
                signature = state.signature,
                signatureCurrentBody = allPagesCombinedText,
                showInlineSignatureDiff = state.showInlineSignatureDiff,
                onOpenSignatureDiff = {
                  val sig = state.signature
                  if (sig != null && sig.isModifiedAgainst(state.title, allPagesCombinedText)) {
                    state.showInlineSignatureDiff = !state.showInlineSignatureDiff
                  } else {
                    state.showSignatureDiffDialog = true
                  }
                },
                orderedImagePaths = state.imagePaths,
                imageCropBiases = state.imageCropBiases,
                imagePans = state.imagePans,
                selectedImagePath = state.selectedImagePath,
                isCropPanActive = state.isCropPanActive,
                onSelectImage = { path ->
                  val wasPanActive = state.isCropPanActive
                  if (path != null) {
                    state.activePanel = ActiveEditorPanel.NONE
                    state.showFormatBar = false
                    state.selectedDrawBlockId = null
                    state.dismissInlineDrawFocus()
                    if (state.selectedImagePath != path) {
                      state.isCropPanActive = false
                      if (wasPanActive) state.persistNote()
                    }
                  } else {
                    state.isCropPanActive = false
                    if (wasPanActive) state.persistNote()
                  }
                  state.selectedImagePath = path
                },
                onToggleCropPan = {
                  val next = !state.isCropPanActive
                  state.isCropPanActive = next
                  if (!next) state.persistNote()
                },
                onImageCropBiasChange = { imgPath, bias ->
                  state.imageCropBiases = state.imageCropBiases + (imgPath to bias.coerceIn(-1f, 1f))
                },
                onImagePanChange = { imgPath, pan ->
                  state.imagePans = state.imagePans + (imgPath to pan)
                },
                onImageResizeHeight = { imgPath, h ->
                  state.resizeImageBlock(imgPath, h)
                },
                onOpenImageMenu = { imgPath ->
                  state.menuImagePath = imgPath
                },
                onImageClick = {
                  state.viewingImageAutoOcr = false
                  state.viewingImageIndex = it
                },
                countdownBadge = countdownBadge,
                reminderLabel = reminderLabel,
                reminderIsPast = reminderIsPast,
                isPinnedNotification = state.isPinnedNotification,
                isBiometricLocked = state.isBiometricLocked,
                assignedLabels = state.assignedLabels,
                onCountdownClick = { if (!state.isViewOnce && !state.isReceivedProtected) state.activePanel = ActiveEditorPanel.TIMER },
                onReminderClick = { if (!state.isViewOnce && !state.isReceivedProtected) state.showReminderDialog = true },
                onPinnedNotifClick = { if (!state.isViewOnce && !state.isReceivedProtected) actions.onTogglePinNotification() },
                onBiometricLockClick = { if (!state.isViewOnce && !state.isReceivedProtected) actions.onToggleBiometricLock() },
                onLabelClick = { if (!state.isViewOnce && !state.isReceivedProtected) state.showLabelDialog = true },
                activeDrawBlockId = state.activeDrawBlockId,
                activeResizeDrawBlockId = state.activeResizeDrawBlockId,
                selectedDrawBlockId = state.selectedDrawBlockId,
                isAnnotatingOverNote = state.isAnnotatingOverNote,
                selectedTool = state.selectedTool,
                selectedStrokeStyle = state.selectedStrokeStyle,
                selectedColorIndex = state.selectedColorIndex,
                customColorArgb = state.customDrawColorArgb,
                toolStrokeSizes = state.toolStrokeSizes,
                activeStamp = state.activeStamp,
                stampSizeNorm = state.stampSizeNorm,
                overlayStrokes = state.overlayStrokes,
                onInlineGestureLockChanged = { state.isInlineGestureLocked = it },
                onInlineDrawStart = {
                  state.showInlineBrushPopover = false
                  state.showInlineStampPicker = false
                },
                onSelectDrawBlock = { drawId ->
                  if (drawId != null) {
                    state.activePanel = ActiveEditorPanel.NONE
                    state.showFormatBar = false
                    state.selectedImagePath = null
                    state.isCropPanActive = false
                  }
                  state.selectedDrawBlockId = drawId
                },
                onOpenDrawMenu = { drawId ->
                  state.menuDrawBlockId = drawId
                },
                onEnterInlineDrawMode = { drawBlockId ->
                  state.selectedImagePath = null
                  state.selectedDrawBlockId = null
                  state.isCropPanActive = false
                  state.activePanel = ActiveEditorPanel.NONE
                  state.showFormatBar = false
                  state.isAnnotatingOverNote = false
                  state.isResizeMode = false
                  state.activeResizeDrawBlockId = null
                  state.activeDrawBlockId = drawBlockId
                  state.isInlineDrawActive = true
                  state.showInlineBrushPopover = false
                  state.showInlineStampPicker = false
                },
                onEnterInlineResizeMode = { drawBlockId ->
                  state.selectedImagePath = null
                  state.selectedDrawBlockId = null
                  state.isCropPanActive = false
                  state.activePanel = ActiveEditorPanel.NONE
                  state.showFormatBar = false
                  state.isAnnotatingOverNote = false
                  state.isInlineDrawActive = false
                  state.activeDrawBlockId = null
                  state.showInlineBrushPopover = false
                  state.showInlineStampPicker = false
                  state.activeResizeDrawBlockId = drawBlockId
                  state.isResizeMode = true
                },
                onDismissEditorOverlays = { state.dismissEditorOverlays() },
                onInlineResize = { drawBlockId, h, w -> state.resizeDrawBlock(drawBlockId, h, w) },
                onInlineResizeEnd = { state.persistNote() },
                onAddInlineStroke = { drawBlockId, stroke -> state.addStrokeToDrawBlock(drawBlockId, stroke) },
                onReplaceLastInlineStroke = { drawBlockId, raw -> state.replaceLastStrokeInDrawBlock(drawBlockId, raw) },
                onUpdateInlineStrokeAt = { drawBlockId, idx, updated -> state.updateStrokeAtInDrawBlock(drawBlockId, idx, updated) },
                onDeleteInlineStrokeAt = { drawBlockId, idx -> state.deleteStrokeAtInDrawBlock(drawBlockId, idx) },
                onAddOverlayStroke = {
                  state.overlayStrokes = state.overlayStrokes + it
                  state.undoneOverlayStrokes = emptyList()
                  state.persistNote()
                },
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
                  val next = state.checklistItems.filterNot { it.id == itemId }
                  state.checklistItems = next
                  if (next.isEmpty()) {
                    state.isChecklistMode = false
                  }
                },
                onAddChecklistItem = {
                  val nextId = (state.checklistItems.maxOfOrNull { it.id } ?: 0L) + 1L
                  state.isChecklistMode = true
                  state.checklistItems = state.checklistItems + ChecklistItemData(nextId, "", false)
                },
                codeBlocks = state.codeBlocks,
                onUpdateCodeBlock = { id, text -> state.updateCodeBlockText(id, text) },
                onDeleteCodeBlock = { id ->
                  val removed = state.deleteCodeBlockWithSnapshot(id)
                  if (removed != null) {
                    scope.launch {
                      val res = snackbarHostState.showSnackbar(
                        message = "Code block deleted",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                      )
                      if (res == SnackbarResult.ActionPerformed) {
                        state.restoreCodeBlockSnapshot(removed.first, removed.second)
                      }
                    }
                  }
                },
                onUpdateScratchCard = { updated -> state.updateScratchCard(updated) },
                onDeleteScratchCard = { scratchId -> state.deleteScratchCard(scratchId) },
                onExpiredScratchCard = { card -> state.permanentlyVanishScratchCard(context, card) },
                onOpenScratchImageLightbox = { card ->
                  if (card.imagePath.isNotBlank()) {
                    state.viewingScratchImagePath = card.imagePath
                    state.viewingScratchImageProtected = card.preventScreenshot || card.timerSeconds > 0
                  }
                },
                voiceNotes = state.voiceNotes,
                onDeleteVoiceNote = { vn ->
                  if (com.example.ui.components.NoteVoicePlayer.state.value.playingPath == vn.filePath) {
                    com.example.ui.components.NoteVoicePlayer.stop()
                  }
                  runCatching { java.io.File(vn.filePath).delete() }
                  state.deleteVoiceNote(vn)
                },
                attachedMusic = state.attachedMusic,
                isMusicCardDismissed = state.isMusicCardDismissed,
                isMusicPlaying = ambientMusicState.isPlaying,
                onToggleMusicPlay = { com.example.ui.components.NoteMusicEngine.togglePlayForNote(state.attachedMusic) },
                onOpenMusicPicker = {
                  if (!state.isViewOnce && !state.isReceivedProtected) {
                    if (state.attachedMusic?.mode == "my_song") {
                      state.showSongPickerScreen = true
                    } else {
                      state.showMusicPickerScreen = true
                    }
                  }
                },
                onDismissMusicCard = {
                  if (!state.isViewOnce && !state.isReceivedProtected) {
                    state.isMusicCardDismissed = true
                  }
                },
                detectedUrls = if (state.isViewOnce) emptyList() else detectedUrls,
                onOpenUrl = { url ->
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  runCatching { uriHandler.openUri(url) }.onFailure {
                    scope.launch { snackbarHostState.showSnackbar("Could not open link.") }
                  }
                },
                onCopyUrl = { url ->
                  if (!state.isViewOnce && !state.isReceivedProtected) {
                    val isSensitiveNote = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
                    NoteImageHelper.copyTextToClipboard(context, "Link", url, isSensitive = isSensitiveNote)
                    scope.launch { snackbarHostState.showSnackbar("Link copied") }
                  }
                },
                onBodyFocusChanged = { state.isBodyFocused = it },
                tonalSurfaceColor = tonalSurfaceColor,
                noteContentInk = noteContentInk,
                noteMutedInk = noteMutedInk,
                isColoredNote = isColoredNote,
                scrollState = if (isActivePage) scrollState else pageScrollState,
                isInlineGestureLocked = state.isInlineGestureLocked,
                isNoteReady = state.hasLoadedExistingNote,
                isExistingOrImportedNote = noteId != 0L,
                showHeaderSection = pageIdx == 0,
                showFooterSection = pageIdx == state.pageCount - 1,
                modifier = Modifier.fillMaxSize()
              )
            } else {
              val previewBlocks = remember(pageData.bodyBlocks, pageData.text) {
                if (pageData.bodyBlocks.isNotEmpty()) {
                  pageData.bodyBlocks
                } else {
                  listOf(
                    NoteBodyBlock.TextBlock(
                      id = 1L,
                      text = pageData.text,
                      richSpans = pageData.richSpans,
                      lineHeadings = pageData.lineHeadings
                    )
                  )
                }
              }
              val previewTextValues = remember(previewBlocks) {
                previewBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().associate { block ->
                  block.id to TextFieldValue(block.text)
                }
              }
              val previewUrls = remember(pageData.text, previewBlocks) {
                detectUrls(pageData.plainText())
              }
              NoteEditorBody(
                title = state.title,
                onTitleChange = {},
                bodyBlocks = previewBlocks,
                textFieldValues = previewTextValues,
                pendingFocusTextBlockId = null,
                onConsumePendingFocus = {},
                onFocusTextBlock = {},
                onTextBlockChange = { _, _ -> },
                showFindBar = state.showFindBar && !state.isViewOnce && !state.isReceivedProtected,
                findQuery = state.findQuery,
                activeFindIndex = pageFindIdx,
                isReadOnlyMode = true,
                isPagedReadMode = false,
                isViewOnce = state.isViewOnce,
                isReceivedNote = state.isReceivedNote,
                receivedAtMs = if (state.receivedAtMs > 0L) state.receivedAtMs else (state.note?.createdAt ?: 0L),
                isReceivedProtected = state.isReceivedProtected,
                signature = state.signature,
                signatureCurrentBody = allPagesCombinedText,
                showInlineSignatureDiff = state.showInlineSignatureDiff,
                onOpenSignatureDiff = {},
                orderedImagePaths = pageData.images,
                imageCropBiases = pageData.imageCropBiases,
                imagePans = pageData.imagePans,
                onImageClick = {},
                countdownBadge = countdownBadge,
                reminderLabel = reminderLabel,
                reminderIsPast = reminderIsPast,
                isPinnedNotification = state.isPinnedNotification,
                isBiometricLocked = state.isBiometricLocked,
                assignedLabels = state.assignedLabels,
                onCountdownClick = {},
                onReminderClick = {},
                onPinnedNotifClick = {},
                onBiometricLockClick = {},
                onLabelClick = {},
                activeDrawBlockId = null,
                activeResizeDrawBlockId = null,
                selectedTool = state.selectedTool,
                selectedColorIndex = state.selectedColorIndex,
                toolStrokeSizes = state.toolStrokeSizes,
                overlayStrokes = pageData.overlayStrokes,
                onInlineGestureLockChanged = {},
                onInlineDrawStart = {},
                onEnterInlineDrawMode = {},
                onEnterInlineResizeMode = {},
                onInlineResize = { _, _, _ -> },
                onAddInlineStroke = { _, _ -> },
                isChecklistMode = state.isChecklistMode,
                checklistItems = state.checklistItems,
                moveTickedToBottom = moveTickedToBottom,
                onToggleChecklistItem = {},
                onUpdateChecklistItem = { _, _ -> },
                onDeleteChecklistItem = {},
                onAddChecklistItem = {},
                codeBlocks = pageData.codeBlocks,
                onUpdateCodeBlock = { _, _ -> },
                onDeleteCodeBlock = {},
                voiceNotes = pageData.voiceNotes,
                attachedMusic = state.attachedMusic,
                isMusicCardDismissed = state.isMusicCardDismissed,
                detectedUrls = if (state.isViewOnce) emptyList() else previewUrls,
                onOpenUrl = {},
                onCopyUrl = {},
                onBodyFocusChanged = {},
                tonalSurfaceColor = tonalSurfaceColor,
                noteContentInk = noteContentInk,
                noteMutedInk = noteMutedInk,
                isColoredNote = isColoredNote,
                scrollState = pageScrollState,
                isInlineGestureLocked = false,
                isNoteReady = state.hasLoadedExistingNote,
                isExistingOrImportedNote = noteId != 0L,
                showHeaderSection = pageIdx == 0,
                showFooterSection = pageIdx == state.pageCount - 1,
                modifier = Modifier.fillMaxSize()
              )
            }
          }
        }
          }
        }

        if (!state.isViewOnce && !(state.isInlineDrawActive || state.isAnnotatingOverNote)) {
          Spacer(modifier = Modifier.height(65.dp))
        }
      }

      if (!state.isViewOnce) {
        NoteEditorDockedBar(
          screenBg = screenBg,
          sheetSurfaceColor = sheetSurfaceColor,
          tonalSurfaceColor = tonalSurfaceColor,
          contentInk = noteContentInk,
          mutedInk = noteMutedInk,
          isColoredNote = isColoredNote,
          activePanel = state.activePanel,
          showFormatBar = state.showFormatBar,
          isReadOnlyMode = state.isReadOnlyMode || state.isReceivedProtected,
          isReceivedProtected = state.isReceivedProtected,
          isInlineDrawActive = state.isInlineDrawActive,
          isAnnotatingOverNote = state.isAnnotatingOverNote,
          showInlineBrushPopover = state.showInlineBrushPopover,
          showInlineStampPicker = state.showInlineStampPicker,
          showTimerButton = (proFeatures.selfDestructEnabled || state.hasScreenshotProtection) && !state.isReceivedProtected,
          expiresAt = state.expiresAt,
          preventScreenshot = state.preventScreenshot,
          nowTick = state.nowTick,
          hasReminder = state.reminderTime > 0L,
          hasLabels = state.assignedLabels.isNotEmpty(),
          enableSharing = enableSharing && !state.isReceivedProtected,
          showSignOption = !state.isReceivedNote && !state.isReadOnlyMode && !state.isReceivedProtected && !state.isViewOnce,
          isSigned = state.signature != null,
          showVersionHistory = proFeatures.versionHistoryEnabled && !state.isReceivedProtected,
          versionCount = state.versionHistory.size,
          showCodeBlockOption = proFeatures.codeBlocksEnabled && !state.isReceivedProtected,
          drawingEnabled = remoteControls.drawingEnabled && !state.isReceivedProtected,
          isHdImageEnabled = hdImageEnabled,
          isSongActive = state.attachedMusic?.mode == "my_song",
          isMusicPlaying = ambientMusicState.isPlaying,
          hasSelectedText = !state.contentField.selection.collapsed,
          showShareCardAction = remoteControls.imageCardShareEnabled && !state.isReceivedProtected,
          showPinNotificationOption = proFeatures.pinNotificationEnabled && !state.isReceivedProtected,
          isPinnedNotification = state.isPinnedNotification,
          showBiometricLockOption = proFeatures.biometricLockEnabled && !state.isReceivedProtected,
          isBiometricLocked = state.isBiometricLocked,
          showAddPageOption = !state.isViewOnce && !state.isReceivedProtected && !state.isReadOnlyMode && !state.isReceivedNote,
          activeHeadingLevel = activeHeadingLevel,
          activeInlineStyles = activeInlineStyles,
          activeHighlightStyle = state.activeHighlightStyle,
          reduceMotion = reduceMotion,
          slideOffsetPx = slideOffsetPx,
          strokePalette = strokePalette,
          selectedColorIndex = state.selectedColorIndex,
          customColorArgb = state.customDrawColorArgb,
          recentWheelColors = recentWheelColors,
          recentNoteTintColors = recentNoteTintColors,
          selectedTool = state.selectedTool,
          selectedStrokeStyle = state.selectedStrokeStyle,
          activeStamp = state.activeStamp,
          stampSizeNorm = state.stampSizeNorm,
          toolStrokeSizes = state.toolStrokeSizes,
          strokesCount = state.activeDrawStrokeCount(),
          canRedoStroke = state.canRedoActiveDrawStroke(),
          color = state.color,
          backgroundPattern = state.backgroundPattern,
          actions = actions,
          modifier = Modifier.align(Alignment.BottomCenter)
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
          Text(
            text = "Extracting text…",
            fontFamily = LocalVeilFontFamily.current,
            style = VeilThemeTokens.cardTitleStyle.copy(fontFamily = LocalVeilFontFamily.current),
            color = colors.text
          )
        }
      }
    }
  }
}
