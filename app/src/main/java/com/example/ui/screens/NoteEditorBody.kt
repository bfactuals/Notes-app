package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.DoodleStrokeData
import com.example.data.ImagePanData
import com.example.data.NoteBodyBlock
import com.example.data.NoteMusicData
import com.example.data.ScratchCardData
import com.example.data.VoiceNoteData
import com.example.ui.components.ActiveWordDiffAnchor
import com.example.ui.components.DetectedUrl
import com.example.ui.components.DrawingStampType
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.EditorStrokeStyle
import com.example.ui.components.InlineNoteImageCard
import com.example.ui.components.InlineVoiceNotesSection
import com.example.ui.components.NoteAnnotationOverlay
import com.example.ui.components.NoteMusicCard
import com.example.ui.components.ResizableInlineDrawBox
import com.example.ui.components.ScratchCardBlock
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilProIcons
import com.example.ui.components.WordDiffFloatingPopover
import com.example.ui.components.WordDiffHelper
import com.example.ui.components.WordDiffSpan
import com.example.ui.components.WysiwygVisualTransformation
import com.example.ui.components.buildWysiwygAnnotatedString
import com.example.ui.components.tactilePress
import com.example.ui.theme.DoodleOrange
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.abs
import kotlin.math.roundToInt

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
  isPagedReadMode: Boolean = false,
  onReadPageStateChanged: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
  isViewOnce: Boolean = false,
  isReceivedNote: Boolean = false,
  receivedAtMs: Long = 0L,
  isReceivedProtected: Boolean = false,
  signature: com.example.data.NoteSignatureData? = null,
  signatureCurrentBody: String = "",
  showInlineSignatureDiff: Boolean = true,
  onOpenSignatureDiff: () -> Unit = {},
  orderedImagePaths: List<String>,
  imageCropBiases: Map<String, Float> = emptyMap(),
  imagePans: Map<String, ImagePanData> = emptyMap(),
  selectedImagePath: String? = null,
  isCropPanActive: Boolean = false,
  onSelectImage: (String?) -> Unit = {},
  onToggleCropPan: () -> Unit = {},
  onImageCropBiasChange: (String, Float) -> Unit = { _, _ -> },
  onImagePanChange: (String, ImagePanData) -> Unit = { _, _ -> },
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
  onDeleteInlineStrokeAt: (Long, Int) -> Unit = { _, _ -> },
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
  onUpdateScratchCard: (ScratchCardData) -> Unit = {},
  onDeleteScratchCard: (Long) -> Unit = {},
  onExpiredScratchCard: (ScratchCardData) -> Unit = {},
  onOpenScratchImageLightbox: (ScratchCardData) -> Unit = {},
  voiceNotes: List<VoiceNoteData> = emptyList(),
  onDeleteVoiceNote: (VoiceNoteData) -> Unit = {},
  attachedMusic: NoteMusicData? = null,
  isMusicCardDismissed: Boolean = false,
  isMusicPlaying: Boolean = false,
  onToggleMusicPlay: () -> Unit = {},
  onOpenMusicPicker: () -> Unit = {},
  onDismissMusicCard: () -> Unit = {},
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
  isNoteReady: Boolean = true,
  isExistingOrImportedNote: Boolean = false,
  showHeaderSection: Boolean = true,
  showFooterSection: Boolean = true,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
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

  val isSignatureModified = remember(signature, title, signatureCurrentBody) {
    signature?.isModifiedAgainst(title, signatureCurrentBody) == true
  }
  val inlineDiffMap = remember(signature, isSignatureModified, showInlineSignatureDiff, bodyBlocks) {
    if (signature != null && isSignatureModified && showInlineSignatureDiff) {
      WordDiffHelper.mapCombinedSpansToBlocks(signature.signedContent, bodyBlocks)
    } else {
      emptyMap()
    }
  }
  val diffHighlightBg = remember(colors.isDark) {
    DoodleOrange.copy(alpha = if (colors.isDark) 0.34f else 0.25f)
  }
  var activeDiffPopover by remember { mutableStateOf<ActiveWordDiffAnchor?>(null) }

  LaunchedEffect(showInlineSignatureDiff, isSignatureModified, signature, scrollState.isScrollInProgress) {
    if (!showInlineSignatureDiff || !isSignatureModified || signature == null || scrollState.isScrollInProgress) {
      activeDiffPopover = null
    }
  }

  // Safe, crash-proof scroll adjustment when IME opens/grows (disabled while dragging selection handles)
  LaunchedEffect(imeBottomPx) {
    val grew = imeBottomPx > lastImeBottomPx
    lastImeBottomPx = imeBottomPx
    val hasActiveSelection = textFieldValues.values.any { !it.selection.collapsed }
    if (!grew || imeBottomPx <= 0 || hasActiveSelection) return@LaunchedEffect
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

  val showInlineMusicCard = attachedMusic != null && !isMusicCardDismissed
  val hasAnyBodyText = remember(bodyBlocks) {
    bodyBlocks.filterIsInstance<NoteBodyBlock.TextBlock>().any { it.text.isNotBlank() }
  }
  val hasRichNonAudioBlocks = remember(bodyBlocks, showChecklist) {
    showChecklist || bodyBlocks.any {
      it is NoteBodyBlock.ImageBlock || it is NoteBodyBlock.DrawBlock ||
        it is NoteBodyBlock.CodeBlock || it is NoteBodyBlock.ScratchBlock
    }
  }
  val hasAnyVoiceBlocks = remember(bodyBlocks) {
    bodyBlocks.any { it is NoteBodyBlock.VoiceBlock }
  }
  val isAudioOnlyEmptyNote = !hasAnyBodyText && !hasRichNonAudioBlocks && (hasAnyVoiceBlocks || showInlineMusicCard)

  val shouldStaggerReveal = isExistingOrImportedNote && !reduceMotion
  var titleRevealStarted by remember { mutableStateOf(!shouldStaggerReveal) }
  var bodyRevealStarted by remember { mutableStateOf(!shouldStaggerReveal) }
  var mediaRevealStarted by remember { mutableStateOf(!shouldStaggerReveal) }

  LaunchedEffect(isNoteReady, shouldStaggerReveal) {
    if (!shouldStaggerReveal) {
      titleRevealStarted = true
      bodyRevealStarted = true
      mediaRevealStarted = true
    } else if (isNoteReady) {
      titleRevealStarted = true
      kotlinx.coroutines.delay(55L)
      bodyRevealStarted = true
      kotlinx.coroutines.delay(55L)
      mediaRevealStarted = true
    }
  }

  val revealSpring = remember {
    spring<Float>(dampingRatio = 0.82f, stiffness = 380f)
  }
  val titleRevealProgress by animateFloatAsState(
    targetValue = if (titleRevealStarted) 1f else 0f,
    animationSpec = revealSpring,
    label = "editor_title_reveal"
  )
  val bodyRevealProgress by animateFloatAsState(
    targetValue = if (bodyRevealStarted) 1f else 0f,
    animationSpec = revealSpring,
    label = "editor_body_reveal"
  )
  val mediaRevealProgress by animateFloatAsState(
    targetValue = if (mediaRevealStarted) 1f else 0f,
    animationSpec = revealSpring,
    label = "editor_media_reveal"
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .onGloballyPositioned { viewportCoords = it }
  ) {
    val viewportHeight = maxHeight
    val centeredAudioMinHeight = (viewportHeight - 160.dp).coerceAtLeast(220.dp)

    if (isReadOnlyMode && isPagedReadMode && !isAnnotatingOverNote && !isViewOnce && !isReceivedProtected) {
      ReadModePagedContent(
        title = title,
        bodyBlocks = bodyBlocks,
        showChecklist = showChecklist,
        checklistItems = checklistItems,
        moveTickedToBottom = moveTickedToBottom,
        isViewOnce = isViewOnce,
        isReceivedNote = isReceivedNote,
        receivedAtMs = receivedAtMs,
        isReceivedProtected = isReceivedProtected,
        signature = signature,
        isSignatureModified = isSignatureModified,
        showInlineSignatureDiff = showInlineSignatureDiff,
        inlineDiffMap = inlineDiffMap,
        diffHighlightBg = diffHighlightBg,
        onOpenSignatureDiff = onOpenSignatureDiff,
        orderedImagePaths = orderedImagePaths,
        imageCropBiases = imageCropBiases,
        imagePans = imagePans,
        onImageClick = onImageClick,
        countdownBadge = countdownBadge,
        reminderLabel = reminderLabel,
        reminderIsPast = reminderIsPast,
        isPinnedNotification = isPinnedNotification,
        isBiometricLocked = isBiometricLocked,
        assignedLabels = assignedLabels,
        onCountdownClick = onCountdownClick,
        onReminderClick = onReminderClick,
        onPinnedNotifClick = onPinnedNotifClick,
        onBiometricLockClick = onBiometricLockClick,
        onLabelClick = onLabelClick,
        showFindBar = showFindBar,
        findQuery = findQuery,
        activeFindIndex = activeFindIndex,
        showInlineMusicCard = showInlineMusicCard,
        attachedMusic = attachedMusic,
        isMusicPlaying = isMusicPlaying,
        onToggleMusicPlay = onToggleMusicPlay,
        detectedUrls = detectedUrls,
        onOpenUrl = onOpenUrl,
        onCopyUrl = onCopyUrl,
        onOpenScratchImageLightbox = onOpenScratchImageLightbox,
        onToggleChecklistItem = onToggleChecklistItem,
        onExpiredScratchCard = onExpiredScratchCard,
        onUpdateScratchCard = onUpdateScratchCard,
        onDeleteVoiceNote = onDeleteVoiceNote,
        onDeleteCodeBlock = onDeleteCodeBlock,
        onUpdateCodeBlock = onUpdateCodeBlock,
        tonalSurfaceColor = tonalSurfaceColor,
        noteContentInk = noteContentInk,
        noteMutedInk = noteMutedInk,
        isColoredNote = isColoredNote,
        onActiveDiffPopoverChange = { activeDiffPopover = it },
        onPageStateChanged = onReadPageStateChanged,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(state = scrollState, enabled = !isInlineGestureLocked && !isAnnotatingOverNote)
          .pointerInput(Unit) {
            detectTapGestures {
              activeDiffPopover = null
              latestDismissOverlays()
            }
          }
      ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
          .padding(horizontal = 20.dp, vertical = 10.dp)
      ) {
        if (showHeaderSection) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              val p = titleRevealProgress.coerceIn(0f, 1f)
              alpha = p
              val s = 0.94f + (0.06f * p)
              scaleX = s
              scaleY = s
              translationY = (1f - p) * 14f
            }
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
        }

        if (isReceivedNote) {
          val formattedReceived = remember(receivedAtMs) {
            if (receivedAtMs > 0L) {
              java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(receivedAtMs))
            } else {
              ""
            }
          }
          if (formattedReceived.isNotEmpty()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
              text = "Received · $formattedReceived",
              fontFamily = activeFontFamily,
              style = VeilThemeTokens.metaStyle.copy(fontFamily = activeFontFamily),
              color = noteMutedInk.copy(alpha = 0.78f),
              modifier = Modifier.testTag("received_timestamp_subtitle")
            )
          }
        }

      Spacer(modifier = Modifier.height(14.dp))

      val canEditMetaChips = !isViewOnce && !isReceivedProtected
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
                enabled = canEditMetaChips,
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
                enabled = canEditMetaChips,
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
                enabled = canEditMetaChips,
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
                enabled = canEditMetaChips,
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
            MetaChipPill(
              bg = tonalSurfaceColor,
              enabled = canEditMetaChips,
              onClick = onLabelClick,
              tag = "editor_label_chip_$lbl"
            ) {
              Text(lbl, style = VeilTextStyles.labelChip, color = noteContentInk)
            }
          }
        }
      }

      if (showInlineMusicCard && !isAudioOnlyEmptyNote && attachedMusic != null) {
        NoteMusicCard(
          attachedMusic = attachedMusic,
          isPlaying = isMusicPlaying,
          tonalSurfaceColor = tonalSurfaceColor,
          contentInk = noteContentInk,
          mutedInk = noteMutedInk,
          isColoredNote = isColoredNote,
          onTogglePlay = onToggleMusicPlay,
          onOpenPicker = { if (!isReceivedProtected && !isReadOnlyMode) onOpenMusicPicker() },
          onDismissCard = { if (!isReceivedProtected && !isReadOnlyMode) onDismissMusicCard() }
        )
        Spacer(modifier = Modifier.height(12.dp))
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
      }

      // Centered empty-note audio viewport (smoothly transitions to normal flow once text is typed)
      val blocksContainerModifier = if (isAudioOnlyEmptyNote) {
        Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = centeredAudioMinHeight)
          .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
      } else {
        Modifier.fillMaxWidth()
      }

      Column(
        modifier = blocksContainerModifier.graphicsLayer {
          val p = bodyRevealProgress.coerceIn(0f, 1f)
          alpha = p
          translationY = (1f - p) * 18f
        },
        verticalArrangement = if (isAudioOnlyEmptyNote) Arrangement.Center else Arrangement.Top
      ) {
        if (showInlineMusicCard && isAudioOnlyEmptyNote && attachedMusic != null) {
          NoteMusicCard(
            attachedMusic = attachedMusic,
            isPlaying = isMusicPlaying,
            tonalSurfaceColor = tonalSurfaceColor,
            contentInk = noteContentInk,
            mutedInk = noteMutedInk,
            isColoredNote = isColoredNote,
            onTogglePlay = onToggleMusicPlay,
            onOpenPicker = { if (!isReceivedProtected && !isReadOnlyMode) onOpenMusicPicker() },
            onDismissCard = { if (!isReceivedProtected && !isReadOnlyMode) onDismissMusicCard() }
          )
          Spacer(modifier = Modifier.height(12.dp))
        }

        // True interleaved inline block flow (TextBlock, ImageBlock, DrawBlock, VoiceBlock, CodeBlock)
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
                  isAudioOnlyEmptyNote -> "Tap to write a note..."
                  index == 0 && !hasNonTextBlocks -> "Write a note..."
                  isLastBlock -> "Continue writing..."
                  else -> ""
                }
                val minHeightDp = when {
                  isAudioOnlyEmptyNote -> 44.dp
                  isOnlyBlock && codeBlocks.isEmpty() -> 220.dp
                  isLastBlock -> 110.dp
                  else -> 32.dp
                }

                val blockDiffSpans = inlineDiffMap[block.id].orEmpty()
                if (isReadOnlyMode) {
                  if (block.text.isNotEmpty()) {
                    var roTextLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
                    var roBlockCoords by remember(block.id) { mutableStateOf<LayoutCoordinates?>(null) }
                    val annotated = remember(
                      block.text, block.richSpans, block.lineHeadings, colors.highlight,
                      noteMutedInk, colors.accent, fontScale, findQuery, activeFindIndex, showFindBar, isViewOnce,
                      blockDiffSpans, diffHighlightBg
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
                        onLinkClick = if (isViewOnce) null else onOpenUrl,
                        isDarkTheme = colors.isDark,
                        diffSpans = blockDiffSpans,
                        diffHighlightBg = diffHighlightBg
                      )
                    }
                    Text(
                      text = annotated,
                      onTextLayout = { roTextLayout = it },
                      fontFamily = activeFontFamily,
                      style = VeilThemeTokens.editorBodyStyle.copy(
                        color = noteContentInk,
                        fontFamily = activeFontFamily
                      ),
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .onGloballyPositioned { roBlockCoords = it }
                        .observeTapWithoutConsuming { tapPos ->
                          activeDiffPopover = resolveTappedWordDiffAnchor(
                            blockId = block.id,
                            diffSpans = blockDiffSpans,
                            tapOffset = tapPos,
                            layout = roTextLayout,
                            coords = roBlockCoords
                          )
                        }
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
                  val keyboardController = LocalSoftwareKeyboardController.current
                  var isThisBlockFocused by remember(block.id) { mutableStateOf(false) }
                  var lastTextLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
                  var thisBlockCoords by remember(block.id) { mutableStateOf<LayoutCoordinates?>(null) }
                  val cursorExtraBottomPx = with(density) { 88.dp.toPx() }
                  val cursorExtraTopPx = with(density) { 24.dp.toPx() }

                  LaunchedEffect(pendingFocusTextBlockId) {
                    if (pendingFocusTextBlockId == block.id) {
                      runCatching {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                      }
                      onConsumePendingFocus()
                    }
                  }

                  var prevTextLength by remember(block.id) { mutableIntStateOf(fieldVal.text.length) }

                  // Auto-scroll cursor above keyboard ONLY when cursor is collapsed AND typing grew text length.
                  // Never triggers while dragging text selection handles (!selection.collapsed).
                  LaunchedEffect(isThisBlockFocused, fieldVal.text.length, imeBottomPx) {
                    val currentLen = fieldVal.text.length
                    val grewByTyping = currentLen > prevTextLength
                    prevTextLength = currentLen
                    if (!isThisBlockFocused || imeBottomPx <= 0 || !fieldVal.selection.collapsed || !grewByTyping) {
                      return@LaunchedEffect
                    }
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
                    block.richSpans, block.lineHeadings, colors.highlight, colors.isDark, noteMutedInk,
                    noteContentInk, colors.accent, isColoredNote, fontScale, findQuery, activeFindIndex, showFindBar,
                    blockDiffSpans, diffHighlightBg
                  ) {
                    WysiwygVisualTransformation(
                      spans = block.richSpans,
                      lineHeadings = block.lineHeadings,
                      highlightBg = colors.highlight,
                      mutedColor = noteMutedInk,
                      accentColor = if (isColoredNote) noteContentInk else colors.accent,
                      fontScale = fontScale,
                      findQuery = if (showFindBar) findQuery else "",
                      activeMatchIndex = if (showFindBar) activeFindIndex else -1,
                      isDarkTheme = colors.isDark,
                      diffSpans = blockDiffSpans,
                      diffHighlightBg = diffHighlightBg
                    )
                  }

                  BasicTextField(
                    value = fieldVal,
                    onValueChange = { nextVal ->
                      activeDiffPopover = null
                      onTextBlockChange(block.id, nextVal)
                    },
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
                        thisBlockCoords = coords
                        if (isThisBlockFocused && coords.isAttached) {
                          focusedBlockCoords = coords
                        }
                      }
                      .focusRequester(focusRequester)
                      .observeTapWithoutConsuming { tapPos ->
                        latestDismissOverlays()
                        onFocusTextBlock(block.id)
                        activeDiffPopover = resolveTappedWordDiffAnchor(
                          blockId = block.id,
                          diffSpans = blockDiffSpans,
                          tapOffset = tapPos,
                          layout = lastTextLayout,
                          coords = thisBlockCoords
                        )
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
              Box(
                modifier = Modifier.graphicsLayer {
                  val p = mediaRevealProgress.coerceIn(0f, 1f)
                  alpha = p
                  val s = 0.94f + (0.06f * p)
                  scaleX = s
                  scaleY = s
                  translationY = (1f - p) * 20f
                }
              ) {
                InlineNoteImageCard(
                  imagePath = block.imagePath,
                  imageIndex = imgIndex,
                  heightDp = block.heightDp,
                  cropBias = imageCropBiases[block.imagePath] ?: 0f,
                  panData = imagePans[block.imagePath] ?: ImagePanData(),
                  isSelected = isSelected,
                  isCropPanActive = isSelected && isCropPanActive,
                  isEditable = !isReadOnlyMode,
                  onSelectImage = onSelectImage,
                  onToggleCropPan = onToggleCropPan,
                  onCropBiasChange = { bias -> onImageCropBiasChange(block.imagePath, bias) },
                  onPanChange = { pan -> onImagePanChange(block.imagePath, pan) },
                  onResizeHeight = { h -> onImageResizeHeight(block.imagePath, h) },
                  onGestureLockChanged = onInlineGestureLockChanged,
                  onOpenFullScreen = { onImageClick(imgIndex) },
                  onOpenMenu = { onOpenImageMenu(block.imagePath) }
                )
              }
              Spacer(modifier = Modifier.height(12.dp))
            }

            is NoteBodyBlock.DrawBlock -> {
              Spacer(modifier = Modifier.height(10.dp))
              Box(
                modifier = Modifier.graphicsLayer {
                  val p = mediaRevealProgress.coerceIn(0f, 1f)
                  alpha = p
                  val s = 0.94f + (0.06f * p)
                  scaleX = s
                  scaleY = s
                  translationY = (1f - p) * 20f
                }
              ) {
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
                  onUpdateStrokeAt = { idx, s -> onUpdateInlineStrokeAt(block.id, idx, s) },
                  onDeleteStrokeAt = { idx -> onDeleteInlineStrokeAt(block.id, idx) }
                )
              }
              Spacer(modifier = Modifier.height(12.dp))
            }

            is NoteBodyBlock.VoiceBlock -> {
              Spacer(modifier = Modifier.height(6.dp))
              Box(
                modifier = Modifier.graphicsLayer {
                  val p = mediaRevealProgress.coerceIn(0f, 1f)
                  alpha = p
                  val s = 0.94f + (0.06f * p)
                  scaleX = s
                  scaleY = s
                  translationY = (1f - p) * 20f
                }
              ) {
                InlineVoiceNotesSection(
                  voiceNotes = listOf(block.voiceNote),
                  isReadOnlyMode = isReadOnlyMode,
                  tonalSurfaceColor = tonalSurfaceColor,
                  contentInk = noteContentInk,
                  mutedInk = noteMutedInk,
                  onDeleteVoiceNote = onDeleteVoiceNote
                )
              }
              Spacer(modifier = Modifier.height(10.dp))
            }

            is NoteBodyBlock.CodeBlock -> {
              Spacer(modifier = Modifier.height(8.dp))
              Box(
                modifier = Modifier.graphicsLayer {
                  val p = mediaRevealProgress.coerceIn(0f, 1f)
                  alpha = p
                  val s = 0.94f + (0.06f * p)
                  scaleX = s
                  scaleY = s
                  translationY = (1f - p) * 20f
                }
              ) {
                NoteEditorCodeBlocksSection(
                  codeBlocks = listOf(block.codeBlock),
                  isReadOnlyMode = isReadOnlyMode,
                  allowCopy = !isViewOnce && !isReceivedProtected,
                  isSensitiveCopy = isBiometricLocked || isReceivedProtected,
                  tonalSurfaceColor = tonalSurfaceColor,
                  contentInk = noteContentInk,
                  mutedInk = noteMutedInk,
                  isColoredNote = isColoredNote,
                  onUpdateCodeBlock = onUpdateCodeBlock,
                  onDeleteCodeBlock = onDeleteCodeBlock,
                  modifier = Modifier.observeTapWithoutConsuming { latestDismissOverlays() }
                )
              }
              Spacer(modifier = Modifier.height(12.dp))
            }

            is NoteBodyBlock.ScratchBlock -> {
              Spacer(modifier = Modifier.height(8.dp))
              Box(
                modifier = Modifier.graphicsLayer {
                  val p = mediaRevealProgress.coerceIn(0f, 1f)
                  alpha = p
                  val s = 0.94f + (0.06f * p)
                  scaleX = s
                  scaleY = s
                  translationY = (1f - p) * 20f
                }
              ) {
                ScratchCardBlock(
                  card = block.scratchCard,
                  isReadOnlyMode = isReadOnlyMode,
                  tonalSurfaceColor = tonalSurfaceColor,
                  contentInk = noteContentInk,
                  mutedInk = noteMutedInk,
                  onUpdateCard = onUpdateScratchCard,
                  onDeleteCard = { onDeleteScratchCard(block.scratchCard.id) },
                  onExpiredVanish = onExpiredScratchCard,
                  onOpenImageLightbox = onOpenScratchImageLightbox,
                  onGestureLockChanged = onInlineGestureLockChanged
                )
              }
              Spacer(modifier = Modifier.height(12.dp))
            }
          }
        }
      }
      }

      if (showFooterSection && signature != null) {
        Spacer(modifier = Modifier.height(14.dp))
        com.example.ui.components.SignedNoteSection(
          signature = signature,
          isModified = isSignatureModified,
          isInlineDiffActive = showInlineSignatureDiff,
          tonalSurfaceColor = tonalSurfaceColor,
          contentInk = noteContentInk,
          mutedInk = noteMutedInk,
          onTapBadge = {
            activeDiffPopover = null
            onOpenSignatureDiff()
          }
        )
      }

      if (showFooterSection && detectedUrls.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        NoteEditorLinksSection(
          detectedUrls = detectedUrls,
          tonalSurfaceColor = tonalSurfaceColor,
          allowCopy = !isViewOnce && !isReceivedProtected,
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

    activeDiffPopover?.let { anchor ->
      WordDiffFloatingPopover(
        anchor = anchor,
        onDismiss = { activeDiffPopover = null }
      )
    }
  }
}

