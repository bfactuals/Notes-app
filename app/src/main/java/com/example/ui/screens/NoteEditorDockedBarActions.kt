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
        state.selectedImagePath = null
        val opening = state.activePanel != ActiveEditorPanel.INSERT
        if (opening) formatting.dismissKeyboardAndSelection()
        state.activePanel = if (opening) ActiveEditorPanel.INSERT else ActiveEditorPanel.NONE
      },
      onToggleTimer = {
        state.selectedImagePath = null
        val opening = state.activePanel != ActiveEditorPanel.TIMER
        if (opening) formatting.dismissKeyboardAndSelection()
        state.activePanel = if (opening) ActiveEditorPanel.TIMER else ActiveEditorPanel.NONE
      },
      onTogglePalette = {
        state.selectedImagePath = null
        val opening = state.activePanel != ActiveEditorPanel.PALETTE
        if (opening) formatting.dismissKeyboardAndSelection()
        state.activePanel = if (opening) ActiveEditorPanel.PALETTE else ActiveEditorPanel.NONE
      },
      onToggleFormatBar = {
        state.selectedImagePath = null
        state.activePanel = ActiveEditorPanel.NONE
        state.showFormatBar = !state.showFormatBar
      },
      onToggleOverflow = {
        state.selectedImagePath = null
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
        state.isAnnotatingOverNote = false
        state.isFullPageDraw = true
      },
      onDrawOverNote = {
        state.activePanel = ActiveEditorPanel.NONE
        formatting.dismissKeyboardAndSelection()
        state.showFormatBar = false
        state.isInlineDrawActive = false
        state.isResizeMode = false
        state.showInlineBrushPopover = false
        state.isAnnotatingOverNote = true
      },
      onInlineDrawBox = {
        state.activePanel = ActiveEditorPanel.NONE
        state.selectedImagePath = null
        state.isCropPanActive = false
        state.isAnnotatingOverNote = false
        state.insertDrawBoxAtCursor()
      },
      onChecklist = {
        state.activePanel = ActiveEditorPanel.NONE
        state.isChecklistMode = !state.isChecklistMode
        if (state.isChecklistMode && state.checklistItems.isEmpty()) {
          state.checklistItems = listOf(ChecklistItemData(1L, "", false))
        }
      },
      onVoiceNote = {
        state.activePanel = ActiveEditorPanel.NONE
        mediaController.requestVoiceInput()
      },
      onInsertCodeBlock = {
        state.activePanel = ActiveEditorPanel.NONE
        val nextId = (state.codeBlocks.maxOfOrNull { it.id } ?: 0L) + 1L
        state.codeBlocks = state.codeBlocks + CodeBlockData(nextId, "")
      },
      onSelectDurationMs = { durationMs ->
        state.expiresAt = if (durationMs <= 0L) 0L else System.currentTimeMillis() + durationMs
        state.nowTick = System.currentTimeMillis()
        state.activePanel = ActiveEditorPanel.NONE
      },
      onSelectColor = { state.color = it },
      onSelectPattern = { state.backgroundPattern = it },
      onToggleReadMode = {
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
      onTogglePinNotification = {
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
          content = state.combinedBodyText(),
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
        val fullText = NoteImageHelper.formatNotePlainText(state.title, state.combinedBodyText(), state.checklistItems)
        NoteImageHelper.copyTextToClipboard(context, state.title.ifBlank { "Note" }, fullText)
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
      onToggleInlinePopover = { state.showInlineBrushPopover = it },
      onInlineStrokeSizeChange = { newSize ->
        state.toolStrokeSizes = state.toolStrokeSizes + (state.selectedTool to newSize)
      },
      onInlineSelectColor = { idx ->
        state.selectedColorIndex = idx
        if (state.selectedTool == EditorDrawTool.ERASER) state.selectedTool = EditorDrawTool.PEN
      },
      onInlineSelectTool = { state.selectedTool = it },
      onInlineUndo = {
        if (state.isAnnotatingOverNote) {
          if (state.overlayStrokes.isNotEmpty()) {
            state.undoneOverlayStrokes = state.undoneOverlayStrokes + state.overlayStrokes.last()
            state.overlayStrokes = state.overlayStrokes.dropLast(1)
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
          }
        } else {
          state.redoActiveDrawStroke()
        }
      },
      onInlineClose = {
        state.dismissInlineDrawFocus()
        state.isAnnotatingOverNote = false
      }
    )
  }
}
