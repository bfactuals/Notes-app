package com.example.ui.screens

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.DoodleStrokeData
import com.example.data.NoteBodyBlock
import com.example.ui.components.DetectedUrl
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.InlineNoteImageCard
import com.example.ui.components.NoteAnnotationOverlay
import com.example.ui.components.ResizableInlineDrawBox
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilProIcons
import com.example.ui.components.WysiwygVisualTransformation
import com.example.ui.components.buildWysiwygAnnotatedString
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.abs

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
  orderedImagePaths: List<String>,
  imageCropBiases: Map<String, Float> = emptyMap(),
  selectedImagePath: String? = null,
  isCropPanActive: Boolean = false,
  onSelectImage: (String?) -> Unit = {},
  onToggleCropPan: () -> Unit = {},
  onImageCropBiasChange: (String, Float) -> Unit = { _, _ -> },
  onDeleteImage: (String) -> Unit = {},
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
  isAnnotatingOverNote: Boolean = false,
  selectedTool: EditorDrawTool,
  selectedColorIndex: Int,
  toolStrokeSizes: Map<EditorDrawTool, Float>,
  overlayStrokes: List<DoodleStrokeData> = emptyList(),
  onInlineGestureLockChanged: (Boolean) -> Unit,
  onInlineDrawStart: () -> Unit,
  onEnterInlineDrawMode: (Long) -> Unit,
  onEnterInlineResizeMode: (Long) -> Unit,
  onDismissEditorOverlays: () -> Unit = {},
  onInlineResize: (Long, Float, Float) -> Unit,
  onAddInlineStroke: (Long, DoodleStrokeData) -> Unit,
  onAddOverlayStroke: (DoodleStrokeData) -> Unit = {},
  onDeleteInlineDrawBox: (Long) -> Unit,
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
  detectedUrls: List<DetectedUrl>,
  onOpenUrl: (String) -> Unit,
  onCopyUrl: (String) -> Unit,
  onBodyFocusChanged: (Boolean) -> Unit,
  tonalSurfaceColor: Color,
  isColoredNote: Boolean = false,
  scrollState: ScrollState,
  isInlineGestureLocked: Boolean,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val fontScale = VeilThemeTokens.typographyPrefs.scale
  val chipAccentTint = if (isColoredNote) colors.text else colors.accent
  val latestDismissOverlays by rememberUpdatedState(onDismissEditorOverlays)
  val hasNonTextBlocks = remember(bodyBlocks) { bodyBlocks.any { it !is NoteBodyBlock.TextBlock } }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(state = scrollState, enabled = !isInlineGestureLocked)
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
            style = VeilThemeTokens.editorTitleStyle,
            color = colors.text,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("note_title_readonly")
          )
        }
      } else {
        BasicTextField(
          value = title,
          onValueChange = onTitleChange,
          textStyle = VeilThemeTokens.editorTitleStyle.copy(color = colors.text),
          cursorBrush = SolidColor(colors.accent),
          decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
              if (title.isEmpty()) {
                Text(
                  text = "Title",
                  style = VeilThemeTokens.editorTitleStyle,
                  color = colors.muted.copy(alpha = 0.55f)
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
                Text("Locked", style = VeilTextStyles.labelChip, color = colors.text)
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
                Text("Pinned to bar", style = VeilTextStyles.labelChip, color = colors.text)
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
                Text("⏱ $countdownBadge", style = VeilTextStyles.labelChip, color = colors.text)
              }
            }
          }
          if (reminderLabel.isNotEmpty()) {
            item {
              val remTint = if (reminderIsPast) colors.muted else colors.text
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
              Text(lbl, style = VeilTextStyles.labelChip, color = colors.text)
            }
          }
        }
      }

      if (isChecklistMode) {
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
              val hideEmptyForChecklist = isChecklistMode && isOnlyBlock && block.text.isBlank()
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
                      colors.muted, colors.accent, fontScale, findQuery, activeFindIndex, showFindBar
                    ) {
                      buildWysiwygAnnotatedString(
                        text = block.text,
                        spans = block.richSpans,
                        lineHeadings = block.lineHeadings,
                        highlightBg = colors.highlight,
                        mutedColor = colors.muted,
                        accentColor = colors.accent,
                        fontScale = fontScale,
                        findQuery = if (showFindBar) findQuery else "",
                        activeMatchIndex = if (showFindBar) activeFindIndex else -1,
                        clickableLinks = true,
                        onLinkClick = onOpenUrl
                      )
                    }
                    Text(
                      text = annotated,
                      style = VeilThemeTokens.editorBodyStyle.copy(color = colors.text),
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag(if (index == 0) "note_content_readonly" else "note_text_block_ro_${block.id}")
                    )
                  } else if (isOnlyBlock && codeBlocks.isEmpty()) {
                    Text(
                      text = "Empty note",
                      style = VeilThemeTokens.editorBodyStyle,
                      color = colors.muted.copy(alpha = 0.55f)
                    )
                  }
                } else {
                  val focusRequester = remember(block.id) { FocusRequester() }
                  LaunchedEffect(pendingFocusTextBlockId) {
                    if (pendingFocusTextBlockId == block.id) {
                      runCatching { focusRequester.requestFocus() }
                      onConsumePendingFocus()
                    }
                  }
                  val blockTransform = remember(
                    block.richSpans, block.lineHeadings, colors.highlight, colors.muted,
                    colors.accent, fontScale, findQuery, activeFindIndex, showFindBar
                  ) {
                    WysiwygVisualTransformation(
                      spans = block.richSpans,
                      lineHeadings = block.lineHeadings,
                      highlightBg = colors.highlight,
                      mutedColor = colors.muted,
                      accentColor = colors.accent,
                      fontScale = fontScale,
                      findQuery = if (showFindBar) findQuery else "",
                      activeMatchIndex = if (showFindBar) activeFindIndex else -1
                    )
                  }

                  BasicTextField(
                    value = fieldVal,
                    onValueChange = { nextVal -> onTextBlockChange(block.id, nextVal) },
                    textStyle = VeilThemeTokens.editorBodyStyle.copy(color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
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
                            style = VeilThemeTokens.editorBodyStyle,
                            color = colors.muted.copy(alpha = 0.52f)
                          )
                        }
                        innerTextField()
                      }
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .focusRequester(focusRequester)
                      .observeTapWithoutConsuming {
                        latestDismissOverlays()
                        onFocusTextBlock(block.id)
                      }
                      .onFocusChanged { f ->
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
                cropBias = imageCropBiases[block.imagePath] ?: 0f,
                isSelected = isSelected,
                isCropPanActive = isSelected && isCropPanActive,
                isEditable = !isReadOnlyMode,
                onSelectImage = onSelectImage,
                onToggleCropPan = onToggleCropPan,
                onCropBiasChange = { bias -> onImageCropBiasChange(block.imagePath, bias) },
                onGestureLockChanged = onInlineGestureLockChanged,
                onOpenFullScreen = { onImageClick(imgIndex) },
                onDeleteImage = { onDeleteImage(block.imagePath) }
              )
              Spacer(modifier = Modifier.height(12.dp))
            }

            is NoteBodyBlock.DrawBlock -> {
              Spacer(modifier = Modifier.height(10.dp))
              ResizableInlineDrawBox(
                strokes = block.strokes,
                heightDp = block.heightDp,
                widthFraction = block.widthFraction,
                isDrawActive = activeDrawBlockId == block.id && !isReadOnlyMode,
                isResizeMode = activeResizeDrawBlockId == block.id && !isReadOnlyMode,
                isEditable = !isReadOnlyMode,
                selectedTool = selectedTool,
                selectedColorIndex = selectedColorIndex,
                strokeSizeDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize,
                onGestureLockChanged = onInlineGestureLockChanged,
                onDrawStart = onInlineDrawStart,
                onEnterDrawMode = { onEnterInlineDrawMode(block.id) },
                onEnterResizeMode = { onEnterInlineResizeMode(block.id) },
                onResize = { h, w -> onInlineResize(block.id, h, w) },
                onAddStroke = { s -> onAddInlineStroke(block.id, s) },
                onDeleteDrawBox = { onDeleteInlineDrawBox(block.id) }
              )
              Spacer(modifier = Modifier.height(12.dp))
            }
          }
        }
      }

      if (codeBlocks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        NoteEditorCodeBlocksSection(
          codeBlocks = codeBlocks,
          isReadOnlyMode = isReadOnlyMode,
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

      Spacer(modifier = Modifier.height(32.dp))
    }

    NoteAnnotationOverlay(
      strokes = overlayStrokes,
      isAnnotating = isAnnotatingOverNote && !isReadOnlyMode,
      selectedTool = selectedTool,
      selectedColorIndex = selectedColorIndex,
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
