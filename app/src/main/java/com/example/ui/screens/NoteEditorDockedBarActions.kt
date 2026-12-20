package com.example.ui.screens

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.NoteImageHelper
import com.example.data.StickyNoteNotificationHelper
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.NoteBiometricHelper
import com.example.ui.components.NoteBiometricHelper.findFragmentActivity
import com.example.viewmodel.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun rememberNoteEditorDockedBarActions(
  state: NoteEditorState,
  formatting: NoteEditorFormattingController,
  mediaController: NoteEditorMediaController,
  viewModel: VeilViewModel,
  context: Context,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  onBack: () -> Unit
): NoteEditorDockedBarActions {
  return remember(state, formatting, mediaController, viewModel) {
    NoteEditorDockedBarActions(
      onToggleInsert = {
        if (state.isAnnotatingOverNote) return@NoteEditorDockedBarActions
        state.selectedImagePath = null
        state.selectedDrawBlockId = null
        val opening = state.activePanel != ActiveEditorPanel.INSERT
        if (opening) {
          state.captureCursorContextForInsert()
          formatting.dismissKeyboardAndSelection()
        }
        state.activePanel = if (opening) ActiveEditorPanel.INSERT else ActiveEditorPanel.NONE
      },
      onToggleTimer = {
        if (state.isAnnotatingOverNote) return@NoteEditorDockedBarActions
        state.selectedImagePath = null
        state.selectedDrawBlockId = null
        val opening = state.activePanel != ActiveEditorPanel.TIMER
        if (opening) formatting.dismissKeyboardAndSelection()
        state.activePanel = if (opening) ActiveEditorPanel.TIMER else ActiveEditorPanel.NONE
      },
      onTogglePalette = {
        if (state.isAnnotatingOverNote) return@NoteEditorDockedBarActions
        state.selectedImagePath = null
        state.selectedDrawBlockId = null
        val opening = state.activePanel != ActiveEditorPanel.PALETTE
        if (opening) formatting.dismissKeyboardAndSelection()
        state.activePanel = if (opening) ActiveEditorPanel.PALETTE else ActiveEditorPanel.NONE
      },
      onToggleFormatBar = {
        if (state.isAnnotatingOverNote) return@NoteEditorDockedBarActions
        state.selectedImagePath = null
        state.selectedDrawBlockId = null
        state.activePanel = ActiveEditorPanel.NONE
        state.showFormatBar = !state.showFormatBar
      },
      onToggleOverflow = {
        if (state.isAnnotatingOverNote) return@NoteEditorDockedBarActions
        state.selectedImagePath = null
        state.selectedDrawBlockId = null
        val opening = state.activePanel != ActiveEditorPanel.OVERFLOW
        if (opening) formatting.dismissKeyboardAndSelection()
        state.activePanel = if (opening) ActiveEditorPanel.OVERFLOW else ActiveEditorPanel.NONE
      },
      onToggleHdImage = {
        viewModel.setHdImageEnabled(!viewModel.hdImageEnabled.value)
      },
      onTakePhoto = {
        state.activePanel = ActiveEditorPanel.NONE
        mediaController.requestCameraCapture()
      },
      onAddImage = {
        state.activePanel = ActiveEditorPanel.NONE
        mediaController.pickImages()
      },
      onFullPageDrawing = {
        state.activePanel = ActiveEditorPanel.NONE
        if (!viewModel.remoteConfig.value.remoteControls.drawingEnabled) {
          scope.launch { snackbarHostState.showSnackbar("Drawing is disabled.") }
          return@NoteEditorDockedBarActions
        }
        state.isAnnotatingOverNote = false
        state.fullPageTargetDrawBlockId = null
        if (state.bodyBlocks.any { it is com.example.data.NoteBodyBlock.DrawBlock }) {
          state.strokes = emptyList()
          state.undoneStrokes = emptyList()
        }
        state.isFullPageDraw = true
      },
      onDrawOverNote = {
        state.activePanel = ActiveEditorPanel.NONE
        if (!viewModel.remoteConfig.value.remoteControls.drawingEnabled) {
          scope.launch { snackbarHostState.showSnackbar("Drawing is disabled.") }
          return@NoteEditorDockedBarActions
        }
        formatting.dismissKeyboardAndSelection()
        state.showFormatBar = false
        state.isInlineDrawActive = false
        state.isResizeMode = false
        state.showInlineBrushPopover = false
        state.isAnnotatingOverNote = true
      },
      onInlineDrawBox = {
        state.activePanel = ActiveEditorPanel.NONE
        if (!viewModel.remoteConfig.value.remoteControls.drawingEnabled) {
          scope.launch { snackbarHostState.showSnackbar("Drawing is disabled.") }
          return@NoteEditorDockedBarActions
        }
        state.selectedImagePath = null
        state.isCropPanActive = false
        state.isAnnotatingOverNote = false
        state.insertDrawBoxAtCursor()
      },
      onChecklist = {
        state.activePanel = ActiveEditorPanel.NONE
        val nextChecklistMode = !state.isChecklistMode
        state.isChecklistMode = nextChecklistMode
        if (nextChecklistMode && state.checklistItems.isEmpty()) {
          state.checklistItems = listOf(ChecklistItemData(1L, "", false))
        } else if (!nextChecklistMode && state.checklistItems.all { it.text.isBlank() && !it.checked }) {
          state.checklistItems = emptyList()
        }
      },
      onVoiceNote = {
        state.activePanel = ActiveEditorPanel.NONE
        mediaController.requestVoiceNoteRecording()
      },
      onDirectVoiceCapture = {
        state.activePanel = ActiveEditorPanel.NONE
        mediaController.requestVoiceInput()
      },
      onOpenSong = {
        state.activePanel = ActiveEditorPanel.NONE
        if (viewModel.proFeatures.value.backgroundMusicEnabled) {
          state.showSongPickerScreen = true
        } else {
          state.pendingProEnableFeature = "song"
        }
      },
      onOpenMusic = {
        state.activePanel = ActiveEditorPanel.NONE
        if (viewModel.proFeatures.value.backgroundMusicEnabled) {
          state.showMusicPickerScreen = true
        } else {
          state.pendingProEnableFeature = "music"
        }
      },
      onInsertCodeBlock = {
        state.activePanel = ActiveEditorPanel.NONE
        if (viewModel.proFeatures.value.codeBlocksEnabled) {
          state.insertCodeBlockSmart()
        } else {
          state.pendingProEnableFeature = "code"
        }
      },
      onInsertScratchCard = {
        state.activePanel = ActiveEditorPanel.NONE
        state.showScratchCreatorSheet = true
      },
      onInsertDate = {
        state.activePanel = ActiveEditorPanel.NONE
        formatting.pushTextUndoSnapshot(force = true)
        state.insertDateAtCursor(includeTime = false)
      },
      onInsertDateTime = {
        state.activePanel = ActiveEditorPanel.NONE
        formatting.pushTextUndoSnapshot(force = true)
        state.insertDateAtCursor(includeTime = true)
      },
      onShareSelectedTextCard = {
        val sel = state.contentField.selection
        val txt = state.contentField.text
        val start = sel.min.coerceIn(0, txt.length)
        val end = sel.max.coerceIn(start, txt.length)
        val passage = if (end > start) txt.substring(start, end).trim() else ""
        if (passage.isNotEmpty()) {
          formatting.dismissKeyboardAndSelection()
          state.shareCardSelectedText = passage
          state.showShareCardScreen = true
        }
      },
      onSelectDurationMs = { durationMs ->
        if (state.isReceivedProtected) return@NoteEditorDockedBarActions
        state.expiresAt = if (durationMs <= 0L) 0L else System.currentTimeMillis() + durationMs
        if (durationMs > 0L) state.preventScreenshot = true
        state.nowTick = System.currentTimeMillis()
        state.activePanel = ActiveEditorPanel.NONE
      },
      onUpdateTimerAndScreenshot = { durationMs, preventSs ->
        if (state.isReceivedProtected) return@NoteEditorDockedBarActions
        state.expiresAt = if (durationMs <= 0L) 0L else System.currentTimeMillis() + durationMs
        state.preventScreenshot = preventSs || durationMs > 0L
        state.nowTick = System.currentTimeMillis()
      },
      onSelectColor = { state.color = it },
      onRecordRecentNoteTintColor = { argb -> viewModel.recordRecentNoteTintColor(argb) },
      onSelectPattern = { state.backgroundPattern = it },
      onToggleReadMode = {
        if (state.isReceivedProtected) return@NoteEditorDockedBarActions
        state.activePanel = ActiveEditorPanel.NONE
        state.selectedImagePath = null
        state.isCropPanActive = false
        val nextRead = !state.isReadOnlyMode
        state.isReadOnlyMode = nextRead
        if (nextRead) {
          formatting.dismissKeyboardAndSelection()
          state.showFormatBar = false
          state.dismissInlineDrawFocus()
          state.isAnnotatingOverNote = false
        }
      },
      onAddPage = {
        if (!state.isReadOnlyMode && !state.isReceivedProtected && !state.isViewOnce) {
          state.activePanel = ActiveEditorPanel.NONE
          state.addNewPage()
        }
      },
      onTogglePinNotification = {
        if (state.isReceivedProtected) return@NoteEditorDockedBarActions
        state.activePanel = ActiveEditorPanel.NONE
        val nextPinned = !state.isPinnedNotification
        if (!nextPinned) {
          state.isPinnedNotification = false
          if (state.effectiveNoteId > 0L) {
            state.persistNote()
          } else {
            StickyNoteNotificationHelper.cancelStickyNote(context, state.effectiveNoteId)
          }
          scope.launch { snackbarHostState.showSnackbar("Unpinned from notification bar") }
        } else {
          mediaController.requestNotificationPermission { granted ->
            if (!granted) {
              scope.launch {
                snackbarHostState.showSnackbar("Allow notifications to pin notes to the status bar.")
              }
            } else {
              state.isPinnedNotification = true
              if (state.effectiveNoteId > 0L && !state.isCompletelyBlank()) {
                state.persistNote()
              }
              scope.launch {
                snackbarHostState.showSnackbar(
                  if (state.effectiveNoteId > 0L) "Pinned to notification bar"
                  else "Pinned to bar · Will post when saved"
                )
              }
            }
          }
        }
      },
      onToggleBiometricLock = {
        if (state.isReceivedProtected) return@NoteEditorDockedBarActions
        state.activePanel = ActiveEditorPanel.NONE
        val nextLocked = !state.isBiometricLocked
        val activity = context.findFragmentActivity()
        if (activity == null || !NoteBiometricHelper.canAuthenticateBiometric(context)) {
          scope.launch {
            snackbarHostState.showSnackbar("Set up fingerprint or screen lock in Android Settings first.")
          }
        } else {
          NoteBiometricHelper.promptBiometricUnlock(
            activity = activity,
            title = if (nextLocked) "Lock this note" else "Unlock this note",
            subtitle = if (nextLocked) {
              "Require fingerprint or device lock before opening"
            } else {
              "Remove biometric lock from this note"
            },
            onSuccess = {
              state.isBiometricLocked = nextLocked
              if (state.effectiveNoteId > 0L && !state.isCompletelyBlank()) {
                state.persistNote()
              }
              scope.launch {
                snackbarHostState.showSnackbar(
                  if (nextLocked) "Note locked with biometrics" else "Biometric lock removed"
                )
              }
            },
            onError = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            }
          )
        }
      },
      onVersionHistory = {
        state.activePanel = ActiveEditorPanel.NONE
        state.showVersionHistoryDialog = true
      },
      onSignNote = {
        if (!state.isReceivedNote && !state.isReadOnlyMode && !state.isReceivedProtected) {
          state.activePanel = ActiveEditorPanel.NONE
          state.showSignatureSheet = true
        }
      },
      onReminder = {
        state.activePanel = ActiveEditorPanel.NONE
        state.showReminderDialog = true
      },
      onLabels = {
        state.activePanel = ActiveEditorPanel.NONE
        state.showLabelDialog = true
      },
      onFindInNote = {
        state.activePanel = ActiveEditorPanel.NONE
        state.showFindBar = true
      },
      onMakeCopy = {
        state.activePanel = ActiveEditorPanel.NONE
        viewModel.duplicateDraftNote(
          title = state.title,
          content = state.allPagesPlainText(),
          color = state.color,
          isPinned = state.isPinned,
          isHidden = state.isHidden,
          labels = state.assignedLabels.joinToString(", "),
          checklistJson = state.buildExtrasJson(),
          reminderTime = state.reminderTime
        )
        scope.launch { snackbarHostState.showSnackbar("Copied note.") }
      },
      onCopyAllText = {
        state.activePanel = ActiveEditorPanel.NONE
        val fullText = NoteImageHelper.formatNotePlainText(state.title, state.allPagesPlainText(), state.checklistItems)
        val isSensitive = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
        NoteImageHelper.copyTextToClipboard(context, state.title.ifBlank { "Note" }, fullText, isSensitive = isSensitive)
        scope.launch { snackbarHostState.showSnackbar("All text copied to clipboard.") }
      },
      onSendShare = {
        state.activePanel = ActiveEditorPanel.NONE
        state.showShareSheet = true
      },
      onArchive = {
        state.activePanel = ActiveEditorPanel.NONE
        state.note?.let { viewModel.archiveNote(it) } ?: state.persistNote()
        onBack()
      },
      onDelete = {
        state.activePanel = ActiveEditorPanel.NONE
        state.note?.let { viewModel.trashNote(it) }
        onBack()
      },
      onHeading1 = { formatting.applyHeadingLevel(1) },
      onHeading2 = { formatting.applyHeadingLevel(2) },
      onNormalText = { formatting.applyHeadingLevel(0) },
      onToggleInlineStyle = { formatting.toggleInlineRichStyle(it) },
      onToggleHighlight = { formatting.toggleHighlightStyle(state.activeHighlightStyle) },
      onSelectHighlightColor = { styleKey ->
        state.activeHighlightStyle = styleKey
        formatting.applyHighlightColor(styleKey)
      },
      onOpenHighlightColorWheel = {
        state.pendingHighlightWheelSelection = formatting.resolveEffectiveSelection()
        state.showHighlightColorWheelDialog = true
      },
      onRemoveHighlight = { formatting.removeHighlight() },
      onToggleInlinePopover = { expanded ->
        state.showInlineBrushPopover = expanded
        if (expanded) state.showInlineStampPicker = false
      },
      onToggleInlineStampPicker = { expanded ->
        state.showInlineStampPicker = expanded
        if (expanded) state.showInlineBrushPopover = false
      },
      onInlineSelectStrokeStyle = { state.selectedStrokeStyle = it },
      onInlineSelectStamp = { stamp ->
        state.activeStamp = stamp
        if (stamp != null) state.showInlineStampPicker = false
      },
      onInlineStampSizeChange = { state.stampSizeNorm = it },
      onInlineStrokeSizeChange = { newSize ->
        state.toolStrokeSizes = state.toolStrokeSizes + (state.selectedTool to newSize)
      },
      onInlineSelectColor = { idx ->
        state.selectedColorIndex = idx
        state.customDrawColorArgb = 0
        if (state.selectedTool == EditorDrawTool.ERASER) state.selectedTool = EditorDrawTool.PEN
      },
      onInlineSelectCustomColor = { argb ->
        state.customDrawColorArgb = argb
        if (state.selectedTool == EditorDrawTool.ERASER) state.selectedTool = EditorDrawTool.PEN
      },
      onInlineRecordWheelColor = { argb -> viewModel.recordRecentWheelColor(argb) },
      onInlineSelectTool = {
        state.selectedTool = it
        state.activeStamp = null
      },
      onInlineUndo = {
        if (state.isAnnotatingOverNote) {
          if (state.overlayStrokes.isNotEmpty()) {
            state.undoneOverlayStrokes = state.undoneOverlayStrokes + state.overlayStrokes.last()
            state.overlayStrokes = state.overlayStrokes.dropLast(1)
            state.persistNote()
          }
        } else {
          state.undoActiveDrawStroke()
        }
      },
      onInlineRedo = {
        if (state.isAnnotatingOverNote) {
          if (state.undoneOverlayStrokes.isNotEmpty()) {
            state.overlayStrokes = state.overlayStrokes + state.undoneOverlayStrokes.last()
            state.undoneOverlayStrokes = state.undoneOverlayStrokes.dropLast(1)
            state.persistNote()
          }
        } else {
          state.redoActiveDrawStroke()
        }
      },
      onInlineClose = {
        val wasAnnotating = state.isAnnotatingOverNote
        state.dismissInlineDrawFocus()
        state.isAnnotatingOverNote = false
        if (wasAnnotating) {
          state.persistNote()
        }
      }
    )
  }
}
