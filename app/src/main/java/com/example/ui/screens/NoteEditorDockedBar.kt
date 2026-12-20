package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import com.example.ui.components.DrawingStampType
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.EditorStrokeStyle
import com.example.ui.components.FloatingDrawingToolbar
import com.example.ui.components.InsertMenuSheet
import com.example.ui.components.NoteColorAndPatternPickerContent
import com.example.ui.components.NoteEditorBottomBar
import com.example.ui.components.NoteOverflowMenuPanel
import com.example.ui.components.RichStyle
import com.example.ui.components.RichTextFormattingBar
import com.example.ui.components.SelfDestructQuickPopup
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilTextStyles

enum class ActiveEditorPanel {
  NONE,
  INSERT,
  TIMER,
  PALETTE,
  OVERFLOW
}

class NoteEditorDockedBarActions(
  val onToggleInsert: () -> Unit,
  val onToggleTimer: () -> Unit,
  val onTogglePalette: () -> Unit,
  val onToggleFormatBar: () -> Unit,
  val onToggleOverflow: () -> Unit,
  val onToggleHdImage: () -> Unit = {},
  val onTakePhoto: () -> Unit,
  val onAddImage: () -> Unit,
  val onFullPageDrawing: () -> Unit,
  val onDrawOverNote: () -> Unit,
  val onInlineDrawBox: () -> Unit,
  val onChecklist: () -> Unit,
  val onVoiceNote: () -> Unit,
  val onDirectVoiceCapture: () -> Unit = onVoiceNote,
  val onOpenSong: () -> Unit = {},
  val onOpenMusic: () -> Unit = {},
  val onInsertCodeBlock: () -> Unit,
  val onInsertScratchCard: () -> Unit = {},
  val onInsertDate: () -> Unit = {},
  val onInsertDateTime: () -> Unit = {},
  val onShareSelectedTextCard: () -> Unit = {},
  val onSelectDurationMs: (Long) -> Unit,
  val onUpdateTimerAndScreenshot: (Long, Boolean) -> Unit = { d, _ -> onSelectDurationMs(d) },
  val onSelectColor: (String) -> Unit,
  val onRecordRecentNoteTintColor: (Int) -> Unit = {},
  val onSelectPattern: (String) -> Unit,
  val onToggleReadMode: () -> Unit,
  val onAddPage: () -> Unit = {},
  val onTogglePinNotification: () -> Unit,
  val onToggleBiometricLock: () -> Unit,
  val onVersionHistory: () -> Unit,
  val onSignNote: () -> Unit = {},
  val onReminder: () -> Unit,
  val onLabels: () -> Unit,
  val onFindInNote: () -> Unit,
  val onMakeCopy: () -> Unit,
  val onCopyAllText: () -> Unit,
  val onSendShare: () -> Unit,
  val onArchive: () -> Unit,
  val onDelete: () -> Unit,
  val onHeading1: () -> Unit,
  val onHeading2: () -> Unit,
  val onNormalText: () -> Unit,
  val onToggleInlineStyle: (String) -> Unit,
  val onToggleHighlight: () -> Unit = {},
  val onSelectHighlightColor: (String) -> Unit = {},
  val onOpenHighlightColorWheel: () -> Unit = {},
  val onRemoveHighlight: () -> Unit = {},
  val onToggleInlinePopover: (Boolean) -> Unit,
  val onToggleInlineStampPicker: (Boolean) -> Unit = {},
  val onInlineSelectStrokeStyle: (EditorStrokeStyle) -> Unit = {},
  val onInlineSelectStamp: (DrawingStampType?) -> Unit = {},
  val onInlineStampSizeChange: (Float) -> Unit = {},
  val onInlineStrokeSizeChange: (Float) -> Unit,
  val onInlineSelectColor: (Int) -> Unit,
  val onInlineSelectCustomColor: (Int) -> Unit = {},
  val onInlineRecordWheelColor: (Int) -> Unit = {},
  val onInlineSelectTool: (EditorDrawTool) -> Unit,
  val onInlineUndo: () -> Unit,
  val onInlineRedo: () -> Unit,
  val onInlineClose: () -> Unit
)

