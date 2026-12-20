package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.ImageOcrHelper
import com.example.data.NoteBodyBlock
import com.example.data.NoteEntity
import com.example.data.NoteImageHelper
import com.example.data.NoteVersionSnapshot
import com.example.ui.NoteShareSheet
import com.example.ui.components.ExistingImageCropDialog
import com.example.ui.components.FullScreenDrawingViewer
import com.example.ui.components.FullScreenImageLightbox
import com.example.ui.components.FullScreenImageViewer
import com.example.ui.components.ImagePreviewCropScreen
import com.example.ui.components.LabelManagerDialog
import com.example.ui.components.MediaMenuActionItem
import com.example.ui.components.MusicPickerScreen
import com.example.ui.components.NoteMediaMenuSheet
import com.example.ui.components.OcrTextViewSheet
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.components.SongPickerScreen
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilProIcons
import com.example.ui.components.VersionHistoryDialog
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    val res = ImageOcrHelper.extractTextFromFile(imgPath)
    state.isRunningOcr = false
    res.onSuccess { extracted ->
      if (extracted.isNotBlank()) {
        val isSensitive = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
        NoteImageHelper.copyTextToClipboard(context, "Extracted Text", extracted, isSensitive = isSensitive)
        state.extractedOcrText = extracted
        snackbarHostState.showSnackbar("Text copied")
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
  ocrEnabled: Boolean = true,
  imageCardShareEnabled: Boolean = true,
  qrScannerEnabled: Boolean = true,
  appDownloadUrl: String = "",
  screenBgColor: Color = VeilThemeTokens.colors.bg,
  surfaceBgColor: Color = VeilThemeTokens.colors.surface,
  sheetBgColor: Color = VeilThemeTokens.colors.surface,
  contentInkColor: Color = VeilThemeTokens.colors.text,
  mutedInkColor: Color = VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  context: Context,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState
) {
  val colors = VeilThemeTokens.colors
  var isInsertingPreviewImages by remember { mutableStateOf(false) }
  var isSavingExistingCrop by remember { mutableStateOf(false) }

  val blockForwardOrCopy = state.isViewOnce || state.isReceivedProtected
  val isProtectedEditor = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
  NoteEditorDialogsHandler(
    showReminderDialog = state.showReminderDialog && !blockForwardOrCopy,
    currentReminderTime = state.reminderTime,
    onDismissReminder = { state.showReminderDialog = false },
    onSetReminder = { ts -> state.showReminderDialog = false; mediaController.applyReminderWithPermission(ts) },
    onClearReminder = { state.reminderTime = 0L; state.showReminderDialog = false },
    showLabelDialog = state.showLabelDialog && !blockForwardOrCopy,
    allLabels = allLabels,
    assignedLabels = state.assignedLabels,
    onToggleLabel = { lbl ->
      state.assignedLabels = if (state.assignedLabels.any { it.equals(lbl, ignoreCase = true) }) {
        state.assignedLabels.filterNot { it.equals(lbl, ignoreCase = true) }.toSet()
      } else state.assignedLabels + lbl
    },
    onCreateLabel = { newLbl -> viewModel.addGlobalLabel(newLbl); state.assignedLabels = state.assignedLabels + newLbl },
    onDismissLabel = { state.showLabelDialog = false },
    showVersionHistoryDialog = state.showVersionHistoryDialog && !blockForwardOrCopy,
    currentTitle = state.title,
    currentContent = state.allPagesPlainText(),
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
    enableSharing = enableSharing && !blockForwardOrCopy,
    ocrEnabled = ocrEnabled && !blockForwardOrCopy,
    autoStartOcr = state.viewingImageAutoOcr && !blockForwardOrCopy,
    allowDelete = !blockForwardOrCopy,
    allowCopyImage = !blockForwardOrCopy,
    protectScreenshots = isProtectedEditor,
    isRunningOcr = state.isRunningOcr,
    onDismissImageViewer = {
      state.viewingImageIndex = null
      state.viewingImageAutoOcr = false
    },
    onCopyOcrText = { text ->
      val isSensitive = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
      NoteImageHelper.copyTextToClipboard(context, "Extracted Text", text, isSensitive = isSensitive)
      scope.launch { snackbarHostState.showSnackbar("Extracted text copied.") }
    },
    onInsertOcrText = { text ->
      formatting.pushTextUndoSnapshot(force = true)
      state.appendTextToActiveBlock(text, doubleNewline = true)
      state.textRedoStack = emptyList()
      state.viewingImageIndex = null
      state.viewingImageAutoOcr = false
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
      state.viewingImageAutoOcr = false
      scope.launch { snackbarHostState.showSnackbar("Image deleted.") }
    },
    sheetBgColor = sheetBgColor,
    tonalBgColor = surfaceBgColor,
    contentInkColor = contentInkColor
  )

  // WhatsApp-style full-screen preview + 0-KB native free crop (no cutoff on 9:16 photos)
  if (state.pendingPreviewImageUris.isNotEmpty()) {
    val pendingUris = state.pendingPreviewImageUris
    ImagePreviewCropScreen(
      uris = pendingUris,
      initialHd = viewModel.hdImageEnabled.value,
      isInserting = isInsertingPreviewImages,
      onConfirmInsert = { isHd, cropRects ->
        if (isInsertingPreviewImages) return@ImagePreviewCropScreen
        isInsertingPreviewImages = true
        viewModel.setHdImageEnabled(isHd)
        scope.launch {
          val copied = withContext(Dispatchers.IO) {
            pendingUris.mapIndexedNotNull { idx, uri ->
              NoteImageHelper.copyUriToInternalStorage(
                context = context,
                sourceUri = uri,
                isHd = isHd,
                cropRect = cropRects[idx]
              )
            }
          }
          isInsertingPreviewImages = false
          state.pendingPreviewImageUris = emptyList()
          if (copied.isNotEmpty()) {
            state.insertImagesAtCursor(copied)
          } else {
            snackbarHostState.showSnackbar("Could not import image.")
          }
        }
      },
      onDismiss = {
        if (!isInsertingPreviewImages) {
          state.pendingPreviewImageUris = emptyList()
        }
      }
    )
  }

  // Full-screen native free crop for an already-attached image (via ⋮ -> Crop)
  val cropTargetImg = state.croppingExistingImagePath
  if (cropTargetImg != null) {
    ExistingImageCropDialog(
      imagePath = cropTargetImg,
      isSaving = isSavingExistingCrop,
      onConfirmCrop = { rect ->
        if (isSavingExistingCrop) return@ExistingImageCropDialog
        isSavingExistingCrop = true
        scope.launch {
          val croppedPath = withContext(Dispatchers.IO) {
            NoteImageHelper.cropExistingImageFile(
              context = context,
              sourcePath = cropTargetImg,
              cropRect = rect,
              isHd = viewModel.hdImageEnabled.value
            )
          }
          isSavingExistingCrop = false
          state.croppingExistingImagePath = null
          if (croppedPath != null) {
            state.replaceImagePath(cropTargetImg, croppedPath)
            NoteImageHelper.deleteImageFile(cropTargetImg)
            snackbarHostState.showSnackbar("Photo cropped.")
          } else {
            snackbarHostState.showSnackbar("Could not crop photo.")
          }
        }
      },
      onDismiss = {
        if (!isSavingExistingCrop) {
          state.croppingExistingImagePath = null
        }
      }
    )
  }

  // Clean Image '⋮' Menu Sheet
  val menuImgPath = state.menuImagePath
  if (menuImgPath != null && !state.isViewOnce) {
    val imageMenuItems = buildList {
      if (!blockForwardOrCopy && !state.isReadOnlyMode) {
        add(
          MediaMenuActionItem(
            label = "Pan",
            testTag = "image_menu_pan",
            icon = { tint -> VeilProIcons.PanArrows(tint = tint, size = 19.dp) },
            onClick = {
              state.selectedImagePath = menuImgPath
              state.isCropPanActive = true
            }
          )
        )
      }
      if (ocrEnabled && !blockForwardOrCopy) {
        add(
          MediaMenuActionItem(
            label = "Copy Text",
            testTag = "image_menu_copy_text",
            icon = { tint -> VeilIcons.TextScanOutline(tint = tint, size = 19.dp) },
            onClick = {
              state.selectedImagePath = null
              state.isCropPanActive = false
              triggerOfflineOcrExtraction(
                state = state,
                context = context,
                scope = scope,
                snackbarHostState = snackbarHostState,
                imgPath = menuImgPath
              )
            }
          )
        )
      }
      if (!blockForwardOrCopy) {
        add(
          MediaMenuActionItem(
            label = "Crop",
            testTag = "image_menu_crop",
            icon = { tint -> VeilIcons.GridOutline(tint = tint, size = 19.dp) },
            onClick = {
              state.selectedImagePath = null
              state.isCropPanActive = false
              state.croppingExistingImagePath = menuImgPath
            }
          )
        )
        if (enableSharing) {
          add(
            MediaMenuActionItem(
              label = "Share",
              testTag = "image_menu_share",
              icon = { tint -> VeilIcons.ShareOutline(tint = tint, size = 19.dp) },
              onClick = { NoteImageHelper.shareImage(context, menuImgPath) }
            )
          )
        }
        add(
          MediaMenuActionItem(
            label = "Delete",
            isDestructive = true,
            testTag = "image_menu_delete",
            icon = { tint -> VeilIcons.Trash(tint = tint, size = 19.dp) },
            onClick = {
              state.deleteImageByPath(menuImgPath)
              NoteImageHelper.deleteImageFile(menuImgPath)
              scope.launch { snackbarHostState.showSnackbar("Image deleted.") }
            }
          )
        )
      }
    }
    NoteMediaMenuSheet(
      title = "Photo",
      actions = imageMenuItems,
      containerColor = sheetBgColor,
      contentColor = contentInkColor,
      itemBgColor = surfaceBgColor,
      onDismiss = { state.menuImagePath = null }
    )
  }

  // Clean Draw Box '⋮' Menu Sheet
  val menuDrawId = state.menuDrawBlockId
  if (menuDrawId != null && !state.isViewOnce) {
    val drawBlock = state.bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == menuDrawId }
    if (drawBlock == null) {
      state.menuDrawBlockId = null
    } else {
      val drawAspect = if (drawBlock.aspectRatio > 0.1f) {
        drawBlock.aspectRatio
      } else {
        (340f / drawBlock.heightDp.coerceIn(120f, 520f)).coerceIn(0.45f, 2.5f)
      }
      val runDirectDrawOcr: () -> Unit = {
        if (!state.isRunningOcr) {
          state.isRunningOcr = true
          scope.launch {
            val res = NoteImageHelper.extractTextFromDrawingStrokes(
              context = context,
              strokes = drawBlock.strokes,
              aspectRatio = drawAspect
            )
            state.isRunningOcr = false
            res.onSuccess { ocr ->
              if (ocr.fullText.isNotBlank()) {
                state.extractedOcrText = ocr.fullText
              } else {
                Toast.makeText(context, "No handwriting detected", Toast.LENGTH_SHORT).show()
              }
            }.onFailure {
              Toast.makeText(context, "No handwriting detected", Toast.LENGTH_SHORT).show()
            }
          }
        }
      }
      val drawMenuItems = buildList {
        add(
          MediaMenuActionItem(
            label = "Full Screen",
            testTag = "draw_menu_fullscreen",
            icon = { tint -> VeilIcons.ImageOutline(tint = tint, size = 19.dp) },
            onClick = {
              state.selectedDrawBlockId = null
              state.viewingFullScreenDrawBlockId = drawBlock.id
            }
          )
        )
        if (ocrEnabled && !blockForwardOrCopy) {
          add(
            MediaMenuActionItem(
              label = "Copy Text",
              testTag = "draw_menu_copy_text",
              icon = { tint -> VeilIcons.TextScanOutline(tint = tint, size = 19.dp) },
              onClick = { runDirectDrawOcr() }
            )
          )
        }
        if (!blockForwardOrCopy) {
          add(
            MediaMenuActionItem(
              label = if (drawBlock.isFrameless) "Framed" else "Frameless",
              testTag = "draw_menu_frameless",
              icon = { tint -> VeilIcons.GridOutline(tint = tint, size = 19.dp) },
              onClick = {
                state.toggleDrawBlockFrameless(menuDrawId)
              }
            )
          )
          add(
            MediaMenuActionItem(
              label = "Edit",
              testTag = "draw_menu_edit",
              icon = { tint -> VeilIcons.FountainPen(tint = tint, size = 19.dp) },
              onClick = {
                state.selectedImagePath = null
                state.selectedDrawBlockId = null
                state.isCropPanActive = false
                state.activePanel = ActiveEditorPanel.NONE
                state.showFormatBar = false
                state.isAnnotatingOverNote = false
                state.isResizeMode = false
                state.activeResizeDrawBlockId = null
                state.activeDrawBlockId = menuDrawId
                state.isInlineDrawActive = true
                state.showInlineBrushPopover = false
                state.showInlineStampPicker = false
              }
            )
          )
          add(
            MediaMenuActionItem(
              label = "Delete",
              isDestructive = true,
              testTag = "draw_menu_delete",
              icon = { tint -> VeilIcons.Trash(tint = tint, size = 19.dp) },
              onClick = {
                state.deleteDrawBlock(menuDrawId)
                scope.launch { snackbarHostState.showSnackbar("Drawing deleted.") }
              }
            )
          )
        }
      }
      NoteMediaMenuSheet(
        title = "Drawing",
        actions = drawMenuItems,
        containerColor = sheetBgColor,
        contentColor = contentInkColor,
        itemBgColor = surfaceBgColor,
        onDismiss = { state.menuDrawBlockId = null }
      )
    }
  }

  // Crisp vector Full-Screen Drawing Viewer (Pinch-to-Zoom, Pan, Copy Text & Edit)
  val fullScreenDrawId = state.viewingFullScreenDrawBlockId
  if (fullScreenDrawId != null) {
    val viewingBlock = state.bodyBlocks
      .filterIsInstance<NoteBodyBlock.DrawBlock>()
      .firstOrNull { it.id == fullScreenDrawId }
    if (viewingBlock == null) {
      state.viewingFullScreenDrawBlockId = null
    } else {
      val drawAspect = if (viewingBlock.aspectRatio > 0.1f) {
        viewingBlock.aspectRatio
      } else {
        (340f / viewingBlock.heightDp.coerceIn(120f, 520f)).coerceIn(0.45f, 2.5f)
      }
      FullScreenDrawingViewer(
        strokes = viewingBlock.strokes,
        sourceAspectRatio = drawAspect,
        canvasBgColor = surfaceBgColor,
        ocrEnabled = ocrEnabled && !blockForwardOrCopy,
        isRunningOcr = state.isRunningOcr,
        allowEdit = !blockForwardOrCopy,
        onCopyText = {
          if (blockForwardOrCopy) return@FullScreenDrawingViewer
          if (!state.isRunningOcr) {
            state.isRunningOcr = true
            scope.launch {
              val res = NoteImageHelper.extractTextFromDrawingStrokes(
                context = context,
                strokes = viewingBlock.strokes,
                aspectRatio = drawAspect
              )
              state.isRunningOcr = false
              res.onSuccess { ocr ->
                if (ocr.fullText.isNotBlank()) {
                  state.extractedOcrText = ocr.fullText
                } else {
                  Toast.makeText(context, "No handwriting detected", Toast.LENGTH_SHORT).show()
                }
              }.onFailure {
                Toast.makeText(context, "No handwriting detected", Toast.LENGTH_SHORT).show()
              }
            }
          }
        },
        onEdit = {
          if (blockForwardOrCopy) {
            state.viewingFullScreenDrawBlockId = null
            return@FullScreenDrawingViewer
          }
          state.viewingFullScreenDrawBlockId = null
          state.selectedImagePath = null
          state.selectedDrawBlockId = null
          state.isCropPanActive = false
          state.activePanel = ActiveEditorPanel.NONE
          state.showFormatBar = false
          state.isAnnotatingOverNote = false
          state.isResizeMode = false
          state.activeResizeDrawBlockId = null
          state.activeDrawBlockId = viewingBlock.id
          state.isInlineDrawActive = true
          state.showInlineBrushPopover = false
          state.showInlineStampPicker = false
        },
        onDismiss = { state.viewingFullScreenDrawBlockId = null }
      )
    }
  }

  // Full-screen viewer for rendered drawing previews (supports Full Screen + High-Contrast Draw OCR)
  val tempDrawPath = state.viewingTempDrawImagePath
  if (tempDrawPath != null) {
    val viewingDrawBlock = state.viewingTempDrawBlockId?.let { id ->
      state.bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().firstOrNull { it.id == id }
    }
    FullScreenImageViewer(
      imagePaths = listOf(tempDrawPath),
      initialIndex = 0,
      enableSharing = enableSharing && !blockForwardOrCopy,
      ocrEnabled = ocrEnabled && !blockForwardOrCopy,
      autoStartOcr = state.viewingImageAutoOcr && !blockForwardOrCopy,
      allowDelete = false,
      allowCopyImage = !blockForwardOrCopy,
      protectScreenshots = isProtectedEditor,
      isRunningOcr = state.isRunningOcr,
      customOcrExtractor = viewingDrawBlock?.let { db ->
        {
          val ar = if (db.aspectRatio > 0.1f) db.aspectRatio else (340f / db.heightDp.coerceIn(120f, 520f))
          NoteImageHelper.extractTextFromDrawingStrokes(context, db.strokes, ar)
        }
      },
      emptyOcrMessage = "No handwriting detected",
      onDismiss = {
        state.viewingTempDrawImagePath = null
        state.viewingTempDrawBlockId = null
        state.viewingImageAutoOcr = false
        runCatching { File(tempDrawPath).delete() }
      },
      onCopyOcrText = { text ->
        val isSensitive = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
        NoteImageHelper.copyTextToClipboard(context, "Extracted Text", text, isSensitive = isSensitive)
        scope.launch { snackbarHostState.showSnackbar("Extracted text copied.") }
      },
      onInsertOcrText = { text ->
        formatting.pushTextUndoSnapshot(force = true)
        state.appendTextToActiveBlock(text, doubleNewline = true)
        state.textRedoStack = emptyList()
        state.viewingTempDrawImagePath = null
        state.viewingTempDrawBlockId = null
        state.viewingImageAutoOcr = false
        runCatching { File(tempDrawPath).delete() }
        scope.launch { snackbarHostState.showSnackbar("Inserted into note.") }
      },
      onCopyImage = { imgPath ->
        val ok = NoteImageHelper.copyImageToClipboard(context, imgPath)
        scope.launch { snackbarHostState.showSnackbar(if (ok) "Drawing copied." else "Could not copy drawing.") }
      },
      onShareImage = { imgPath -> NoteImageHelper.shareImage(context, imgPath) },
      onDeleteImage = {}
    )
  }

  val ocrText = state.extractedOcrText
  if (ocrText != null) {
    OcrTextViewSheet(
      initialText = ocrText,
      containerColor = sheetBgColor,
      contentColor = contentInkColor,
      fieldBgColor = surfaceBgColor,
      onCopy = { text ->
        val isSensitive = state.isHidden || state.isBiometricLocked || state.hasScreenshotProtection || state.isReceivedProtected
        NoteImageHelper.copyTextToClipboard(context, "Extracted Text", text, isSensitive = isSensitive)
        state.extractedOcrText = null
        scope.launch { snackbarHostState.showSnackbar("Extracted text copied.") }
      },
      onInsertIntoNote = { text ->
        formatting.pushTextUndoSnapshot(force = true)
        state.appendTextToActiveBlock(text, doubleNewline = true)
        state.textRedoStack = emptyList()
        state.extractedOcrText = null
        state.viewingImageIndex = null
        state.viewingImageAutoOcr = false
        scope.launch { snackbarHostState.showSnackbar("Inserted into note.") }
      },
      onDismiss = { state.extractedOcrText = null }
    )
  }

  val snapshotForShare = if (!blockForwardOrCopy && (state.showShareSheet || state.showShareCardScreen)) {
    NoteEntity(
      id = state.effectiveNoteId,
      title = state.title,
      content = state.allPagesPlainText(),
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
  } else null

  val savedSigStrokes by viewModel.savedSignatureStrokes.collectAsState()
  if (!blockForwardOrCopy && state.showShareSheet && snapshotForShare != null) {
    NoteShareSheet(
      note = snapshotForShare,
      appDownloadUrl = appDownloadUrl,
      imageCardShareEnabled = imageCardShareEnabled,
      qrScannerEnabled = qrScannerEnabled,
      allowSign = !state.isReceivedNote && !state.isReadOnlyMode && !state.isReceivedProtected && !state.isViewOnce,
      savedSignatureStrokes = savedSigStrokes,
      onSavePersonalSignature = { strokes -> viewModel.setSavedSignatureStrokes(strokes) },
      onSignNoteBeforeShare = { strokes ->
        state.applySignature(strokes)
        snapshotForShare.copy(checklistJson = state.buildExtrasJson())
      },
      onOpenShareCard = {
        state.shareCardSelectedText = null
        state.showShareCardScreen = true
      },
      onDismiss = { state.showShareSheet = false },
      onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
  }

  if (!state.isReceivedNote && !state.isReadOnlyMode && !state.isReceivedProtected && state.showSignatureSheet) {
    com.example.ui.components.SignatureSheet(
      savedSignatureStrokes = savedSigStrokes,
      onSavePersonalSignature = { strokes -> viewModel.setSavedSignatureStrokes(strokes) },
      onConfirmSign = { strokes ->
        state.applySignature(strokes)
        state.showSignatureSheet = false
        scope.launch { snackbarHostState.showSnackbar("Signed") }
      },
      onDismiss = { state.showSignatureSheet = false }
    )
  }

  val activeSignature = state.signature
  if (state.showSignatureDiffDialog && activeSignature != null) {
    val canResign = !state.isReceivedNote && !state.isReadOnlyMode && !state.isReceivedProtected && !state.isViewOnce
    com.example.ui.components.SignatureDiffDialog(
      signature = activeSignature,
      currentTitle = state.title,
      currentContent = state.allPagesPlainText(),
      canResign = canResign,
      onResign = { state.showSignatureSheet = true },
      onDismiss = { state.showSignatureDiffDialog = false }
    )
  }

  if (!blockForwardOrCopy && state.showShareCardScreen && snapshotForShare != null) {
    val savedIgHandle by viewModel.shareCardIgHandle.collectAsState()
    val remoteCfg by viewModel.remoteConfig.collectAsState()
    ShareCardScreen(
      note = snapshotForShare,
      selectedPassage = state.shareCardSelectedText,
      noteBgColor = screenBgColor,
      noteInkColor = contentInkColor,
      noteMutedColor = mutedInkColor,
      savedIgHandle = savedIgHandle,
      remoteInstagramUrl = remoteCfg.socialLinks.instagram,
      onSaveIgHandle = { handle -> viewModel.setShareCardIgHandle(handle) },
      onDismiss = {
        state.showShareCardScreen = false
        state.shareCardSelectedText = null
      },
      onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
  }

  if (!blockForwardOrCopy && state.showSongPickerScreen) {
    SongPickerScreen(
      screenBg = screenBgColor,
      tonalSurfaceColor = surfaceBgColor,
      contentInk = contentInkColor,
      mutedInk = mutedInkColor,
      isColoredNote = isColoredNote,
      hasAttachedSong = state.attachedMusic?.mode == "my_song",
      onDone = { musicData ->
        state.attachedMusic = musicData
        state.isMusicCardDismissed = false
        state.persistNote()
        state.showSongPickerScreen = false
        scope.launch { snackbarHostState.showSnackbar("Song added to note.") }
      },
      onRemoveFromNote = {
        state.attachedMusic = null
        state.isMusicCardDismissed = false
        state.persistNote()
        state.showSongPickerScreen = false
        scope.launch { snackbarHostState.showSnackbar("Song removed from note.") }
      },
      onDismiss = { state.showSongPickerScreen = false },
      onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    )
  }

  if (!blockForwardOrCopy && (state.showMusicPickerScreen || state.showAmbientMusicSheet)) {
    MusicPickerScreen(
      screenBg = screenBgColor,
      tonalSurfaceColor = surfaceBgColor,
      contentInk = contentInkColor,
      mutedInk = mutedInkColor,
      isColoredNote = isColoredNote,
      hasAttachedMusic = state.attachedMusic != null && state.attachedMusic?.mode != "my_song",
      onDone = { musicData ->
        state.attachedMusic = musicData
        state.isMusicCardDismissed = false
        state.persistNote()
        state.showMusicPickerScreen = false
        state.showAmbientMusicSheet = false
        scope.launch { snackbarHostState.showSnackbar("Music added to note.") }
      },
      onRemoveFromNote = {
        state.attachedMusic = null
        state.isMusicCardDismissed = false
        state.persistNote()
        state.showMusicPickerScreen = false
        state.showAmbientMusicSheet = false
        scope.launch { snackbarHostState.showSnackbar("Music removed from note.") }
      },
      onDismiss = {
        state.showMusicPickerScreen = false
        state.showAmbientMusicSheet = false
      }
    )
  }

  if (state.showVoiceRecorderSheet) {
    com.example.ui.components.VoiceRecorderSheet(
      onSaved = { voiceNote ->
        state.insertVoiceNoteSmart(voiceNote)
        state.persistNote()
        scope.launch { snackbarHostState.showSnackbar("Voice note saved.") }
      },
      onDismiss = { state.showVoiceRecorderSheet = false },
      onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } }
    )
  }

  if (state.showScratchCreatorSheet) {
    com.example.ui.components.ScratchCardCreatorDialog(
      initialHd = viewModel.hdImageEnabled.value,
      sheetBgColor = sheetBgColor,
      surfaceBgColor = surfaceBgColor,
      contentInk = contentInkColor,
      mutedInk = mutedInkColor,
      onCreate = { card ->
        state.showScratchCreatorSheet = false
        state.insertConfiguredScratchCard(card)
      },
      onDismiss = { state.showScratchCreatorSheet = false }
    )
  }

  state.pendingProEnableFeature?.let { featureKey ->
    val isSong = featureKey == "song"
    val isMusic = featureKey == "music"
    val isAudioFeature = isSong || isMusic
    val isProUnlocked by viewModel.proGiftClaimed.collectAsState()
    if (!isProUnlocked) {
      com.example.ui.components.PromoCodeUnlockDialog(
        onVerifyCode = { entered ->
          val ok = viewModel.redeemPromoCode(entered)
          if (ok) {
            state.pendingProEnableFeature = null
            when {
              isSong -> state.showSongPickerScreen = true
              isMusic -> state.showMusicPickerScreen = true
              else -> state.insertCodeBlockSmart()
            }
            scope.launch { snackbarHostState.showSnackbar("Pro Unlocked") }
          }
          ok
        },
        onSyncRemote = { viewModel.refreshRemoteData(force = true) },
        onDismiss = { state.pendingProEnableFeature = null }
      )
    } else {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { state.pendingProEnableFeature = null },
        containerColor = com.example.ui.theme.VeilThemeTokens.colors.surface,
        titleContentColor = com.example.ui.theme.VeilThemeTokens.colors.text,
        textContentColor = com.example.ui.theme.VeilThemeTokens.colors.muted,
        title = {
          androidx.compose.material3.Text(
            text = when {
              isSong -> "Enable Song?"
              isMusic -> "Enable Music?"
              else -> "Enable Code Blocks?"
            }
          )
        },
        text = {
          androidx.compose.material3.Text(
            text = if (isAudioFeature) {
              "Turn on Background Music in Pro Features to play Music or your own Song while writing."
            } else {
              "Turn on Code Blocks in Pro Features to insert copyable raw snippet cards."
            }
          )
        },
        confirmButton = {
          androidx.compose.material3.TextButton(
            onClick = {
              state.pendingProEnableFeature = null
              when {
                isSong -> {
                  viewModel.setProBackgroundMusic(true)
                  state.showSongPickerScreen = true
                }
                isMusic -> {
                  viewModel.setProBackgroundMusic(true)
                  state.showMusicPickerScreen = true
                }
                else -> {
                  viewModel.setProCodeBlocks(true)
                  state.insertCodeBlockSmart()
                }
              }
            }
          ) {
            androidx.compose.material3.Text("Enable")
          }
        },
        dismissButton = {
          androidx.compose.material3.TextButton(onClick = { state.pendingProEnableFeature = null }) {
            androidx.compose.material3.Text("Cancel")
          }
        }
      )
    }
  }

  if (state.showHighlightColorWheelDialog) {
    val initArgb = com.example.ui.components.RichStyle.parseCustomHighlightArgb(state.activeHighlightStyle)
    val initColor = if (initArgb != null) {
      Color(initArgb)
    } else {
      com.example.ui.components.HighlightColorOption.resolveIndicatorColor(
        style = state.activeHighlightStyle,
        isDark = colors.isDark
      )
    }
    com.example.ui.components.RainbowColorWheelDialog(
      initialColor = initColor,
      title = "Highlight Color",
      showAlpha = false,
      onDismiss = { state.showHighlightColorWheelDialog = false },
      onSelectColor = { pickedColor ->
        val styleKey = com.example.ui.components.RichStyle.customHighlightStyle(pickedColor.toArgb())
        state.activeHighlightStyle = styleKey
        formatting.applyHighlightColor(
          highlightStyle = styleKey,
          explicitSelection = state.pendingHighlightWheelSelection
        )
        state.pendingHighlightWheelSelection = androidx.compose.ui.text.TextRange.Zero
        state.showHighlightColorWheelDialog = false
      }
    )
  }

  state.viewingScratchImagePath?.let { scratchImgPath ->
    FullScreenImageLightbox(
      imagePaths = listOf(scratchImgPath),
      initialIndex = 0,
      protectScreenshots = state.viewingScratchImageProtected || isProtectedEditor,
      onDismiss = {
        state.viewingScratchImagePath = null
        state.viewingScratchImageProtected = false
      }
    )
  }

  if (state.showPageGridSheet && state.hasMultiPages) {
    val pageSnapshots = state.buildUpdatedPagesSnapshot()
    NotePageGridSheet(
      pages = pageSnapshots,
      currentPageIndex = state.currentPageIndex,
      sheetBgColor = sheetBgColor,
      surfaceBgColor = surfaceBgColor,
      contentInkColor = contentInkColor,
      mutedInkColor = mutedInkColor,
      isColoredNote = isColoredNote,
      canEdit = !state.isReadOnlyMode && !blockForwardOrCopy,
      onSelectPage = { idx ->
        state.switchToPage(idx)
        state.showPageGridSheet = false
      },
      onAddPage = {
        state.showPageGridSheet = false
        state.addNewPage()
      },
      onReorderPage = { from, to ->
        state.reorderPage(from, to)
      },
      onDeletePage = { idx ->
        state.deletePage(idx)
      },
      onDismiss = { state.showPageGridSheet = false }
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
  ocrEnabled: Boolean = true,
  autoStartOcr: Boolean = false,
  allowDelete: Boolean = true,
  allowCopyImage: Boolean = true,
  protectScreenshots: Boolean = false,
  isRunningOcr: Boolean,
  onDismissImageViewer: () -> Unit,
  onCopyOcrText: (String) -> Unit,
  onInsertOcrText: (String) -> Unit,
  onCopyImage: (String) -> Unit,
  onShareImage: (String) -> Unit,
  onDeleteImage: (String) -> Unit,
  sheetBgColor: Color = VeilThemeTokens.colors.surface,
  tonalBgColor: Color = VeilThemeTokens.colors.bg,
  contentInkColor: Color = VeilThemeTokens.colors.text
) {
  if (showReminderDialog) {
    ReminderPickerDialog(
      currentReminderTime = currentReminderTime,
      containerColor = sheetBgColor,
      contentColor = contentInkColor,
      tonalColor = tonalBgColor,
      onDismiss = onDismissReminder,
      onSetReminder = onSetReminder,
      onClearReminder = onClearReminder
    )
  }

  if (showLabelDialog) {
    LabelManagerDialog(
      allLabels = allLabels,
      assignedLabels = assignedLabels,
      containerColor = sheetBgColor,
      contentColor = contentInkColor,
      tonalColor = tonalBgColor,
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
    FullScreenImageLightbox(
      imagePaths = imagePaths,
      initialIndex = idx,
      protectScreenshots = protectScreenshots,
      onDismiss = onDismissImageViewer
    )
  }
}
