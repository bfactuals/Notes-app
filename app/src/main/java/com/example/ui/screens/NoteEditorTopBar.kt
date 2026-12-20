package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.FindInNoteBar
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NoteEditorTopBar(
  state: NoteEditorState,
  formatting: NoteEditorFormattingController,
  screenBg: Color,
  tonalSurfaceColor: Color,
  isColoredNote: Boolean,
  enableSharing: Boolean = true,
  findMatchCount: Int,
  isPagedReadMode: Boolean = false,
  currentReadPage: Int = 0,
  totalReadPages: Int = 1,
  onToggleReadViewMode: () -> Unit = {},
  notePageIndex: Int = 0,
  notePageCount: Int = 1,
  onOpenPageGrid: () -> Unit = {},
  musicLabel: String = "",
  isMusicPlaying: Boolean = false,
  onToggleMusicPill: () -> Unit = {},
  onOpenMusicPicker: () -> Unit = {},
  haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  NoteEditorTopBar(
    noteId = state.effectiveNoteId,
    isReadOnlyMode = state.isReadOnlyMode || state.isViewOnce || state.isReceivedProtected,
    isPagedReadMode = isPagedReadMode,
    currentReadPage = currentReadPage,
    totalReadPages = totalReadPages,
    onToggleReadViewMode = onToggleReadViewMode,
    notePageIndex = notePageIndex,
    notePageCount = notePageCount,
    onOpenPageGrid = onOpenPageGrid,
    isViewOnce = state.isViewOnce,
    isReceivedProtected = state.isReceivedProtected,
    isAnnotatingOverNote = state.isAnnotatingOverNote,
    hasOverlayStrokes = state.overlayStrokes.isNotEmpty(),
    onClearOverlay = {
      state.overlayStrokes = emptyList()
      state.undoneOverlayStrokes = emptyList()
      state.persistNote()
    },
    onDoneAnnotating = {
      state.isAnnotatingOverNote = false
      state.showInlineBrushPopover = false
      state.persistNote()
    },
    onToggleReadOnlyMode = {
      if (state.isViewOnce || state.isReceivedProtected) return@NoteEditorTopBar
      val nextRead = !state.isReadOnlyMode
      state.isReadOnlyMode = nextRead
      if (nextRead) {
        formatting.dismissKeyboardAndSelection()
        state.showFormatBar = false
        state.selectedImagePath = null
        state.selectedDrawBlockId = null
        state.isCropPanActive = false
        state.dismissInlineDrawFocus()
        state.isAnnotatingOverNote = false
      }
    },
    showTextUndoRedo = !state.isViewOnce && !state.isReceivedProtected && !state.isReadOnlyMode && !state.isAnnotatingOverNote && (state.isBodyFocused || state.textUndoStack.isNotEmpty() || state.textRedoStack.isNotEmpty()),
    canUndoText = state.textUndoStack.isNotEmpty(),
    canRedoText = state.textRedoStack.isNotEmpty(),
    onUndoText = { formatting.performTextUndo() },
    onRedoText = { formatting.performTextRedo() },
    enableSharing = enableSharing && !state.isViewOnce && !state.isReceivedProtected,
    onShareClick = {
      state.activePanel = ActiveEditorPanel.NONE
      state.showShareSheet = true
    },
    isPinned = state.isPinned,
    onTogglePin = { state.isPinned = !state.isPinned },
    onStealthVaultHold = {
      if (state.isViewOnce || state.isReceivedProtected) return@NoteEditorTopBar
      val nextHidden = !state.isHidden
      state.isHidden = nextHidden
      state.persistNote(overrideHidden = nextHidden)
      onBack()
    },
    onBack = {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      if (!state.isViewOnce) {
        state.persistNote()
      }
      onBack()
    },
    showFindBar = state.showFindBar,
    findQuery = state.findQuery,
    findMatchCount = findMatchCount,
    activeFindIndex = state.activeFindIndex,
    onFindQueryChange = { state.findQuery = it; state.activeFindIndex = 0 },
    onFindPrev = {
      if (findMatchCount > 0) state.activeFindIndex = (state.activeFindIndex - 1 + findMatchCount) % findMatchCount
    },
    onFindNext = {
      if (findMatchCount > 0) state.activeFindIndex = (state.activeFindIndex + 1) % findMatchCount
    },
    onCloseFindBar = { state.showFindBar = false; state.findQuery = "" },
    screenBg = screenBg,
    tonalSurfaceColor = tonalSurfaceColor,
    isColoredNote = isColoredNote,
    musicLabel = musicLabel,
    isMusicPlaying = isMusicPlaying,
    onToggleMusicPill = onToggleMusicPill,
    onOpenMusicPicker = onOpenMusicPicker,
    modifier = modifier
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteEditorTopBar(
  noteId: Long,
  isReadOnlyMode: Boolean,
  isPagedReadMode: Boolean = false,
  currentReadPage: Int = 0,
  totalReadPages: Int = 1,
  onToggleReadViewMode: () -> Unit = {},
  notePageIndex: Int = 0,
  notePageCount: Int = 1,
  onOpenPageGrid: () -> Unit = {},
  isViewOnce: Boolean = false,
  isReceivedProtected: Boolean = false,
  isAnnotatingOverNote: Boolean = false,
  hasOverlayStrokes: Boolean = false,
  onClearOverlay: () -> Unit = {},
  onDoneAnnotating: () -> Unit = {},
  onToggleReadOnlyMode: () -> Unit,
  showTextUndoRedo: Boolean,
  canUndoText: Boolean,
  canRedoText: Boolean,
  onUndoText: () -> Unit,
  onRedoText: () -> Unit,
  enableSharing: Boolean = true,
  onShareClick: () -> Unit = {},
  isPinned: Boolean,
  onTogglePin: () -> Unit,
  onStealthVaultHold: () -> Unit,
  onBack: () -> Unit,
  showFindBar: Boolean,
  findQuery: String,
  findMatchCount: Int,
  activeFindIndex: Int,
  onFindQueryChange: (String) -> Unit,
  onFindPrev: () -> Unit,
  onFindNext: () -> Unit,
  onCloseFindBar: () -> Unit,
  screenBg: Color,
  tonalSurfaceColor: Color,
  isColoredNote: Boolean,
  musicLabel: String = "",
  isMusicPlaying: Boolean = false,
  onToggleMusicPill: () -> Unit = {},
  onOpenMusicPicker: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val isLightSurface = screenBg.luminance() > 0.45f
  val surfaceInk = if (isColoredNote) {
    if (isLightSurface) Color(0xFF181826) else Color(0xFFF6F6FC)
  } else {
    colors.text
  }
  val pinnedPillBg = if (isColoredNote) surfaceInk else colors.accent
  val pinnedIconTint = if (isColoredNote) {
    if (isLightSurface) Color.White else Color(0xFF181826)
  } else {
    colors.onAccent
  }
  val activePillBg = if (isColoredNote) tonalSurfaceColor else colors.accentContainer
  val activeLabelTint = if (isColoredNote) surfaceInk else colors.onAccentContainer

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .size(48.dp)
          .semantics { contentDescription = "Navigate back" }
          .testTag("editor_back_button")
      ) {
        VeilIcons.ArrowBack(tint = surfaceInk, size = 24.dp)
      }

      val showMultiPagePill = notePageCount >= 2 &&
        !isAnnotatingOverNote &&
        !(isReadOnlyMode && isPagedReadMode)
      if (showMultiPagePill) {
        val safePageNum = (notePageIndex + 1).coerceIn(1, notePageCount)
        Row(
          modifier = Modifier
            .padding(start = 2.dp, end = 6.dp)
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tonalSurfaceColor)
            .then(
              if (isLightSurface) {
                Modifier.border(1.dp, surfaceInk.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
              } else {
                Modifier
              }
            )
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onOpenPageGrid)
            .padding(horizontal = 10.dp)
            .semantics {
              contentDescription = "Page $safePageNum of $notePageCount, open page grid"
            }
            .testTag("editor_page_pill"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = "$safePageNum / $notePageCount ▾",
            style = VeilTextStyles.labelChip.copy(
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum"
            ),
            color = surfaceInk,
            maxLines = 1
          )
        }
      }

      if (musicLabel.isNotBlank()) {
        val pillShape = RoundedCornerShape(14.dp)
        val pillBg = tonalSurfaceColor
        val pillBorder = surfaceInk.copy(alpha = if (isMusicPlaying) 0.24f else 0.10f)
        val playTint = if (isColoredNote) surfaceInk else colors.accent
        Row(
          modifier = Modifier
            .padding(start = 2.dp, end = 6.dp)
            .height(40.dp)
            .widthIn(max = 166.dp)
            .clip(pillShape)
            .background(pillBg)
            .border(1.dp, pillBorder, pillShape)
            .testTag("editor_topbar_music_pill"),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Tap play/pause or equalizer wave to toggle audio WITHOUT re-showing dismissed card
          Row(
            modifier = Modifier
              .fillMaxHeight()
              .tactilePress(scaleDown = 0.92f, hapticOnClick = true) {
                onToggleMusicPill()
              }
              .padding(start = 10.dp, end = 7.dp)
              .semantics { contentDescription = if (isMusicPlaying) "Pause $musicLabel" else "Play $musicLabel" }
              .testTag("editor_topbar_music_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            if (isMusicPlaying) {
              AnimatedEqualizerBars(tint = playTint, isPlaying = true)
            } else {
              VeilIcons.PlayFill(tint = playTint, size = 13.dp)
            }
          }

          // Tap title to open matching Song or Music picker
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .then(
                if (!isReceivedProtected) {
                  Modifier.tactilePress(scaleDown = 0.96f, hapticOnClick = true) {
                    onOpenMusicPicker()
                  }
                } else {
                  Modifier
                }
              )
              .padding(end = 11.dp)
              .semantics { contentDescription = "Open music settings for $musicLabel" }
              .testTag("editor_topbar_music_title"),
            contentAlignment = Alignment.CenterStart
          ) {
            Text(
              text = musicLabel,
              style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
              color = surfaceInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      Spacer(modifier = Modifier.weight(1f))

      AnimatedVisibility(
        visible = isAnnotatingOverNote && !isReadOnlyMode,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(120))
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(end = 8.dp)
        ) {
          if (hasOverlayStrokes) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colors.doodlePink.copy(alpha = 0.14f))
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onClearOverlay)
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("annotate_clear_pill"),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Clear", style = VeilTextStyles.labelChip, color = colors.doodlePink)
            }
          }
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(activePillBg)
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onDoneAnnotating)
              .padding(horizontal = 10.dp, vertical = 7.dp)
              .testTag("annotate_done_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            VeilIcons.Highlighter(tint = activeLabelTint, size = 15.dp)
            Text("Done", style = VeilTextStyles.labelChip, color = activeLabelTint)
          }
        }
      }

      AnimatedVisibility(
        visible = isReadOnlyMode && !isViewOnce && !isReceivedProtected,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(120))
      ) {
        val safeTotal = totalReadPages.coerceAtLeast(1)
        val safePage = (currentReadPage + 1).coerceIn(1, safeTotal)
        Row(
          modifier = Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(activePillBg)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onToggleReadOnlyMode)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .semantics {
              contentDescription = if (isPagedReadMode) {
                "Page $safePage of $safeTotal, tap to exit read mode"
              } else {
                "Read mode active, tap to exit"
              }
            }
            .testTag(if (isPagedReadMode) "read_mode_page_indicator_pill" else "read_mode_indicator_pill"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          AnimatedContent(
            targetState = isPagedReadMode,
            transitionSpec = { fadeIn(tween(140)).togetherWith(fadeOut(tween(100))) },
            label = "read_mode_topbar_pill"
          ) { paged ->
            if (paged) {
              Text(
                text = "$safePage / $safeTotal",
                style = VeilTextStyles.labelChip.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontFeatureSettings = "tnum"
                ),
                color = activeLabelTint,
                maxLines = 1
              )
            } else {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                VeilIcons.ReadBookOutline(tint = activeLabelTint, size = 15.dp)
                Text("Read mode", style = VeilTextStyles.labelChip, color = activeLabelTint)
              }
            }
          }
        }
      }

      AnimatedVisibility(
        visible = showTextUndoRedo,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(120))
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(end = 8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(if (canUndoText) tonalSurfaceColor else tonalSurfaceColor.copy(alpha = 0.45f))
              .tactilePress(scaleDown = 0.90f, enabled = canUndoText, hapticOnClick = false) {
                onUndoText()
              }
              .semantics { contentDescription = "Undo text edit" }
              .testTag("editor_text_undo_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Undo(
              tint = if (canUndoText) surfaceInk else surfaceInk.copy(alpha = 0.35f),
              size = 19.dp
            )
          }

          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(if (canRedoText) tonalSurfaceColor else tonalSurfaceColor.copy(alpha = 0.45f))
              .tactilePress(scaleDown = 0.90f, enabled = canRedoText, hapticOnClick = false) {
                onRedoText()
              }
              .semantics { contentDescription = "Redo text edit" }
              .testTag("editor_text_redo_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Redo(
              tint = if (canRedoText) surfaceInk else surfaceInk.copy(alpha = 0.35f),
              size = 19.dp
            )
          }
        }
      }

      if (enableSharing && !isAnnotatingOverNote && !isViewOnce && !isReceivedProtected) {
        Box(
          modifier = Modifier
            .padding(end = 8.dp)
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tonalSurfaceColor)
            .tactilePress(scaleDown = 0.90f, hapticOnClick = true, onClick = onShareClick)
            .semantics { contentDescription = "Share note" }
            .testTag("editor_share_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.ShareOutline(tint = surfaceInk, size = 19.dp)
        }
      }

      if (!isAnnotatingOverNote && !isViewOnce && !isReceivedProtected) {
        val pillShape = RoundedCornerShape(12.dp)
        if (isReadOnlyMode) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(pillShape)
              .background(tonalSurfaceColor)
              .then(
                if (isLightSurface) {
                  Modifier.border(1.dp, surfaceInk.copy(alpha = 0.08f), pillShape)
                } else {
                  Modifier
                }
              )
              .tactilePress(scaleDown = 0.90f, hapticOnClick = true, onClick = onToggleReadViewMode)
              .semantics {
                contentDescription = if (isPagedReadMode) {
                  "Switch to vertical scroll view"
                } else {
                  "Switch to swipeable pages view"
                }
              }
              .testTag("editor_read_view_toggle_button"),
            contentAlignment = Alignment.Center
          ) {
            AnimatedContent(
              targetState = isPagedReadMode,
              transitionSpec = { fadeIn(tween(140)).togetherWith(fadeOut(tween(100))) },
              label = "read_view_toggle_icon"
            ) { paged ->
              if (paged) {
                VeilIcons.VerticalScrollOutline(tint = surfaceInk, size = 20.dp)
              } else {
                VeilIcons.ReadBookOutline(tint = surfaceInk, size = 20.dp)
              }
            }
          }
        } else {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(pillShape)
              .background(if (isPinned) pinnedPillBg else tonalSurfaceColor)
              .then(
                if (!isPinned && isLightSurface) {
                  Modifier.border(1.dp, surfaceInk.copy(alpha = 0.08f), pillShape)
                } else {
                  Modifier
                }
              )
              .pointerInput(noteId) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  var triggeredVault = false
                  val holdJob = scope.launch {
                    delay(1500L)
                    triggeredVault = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onStealthVaultHold()
                  }
                  val up = waitForUpOrCancellation()
                  holdJob.cancel()
                  if (!triggeredVault && up != null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePin()
                  }
                }
              }
              .semantics { contentDescription = if (isPinned) "Unpin note" else "Pin note" }
              .testTag("editor_pin_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Pin(
              tint = if (isPinned) pinnedIconTint else surfaceInk,
              size = 20.dp
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = showFindBar,
      enter = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)) + fadeIn(tween(180)),
      exit = shrinkVertically() + fadeOut(tween(150))
    ) {
      FindInNoteBar(
        query = findQuery,
        matchCount = findMatchCount,
        activeIndex = activeFindIndex,
        surfaceColor = tonalSurfaceColor,
        contentInk = surfaceInk,
        mutedInk = surfaceInk.copy(alpha = 0.62f),
        onQueryChange = onFindQueryChange,
        onPrev = onFindPrev,
        onNext = onFindNext,
        onClose = onCloseFindBar
      )
    }
  }
}