@Composable
fun NoteEditorDockedBar(
  screenBg: Color,
  sheetSurfaceColor: Color,
  tonalSurfaceColor: Color,
  contentInk: Color = com.example.ui.theme.VeilThemeTokens.colors.text,
  mutedInk: Color = com.example.ui.theme.VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  activePanel: ActiveEditorPanel,
  showFormatBar: Boolean,
  isReadOnlyMode: Boolean,
  isReceivedProtected: Boolean = false,
  isInlineDrawActive: Boolean,
  isAnnotatingOverNote: Boolean = false,
  showInlineBrushPopover: Boolean,
  showInlineStampPicker: Boolean = false,
  showTimerButton: Boolean,
  expiresAt: Long,
  preventScreenshot: Boolean = false,
  nowTick: Long,
  hasReminder: Boolean,
  hasLabels: Boolean,
  enableSharing: Boolean,
  showSignOption: Boolean = false,
  isSigned: Boolean = false,
  showVersionHistory: Boolean,
  versionCount: Int,
  showCodeBlockOption: Boolean,
  drawingEnabled: Boolean = true,
  isHdImageEnabled: Boolean = false,
  isSongActive: Boolean = false,
  isMusicPlaying: Boolean = false,
  hasSelectedText: Boolean = false,
  showShareCardAction: Boolean = true,
  showPinNotificationOption: Boolean,
  isPinnedNotification: Boolean,
  showBiometricLockOption: Boolean,
  isBiometricLocked: Boolean,
  showAddPageOption: Boolean = false,
  activeHeadingLevel: Int,
  activeInlineStyles: Set<String>,
  activeHighlightStyle: String = RichStyle.HIGHLIGHT,
  reduceMotion: Boolean,
  slideOffsetPx: Int,
  strokePalette: List<Color>,
  selectedColorIndex: Int,
  customColorArgb: Int = 0,
  recentWheelColors: List<Int> = emptyList(),
  recentNoteTintColors: List<Int> = emptyList(),
  selectedTool: EditorDrawTool,
  selectedStrokeStyle: EditorStrokeStyle = EditorStrokeStyle.SOLID,
  activeStamp: DrawingStampType? = null,
  stampSizeNorm: Float = 0.16f,
  toolStrokeSizes: Map<EditorDrawTool, Float>,
  strokesCount: Int,
  canRedoStroke: Boolean,
  color: String,
  backgroundPattern: String,
  actions: NoteEditorDockedBarActions,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val imeBottomPx = WindowInsets.ime.getBottom(density)
  var isPanelReady by remember { mutableStateOf(true) }
  LaunchedEffect(activePanel) {
    if (activePanel == ActiveEditorPanel.NONE) {
      isPanelReady = false
    } else if (imeBottomPx > 12) {
      isPanelReady = false
      val startMs = System.currentTimeMillis()
      while (System.currentTimeMillis() - startMs < 180L) {
        delay(16L)
      }
      isPanelReady = true
    } else {
      isPanelReady = true
    }
  }
  val showActivePanel = activePanel != ActiveEditorPanel.NONE && isPanelReady

  Box(
    modifier = modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
  ) {
    val isAnyDrawingActive = isInlineDrawActive || isAnnotatingOverNote
    if (!isAnyDrawingActive) {
      val sheetBorderColor = if (sheetSurfaceColor.luminance() < 0.45f) {
        Color.White.copy(alpha = 0.12f)
      } else {
        Color.Black.copy(alpha = 0.09f)
      }
      val floatingSheetModifier = Modifier
        .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)

      // Floating panels expand upward cleanly above the stationary 65dp bottom bar without pushing or resizing it
      Column(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(bottom = 65.dp)
          .zIndex(1f)
      ) {

        AnimatedVisibility(
          visible = showActivePanel && activePanel == ActiveEditorPanel.INSERT && !isReadOnlyMode,
          enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(if (reduceMotion) 0 else 180)) { it / 6 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 130)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 130)) { it / 6 }
        ) {
          InsertMenuSheet(
            sheetBg = sheetSurfaceColor,
            tonalColor = tonalSurfaceColor,
            contentInk = contentInk,
            isColoredNote = isColoredNote,
            isSongActive = isSongActive,
            isMusicPlaying = isMusicPlaying,
            onAddImage = actions.onAddImage,
            onTakePhoto = actions.onTakePhoto,
            onFullPageDrawing = actions.onFullPageDrawing,
            onInlineDrawBox = actions.onInlineDrawBox,
            onDrawOverNote = actions.onDrawOverNote,
            onChecklist = actions.onChecklist,
            onInsertCodeBlock = actions.onInsertCodeBlock,
            onInsertScratchCard = actions.onInsertScratchCard,
            onVoiceNote = actions.onVoiceNote,
            onDirectVoiceCapture = actions.onDirectVoiceCapture,
            onOpenSong = actions.onOpenSong,
            onOpenMusic = actions.onOpenMusic,
            onInsertDate = actions.onInsertDate,
            onInsertDateTime = actions.onInsertDateTime,
            modifier = floatingSheetModifier
          )
        }

        AnimatedVisibility(
          visible = showActivePanel && activePanel == ActiveEditorPanel.TIMER && showTimerButton && !isReceivedProtected,
          enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(if (reduceMotion) 0 else 180)) { it / 6 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 130)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 130)) { it / 6 }
        ) {
          SelfDestructQuickPopup(
            currentExpiresAt = expiresAt,
            preventScreenshot = preventScreenshot,
            sheetBg = sheetSurfaceColor,
            tonalColor = tonalSurfaceColor,
            contentInk = contentInk,
            mutedInk = mutedInk,
            onUpdateTimerAndScreenshot = actions.onUpdateTimerAndScreenshot,
            modifier = floatingSheetModifier
          )
        }

        AnimatedVisibility(
          visible = showActivePanel && activePanel == ActiveEditorPanel.PALETTE && !isReceivedProtected,
          enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(if (reduceMotion) 0 else 180)) { it / 6 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 130)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 130)) { it / 6 }
        ) {
          val sheetShape = RoundedCornerShape(22.dp)
          Box(
            modifier = floatingSheetModifier
              .fillMaxWidth()
              .shadow(
                elevation = 6.dp,
                shape = sheetShape,
                ambientColor = com.example.ui.theme.VeilThemeTokens.colors.toolbarShadow,
                spotColor = com.example.ui.theme.VeilThemeTokens.colors.toolbarShadow
              )
              .clip(sheetShape)
              .background(sheetSurfaceColor)
              .border(1.dp, sheetBorderColor, sheetShape)
              .pointerInput(Unit) { detectTapGestures { } }
              .padding(top = 6.dp, bottom = 6.dp)
          ) {
            NoteColorAndPatternPickerContent(
              selectedColor = color,
              selectedPattern = backgroundPattern,
              recentNoteTintColors = recentNoteTintColors,
              onRecordRecentNoteTintColor = actions.onRecordRecentNoteTintColor,
              onSelectColor = actions.onSelectColor,
              onSelectPattern = actions.onSelectPattern
            )
          }
        }

        AnimatedVisibility(
          visible = showActivePanel && activePanel == ActiveEditorPanel.OVERFLOW,
          enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(if (reduceMotion) 0 else 180)) { it / 6 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 130)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 130)) { it / 6 }
        ) {
          NoteOverflowMenuPanel(
            sheetBg = sheetSurfaceColor,
            tonalColor = tonalSurfaceColor,
            contentInk = contentInk,
            mutedInk = mutedInk,
            isColoredNote = isColoredNote,
            isReadOnlyMode = isReadOnlyMode,
            isReceivedProtected = isReceivedProtected,
            hasReminder = hasReminder,
            hasLabels = hasLabels,
            enableSharing = enableSharing,
            showSignOption = showSignOption,
            isSigned = isSigned,
            showVersionHistory = showVersionHistory,
            versionCount = versionCount,
            showPinNotificationOption = showPinNotificationOption,
            isPinnedNotification = isPinnedNotification,
            showBiometricLockOption = showBiometricLockOption,
            isBiometricLocked = isBiometricLocked,
            showAddPageOption = showAddPageOption,
            onToggleReadMode = actions.onToggleReadMode,
            onAddPage = actions.onAddPage,
            onSignNote = actions.onSignNote,
            onTogglePinNotification = actions.onTogglePinNotification,
            onToggleBiometricLock = actions.onToggleBiometricLock,
            onVersionHistory = actions.onVersionHistory,
            onReminder = actions.onReminder,
            onLabels = actions.onLabels,
            onFindInNote = actions.onFindInNote,
            onMakeCopy = actions.onMakeCopy,
            onCopyAllText = actions.onCopyAllText,
            onSendShare = actions.onSendShare,
            onArchive = actions.onArchive,
            onDelete = actions.onDelete,
            modifier = floatingSheetModifier
          )
        }

        AnimatedVisibility(
          visible = showFormatBar && activePanel == ActiveEditorPanel.NONE && !isReadOnlyMode,
          enter = fadeIn(tween(if (reduceMotion) 0 else 150)) + expandVertically(
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
          ),
          exit = fadeOut(tween(if (reduceMotion) 0 else 120)) + shrinkVertically()
        ) {
          RichTextFormattingBar(
            sheetBg = sheetSurfaceColor,
            tonalColor = tonalSurfaceColor,
            contentInk = contentInk,
            mutedInk = mutedInk,
            isColoredNote = isColoredNote,
            activeHeadingLevel = activeHeadingLevel,
            activeInlineStyles = activeInlineStyles,
            activeHighlightStyle = activeHighlightStyle,
            onHeading1 = actions.onHeading1,
            onHeading2 = actions.onHeading2,
            onNormalText = actions.onNormalText,
            onBold = { actions.onToggleInlineStyle(RichStyle.BOLD) },
            onItalic = { actions.onToggleInlineStyle(RichStyle.ITALIC) },
            onUnderline = { actions.onToggleInlineStyle(RichStyle.UNDERLINE) },
            onStrikethrough = { actions.onToggleInlineStyle(RichStyle.STRIKE) },
            onHighlight = actions.onToggleHighlight,
            onSelectHighlightColor = actions.onSelectHighlightColor,
            onOpenHighlightColorWheel = actions.onOpenHighlightColorWheel,
            onRemoveHighlight = actions.onRemoveHighlight,
            modifier = floatingSheetModifier
          )
        }

        AnimatedVisibility(
          visible = hasSelectedText && showShareCardAction && enableSharing && activePanel == ActiveEditorPanel.NONE && !isReadOnlyMode,
          enter = fadeIn(tween(if (reduceMotion) 0 else 140)) + expandVertically(),
          exit = fadeOut(tween(if (reduceMotion) 0 else 110)) + shrinkVertically()
        ) {
          val sharePillBg = if (isColoredNote) tonalSurfaceColor else com.example.ui.theme.VeilThemeTokens.colors.accentContainer
          val sharePillFg = if (isColoredNote) contentInk else com.example.ui.theme.VeilThemeTokens.colors.onAccentContainer
          val sharePillBorder = if (isColoredNote) contentInk.copy(alpha = 0.22f) else com.example.ui.theme.VeilThemeTokens.colors.accent.copy(alpha = 0.35f)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
          ) {
            androidx.compose.foundation.layout.Row(
              modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(sharePillBg)
                .border(1.dp, sharePillBorder, RoundedCornerShape(20.dp))
                .focusProperties { canFocus = false }
                .tactilePress(scaleDown = 0.95f, hapticOnClick = true) {
                  actions.onShareSelectedTextCard()
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
            ) {
              VeilIcons.ImageOutline(
                tint = sharePillFg,
                size = 16.dp
              )
              androidx.compose.material3.Text(
                text = "Share Card",
                style = VeilTextStyles.labelChip.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = sharePillFg
              )
            }
          }
        }
      }

      // Stationary anchored bottom action bar (never pushed/jumped by panels above)
      Column(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(screenBg)
          .zIndex(2f)
      ) {
        HorizontalDivider(
          color = sheetBorderColor,
          thickness = 1.dp
        )

        NoteEditorBottomBar(
          barBgColor = screenBg,
          tonalColor = tonalSurfaceColor,
          contentInk = contentInk,
          isColoredNote = isColoredNote,
          isInsertOpen = activePanel == ActiveEditorPanel.INSERT,
          isPaletteOpen = activePanel == ActiveEditorPanel.PALETTE,
          isFormatBarOpen = showFormatBar,
          isOverflowOpen = activePanel == ActiveEditorPanel.OVERFLOW,
          isReadOnlyMode = isReadOnlyMode,
          isReceivedProtected = isReceivedProtected,
          showTimerButton = showTimerButton && !isReceivedProtected,
          isTimerOpen = activePanel == ActiveEditorPanel.TIMER,
          hasActiveTimer = expiresAt > nowTick || preventScreenshot,
          onToggleInsert = actions.onToggleInsert,
          onToggleTimer = actions.onToggleTimer,
          onTogglePalette = actions.onTogglePalette,
          onToggleFormatBar = actions.onToggleFormatBar,
          onToggleOverflow = actions.onToggleOverflow
        )
      }
    }

    AnimatedVisibility(
      visible = isAnyDrawingActive && !isReadOnlyMode,
      enter = slideInVertically(
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240, easing = VeilEasing),
        initialOffsetY = { slideOffsetPx }
      ) + fadeIn(tween(if (reduceMotion) 0 else 240, easing = VeilEasing)),
      exit = slideOutVertically(
        animationSpec = tween(if (reduceMotion) 0 else 180, easing = VeilEasing),
        targetOffsetY = { slideOffsetPx }
      ) + fadeOut(tween(if (reduceMotion) 0 else 180)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      FloatingDrawingToolbar(
        strokePalette = strokePalette,
        selectedColorIndex = selectedColorIndex,
        customColorArgb = customColorArgb,
        recentWheelColors = recentWheelColors,
        selectedTool = selectedTool,
        selectedStrokeStyle = selectedStrokeStyle,
        strokeSizeDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize,
        activeStamp = activeStamp,
        stampSizeNorm = stampSizeNorm,
        isPopoverExpanded = showInlineBrushPopover,
        isStampPickerExpanded = showInlineStampPicker,
        showStampsButton = !isAnnotatingOverNote,
        containerBg = sheetSurfaceColor,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onTogglePopover = actions.onToggleInlinePopover,
        onToggleStampPicker = actions.onToggleInlineStampPicker,
        onSelectStrokeStyle = actions.onInlineSelectStrokeStyle,
        onSelectStamp = actions.onInlineSelectStamp,
        onStampSizeChange = actions.onInlineStampSizeChange,
        onStrokeSizeChange = actions.onInlineStrokeSizeChange,
        canUndo = strokesCount > 0,
        canRedo = canRedoStroke,
        onSelectColor = actions.onInlineSelectColor,
        onSelectCustomColor = actions.onInlineSelectCustomColor,
        onRecordWheelColor = actions.onInlineRecordWheelColor,
        onSelectTool = actions.onInlineSelectTool,
        onUndo = actions.onInlineUndo,
        onRedo = actions.onInlineRedo,
        onClose = actions.onInlineClose
      )
    }
  }
}
