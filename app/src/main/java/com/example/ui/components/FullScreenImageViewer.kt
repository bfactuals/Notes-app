package com.example.ui.components

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.backup.CryptoVaultManager
import com.example.data.NoteImageHelper
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * Full-screen immersive image viewer:
 * - Uncropped ContentScale.Fit display with pinch-to-zoom and double-tap zoom toggle.
 * - Direct bottom actions: Grab Text (offline ML Kit in-place line highlights), Share, Delete.
 * - Tapping Grab Text highlights every detected line directly over the image so users can tap
 *   individual lines to toggle-select and Copy or Insert into Note.
 */
@Composable
fun FullScreenImageViewer(
  imagePaths: List<String>,
  initialIndex: Int,
  enableSharing: Boolean,
  isRunningOcr: Boolean,
  ocrEnabled: Boolean = true,
  autoStartOcr: Boolean = false,
  allowDelete: Boolean = true,
  allowCopyImage: Boolean = true,
  protectScreenshots: Boolean = false,
  customOcrExtractor: (suspend () -> Result<NoteImageHelper.OcrImageResult>)? = null,
  emptyOcrMessage: String = "No readable text found.",
  onDismiss: () -> Unit,
  onCopyOcrText: (String) -> Unit,
  onInsertOcrText: (String) -> Unit,
  onCopyImage: (String) -> Unit,
  onShareImage: (String) -> Unit,
  onDeleteImage: (String) -> Unit
) {
  if (imagePaths.isEmpty()) {
    LaunchedEffect(Unit) { onDismiss() }
    return
  }

  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  var currentIndex by remember(imagePaths.size, initialIndex) {
    mutableIntStateOf(initialIndex.coerceIn(0, (imagePaths.size - 1).coerceAtLeast(0)))
  }
  val currentPath = imagePaths.getOrNull(currentIndex) ?: return

  var scale by remember(currentPath) { mutableFloatStateOf(1f) }
  var offset by remember(currentPath) { mutableStateOf(Offset.Zero) }
  var dismissDragY by remember(currentPath) { mutableFloatStateOf(0f) }
  var isDraggingDismiss by remember(currentPath) { mutableStateOf(false) }
  val animatedDismissY by animateFloatAsState(
    targetValue = dismissDragY,
    label = "viewer_dismiss_y"
  )
  val dismissThresholdPx = with(density) { 120.dp.toPx() }
  val latestOnDismiss by rememberUpdatedState(onDismiss)
  var containerSize by remember { mutableStateOf(IntSize.Zero) }
  var menuExpanded by remember { mutableStateOf(false) }

  var isScanningOcr by remember(currentPath) { mutableStateOf(false) }
  var ocrResult by remember(currentPath) { mutableStateOf<NoteImageHelper.OcrImageResult?>(null) }
  var selectedLineIds by remember(currentPath) { mutableStateOf<Set<Int>>(emptySet()) }
  var ocrNotice by remember(currentPath) { mutableStateOf<String?>(null) }
  var showTextViewSheet by remember(currentPath) { mutableStateOf(false) }

  fun runInPlaceOcr() {
    if (!ocrEnabled || isScanningOcr) return
    isScanningOcr = true
    ocrNotice = null
    scope.launch {
      val res = if (customOcrExtractor != null) {
        customOcrExtractor()
      } else {
        NoteImageHelper.extractOcrLinesFromImage(context, currentPath)
      }
      isScanningOcr = false
      res.onSuccess { result ->
        if (result.lines.isEmpty() && result.fullText.isBlank()) {
          ocrResult = null
          selectedLineIds = emptySet()
          ocrNotice = emptyOcrMessage
        } else {
          ocrResult = result
          selectedLineIds = emptySet()
        }
      }.onFailure {
        ocrNotice = emptyOcrMessage
      }
    }
  }

  LaunchedEffect(currentPath, autoStartOcr, ocrEnabled) {
    if (autoStartOcr && ocrEnabled && ocrResult == null && !isScanningOcr) {
      runInPlaceOcr()
    }
  }

  fun resolvedSelectedText(): String {
    val result = ocrResult ?: return ""
    val lines = if (selectedLineIds.isEmpty()) {
      result.lines
    } else {
      result.lines.filter { selectedLineIds.contains(it.id) }
    }
    return lines.joinToString("\n") { it.text }.trim()
  }

  if (showTextViewSheet && ocrResult != null) {
    OcrTextViewSheet(
      initialText = resolvedSelectedText().ifBlank { ocrResult?.fullText.orEmpty() },
      onCopy = { text ->
        showTextViewSheet = false
        onCopyOcrText(text)
        ocrNotice = "Copied to clipboard."
      },
      onInsertIntoNote = { text ->
        showTextViewSheet = false
        onInsertOcrText(text)
      },
      onDismiss = { showTextViewSheet = false }
    )
  }

  val effectiveDismissY = if (isDraggingDismiss) dismissDragY else animatedDismissY
  val backdropAlpha = (0.96f - (effectiveDismissY.coerceAtLeast(0f) / (dismissThresholdPx * 3.2f))).coerceIn(0.35f, 0.96f)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    val view = LocalView.current
    SideEffect {
      (view.parent as? DialogWindowProvider)?.window?.let { win ->
        WindowCompat.setDecorFitsSystemWindows(win, false)
        if (protectScreenshots) {
          win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
          win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
      }
    }
    BackHandler {
      if (ocrResult != null) {
        ocrResult = null
        selectedLineIds = emptySet()
      } else {
        onDismiss()
      }
    }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF0B0B14).copy(alpha = backdropAlpha))
      .testTag("full_screen_image_viewer")
  ) {
    // Zoomable image canvas + swipe-down-to-dismiss + synchronized in-place OCR highlight overlay
    Box(
      modifier = Modifier
        .fillMaxSize()
        .onSizeChanged { containerSize = it }
        .pointerInput(currentPath) {
          detectTapGestures(
            onDoubleTap = {
              if (scale > 1.05f) {
                scale = 1f
                offset = Offset.Zero
              } else {
                scale = 2.2f
              }
            }
          )
        }
        .pointerInput(currentPath, ocrResult != null) {
          detectVerticalDragGestures(
            onDragStart = {
              if (scale <= 1.02f && ocrResult == null) {
                isDraggingDismiss = true
              }
            },
            onVerticalDrag = { _, dragAmount ->
              if (scale <= 1.02f && ocrResult == null) {
                isDraggingDismiss = true
                dismissDragY = (dismissDragY + dragAmount).coerceAtLeast(0f)
              }
            },
            onDragEnd = {
              if (dismissDragY > dismissThresholdPx && scale <= 1.02f && ocrResult == null) {
                latestOnDismiss()
              } else {
                dismissDragY = 0f
              }
              isDraggingDismiss = false
            },
            onDragCancel = {
              dismissDragY = 0f
              isDraggingDismiss = false
            }
          )
        }
        .pointerInput(currentPath) {
          detectTransformGestures { _, pan, zoom, _ ->
            val nextScale = (scale * zoom).coerceIn(1f, 4f)
            scale = nextScale
            if (nextScale > 1.02f) {
              dismissDragY = 0f
              isDraggingDismiss = false
              offset += pan
            } else {
              offset = Offset.Zero
            }
          }
        },
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y + effectiveDismissY
          }
      ) {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(CryptoVaultManager.resolveReadableFile(context, currentPath))
            .crossfade(true)
            .build(),
          contentDescription = "Full screen attached image",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize()
        )

        val activeOcr = ocrResult
        if (activeOcr != null && containerSize.width > 0 && containerSize.height > 0) {
          val cw = containerSize.width.toFloat()
          val ch = containerSize.height.toFloat()
          val imgAspect = activeOcr.imageWidth.toFloat() / activeOcr.imageHeight.coerceAtLeast(1).toFloat()
          val containerAspect = cw / ch.coerceAtLeast(1f)
          val displayedW: Float
          val displayedH: Float
          if (imgAspect > containerAspect) {
            displayedW = cw
            displayedH = cw / imgAspect
          } else {
            displayedH = ch
            displayedW = ch * imgAspect
          }
          val offsetX = (cw - displayedW) / 2f
          val offsetY = (ch - displayedH) / 2f
          val minBoxPx = with(density) { 18.dp.toPx() }
          val padPx = with(density) { 3.dp.toPx() }

          activeOcr.lines.forEach { line ->
            val isSelected = selectedLineIds.contains(line.id)
            val leftPx = (offsetX + line.normalizedBox.left * displayedW - padPx).coerceAtLeast(0f)
            val topPx = (offsetY + line.normalizedBox.top * displayedH - padPx).coerceAtLeast(0f)
            val widthPx = (line.normalizedBox.width() * displayedW + padPx * 2f).coerceAtLeast(minBoxPx)
            val heightPx = (line.normalizedBox.height() * displayedH + padPx * 2f).coerceAtLeast(minBoxPx)
            val boxW = with(density) { widthPx.toDp() }
            val boxH = with(density) { heightPx.toDp() }
            val boxShape = RoundedCornerShape(4.dp)

            Box(
              modifier = Modifier
                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                .size(width = boxW, height = boxH)
                .clip(boxShape)
                .background(
                  if (isSelected) colors.accent.copy(alpha = 0.42f)
                  else Color.White.copy(alpha = 0.22f)
                )
                .border(
                  width = if (isSelected) 1.8.dp else 1.dp,
                  color = if (isSelected) colors.accent else Color.White.copy(alpha = 0.78f),
                  shape = boxShape
                )
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  selectedLineIds = if (isSelected) {
                    selectedLineIds - line.id
                  } else {
                    selectedLineIds + line.id
                  }
                }
                .semantics { contentDescription = "Detected text: ${line.text}" }
                .testTag("ocr_line_box_${line.id}")
            )
          }
        }
      }
    }

    // OCR scanning indicator
    AnimatedVisibility(
      visible = isScanningOcr || isRunningOcr,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center)
    ) {
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(20.dp))
          .background(colors.surface.copy(alpha = 0.95f))
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          color = colors.accent,
          strokeWidth = 2.dp
        )
        Text("Scanning text…", style = VeilTextStyles.cardTitle, color = colors.text)
      }
    }

    // Top overlay bar: Back + counter + Three-Dot Menu
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .displayCutoutPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      IconButton(
        onClick = {
          if (ocrResult != null) {
            ocrResult = null
            selectedLineIds = emptySet()
          } else {
            onDismiss()
          }
        },
        modifier = Modifier
          .size(48.dp)
          .semantics { contentDescription = "Close image viewer" }
          .testTag("image_viewer_back_button")
      ) {
        VeilIcons.ArrowBack(tint = Color.White, size = 24.dp)
      }

      if (ocrResult != null) {
        Text(
          text = if (selectedLineIds.isEmpty()) "Tap text to select" else "${selectedLineIds.size} selected",
          style = VeilTextStyles.cardTitle,
          color = Color.White
        )
      } else if (imagePaths.size > 1) {
        Text(
          text = "${currentIndex + 1} / ${imagePaths.size}",
          style = VeilTextStyles.cardTitle,
          color = Color.White.copy(alpha = 0.9f)
        )
      }

      val hasMenuActions = ocrEnabled || allowCopyImage || enableSharing || allowDelete
      if (hasMenuActions) {
        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier
              .size(48.dp)
              .semantics { contentDescription = "Image actions" }
              .testTag("image_viewer_more_button")
          ) {
            VeilIcons.MoreVert(tint = Color.White, size = 24.dp)
          }

          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(18.dp)
          ) {
            if (ocrEnabled) {
              DropdownMenuItem(
                text = { Text("Copy Text", style = VeilTextStyles.cardBody, color = colors.text) },
                leadingIcon = { VeilIcons.TextScanOutline(tint = colors.accent, size = 20.dp) },
                onClick = {
                  menuExpanded = false
                  runInPlaceOcr()
                },
                modifier = Modifier.testTag("image_action_ocr")
              )
            }
            if (allowCopyImage) {
              DropdownMenuItem(
                text = { Text("Copy Image", style = VeilTextStyles.cardBody, color = colors.text) },
                leadingIcon = { VeilIcons.CopyOutline(tint = colors.text, size = 20.dp) },
                onClick = {
                  menuExpanded = false
                  onCopyImage(currentPath)
                },
                modifier = Modifier.testTag("image_action_copy")
              )
            }
            if (enableSharing) {
              DropdownMenuItem(
                text = { Text("Share", style = VeilTextStyles.cardBody, color = colors.text) },
                leadingIcon = { VeilIcons.ShareOutline(tint = colors.text, size = 20.dp) },
                onClick = {
                  menuExpanded = false
                  onShareImage(currentPath)
                },
                modifier = Modifier.testTag("image_action_share")
              )
            }
            if (allowDelete) {
              HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)
              DropdownMenuItem(
                text = { Text("Delete", style = VeilTextStyles.cardBody, color = colors.doodlePink) },
                leadingIcon = { VeilIcons.Trash(tint = colors.doodlePink, size = 20.dp) },
                onClick = {
                  menuExpanded = false
                  onDeleteImage(currentPath)
                },
                modifier = Modifier.testTag("image_action_delete")
              )
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.size(48.dp))
      }
    }

    // Bottom bar: either in-place OCR Selection Bar OR standard Grab Text / Share / Delete bar
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      ocrNotice?.let { notice ->
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xDD1A1C28))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
          Text(notice, style = VeilTextStyles.meta, color = Color.White)
        }
      }

      val activeOcr = ocrResult
      if (activeOcr != null) {
        val allSelected = selectedLineIds.size == activeOcr.lines.size
        val selectionLabel = if (selectedLineIds.isEmpty()) "All" else "${selectedLineIds.size}"
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xEB151824))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("ocr_overlay_action_bar"),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = if (selectedLineIds.isEmpty()) {
                "${activeOcr.lines.size} lines detected · Tap any to select"
              } else {
                "${selectedLineIds.size} of ${activeOcr.lines.size} lines selected"
              },
              style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
              color = Color.White.copy(alpha = 0.82f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = if (allSelected) "Clear" else "Select All",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    selectedLineIds = if (allSelected) emptySet() else activeOcr.lines.map { it.id }.toSet()
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("ocr_select_all_button")
              )
              Text(
                text = "Done",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    ocrResult = null
                    selectedLineIds = emptySet()
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("ocr_done_button")
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ViewerBottomActionPill(
              label = "Text View",
              bgColor = Color(0xFF252A3C),
              contentColor = Color.White,
              testTag = "ocr_text_view_button",
              modifier = Modifier.weight(1f),
              onClick = { showTextViewSheet = true },
              icon = { VeilIcons.NoteDoc(tint = Color.White, size = 15.dp) }
            )
            ViewerBottomActionPill(
              label = "Copy ($selectionLabel)",
              bgColor = Color(0xFF252A3C),
              contentColor = Color.White,
              testTag = "ocr_copy_selected_button",
              modifier = Modifier.weight(1f),
              onClick = {
                val text = resolvedSelectedText()
                if (text.isNotEmpty()) {
                  onCopyOcrText(text)
                  ocrNotice = "Copied to clipboard."
                }
              },
              icon = { VeilIcons.CopyOutline(tint = Color.White, size = 15.dp) }
            )
            ViewerBottomActionPill(
              label = "Insert",
              bgColor = colors.accent,
              contentColor = colors.onAccent,
              testTag = "ocr_insert_selected_button",
              modifier = Modifier.weight(1f),
              onClick = {
                val text = resolvedSelectedText()
                if (text.isNotEmpty()) {
                  onInsertOcrText(text)
                }
              },
              icon = { VeilIcons.Plus(tint = colors.onAccent, size = 15.dp) }
            )
          }
        }
      } else {
        if (ocrEnabled || enableSharing || allowDelete) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(24.dp))
              .background(Color(0xDD171926))
              .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (ocrEnabled) {
              ViewerBottomActionPill(
                label = "Copy Text",
                bgColor = colors.accent.copy(alpha = 0.22f),
                contentColor = Color.White,
                testTag = "image_viewer_extract_text_pill",
                onClick = { runInPlaceOcr() },
                icon = { VeilIcons.TextScanOutline(tint = colors.accent, size = 16.dp) }
              )
            }
            if (enableSharing) {
              ViewerBottomActionPill(
                label = "Share",
                bgColor = Color.White.copy(alpha = 0.10f),
                contentColor = Color.White,
                testTag = "image_viewer_share_pill",
                onClick = { onShareImage(currentPath) },
                icon = { VeilIcons.ShareOutline(tint = Color.White, size = 16.dp) }
              )
            }
            if (allowDelete) {
              ViewerBottomActionPill(
                label = "Delete",
                bgColor = colors.doodlePink.copy(alpha = 0.18f),
                contentColor = colors.doodlePink,
                testTag = "image_viewer_delete_pill",
                onClick = { onDeleteImage(currentPath) },
                icon = { VeilIcons.Trash(tint = colors.doodlePink, size = 16.dp) }
              )
            }
          }
        }

        if (imagePaths.size > 1) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(24.dp))
              .background(Color(0xAA141422))
              .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            imagePaths.forEachIndexed { idx, path ->
              val active = idx == currentIndex
              Box(
                modifier = Modifier
                  .size(if (active) 48.dp else 40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(
                    width = if (active) 2.dp else 0.dp,
                    color = if (active) colors.accent else Color.Transparent,
                    shape = RoundedCornerShape(10.dp)
                  )
                  .clickable { currentIndex = idx }
              ) {
                AsyncImage(
                  model = CryptoVaultManager.resolveReadableFile(context, path),
                  contentDescription = "Thumbnail ${idx + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
                )
              }
            }
          }
        }
      }
    }
  }
  }
}

@Composable
private fun ViewerBottomActionPill(
  label: String,
  bgColor: Color,
  contentColor: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: @Composable () -> Unit
) {
  val shape = RoundedCornerShape(18.dp)
  Row(
    modifier = modifier
      .height(38.dp)
      .clip(shape)
      .background(bgColor)
      .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .padding(horizontal = 12.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
  ) {
    icon()
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
      color = contentColor,
      maxLines = 1
    )
  }
}
