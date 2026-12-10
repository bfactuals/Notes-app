package com.example.ui.screens

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.NoteEntity
import com.example.data.NoteImageHelper
import com.example.data.NoteVersionSnapshot
import com.example.ui.NoteShareSheet
import com.example.ui.components.FullScreenImageViewer
import com.example.ui.components.LabelManagerDialog
import com.example.ui.components.OcrResultDialog
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.components.VersionHistoryDialog
import com.example.viewmodel.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

fun triggerOfflineOcrExtraction(
  state: NoteEditorState,
  context: Context,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  imgPath: String
) {
  if (state.isRunningOcr) return
  state.isRunningOcr = true
  scope.launch {
    val res = NoteImageHelper.extractTextFromImage(context, imgPath)
    state.isRunningOcr = false
    res.onSuccess { extracted ->
      if (extracted.isNotBlank()) {
        state.extractedOcrText = extracted
      } else {
        snackbarHostState.showSnackbar("No readable text found in image.")
      }
    }.onFailure {
      snackbarHostState.showSnackbar("Could not extract text from image.")
    }
  }
}

@Composable
fun NoteEditorDialogsHandler(
  state: NoteEditorState,
  formatting: NoteEditorFormattingController,
  mediaController: NoteEditorMediaController,
  viewModel: VeilViewModel,
  allLabels: List<String>,
  enableSharing: Boolean,
  context: Context,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState
) {
  NoteEditorDialogsHandler(
    showReminderDialog = state.showReminderDialog,
    currentReminderTime = state.reminderTime,
    onDismissReminder = { state.showReminderDialog = false },
    onSetReminder = { ts -> state.showReminderDialog = false; mediaController.applyReminderWithPermission(ts) },
    onClearReminder = { state.reminderTime = 0L; state.showReminderDialog = false },
    showLabelDialog = state.showLabelDialog,
    allLabels = allLabels,
    assignedLabels = state.assignedLabels,
    onToggleLabel = { lbl ->
      state.assignedLabels = if (state.assignedLabels.any { it.equals(lbl, ignoreCase = true) }) {
        state.assignedLabels.filterNot { it.equals(lbl, ignoreCase = true) }.toSet()
      } else state.assignedLabels + lbl
    },
    onCreateLabel = { newLbl -> viewModel.addGlobalLabel(newLbl); state.assignedLabels = state.assignedLabels + newLbl },
    onDismissLabel = { state.showLabelDialog = false },
    showVersionHistoryDialog = state.showVersionHistoryDialog,
    currentTitle = state.title,
    currentContent = state.combinedBodyText(),
    versionHistory = state.versionHistory,
    onRestoreVersion = { snapshot ->
      formatting.pushTextUndoSnapshot(force = true)
      state.restoreFromVersionSnapshot(snapshot)
      state.showVersionHistoryDialog = false
      scope.launch { snackbarHostState.showSnackbar("Version restored.") }
    },
    onDismissVersionHistory = { state.showVersionHistoryDialog = false },
    viewingImageIndex = state.viewingImageIndex,
    imagePaths = state.imagePaths,
    enableSharing = enableSharing,
    isRunningOcr = state.isRunningOcr,
    onDismissImageViewer = { state.viewingImageIndex = null },
    onCopyOcrText = { text ->
      NoteImageHelper.copyTextToClipboard(context, "Extracted Text", text)
      scope.launch { snackbarHostState.showSnackbar("Extracted text copied.") }
    },
    onInsertOcrText = { text ->
      formatting.pushTextUndoSnapshot(force = true)
      state.appendTextToActiveBlock(text, doubleNewline = true)
      state.textRedoStack = emptyList()
      state.viewingImageIndex = null
      scope.launch { snackbarHostState.showSnackbar("Inserted into note.") }
    },
    onCopyImage = { imgPath ->
      val ok = NoteImageHelper.copyImageToClipboard(context, imgPath)
      scope.launch { snackbarHostState.showSnackbar(if (ok) "Image copied to clipboard." else "Could not copy image.") }
    },
    onShareImage = { imgPath -> NoteImageHelper.shareImage(context, imgPath) },
    onDeleteImage = { imgPath ->
      val currentIdx = state.viewingImageIndex ?: 0
      state.deleteImageByPath(imgPath)
      NoteImageHelper.deleteImageFile(imgPath)
      state.viewingImageIndex = if (state.imagePaths.isEmpty()) null else currentIdx.coerceAtMost(state.imagePaths.lastIndex)
      scope.launch { snackbarHostState.showSnackbar("Image deleted.") }
    }
  )

  val ocrText = state.extractedOcrText
  if (ocrText != null) {
    OcrResultDialog(
      initialText = ocrText,
      onCopy = { text ->
        NoteImageHelper.copyTextToClipboard(context, "Extracted Text", text)
        state.extractedOcrText = null
        scope.launch { snackbarHostState.showSnackbar("Extracted text copied.") }
      },
      onInsertIntoNote = { text ->
        formatting.pushTextUndoSnapshot(force = true)
        state.appendTextToActiveBlock(text, doubleNewline = true)
        state.textRedoStack = emptyList()
        state.extractedOcrText = null
        state.viewingImageIndex = null
        scope.launch { snackbarHostState.showSnackbar("Inserted into note.") }
      },
      onDismiss = { state.extractedOcrText = null }
    )
  }

  if (state.showShareSheet) {
    val snapshotNote = NoteEntity(
      id = state.effectiveNoteId,
      title = state.title,
      content = state.combinedBodyText(),
      color = state.color,
      isPinned = state.isPinned,
      isHidden = state.isHidden,
      labels = state.assignedLabels.joinToString(", "),
      checklistJson = state.buildExtrasJson(),
      reminderTime = state.reminderTime,
      isLinkCard = state.savedLink != null || state.note?.isLinkCard == true,
      sourcePlatform = state.savedLink?.platformId ?: state.note?.sourcePlatform.orEmpty(),
      cleanUrl = state.savedLink?.cleanUrl ?: state.note?.cleanUrl.orEmpty(),
      intentTag = state.savedLink?.intentTag ?: state.note?.intentTag.orEmpty(),
      reasonNote = state.savedLink?.reason ?: state.note?.reasonNote.orEmpty()
    )
    NoteShareSheet(
      note = snapshotNote,
      onDismiss = { state.showShareSheet = false },
      onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
  }
}

@Composable
fun NoteEditorDialogsHandler(
  showReminderDialog: Boolean,
  currentReminderTime: Long,
  onDismissReminder: () -> Unit,
  onSetReminder: (Long) -> Unit,
  onClearReminder: () -> Unit,
  showLabelDialog: Boolean,
  allLabels: List<String>,
  assignedLabels: Set<String>,
  onToggleLabel: (String) -> Unit,
  onCreateLabel: (String) -> Unit,
  onDismissLabel: () -> Unit,
  showVersionHistoryDialog: Boolean,
  currentTitle: String,
  currentContent: String,
  versionHistory: List<NoteVersionSnapshot>,
  onRestoreVersion: (NoteVersionSnapshot) -> Unit,
  onDismissVersionHistory: () -> Unit,
  viewingImageIndex: Int?,
  imagePaths: List<String>,
  enableSharing: Boolean,
  isRunningOcr: Boolean,
  onDismissImageViewer: () -> Unit,
  onCopyOcrText: (String) -> Unit,
  onInsertOcrText: (String) -> Unit,
  onCopyImage: (String) -> Unit,
  onShareImage: (String) -> Unit,
  onDeleteImage: (String) -> Unit
) {
  if (showReminderDialog) {
    ReminderPickerDialog(
      currentReminderTime = currentReminderTime,
      onDismiss = onDismissReminder,
      onSetReminder = onSetReminder,
      onClearReminder = onClearReminder
    )
  }

  if (showLabelDialog) {
    LabelManagerDialog(
      allLabels = allLabels,
      assignedLabels = assignedLabels,
      onToggleLabel = onToggleLabel,
      onCreateAndAssignLabel = onCreateLabel,
      onDismiss = onDismissLabel
    )
  }

  if (showVersionHistoryDialog) {
    VersionHistoryDialog(
      versions = versionHistory,
      currentTitle = currentTitle,
      currentContent = currentContent,
      onRestore = onRestoreVersion,
      onDismiss = onDismissVersionHistory
    )
  }

  viewingImageIndex?.let { idx ->
    FullScreenImageViewer(
      imagePaths = imagePaths,
      initialIndex = idx,
      enableSharing = enableSharing,
      isRunningOcr = isRunningOcr,
      onDismiss = onDismissImageViewer,
      onCopyOcrText = onCopyOcrText,
      onInsertOcrText = onInsertOcrText,
      onCopyImage = onCopyImage,
      onShareImage = onShareImage,
      onDeleteImage = onDeleteImage
    )
  }
}
