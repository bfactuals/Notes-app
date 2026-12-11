package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.DoodleStrokeData
import com.example.data.NoteBodyBlock
import com.example.data.VoiceNoteData
import com.example.ui.components.DetectedUrl
import com.example.ui.components.DrawingStampType
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.EditorStrokeStyle
import com.example.ui.components.InlineNoteImageCard
import com.example.ui.components.InlineVoiceNotesSection
import com.example.ui.components.NoteAnnotationOverlay
import com.example.ui.components.ResizableInlineDrawBox
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilProIcons
import com.example.ui.components.WysiwygVisualTransformation
import com.example.ui.components.buildWysiwygAnnotatedString
import com.example.ui.components.tactilePress
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteEditorBody(
  title: String,
  onTitleChange: (String) -> Unit,
  bodyBlocks: List<NoteBodyBlock>,
  textFieldValues: Map<Long, TextFieldValue>,
  pendingFocusTextBlockId: Long?,
  onConsumePendingFocus: () -> Unit,
  onFocusTextBlock: (Long) -> Unit,
  onTextBlockChange: (Long, TextFieldValue) -> Unit,
  showFindBar: Boolean,
  findQuery: String,
  activeFindIndex: Int,
  isReadOnlyMode: Boolean,
  isViewOnce: Boolean = false,
  orderedImagePaths: List<String>,
  imageCropBiases: Map<String, Float> = emptyMap(),
  selectedImagePath: String? = null,
  isCropPanActive: Boolean = false,
  onSelectImage: (String?) -> Unit = {},
  onToggleCropPan: () -> Unit = {},
  onImageCropBiasChange: (String, Float) -> Unit = { _, _ -> },
  onImageResizeHeight: (String, Float) -> Unit = { _, _ -> },
  onOpenImageMenu: (String) -> Unit = {},
  onImageClick: (Int) -> Unit,
  countdownBadge: String,
  reminderLabel: String,
  reminderIsPast: Boolean,
  isPinnedNotification: Boolean,
  isBiometricLocked: Boolean,
  assignedLabels: Set<String>,
  onCountdownClick: () -> Unit,
  onReminderClick: () -> Unit,
  onPinnedNotifClick: () -> Unit,
  onBiometricLockClick: () -> Unit,
  onLabelClick: () -> Unit,
  activeDrawBlockId: Long?,
  activeResizeDrawBlockId: Long?,
  selectedDrawBlockId: Long? = null,
  isAnnotatingOverNote: Boolean = false,
  selectedTool: EditorDrawTool,
  selectedStrokeStyle: EditorStrokeStyle = EditorStrokeStyle.SOLID,
  selectedColorIndex: Int,
  customColorArgb: Int = 0,
  toolStrokeSizes: Map<EditorDrawTool, Float>,
  activeStamp: DrawingStampType? = null,
  stampSizeNorm: Float = 0.16f,
  overlayStrokes: List<DoodleStrokeData> = emptyList(),
  onInlineGestureLockChanged: (Boolean) -> Unit,
  onInlineDrawStart: () -> Unit,
  onSelectDrawBlock: (Long?) -> Unit = {},
  onOpenDrawMenu: (Long) -> Unit = {},
  onEnterInlineDrawMode: (Long) -> Unit,
  onEnterInlineResizeMode: (Long) -> Unit,
  onDismissEditorOverlays: () -> Unit = {},
  onInlineResize: (Long, Float, Float) -> Unit,
  onInlineResizeEnd: () -> Unit = {},
  onAddInlineStroke: (Long, DoodleStrokeData) -> Unit,
  onReplaceLastInlineStroke: (Long, DoodleStrokeData) -> Unit = { _, _ -> },
  onUpdateInlineStrokeAt: (Long, Int, DoodleStrokeData) -> Unit = { _, _, _ -> },
  onAddOverlayStroke: (DoodleStrokeData) -> Unit = {},
  isChecklistMode: Boolean,
  checklistItems: List<ChecklistItemData>,
  moveTickedToBottom: Boolean,
  onToggleChecklistItem: (Long) -> Unit,
  onUpdateChecklistItem: (Long, String) -> Unit,
  onDeleteChecklistItem: (Long) -> Unit,
  onAddChecklistItem: () -> Unit,
  codeBlocks: List<CodeBlockData>,
  onUpdateCodeBlock: (Long, String) -> Unit,
  onDeleteCodeBlock: (Long) -> Unit,
  voiceNotes: List<VoiceNoteData> = emptyList(),
  onDeleteVoiceNote: (VoiceNoteData) -> Unit = {},
  detectedUrls: List<DetectedUrl>,
  onOpenUrl: (String) -> Unit,
  onCopyUrl: (String) -> Unit,
  onBodyFocusChanged: (Boolean) -> Unit,
  tonalSurfaceColor: Color,
  noteContentInk: Color = VeilThemeTokens.colors.text,
  noteMutedInk: Color = VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  scrollState: ScrollState,
  isInlineGestureLocked: Boolean,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val density = LocalDensity.current
  val imeBottomPx = WindowInsets.ime.getBottom(density)
  val activeFontFamily = LocalVeilFontFamily.current
  val fontScale = VeilThemeTokens.typographyPrefs.scale
  val chipAccentTint = if (isColoredNote) noteContentInk else colors.accent
  val latestDismissOverlays by rememberUpdatedState(onDismissEditorOverlays)
  val hasNonTextBlocks = remember(bodyBlocks) { bodyBlocks.any { it !is NoteBodyBlock.TextBlock } }
  val showChecklist = isChecklistMode && checklistItems.isNotEmpty()

  var viewportCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var focusedBlockCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var lastImeBottomPx by remember { mutableIntStateOf(0) }
  val extraImeClearancePx = with(density) { 48.dp.toPx() }

  // Safe, crash-proof scroll adjustment when IME opens/grows (zero BringIntoViewRequester)
  LaunchedEffect(imeBottomPx) {
    val grew = imeBottomPx > lastImeBottomPx
    lastImeBottomPx = imeBottomPx
    if (!grew || imeBottomPx <= 0) return@LaunchedEffect
    try {
      val vp = viewportCoords ?: return@LaunchedEffect
      val focused = focusedBlockCoords ?: return@LaunchedEffect
      if (!vp.isAttached || !focused.isAttached) return@LaunchedEffect
      val vpBounds = vp.boundsInWindow()
      val blockBounds = focused.boundsInWindow()
      if (vpBounds.height <= 0f) return@LaunchedEffect
      val blockNearOrBelowBottom = blockBounds.top > vpBounds.bottom - extraImeClearancePx * 2f ||
        (blockBounds.bottom > vpBounds.bottom && blockBounds.height < vpBounds.height * 0.7f)
      if (blockNearOrBelowBottom && scrollState.maxValue > 0) {
        val overflowPx = (blockBounds.bottom + extraImeClearancePx - vpBounds.bottom).toInt()
        if (overflowPx > 0) {
          val target = (scrollState.value + overflowPx).coerceIn(0, scrollState.maxValue)
          scrollState.animateScrollTo(target)
        }
      }
    } catch (_: Throwable) {
      // Guard against detached coordinates or concurrent IME layout passes
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .onGloballyPositioned { viewportCoords = it }
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(state = scrollState, enabled = !isInlineGestureLocked && !isAnnotatingOverNote)
        .pointerInput(Unit) {
          detectTapGestures { latestDismissOverlays() }
        }
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 10.dp)
      ) {
        if (isReadOnlyMode) {
          if (title.isNotBlank()) {
            Text(
              text = title,
              fontFamily = activeFontFamily,
              style = VeilThemeTokens.editorTitleStyle.copy(fontFamily = activeFontFamily),
              color = noteContentInk,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("note_title_readonly")
            )
          }
        } else {
          BasicTextField(
            value = title,
            onValueChange = onTitleChange,
            textStyle = VeilThemeTokens.editorTitleStyle.copy(
              color = noteContentInk,
              fontFamily = activeFontFamily
            ),
            cursorBrush = SolidColor(if (isColoredNote) noteContentInk else colors.accent),
            decorationBox = { innerTextField ->
              Box(modifier = Modifier.fillMaxWidth()) {
                if (title.isEmpty()) {
                  Text(
                    text = "Title",
                    fontFamily = activeFontFamily,
                    style = VeilThemeTokens.editorTitleStyle.copy(fontFamily = activeFontFamily),
                    color = noteMutedInk.copy(alpha = 0.62f)
                  )
                }
                innerTextField()
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .observeTapWithoutConsuming { latestDismissOverlays() }
              .onFocusChanged { if (it.isFocused) latestDismissOverlays() }
              .testTag("note_title_input")
          )
        }

      Spacer(modifier = Modifier.height(14.dp))

      if (countdownBadge.isNotEmpty() || reminderLabel.isNotEmpty() || isPinnedNotification || isBiometricLocked || assignedLabels.isNotEmpty()) {
        LazyRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (isBiometricLocked) {
            item {
              MetaChipPill(
                bg = tonalSurfaceColor,
                onClick = onBiometricLockClick,
                tag = "editor_biometric_chip"
              ) {
                VeilIcons.LockOutline(tint = chipAccentTint, size = 13.dp)
                Text("Locked", style = VeilTextStyles.labelChip, color = noteContentInk)
              }
            }
          }
          if (isPinnedNotification) {
            item {
              MetaChipPill(
                bg = tonalSurfaceColor,
                onClick = onPinnedNotifClick,
                tag = "editor_pinned_notif_chip"
              ) {
                VeilProIcons.PinNotifOutline(tint = chipAccentTint, size = 13.dp)
                Text("Pinned to bar", style = VeilTextStyles.labelChip, color = noteContentInk)
              }
            }
          }
          if (countdownBadge.isNotEmpty()) {
            item {
              MetaChipPill(
                bg = tonalSurfaceColor,
                onClick = onCountdownClick,
                tag = "editor_countdown_badge"
              ) {
                Text("⏱ $countdownBadge", style = VeilTextStyles.labelChip, color = noteContentInk)
              }
            }
          }
          if (reminderLabel.isNotEmpty()) {
            item {
              val remTint = if (reminderIsPast) noteMutedInk else noteContentInk
              MetaChipPill(
                bg = if (reminderIsPast) tonalSurfaceColor.copy(alpha = 0.55f) else tonalSurfaceColor,
                onClick = onReminderClick,
                tag = "editor_reminder_chip"
              ) {
                VeilIcons.Bell(tint = remTint, size = 13.dp)
                Text(
                  text = if (reminderIsPast) "Past · $reminderLabel" else reminderLabel,
                  style = VeilTextStyles.labelChip.copy(
                    textDecoration = if (reminderIsPast) TextDecoration.LineThrough else TextDecoration.None
                  ),
                  color = remTint
                )
              }
            }
          }
          items(assignedLabels.take(4).toList()) { lbl ->
            MetaChipPill(bg = tonalSurfaceColor, onClick = onLabelClick, tag = "editor_label_chip_$lbl") {
              Text(lbl, style = VeilTextStyles.labelChip, color = noteContentInk)
            }
          }
        }
      }

      if (showChecklist) {
        NoteEditorChecklistSection(
          checklistItems = checklistItems,
          moveTickedToBottom = moveTickedToBottom,
          isReadOnlyMode = isReadOnlyMode,
          onToggleChecklistItem = onToggleChecklistItem,
          onUpdateChecklistItem = onUpdateChecklistItem,
          onDeleteChecklistItem = onDeleteChecklistItem,
          onAddChecklistItem = onAddChecklistItem,
          modifier = Modifier.observeTapWithoutConsuming { latestDismissOverlays() }
        )
        Spacer(modifier = Modifier.height(14.dp))
      }

      // True interleaved inline block flow (TextBlock, ImageBlock, DrawBlock)
      bodyBlocks.forEachIndexed { index, block ->
        key(block.id) {
          when (block) {
            is NoteBodyBlock.TextBlock -> {
              val isOnlyBlock = bodyBlocks.size == 1
              val hideEmptyForChecklist = showChecklist && isOnlyBlock && block.text.isBlank()
              if (!hideEmptyForChecklist) {
                val fieldVal = textFieldValues[block.id]
                  ?: TextFieldValue(block.text, TextRange(block.text.length))
                val isLastBlock = index == bodyBlocks.lastIndex
                val placeholderText = when {
                  index == 0 && !hasNonTextBlocks -> "Write a note..."
                  isLastBlock -> "Continue writing..."
                  else -> ""
                }
                val minHeightDp = when {
                  isOnlyBlock && codeBlocks.isEmpty() -> 220.dp
                  isLastBlock -> 110.dp
                  else -> 32.dp
                }

                if (isReadOnlyMode) {
                  if (block.text.isNotEmpty()) {
                    val annotated = remember(
                      block.text, block.richSpans, block.lineHeadings, colors.highlight,
                      noteMutedInk, colors.accent, fontScale, findQuery, activeFindIndex, showFindBar, isViewOnce
                    ) {
                      buildWysiwygAnnotatedString(
                        text = block.text,
                        spans = block.richSpans,
                        lineHeadings = block.lineHeadings,
                        highlightBg = colors.highlight,
                        mutedColor = noteMutedInk,
                        accentColor = if (isColoredNote) noteContentInk else colors.accent,
                        fontScale = fontScale,
                        findQuery = if (showFindBar) findQuery else "",
                        activeMatchIndex = if (showFindBar) activeFindIndex else -1,
                        clickableLinks = !isViewOnce,
                        onLinkClick = if (isViewOnce) null else onOpenUrl
                      )
                    }
                    Text(
                      text = annotated,
                      fontFamily = activeFontFamily,
                      style = VeilThemeTokens.editorBodyStyle.copy(
                        color = noteContentInk,
                        fontFamily = activeFontFamily
                      ),
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag(if (index == 0) "note_content_readonly" else "note_text_block_ro_${block.id}")
                    )
                  } else if (isOnlyBlock && codeBlocks.isEmpty()) {
                    Text(
                      text = "Empty note",
                      fontFamily = activeFontFamily,
                      style = VeilThemeTokens.editorBodyStyle.copy(fontFamily = activeFontFamily),
                      color = noteMutedInk.copy(alpha = 0.6f)
                    )
                  }
                } else {
                  val focusRequester = remember(block.id) { FocusRequester() }
                  val bringIntoViewRequester = remember(block.id) { BringIntoViewRequester() }
                  var isThisBlockFocused by remember(block.id) { mutableStateOf(false) }
                  var lastTextLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
                  val cursorExtraBottomPx = with(density) { 88.dp.toPx() }
                  val cursorExtraTopPx = with(density) { 24.dp.toPx() }

                  LaunchedEffect(pendingFocusTextBlockId) {
                    if (pendingFocusTextBlockId == block.id) {
                      runCatching { focusRequester.requestFocus() }
                      onConsumePendingFocus()
                    }
                  }

                  // Safe cursor auto-scroll above keyboard & bottom toolbar (never called inside onTextLayout)
                  LaunchedEffect(isThisBlockFocused, fieldVal.selection, fieldVal.text.length, imeBottomPx) {
                    if (!isThisBlockFocused || imeBottomPx <= 0) return@LaunchedEffect
                    val layout = lastTextLayout ?: return@LaunchedEffect
                    runCatching {
                      val maxOffset = layout.layoutInput.text.length
                      val cursorIdx = fieldVal.selection.end.coerceIn(0, maxOffset)
                      val rawRect = layout.getCursorRect(cursorIdx)
                      val paddedRect = Rect(
                        left = rawRect.left,
                        top = (rawRect.top - cursorExtraTopPx).coerceAtLeast(0f),
                        right = rawRect.right,
                        bottom = rawRect.bottom + cursorExtraBottomPx
                      )
                      bringIntoViewRequester.bringIntoView(paddedRect)
                    }
                  }

                  val blockTransform = remember(
                    block.richSpans, block.lineHeadings, colors.highlight, noteMutedInk,
                    noteContentInk, colors.accent, isColoredNote, fontScale, findQuery, activeFindIndex, showFindBar
                  ) {
                    WysiwygVisualTransformation(
                      spans = block.richSpans,
                      lineHeadings = block.lineHeadings,
                      highlightBg = colors.highlight,
                      mutedColor = noteMutedInk,
                      accentColor = if (isColoredNote) noteContentInk else colors.accent,
                      fontScale = fontScale,
                      findQuery = if (showFindBar) findQuery else "",
                      activeMatchIndex = if (showFindBar) activeFindIndex else -1
                    )
                  }

                  BasicTextField(
                    value = fieldVal,
                    onValueChange = { nextVal -> onTextBlockChange(block.id, nextVal) },
                    onTextLayout = { layoutResult -> lastTextLayout = layoutResult },
                    textStyle = VeilThemeTokens.editorBodyStyle.copy(
                      color = noteContentInk,
                      fontFamily = activeFontFamily
                    ),
                    cursorBrush = SolidColor(if (isColoredNote) noteContentInk else colors.accent),
                    visualTransformation = blockTransform,
                    decorationBox = { innerTextField ->
                      Box(
                        modifier = Modifier
                          .fillMaxWidth()
                          .defaultMinSize(minHeight = minHeightDp)
                      ) {
                        if (fieldVal.text.isEmpty() && placeholderText.isNotEmpty()) {
                          Text(
                            text = placeholderText,
                            fontFamily = activeFontFamily,
                            style = VeilThemeTokens.editorBodyStyle.copy(fontFamily = activeFontFamily),
                            color = noteMutedInk.copy(alpha = 0.58f)
                          )
                        }
                        innerTextField()
                      }
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .bringIntoViewRequester(bringIntoViewRequester)
                      .onGloballyPositioned { coords ->
                        if (isThisBlockFocused && coords.isAttached) {
                          focusedBlockCoords = coords
                        }
                      }
                      .focusRequester(focusRequester)
                      .observeTapWithoutConsuming {
                        latestDismissOverlays()
                        onFocusTextBlock(block.id)
                      }
                      .onFocusChanged { f ->
                        isThisBlockFocused = f.isFocused
                        if (f.isFocused) {
                          latestDismissOverlays()
                          onFocusTextBlock(block.id)
                        }
                        onBodyFocusChanged(f.isFocused)
                      }
                      .testTag(if (index == 0) "note_content_input" else "note_text_block_${block.id}")
                  )
                }
              }
            }

            is NoteBodyBlock.ImageBlock -> {
              val imgIndex = orderedImagePaths.indexOf(block.imagePath).coerceAtLeast(0)
              val isSelected = selectedImagePath == block.imagePath
              Spacer(modifier = Modifier.height(10.dp))
              InlineNoteImageCard(
                imagePath = block.imagePath,
                imageIndex = imgIndex,
                heightDp = block.heightDp,
                cropBias = imageCropBiases[block.imagePath] ?: 0f,
                isSelected = isSelected,
                isCropPanActive = isSelected && isCropPanActive,
                isEditable = !isReadOnlyMode,
                onSelectImage = onSelectImage,
                onToggleCropPan = onToggleCropPan,
                onCropBiasChange = { bias -> onImageCropBiasChange(block.imagePath, bias) },
                onResizeHeight = { h -> onImageResizeHeight(block.imagePath, h) },
                onGestureLockChanged = onInlineGestureLockChanged,
                onOpenFullScreen = { onImageClick(imgIndex) },
                onOpenMenu = { onOpenImageMenu(block.imagePath) }
              )
              Spacer(modifier = Modifier.height(12.dp))
            }

            is NoteBodyBlock.DrawBlock -> {
              Spacer(modifier = Modifier.height(10.dp))
              ResizableInlineDrawBox(
                strokes = block.strokes,
                heightDp = block.heightDp,
                widthFraction = block.widthFraction,
                sourceAspectRatio = block.aspectRatio,
                isFrameless = block.isFrameless,
                isSelected = selectedDrawBlockId == block.id && !isReadOnlyMode,
                isDrawActive = activeDrawBlockId == block.id && !isReadOnlyMode,
                isResizeMode = activeResizeDrawBlockId == block.id && !isReadOnlyMode,
                isEditable = !isReadOnlyMode,
                surfaceBgColor = tonalSurfaceColor,
                selectedTool = selectedTool,
                selectedStrokeStyle = selectedStrokeStyle,
                selectedColorIndex = selectedColorIndex,
                customColorArgb = customColorArgb,
                strokeSizeDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize,
                activeStamp = activeStamp,
                stampSizeNorm = stampSizeNorm,
                onGestureLockChanged = onInlineGestureLockChanged,
                onDrawStart = onInlineDrawStart,
                onSelectBlock = {
                  onSelectDrawBlock(if (selectedDrawBlockId == block.id) null else block.id)
                },
                onOpenMenu = { onOpenDrawMenu(block.id) },
                onEnterDrawMode = { onEnterInlineDrawMode(block.id) },
                onEnterResizeMode = { onEnterInlineResizeMode(block.id) },
                onResize = { h, w -> onInlineResize(block.id, h, w) },
                onResizeEnd = onInlineResizeEnd,
                onAddStroke = { s -> onAddInlineStroke(block.id, s) },
                onReplaceLastStroke = { s -> onReplaceLastInlineStroke(block.id, s) },
                onUpdateStrokeAt = { idx, s -> onUpdateInlineStrokeAt(block.id, idx, s) }
              )
              Spacer(modifier = Modifier.height(12.dp))
            }
          }
        }
      }

      if (voiceNotes.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        InlineVoiceNotesSection(
          voiceNotes = voiceNotes,
          isReadOnlyMode = isReadOnlyMode,
          tonalSurfaceColor = tonalSurfaceColor,
          contentInk = noteContentInk,
          mutedInk = noteMutedInk,
          onDeleteVoiceNote = onDeleteVoiceNote
        )
      }

      if (codeBlocks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        NoteEditorCodeBlocksSection(
          codeBlocks = codeBlocks,
          isReadOnlyMode = isReadOnlyMode,
          allowCopy = !isViewOnce,
          onUpdateCodeBlock = onUpdateCodeBlock,
          onDeleteCodeBlock = onDeleteCodeBlock,
          modifier = Modifier.observeTapWithoutConsuming { latestDismissOverlays() }
        )
      }

      if (detectedUrls.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        NoteEditorLinksSection(
          detectedUrls = detectedUrls,
          tonalSurfaceColor = tonalSurfaceColor,
          onOpenUrl = onOpenUrl,
          onCopyUrl = onCopyUrl
        )
      }

      Spacer(modifier = Modifier.height(if (imeBottomPx > 0) 96.dp else 56.dp))
      }
    }

    NoteAnnotationOverlay(
      strokes = overlayStrokes,
      isAnnotating = isAnnotatingOverNote && !isReadOnlyMode,
      scrollOffsetPx = scrollState.value,
      selectedTool = selectedTool,
      selectedStrokeStyle = selectedStrokeStyle,
      selectedColorIndex = selectedColorIndex,
      customColorArgb = customColorArgb,
      strokeSizeDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize,
      onGestureLockChanged = onInlineGestureLockChanged,
      onDrawStart = onInlineDrawStart,
      onAddStroke = onAddOverlayStroke,
      modifier = Modifier.matchParentSize()
    )
  }
}

@Composable
private fun MetaChipPill(
  bg: Color,
  onClick: () -> Unit,
  tag: String,
  content: @Composable () -> Unit
) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 5.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    content()
  }
}

private fun Modifier.observeTapWithoutConsuming(onTap: () -> Unit): Modifier = pointerInput(onTap) {
  val touchSlop = viewConfiguration.touchSlop
  awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    var maxDist = 0f
    while (true) {
      val event = awaitPointerEvent(pass = PointerEventPass.Initial)
      val change = event.changes.firstOrNull { it.id == down.id } ?: break
      val dist = (change.position - down.position).let { d ->
        kotlin.math.max(abs(d.x), abs(d.y))
      }
      if (dist > maxDist) maxDist = dist
      if (!change.pressed) {
        if (maxDist <= touchSlop) {
          onTap()
        }
        break
      }
    }
  }
}
