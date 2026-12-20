package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.NoteEntity
import com.example.data.PinnedLinkConfig
import com.example.ui.components.NotePreviewCache
import com.example.ui.components.RemotePinnedLinkCard
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay

@Composable
fun HomeNotesGrid(
  isGridView: Boolean,
  sortOrder: String,
  reduceMotion: Boolean,
  moveTickedToBottom: Boolean,
  selfDestructEnabled: Boolean,
  smartLinkSaverEnabled: Boolean,
  swipeToArchive: Boolean = false,
  showNotePills: Boolean = true,
  showLockIconOnLockedCards: Boolean = false,
  selectedIds: Set<Long>,
  contextualNoteId: Long?,
  areHiddenUnlocked: Boolean,
  filteredHiddenNotes: List<NoteEntity>,
  pinnedNotes: List<NoteEntity>,
  otherNotes: List<NoteEntity>,
  topPinnedLinks: List<PinnedLinkConfig> = emptyList(),
  bottomPinnedLinks: List<PinnedLinkConfig> = emptyList(),
  onOpenPinnedLinkDetail: (PinnedLinkConfig) -> Unit = {},
  onDismissPinnedLink: (String) -> Unit = {},
  onNoteClick: (Long) -> Unit,
  onOpenLink: (String) -> Unit,
  onCopyLink: (String) -> Unit,
  onToggleNoteSelection: (Long) -> Unit,
  onSelectNote: (Long) -> Unit,
  onClearSelection: () -> Unit,
  onOpenContextualNote: (Long) -> Unit,
  onDismissContextualNote: () -> Unit,
  onTogglePinNote: (NoteEntity) -> Unit,
  onChangeNoteColor: (NoteEntity, String) -> Unit,
  onArchiveNote: (NoteEntity) -> Unit,
  onDeleteNote: (NoteEntity) -> Unit,
  onReorderCustomNotes: (List<Long>) -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  val itemBounds = remember { mutableStateMapOf<Long, Rect>() }
  var gridContainerTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
  var draggingNoteId by remember { mutableStateOf<Long?>(null) }
  var draggingNoteSnapshot by remember { mutableStateOf<NoteEntity?>(null) }
  var dragInitialBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
  var dragTotalDelta by remember { mutableStateOf(Offset.Zero) }
  var lastSwappedTargetId by remember { mutableStateOf<Long?>(null) }
  var lastSwapTimeMs by remember { mutableLongStateOf(0L) }

  var livePinnedIds by remember { mutableStateOf<List<Long>>(emptyList()) }
  var liveOtherIds by remember { mutableStateOf<List<Long>>(emptyList()) }
  var pendingCommittedIds by remember { mutableStateOf<List<Long>?>(null) }

  // Reset optimistic reorder cache immediately whenever sortOrder changes so re-sorting is crisp and deterministic
  LaunchedEffect(sortOrder) {
    pendingCommittedIds = null
    if (draggingNoteId == null) {
      livePinnedIds = pinnedNotes.map { it.id }
      liveOtherIds = otherNotes.map { it.id }
    }
  }

  LaunchedEffect(pinnedNotes, otherNotes, draggingNoteId) {
    if (draggingNoteId == null) {
      val committed = pendingCommittedIds
      val roomCombined = pinnedNotes.map { it.id } + otherNotes.map { it.id }
      if (committed == null || roomCombined == committed) {
        livePinnedIds = pinnedNotes.map { it.id }
        liveOtherIds = otherNotes.map { it.id }
        pendingCommittedIds = null
      }
    }
  }

  LaunchedEffect(pendingCommittedIds) {
    if (pendingCommittedIds != null) {
      delay(450L)
      pendingCommittedIds = null
      if (draggingNoteId == null) {
        livePinnedIds = pinnedNotes.map { it.id }
        liveOtherIds = otherNotes.map { it.id }
      }
    }
  }

  val useOptimisticOrder = draggingNoteId != null || pendingCommittedIds != null
  val orderedPinnedNotes = remember(pinnedNotes, livePinnedIds, useOptimisticOrder) {
    if (useOptimisticOrder && livePinnedIds.isNotEmpty()) {
      val map = pinnedNotes.associateBy { it.id }
      livePinnedIds.mapNotNull { map[it] } + pinnedNotes.filter { it.id !in livePinnedIds }
    } else pinnedNotes
  }
  val orderedOtherNotes = remember(otherNotes, liveOtherIds, useOptimisticOrder) {
    if (useOptimisticOrder && liveOtherIds.isNotEmpty()) {
      val map = otherNotes.associateBy { it.id }
      liveOtherIds.mapNotNull { map[it] } + otherNotes.filter { it.id !in liveOtherIds }
    } else otherNotes
  }

  fun handleLiveReorderSwap(draggedId: Long, isPinnedSection: Boolean, totalOffset: Offset) {
    dragTotalDelta = totalOffset
    val initRect = dragInitialBoundsInRoot ?: return
    val liveCenter = initRect.center + totalOffset
    val currentList = if (isPinnedSection) livePinnedIds else liveOtherIds
    val nowMs = System.currentTimeMillis()
    val targetId = currentList.firstOrNull { candidateId ->
      if (candidateId == draggedId) return@firstOrNull false
      val rect = itemBounds[candidateId] ?: return@firstOrNull false
      val insetX = rect.width * 0.10f
      val insetY = rect.height * 0.10f
      liveCenter.x in (rect.left + insetX)..(rect.right - insetX) &&
        liveCenter.y in (rect.top + insetY)..(rect.bottom - insetY)
    }
    if (targetId == null) {
      if (nowMs - lastSwapTimeMs > 180L) lastSwappedTargetId = null
      return
    }
    if (targetId == lastSwappedTargetId && nowMs - lastSwapTimeMs < 240L) return
    val fromIdx = currentList.indexOf(draggedId)
    val toIdx = currentList.indexOf(targetId)
    if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
      val reordered = currentList.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
      if (isPinnedSection) livePinnedIds = reordered else liveOtherIds = reordered
      lastSwappedTargetId = targetId
      lastSwapTimeMs = nowMs
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  val animatePlacement = !reduceMotion
  val colors = VeilThemeTokens.colors
  val precomputedPreviews = remember(
    filteredHiddenNotes,
    orderedPinnedNotes,
    orderedOtherNotes,
    moveTickedToBottom,
    selfDestructEnabled,
    smartLinkSaverEnabled
  ) {
    val all = ArrayList<NoteEntity>(filteredHiddenNotes.size + orderedPinnedNotes.size + orderedOtherNotes.size)
    all.addAll(filteredHiddenNotes)
    all.addAll(orderedPinnedNotes)
    all.addAll(orderedOtherNotes)
    all.associate { note ->
      note.id to NotePreviewCache.getOrBuildPreview(
        note = note,
        moveTickedToBottom = moveTickedToBottom,
        showSelfDestructBadge = selfDestructEnabled,
        smartLinkSaverEnabled = smartLinkSaverEnabled
      )
    }
  }
  val precomputedPatterns = remember(filteredHiddenNotes, orderedPinnedNotes, orderedOtherNotes) {
    val all = ArrayList<NoteEntity>(filteredHiddenNotes.size + orderedPinnedNotes.size + orderedOtherNotes.size)
    all.addAll(filteredHiddenNotes)
    all.addAll(orderedPinnedNotes)
    all.addAll(orderedOtherNotes)
    all.associate { note ->
      note.id to NotePreviewCache.getOrDecodeExtras(note.id, note.updatedAt, note.checklistJson).backgroundPattern
    }
  }
  val precomputedThemes = remember(filteredHiddenNotes, orderedPinnedNotes, orderedOtherNotes, colors) {
    val uniqueColors = HashSet<String>()
    filteredHiddenNotes.forEach { uniqueColors.add(it.color) }
    orderedPinnedNotes.forEach { uniqueColors.add(it.color) }
    orderedOtherNotes.forEach { uniqueColors.add(it.color) }
    uniqueColors.associateWith { colorKey ->
      val isColoredCard = colorKey.lowercase().let { it.isNotEmpty() && it != "plain" && it != "white" }
      val cardInk = colors.noteOnSurfaceColor(colorKey)
      HomeCardThemeColors(
        cardBg = colors.noteCardColor(colorKey),
        cardBorder = colors.noteCardBorderColor(colorKey),
        isDefaultPlainCard = !isColoredCard,
        cardInk = cardInk,
        cardMuted = colors.noteMutedOnSurfaceColor(colorKey),
        tonalPillBg = if (isColoredCard) colors.noteTonalColor(colorKey) else colors.accentContainer,
        tonalPillInk = if (isColoredCard) cardInk else colors.onAccentContainer
      )
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords -> gridContainerTopLeftInRoot = coords.positionInRoot() }
  ) {
    LazyVerticalStaggeredGrid(
      columns = StaggeredGridCells.Fixed(if (isGridView) 2 else 1),
        userScrollEnabled = draggingNoteId == null,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 8.dp,
          bottom = 112.dp + navBottom
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp
      ) {
        val placementSpec = spring<IntOffset>(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
        val itemFadeSpec = tween<Float>(durationMillis = 190, easing = VeilEasing)

        if (topPinnedLinks.isNotEmpty()) {
          itemsIndexed(
            items = topPinnedLinks,
            span = { _, _ -> StaggeredGridItemSpan.FullLine },
            key = { _, link -> "pinned_top_${link.resolvedId}" },
            contentType = { _, _ -> "pinned_link" }
          ) { _, link ->
            RemotePinnedLinkCard(
              link = link,
              onOpenUrl = onOpenLink,
              onCardClick = onOpenPinnedLinkDetail,
              onDismiss = if (link.allowDelete) onDismissPinnedLink else null
            )
          }
        }

        if (areHiddenUnlocked && filteredHiddenNotes.isNotEmpty()) {
          item(span = StaggeredGridItemSpan.FullLine, key = "header_hidden", contentType = "section_header") {
            SectionLabel(
              text = "HIDDEN NOTES",
              modifier = if (!animatePlacement) Modifier else Modifier.animateItem(
                fadeInSpec = itemFadeSpec,
                placementSpec = placementSpec,
                fadeOutSpec = itemFadeSpec
              )
            )
          }
          itemsIndexed(
            items = filteredHiddenNotes,
            span = { _, _ -> StaggeredGridItemSpan.FullLine },
            key = { _, note -> note.id },
            contentType = { _, _ -> "hidden_note" }
          ) { _, note ->
            Box(
              modifier = if (!animatePlacement) Modifier else Modifier.animateItem(
                fadeInSpec = itemFadeSpec,
                placementSpec = placementSpec,
                fadeOutSpec = itemFadeSpec
              )
            ) {
            HiddenNoteCard(
              note = note,
              isSelected = selectedIds.contains(note.id) || contextualNoteId == note.id,
              isListView = !isGridView,
              moveTickedToBottom = moveTickedToBottom,
              showSelfDestructBadge = selfDestructEnabled,
              smartLinkSaverEnabled = smartLinkSaverEnabled,
              showNotePills = showNotePills,
              showLockIconOnLockedCards = showLockIconOnLockedCards,
              precomputedPreview = precomputedPreviews[note.id],
              precomputedPattern = precomputedPatterns[note.id],
              onOpenLink = if (selectedIds.isEmpty()) onOpenLink else null,
              onCopyLink = if (selectedIds.isEmpty()) onCopyLink else null,
              onClick = {
                if (contextualNoteId != null) {
                  onDismissContextualNote()
                } else if (selectedIds.isNotEmpty()) {
                  onToggleNoteSelection(note.id)
                } else {
                  onNoteClick(note.id)
                }
              },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSelectNote(note.id)
              }
            )
          }
        }
      }

      if (orderedPinnedNotes.isNotEmpty()) {
        item(span = StaggeredGridItemSpan.FullLine, key = "header_pinned", contentType = "section_header") {
          SectionLabel(
            text = "PINNED",
            modifier = if (!animatePlacement) Modifier else Modifier.animateItem(
              fadeInSpec = null,
              placementSpec = placementSpec,
              fadeOutSpec = null
            )
          )
        }
        itemsIndexed(
          items = orderedPinnedNotes,
          key = { _, note -> note.id },
          contentType = { _, _ -> "note_card" }
        ) { _, note ->
          val isDraggingThis = draggingNoteId == note.id
          val canDragThis = selectedIds.isEmpty() || (selectedIds.size == 1 && selectedIds.contains(note.id))
          val cardPreview = precomputedPreviews[note.id]
          val isRecProtected = cardPreview?.isReceivedProtected ?: false
          Box(
            modifier = Modifier
              .zIndex(if (isDraggingThis) 10f else 0f)
              .then(
                if (!animatePlacement) Modifier else Modifier.animateItem(
                  fadeInSpec = itemFadeSpec,
                  placementSpec = placementSpec,
                  fadeOutSpec = itemFadeSpec
                )
              )
          ) {
            InteractiveHomeNoteCard(
              note = note,
              isSelected = selectedIds.contains(note.id),
              isListView = !isGridView,
              isContextHighlighted = contextualNoteId == note.id,
              isDragging = isDraggingThis,
              swipeEnabled = !isRecProtected && swipeToArchive && draggingNoteId == null && selectedIds.isEmpty() && contextualNoteId == null,
              canStartDrag = canDragThis,
              moveTickedToBottom = moveTickedToBottom,
              showSelfDestructBadge = selfDestructEnabled,
              smartLinkSaverEnabled = smartLinkSaverEnabled,
              showNotePills = showNotePills,
              showLockIconOnLockedCards = showLockIconOnLockedCards,
              precomputedPreview = cardPreview,
              precomputedPattern = precomputedPatterns[note.id],
              precomputedTheme = precomputedThemes[note.color],
              onOpenLink = if (selectedIds.isEmpty() && contextualNoteId == null) onOpenLink else null,
              onCopyLink = if (selectedIds.isEmpty() && contextualNoteId == null) onCopyLink else null,
              onBoundsMeasured = { bounds -> itemBounds[note.id] = bounds },
              onClick = {
                if (contextualNoteId != null) {
                  onDismissContextualNote()
                } else if (selectedIds.isNotEmpty()) {
                  onToggleNoteSelection(note.id)
                } else {
                  onNoteClick(note.id)
                }
              },
              onSwipeArchive = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onArchiveNote(note)
              },
              onLongPressSelect = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (selectedIds.isNotEmpty()) {
                  onToggleNoteSelection(note.id)
                } else {
                  onSelectNote(note.id)
                }
              },
              onLongPressDragStart = { initialOffset ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismissContextualNote()
                onClearSelection()
                livePinnedIds = orderedPinnedNotes.map { it.id }
                liveOtherIds = orderedOtherNotes.map { it.id }
                draggingNoteId = note.id
                draggingNoteSnapshot = note
                dragInitialBoundsInRoot = itemBounds[note.id]
                dragTotalDelta = initialOffset
                lastSwappedTargetId = null
                lastSwapTimeMs = 0L
              },
              onLongPressDrag = { totalOffset ->
                handleLiveReorderSwap(draggedId = note.id, isPinnedSection = true, totalOffset = totalOffset)
              },
              onLongPressDragEnd = { commitOrder ->
                if (commitOrder) {
                  val committed = livePinnedIds + liveOtherIds
                  pendingCommittedIds = committed
                  onReorderCustomNotes(committed)
                }
                draggingNoteId = null
                draggingNoteSnapshot = null
                dragInitialBoundsInRoot = null
                dragTotalDelta = Offset.Zero
                lastSwappedTargetId = null
              }
            )
          }
        }
      }

      if (orderedOtherNotes.isNotEmpty()) {
        if (orderedPinnedNotes.isNotEmpty() || (areHiddenUnlocked && filteredHiddenNotes.isNotEmpty())) {
          item(span = StaggeredGridItemSpan.FullLine, key = "header_others", contentType = "section_header") {
            SectionLabel(
              text = "OTHERS",
              modifier = if (!animatePlacement) Modifier else Modifier.animateItem(
                fadeInSpec = null,
                placementSpec = placementSpec,
                fadeOutSpec = null
              )
            )
          }
        }
        itemsIndexed(
          items = orderedOtherNotes,
          key = { _, note -> note.id },
          contentType = { _, _ -> "note_card" }
        ) { _, note ->
          val isDraggingThis = draggingNoteId == note.id
          val canDragThis = selectedIds.isEmpty() || (selectedIds.size == 1 && selectedIds.contains(note.id))
          val cardPreview = precomputedPreviews[note.id]
          val isRecProtected = cardPreview?.isReceivedProtected ?: false
          Box(
            modifier = Modifier
              .zIndex(if (isDraggingThis) 10f else 0f)
              .then(
                if (!animatePlacement) Modifier else Modifier.animateItem(
                  fadeInSpec = itemFadeSpec,
                  placementSpec = placementSpec,
                  fadeOutSpec = itemFadeSpec
                )
              )
          ) {
            InteractiveHomeNoteCard(
              note = note,
              isSelected = selectedIds.contains(note.id),
              isListView = !isGridView,
              isContextHighlighted = contextualNoteId == note.id,
              isDragging = isDraggingThis,
              swipeEnabled = !isRecProtected && swipeToArchive && draggingNoteId == null && selectedIds.isEmpty() && contextualNoteId == null,
              canStartDrag = canDragThis,
              moveTickedToBottom = moveTickedToBottom,
              showSelfDestructBadge = selfDestructEnabled,
              smartLinkSaverEnabled = smartLinkSaverEnabled,
              showNotePills = showNotePills,
              showLockIconOnLockedCards = showLockIconOnLockedCards,
              precomputedPreview = cardPreview,
              precomputedPattern = precomputedPatterns[note.id],
              precomputedTheme = precomputedThemes[note.color],
              onOpenLink = if (selectedIds.isEmpty() && contextualNoteId == null) onOpenLink else null,
              onCopyLink = if (selectedIds.isEmpty() && contextualNoteId == null) onCopyLink else null,
              onBoundsMeasured = { bounds -> itemBounds[note.id] = bounds },
              onClick = {
                if (contextualNoteId != null) {
                  onDismissContextualNote()
                } else if (selectedIds.isNotEmpty()) {
                  onToggleNoteSelection(note.id)
                } else {
                  onNoteClick(note.id)
                }
              },
              onSwipeArchive = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onArchiveNote(note)
              },
              onLongPressSelect = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (selectedIds.isNotEmpty()) {
                  onToggleNoteSelection(note.id)
                } else {
                  onSelectNote(note.id)
                }
              },
              onLongPressDragStart = { initialOffset ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismissContextualNote()
                onClearSelection()
                livePinnedIds = orderedPinnedNotes.map { it.id }
                liveOtherIds = orderedOtherNotes.map { it.id }
                draggingNoteId = note.id
                draggingNoteSnapshot = note
                dragInitialBoundsInRoot = itemBounds[note.id]
                dragTotalDelta = initialOffset
                lastSwappedTargetId = null
                lastSwapTimeMs = 0L
              },
              onLongPressDrag = { totalOffset ->
                handleLiveReorderSwap(draggedId = note.id, isPinnedSection = false, totalOffset = totalOffset)
              },
              onLongPressDragEnd = { commitOrder ->
                if (commitOrder) {
                  val committed = livePinnedIds + liveOtherIds
                  pendingCommittedIds = committed
                  onReorderCustomNotes(committed)
                }
                draggingNoteId = null
                draggingNoteSnapshot = null
                dragInitialBoundsInRoot = null
                dragTotalDelta = Offset.Zero
                lastSwappedTargetId = null
              }
            )
          }
        }
      }

      if (bottomPinnedLinks.isNotEmpty()) {
        itemsIndexed(
          items = bottomPinnedLinks,
          span = { _, _ -> StaggeredGridItemSpan.FullLine },
          key = { _, link -> "pinned_bottom_${link.resolvedId}" },
          contentType = { _, _ -> "pinned_link" }
        ) { _, link ->
          RemotePinnedLinkCard(
            link = link,
            onOpenUrl = onOpenLink,
            onCardClick = onOpenPinnedLinkDetail,
            onDismiss = if (link.allowDelete) onDismissPinnedLink else null
          )
        }
      }
    }

    val activeDragNote = draggingNoteSnapshot
    val activeDragBounds = dragInitialBoundsInRoot
    if (draggingNoteId != null && activeDragNote != null && activeDragBounds != null) {
      FloatingDragNoteCardOverlay(
        activeDragNote = activeDragNote,
        activeDragBounds = activeDragBounds,
        gridContainerTopLeftInRoot = gridContainerTopLeftInRoot,
        dragTotalDelta = dragTotalDelta,
        reduceMotion = reduceMotion,
        moveTickedToBottom = moveTickedToBottom,
        selfDestructEnabled = selfDestructEnabled,
        showNotePills = showNotePills,
        showLockIconOnLockedCards = showLockIconOnLockedCards
      )
    }
  }
}
