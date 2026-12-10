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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.FloatingDrawingToolbar
import com.example.ui.components.InsertToolsPanel
import com.example.ui.components.NoteColorAndPatternPickerContent
import com.example.ui.components.NoteEditorBottomBar
import com.example.ui.components.NoteOverflowMenuPanel
import com.example.ui.components.RichStyle
import com.example.ui.components.RichTextFormattingBar
import com.example.ui.components.SelfDestructQuickPopup
import com.example.ui.theme.VeilEasing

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
  val onInsertCodeBlock: () -> Unit,
  val onSelectDurationMs: (Long) -> Unit,
  val onSelectColor: (String) -> Unit,
  val onSelectPattern: (String) -> Unit,
  val onToggleReadMode: () -> Unit,
  val onTogglePinNotification: () -> Unit,
  val onToggleBiometricLock: () -> Unit,
  val onVersionHistory: () -> Unit,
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
  val onToggleInlinePopover: (Boolean) -> Unit,
  val onInlineStrokeSizeChange: (Float) -> Unit,
  val onInlineSelectColor: (Int) -> Unit,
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
  isColoredNote: Boolean = false,
  activePanel: ActiveEditorPanel,
  showFormatBar: Boolean,
  isReadOnlyMode: Boolean,
  isInlineDrawActive: Boolean,
  isAnnotatingOverNote: Boolean = false,
  showInlineBrushPopover: Boolean,
  showTimerButton: Boolean,
  expiresAt: Long,
  nowTick: Long,
  hasReminder: Boolean,
  hasLabels: Boolean,
  enableSharing: Boolean,
  showVersionHistory: Boolean,
  versionCount: Int,
  showCodeBlockOption: Boolean,
  isHdImageEnabled: Boolean = false,
  showPinNotificationOption: Boolean,
  isPinnedNotification: Boolean,
  showBiometricLockOption: Boolean,
  isBiometricLocked: Boolean,
  activeHeadingLevel: Int,
  activeInlineStyles: Set<String>,
  reduceMotion: Boolean,
  slideOffsetPx: Int,
  strokePalette: List<Color>,
  selectedColorIndex: Int,
  selectedTool: EditorDrawTool,
  toolStrokeSizes: Map<EditorDrawTool, Float>,
  strokesCount: Int,
  canRedoStroke: Boolean,
  color: String,
  backgroundPattern: String,
  actions: NoteEditorDockedBarActions,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(screenBg)
      .navigationBarsPadding()
      .imePadding()
  ) {
    val isAnyDrawingActive = isInlineDrawActive || isAnnotatingOverNote
    AnimatedVisibility(
      visible = !isAnyDrawingActive,
      enter = fadeIn(tween(if (reduceMotion) 0 else 180, easing = VeilEasing)),
      exit = fadeOut(tween(if (reduceMotion) 0 else 140))
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        val sheetBorderColor = if (com.example.ui.theme.VeilThemeTokens.colors.isDark) {
          Color.White.copy(alpha = 0.10f)
        } else {
          Color.Black.copy(alpha = 0.09f)
        }
        val floatingSheetModifier = Modifier
          .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)

        AnimatedVisibility(
          visible = activePanel == ActiveEditorPanel.INSERT && !isReadOnlyMode,
          enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(if (reduceMotion) 0 else 180)) { it / 6 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 130)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 130)) { it / 6 }
        ) {
          InsertToolsPanel(
            sheetBg = sheetSurfaceColor,
            tonalColor = tonalSurfaceColor,
            showCodeBlockOption = showCodeBlockOption,
            isHdImageEnabled = isHdImageEnabled,
            onToggleHdImage = actions.onToggleHdImage,
            onTakePhoto = actions.onTakePhoto,
            onAddImage = actions.onAddImage,
            onFullPageDrawing = actions.onFullPageDrawing,
            onDrawOverNote = actions.onDrawOverNote,
            onInlineDrawBox = actions.onInlineDrawBox,
            onChecklist = actions.onChecklist,
            onVoiceNote = actions.onVoiceNote,
            onInsertCodeBlock = actions.onInsertCodeBlock,
            modifier = floatingSheetModifier
          )
        }

        AnimatedVisibility(
          visible = activePanel == ActiveEditorPanel.TIMER && showTimerButton,
          enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(if (reduceMotion) 0 else 180)) { it / 6 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 130)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 130)) { it / 6 }
        ) {
          SelfDestructQuickPopup(
            currentExpiresAt = expiresAt,
            sheetBg = sheetSurfaceColor,
            tonalColor = tonalSurfaceColor,
            onSelectDurationMs = actions.onSelectDurationMs,
            modifier = floatingSheetModifier
          )
        }

        AnimatedVisibility(
          visible = activePanel == ActiveEditorPanel.PALETTE,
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
              onSelectColor = actions.onSelectColor,
              onSelectPattern = actions.onSelectPattern
            )
          }
        }

        AnimatedVisibility(
          visible = activePanel == ActiveEditorPanel.OVERFLOW,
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
            isColoredNote = isColoredNote,
            isReadOnlyMode = isReadOnlyMode,
            hasReminder = hasReminder,
            hasLabels = hasLabels,
            enableSharing = enableSharing,
            showVersionHistory = showVersionHistory,
            versionCount = versionCount,
            showPinNotificationOption = showPinNotificationOption,
            isPinnedNotification = isPinnedNotification,
            showBiometricLockOption = showBiometricLockOption,
            isBiometricLocked = isBiometricLocked,
            onToggleReadMode = actions.onToggleReadMode,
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
            isColoredNote = isColoredNote,
            activeHeadingLevel = activeHeadingLevel,
            activeInlineStyles = activeInlineStyles,
            onHeading1 = actions.onHeading1,
            onHeading2 = actions.onHeading2,
            onNormalText = actions.onNormalText,
            onBold = { actions.onToggleInlineStyle(RichStyle.BOLD) },
            onItalic = { actions.onToggleInlineStyle(RichStyle.ITALIC) },
            onUnderline = { actions.onToggleInlineStyle(RichStyle.UNDERLINE) },
            onStrikethrough = { actions.onToggleInlineStyle(RichStyle.STRIKE) },
            onHighlight = { actions.onToggleInlineStyle(RichStyle.HIGHLIGHT) },
            modifier = floatingSheetModifier
          )
        }

        HorizontalDivider(
          color = sheetBorderColor,
          thickness = 1.dp
        )

        NoteEditorBottomBar(
          barBgColor = screenBg,
          tonalColor = tonalSurfaceColor,
          isColoredNote = isColoredNote,
          isInsertOpen = activePanel == ActiveEditorPanel.INSERT,
          isPaletteOpen = activePanel == ActiveEditorPanel.PALETTE,
          isFormatBarOpen = showFormatBar,
          isOverflowOpen = activePanel == ActiveEditorPanel.OVERFLOW,
          isReadOnlyMode = isReadOnlyMode,
          showTimerButton = showTimerButton,
          isTimerOpen = activePanel == ActiveEditorPanel.TIMER,
          hasActiveTimer = expiresAt > nowTick,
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
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      FloatingDrawingToolbar(
        strokePalette = strokePalette,
        selectedColorIndex = selectedColorIndex,
        selectedTool = selectedTool,
        strokeSizeDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize,
        isPopoverExpanded = showInlineBrushPopover,
        onTogglePopover = actions.onToggleInlinePopover,
        onStrokeSizeChange = actions.onInlineStrokeSizeChange,
        canUndo = strokesCount > 0,
        canRedo = canRedoStroke,
        onSelectColor = actions.onInlineSelectColor,
        onSelectTool = actions.onInlineSelectTool,
        onUndo = actions.onInlineUndo,
        onRedo = actions.onInlineRedo,
        onClose = actions.onInlineClose
      )
    }
  }
}