@Composable
internal fun MetaChipPill(
  bg: Color,
  enabled: Boolean = true,
  onClick: () -> Unit,
  tag: String,
  content: @Composable () -> Unit
) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .then(
        if (enabled) {
          Modifier.tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onClick)
        } else {
          Modifier
        }
      )
      .padding(horizontal = 10.dp, vertical = 5.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    content()
  }
}

@Composable
internal fun Modifier.observeTapWithoutConsuming(onTap: (Offset) -> Unit): Modifier {
  val latestOnTap by rememberUpdatedState(onTap)
  return pointerInput(Unit) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
      val downTime = System.currentTimeMillis()
      var maxDist = 0f
      while (true) {
        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        val dist = (change.position - down.position).let { d ->
          kotlin.math.max(abs(d.x), abs(d.y))
        }
        if (dist > maxDist) maxDist = dist
        if (!change.pressed) {
          val elapsed = System.currentTimeMillis() - downTime
          if (maxDist <= touchSlop && elapsed < 260L) {
            latestOnTap(change.position)
          }
          break
        }
      }
    }
  }
}

internal fun resolveTappedWordDiffAnchor(
  blockId: Long,
  diffSpans: List<WordDiffSpan>,
  tapOffset: Offset,
  layout: TextLayoutResult?,
  coords: LayoutCoordinates?
): ActiveWordDiffAnchor? {
  if (diffSpans.isEmpty() || layout == null || coords == null || !coords.isAttached) return null
  val len = layout.layoutInput.text.length
  if (len <= 0) return null
  val charOffset = layout.getOffsetForPosition(tapOffset).coerceIn(0, len)
  val hit = (diffSpans.firstOrNull { charOffset in it.start until it.end }
    ?: if (charOffset > 0) diffSpans.firstOrNull { (charOffset - 1) in it.start until it.end } else null)
    ?: return null
  val sIdx = hit.start.coerceIn(0, len - 1)
  val eIdx = (hit.end - 1).coerceIn(sIdx, len - 1)
  val startBox = layout.getBoundingBox(sIdx)
  val endBox = layout.getBoundingBox(eIdx)
  val anchorLocal = Offset((startBox.left + endBox.right) * 0.5f, minOf(startBox.top, endBox.top))
  val anchorWin = coords.localToWindow(anchorLocal)
  return ActiveWordDiffAnchor(
    blockId = blockId,
    span = hit,
    windowX = anchorWin.x.roundToInt(),
    windowY = anchorWin.y.roundToInt(),
    lineHeightPx = (startBox.bottom - startBox.top).roundToInt().coerceAtLeast(24)
  )
}
