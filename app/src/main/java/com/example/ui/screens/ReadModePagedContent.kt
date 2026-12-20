package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItemData
import com.example.data.DoodleStrokeData
import com.example.data.ImagePanData
import com.example.data.NoteBodyBlock
import com.example.data.NoteMusicData
import com.example.data.NoteSignatureData
import com.example.data.ScratchCardData
import com.example.data.VoiceNoteData
import com.example.ui.components.ActiveWordDiffAnchor
import com.example.ui.components.DetectedUrl
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.EditorStrokeStyle
import com.example.ui.components.InlineNoteImageCard
import com.example.ui.components.InlineVoiceNotesSection
import com.example.ui.components.NoteMusicCard
import com.example.ui.components.ResizableInlineDrawBox
import com.example.ui.components.ScratchCardBlock
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilProIcons
import com.example.ui.components.WordDiffSpan
import com.example.ui.components.buildWysiwygAnnotatedString
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun ReadModePagedContent(
  title: String,
  bodyBlocks: List<NoteBodyBlock>,
  showChecklist: Boolean,
  checklistItems: List<ChecklistItemData>,
  moveTickedToBottom: Boolean,
  isViewOnce: Boolean,
  isReceivedNote: Boolean,
  receivedAtMs: Long,
  isReceivedProtected: Boolean,
  signature: NoteSignatureData?,
  isSignatureModified: Boolean,
  showInlineSignatureDiff: Boolean,
  inlineDiffMap: Map<Long, List<WordDiffSpan>>,
  diffHighlightBg: Color,
  onOpenSignatureDiff: () -> Unit,
  orderedImagePaths: List<String>,
  imageCropBiases: Map<String, Float>,
  imagePans: Map<String, ImagePanData>,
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
  showFindBar: Boolean,
  findQuery: String,
  activeFindIndex: Int,
  showInlineMusicCard: Boolean,
  attachedMusic: NoteMusicData?,
  isMusicPlaying: Boolean,
  onToggleMusicPlay: () -> Unit,
  detectedUrls: List<DetectedUrl>,
  onOpenUrl: (String) -> Unit,
  onCopyUrl: (String) -> Unit,
  onOpenScratchImageLightbox: (ScratchCardData) -> Unit,
  onToggleChecklistItem: (Long) -> Unit,
  onExpiredScratchCard: (ScratchCardData) -> Unit,
  onUpdateScratchCard: (ScratchCardData) -> Unit,
  onDeleteVoiceNote: (VoiceNoteData) -> Unit,
  onDeleteCodeBlock: (Long) -> Unit,
  onUpdateCodeBlock: (Long, String) -> Unit,
  tonalSurfaceColor: Color,
  noteContentInk: Color,
  noteMutedInk: Color,
  isColoredNote: Boolean,
  onActiveDiffPopoverChange: (ActiveWordDiffAnchor?) -> Unit,
  onPageStateChanged: (currentPage: Int, totalPages: Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val density = LocalDensity.current
  val activeFontFamily = LocalVeilFontFamily.current
  val typoPrefs = VeilThemeTokens.typographyPrefs
  val fontScale = typoPrefs.scale
  val fontStyleName = typoPrefs.fontStyle
  val chipAccentTint = if (isColoredNote) noteContentInk else colors.accent
  val hasMetaChips = countdownBadge.isNotEmpty() ||
    reminderLabel.isNotEmpty() ||
    isPinnedNotification ||
    isBiometricLocked ||
    assignedLabels.isNotEmpty()

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val viewportWidthDp = maxWidth.value
    val viewportHeightDp = maxHeight.value

    val pages = remember(
      title,
      bodyBlocks,
      showChecklist,
      checklistItems,
      showInlineMusicCard,
      hasMetaChips,
      isReceivedNote,
      signature,
      detectedUrls,
      viewportWidthDp,
      viewportHeightDp,
      fontScale,
      fontStyleName,
      inlineDiffMap
    ) {
      ReadModePaginationHelper.paginate(
        title = title,
        bodyBlocks = bodyBlocks,
        showChecklist = showChecklist,
        checklistItems = checklistItems,
        hasMusicCard = showInlineMusicCard && attachedMusic != null,
        hasMetaChips = hasMetaChips,
        isReceivedNote = isReceivedNote,
        signature = signature,
        detectedUrls = detectedUrls,
        viewportWidthDp = viewportWidthDp,
        viewportHeightDp = viewportHeightDp,
        density = density,
        fontScale = fontScale,
        fontStyleName = fontStyleName,
        inlineDiffMap = inlineDiffMap
      )
    }

    val safePageCount = pages.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { safePageCount })

    LaunchedEffect(safePageCount) {
      if (pagerState.currentPage >= safePageCount) {
        pagerState.scrollToPage(safePageCount - 1)
      }
    }

    LaunchedEffect(pagerState.currentPage, safePageCount) {
      onActiveDiffPopoverChange(null)
      onPageStateChanged(pagerState.currentPage.coerceIn(0, safePageCount - 1), safePageCount)
    }

    HorizontalPager(
      state = pagerState,
      beyondViewportPageCount = 1,
      modifier = Modifier
        .fillMaxSize()
        .testTag("read_mode_horizontal_pager")
    ) { pageIndex ->
      val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp, vertical = 12.dp)
      ) {
        if (page.showHeader) {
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
          if (isReceivedNote) {
            val formattedReceived = remember(receivedAtMs) {
              if (receivedAtMs > 0L) {
                java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault())
                  .format(java.util.Date(receivedAtMs))
              } else ""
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
          if (hasMetaChips) {
            LazyRow(
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (isBiometricLocked) {
                item {
                  MetaChipPill(tonalSurfaceColor, canEditMetaChips, onBiometricLockClick, "editor_biometric_chip") {
                    VeilIcons.LockOutline(tint = chipAccentTint, size = 13.dp)
                    Text("Locked", style = VeilTextStyles.labelChip, color = noteContentInk)
                  }
                }
              }
              if (isPinnedNotification) {
                item {
                  MetaChipPill(tonalSurfaceColor, canEditMetaChips, onPinnedNotifClick, "editor_pinned_notif_chip") {
                    VeilProIcons.PinNotifOutline(tint = chipAccentTint, size = 13.dp)
                    Text("Pinned to bar", style = VeilTextStyles.labelChip, color = noteContentInk)
                  }
                }
              }
              if (countdownBadge.isNotEmpty()) {
                item {
                  MetaChipPill(tonalSurfaceColor, canEditMetaChips, onCountdownClick, "editor_countdown_badge") {
                    Text("⏱ $countdownBadge", style = VeilTextStyles.labelChip, color = noteContentInk)
                  }
                }
              }
              if (reminderLabel.isNotEmpty()) {
                item {
                  val remTint = if (reminderIsPast) noteMutedInk else noteContentInk
                  MetaChipPill(
                    if (reminderIsPast) tonalSurfaceColor.copy(alpha = 0.55f) else tonalSurfaceColor,
                    canEditMetaChips,
                    onReminderClick,
                    "editor_reminder_chip"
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
                MetaChipPill(tonalSurfaceColor, canEditMetaChips, onLabelClick, "editor_label_chip_$lbl") {
                  Text(lbl, style = VeilTextStyles.labelChip, color = noteContentInk)
                }
              }
            }
          }

          if (showInlineMusicCard && attachedMusic != null) {
            NoteMusicCard(
              attachedMusic = attachedMusic,
              isPlaying = isMusicPlaying,
              tonalSurfaceColor = tonalSurfaceColor,
              contentInk = noteContentInk,
              mutedInk = noteMutedInk,
              isColoredNote = isColoredNote,
              onTogglePlay = onToggleMusicPlay,
              onOpenPicker = {},
              onDismissCard = {}
            )
            Spacer(modifier = Modifier.height(12.dp))
          }
        }

        page.elements.forEach { elem ->
          when (elem) {
            is ReadPageElement.TextSlice -> {
              var textLayout by remember(pageIndex, elem.blockId, elem.text) { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
              var textCoords by remember(pageIndex, elem.blockId, elem.text) { mutableStateOf<LayoutCoordinates?>(null) }
              val annotated = remember(
                elem.text, elem.richSpans, elem.lineHeadings, colors.highlight,
                noteMutedInk, colors.accent, fontScale, findQuery, activeFindIndex, showFindBar, isViewOnce,
                elem.diffSpans, diffHighlightBg
              ) {
                buildWysiwygAnnotatedString(
                  text = elem.text,
                  spans = elem.richSpans,
                  lineHeadings = elem.lineHeadings,
                  highlightBg = colors.highlight,
                  mutedColor = noteMutedInk,
                  accentColor = if (isColoredNote) noteContentInk else colors.accent,
                  fontScale = fontScale,
                  findQuery = if (showFindBar) findQuery else "",
                  activeMatchIndex = if (showFindBar) activeFindIndex else -1,
                  clickableLinks = !isViewOnce,
                  onLinkClick = if (isViewOnce) null else onOpenUrl,
                  isDarkTheme = colors.isDark,
                  diffSpans = elem.diffSpans,
                  diffHighlightBg = diffHighlightBg
                )
              }
              Text(
                text = annotated,
                onTextLayout = { textLayout = it },
                fontFamily = activeFontFamily,
                style = VeilThemeTokens.editorBodyStyle.copy(
                  color = noteContentInk,
                  fontFamily = activeFontFamily
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 4.dp)
                  .onGloballyPositioned { textCoords = it }
                  .observeTapWithoutConsuming { tapPos ->
                    onActiveDiffPopoverChange(
                      resolveTappedWordDiffAnchor(
                        blockId = elem.blockId,
                        diffSpans = elem.diffSpans,
                        tapOffset = tapPos,
                        layout = textLayout,
                        coords = textCoords
                      )
                    )
                  }
                  .testTag(if (elem.isFirstTextSlice) "note_content_readonly" else "note_paged_text_${pageIndex}_${elem.blockId}")
              )
            }

            is ReadPageElement.ChecklistSection -> {
              NoteEditorChecklistSection(
                checklistItems = elem.items,
                moveTickedToBottom = moveTickedToBottom,
                isReadOnlyMode = true,
                onToggleChecklistItem = onToggleChecklistItem,
                onUpdateChecklistItem = { _, _ -> },
                onDeleteChecklistItem = {},
                onAddChecklistItem = {}
              )
              Spacer(modifier = Modifier.height(10.dp))
            }

            is ReadPageElement.MediaBlock -> {
              when (val block = elem.block) {
                is NoteBodyBlock.ImageBlock -> {
                  val imgIdx = orderedImagePaths.indexOf(block.imagePath).coerceAtLeast(0)
                  Spacer(modifier = Modifier.height(6.dp))
                  InlineNoteImageCard(
                    imagePath = block.imagePath,
                    imageIndex = imgIdx,
                    heightDp = block.heightDp,
                    cropBias = imageCropBiases[block.imagePath] ?: 0f,
                    panData = imagePans[block.imagePath] ?: ImagePanData(),
                    isSelected = false,
                    isCropPanActive = false,
                    isEditable = false,
                    onSelectImage = {},
                    onToggleCropPan = {},
                    onCropBiasChange = {},
                    onGestureLockChanged = {},
                    onOpenFullScreen = { onImageClick(imgIdx) }
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                }
                is NoteBodyBlock.DrawBlock -> {
                  Spacer(modifier = Modifier.height(6.dp))
                  ResizableInlineDrawBox(
                    strokes = block.strokes,
                    heightDp = block.heightDp,
                    widthFraction = block.widthFraction,
                    sourceAspectRatio = block.aspectRatio,
                    isFrameless = block.isFrameless,
                    isSelected = false,
                    isDrawActive = false,
                    isResizeMode = false,
                    isEditable = false,
                    surfaceBgColor = tonalSurfaceColor,
                    selectedTool = EditorDrawTool.PEN,
                    selectedStrokeStyle = EditorStrokeStyle.SOLID,
                    selectedColorIndex = 0,
                    strokeSizeDp = EditorDrawTool.PEN.defaultSize,
                    onGestureLockChanged = {},
                    onDrawStart = {},
                    onEnterDrawMode = {},
                    onEnterResizeMode = {},
                    onResize = { _, _ -> },
                    onAddStroke = {}
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                }
                is NoteBodyBlock.VoiceBlock -> {
                  Spacer(modifier = Modifier.height(4.dp))
                  InlineVoiceNotesSection(
                    voiceNotes = listOf(block.voiceNote),
                    isReadOnlyMode = true,
                    tonalSurfaceColor = tonalSurfaceColor,
                    contentInk = noteContentInk,
                    mutedInk = noteMutedInk,
                    onDeleteVoiceNote = onDeleteVoiceNote
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                }
                is NoteBodyBlock.CodeBlock -> {
                  Spacer(modifier = Modifier.height(6.dp))
                  NoteEditorCodeBlocksSection(
                    codeBlocks = listOf(block.codeBlock),
                    isReadOnlyMode = true,
                    allowCopy = !isViewOnce && !isReceivedProtected,
                    isSensitiveCopy = isBiometricLocked || isReceivedProtected,
                    tonalSurfaceColor = tonalSurfaceColor,
                    contentInk = noteContentInk,
                    mutedInk = noteMutedInk,
                    isColoredNote = isColoredNote,
                    onUpdateCodeBlock = onUpdateCodeBlock,
                    onDeleteCodeBlock = onDeleteCodeBlock
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                }
                is NoteBodyBlock.ScratchBlock -> {
                  Spacer(modifier = Modifier.height(6.dp))
                  ScratchCardBlock(
                    card = block.scratchCard,
                    isReadOnlyMode = true,
                    tonalSurfaceColor = tonalSurfaceColor,
                    contentInk = noteContentInk,
                    mutedInk = noteMutedInk,
                    onUpdateCard = onUpdateScratchCard,
                    onDeleteCard = {},
                    onExpiredVanish = onExpiredScratchCard,
                    onOpenImageLightbox = onOpenScratchImageLightbox,
                    onGestureLockChanged = {}
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                }
                is NoteBodyBlock.TextBlock -> Unit
              }
            }

            is ReadPageElement.SignatureSection -> {
              Spacer(modifier = Modifier.height(10.dp))
              com.example.ui.components.SignedNoteSection(
                signature = elem.signature,
                isModified = isSignatureModified,
                isInlineDiffActive = showInlineSignatureDiff,
                tonalSurfaceColor = tonalSurfaceColor,
                contentInk = noteContentInk,
                mutedInk = noteMutedInk,
                onTapBadge = {
                  onActiveDiffPopoverChange(null)
                  onOpenSignatureDiff()
                }
              )
            }

            is ReadPageElement.LinksSection -> {
              Spacer(modifier = Modifier.height(12.dp))
              NoteEditorLinksSection(
                detectedUrls = elem.urls,
                tonalSurfaceColor = tonalSurfaceColor,
                allowCopy = !isViewOnce && !isReceivedProtected,
                onOpenUrl = onOpenUrl,
                onCopyUrl = onCopyUrl
              )
            }

            ReadPageElement.EmptyNoteFallback -> {
              Text(
                text = "Empty note",
                fontFamily = activeFontFamily,
                style = VeilThemeTokens.editorBodyStyle.copy(fontFamily = activeFontFamily),
                color = noteMutedInk.copy(alpha = 0.6f)
              )
            }
          }
        }
      }
    }
  }
}
