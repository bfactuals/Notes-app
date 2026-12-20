package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.onLongClick as semanticsOnLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.NoteEntity
import com.example.ui.components.HomeCardPreviewData
import com.example.ui.components.NoteBackgroundPatternOverlay
import com.example.ui.components.NotePreviewCache
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sign

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HiddenNoteCard(
  note: NoteEntity,
  isSelected: Boolean,
  isListView: Boolean = false,
  moveTickedToBottom: Boolean,
  showSelfDestructBadge: Boolean,
  smartLinkSaverEnabled: Boolean = true,
  showNotePills: Boolean = true,
  showLockIconOnLockedCards: Boolean = false,
  precomputedPreview: HomeCardPreviewData? = null,
  precomputedPattern: String? = null,
  onOpenLink: ((String) -> Unit)? = null,
  onCopyLink: ((String) -> Unit)? = null,
  onClick: () -> Unit,
  onLongClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && !reduceMotion) 0.98f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "hidden_card_press_scale"
  )
  val cardShape = RoundedCornerShape(16.dp)
  val bgPattern = precomputedPattern ?: remember(note.id, note.updatedAt) {
    NotePreviewCache.getOrDecodeExtras(note.id, note.updatedAt, note.checklistJson).backgroundPattern
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(cardShape)
      .background(colors.accentSoft)
      .border(
        width = if (isSelected) 2.dp else 1.dp,
        color = if (isSelected) colors.accent else colors.hiddenBorder,
        shape = cardShape
      )
      .combinedClickable(
        interactionSource = interactionSource,
        indication = ripple(),
        onClick = onClick,
        onLongClick = onLongClick
      )
      .testTag("hidden_note_card_${note.id}")
  ) {
    NoteBackgroundPatternOverlay(
      pattern = bgPattern,
      tint = colors.text,
      alphaScale = 0.85f,
      modifier = Modifier.matchParentSize()
    )
    Box(modifier = Modifier.padding(14.dp)) {
      NoteCardContent(
        note = note,
        isHiddenStyle = true,
        isListView = isListView,
        moveTickedToBottom = moveTickedToBottom,
        showSelfDestructBadge = showSelfDestructBadge,
        smartLinkSaverEnabled = smartLinkSaverEnabled,
        showNotePills = showNotePills,
        showLockIconOnLockedCards = showLockIconOnLockedCards,
        precomputedPreview = precomputedPreview,
        onOpenLink = onOpenLink,
        onCopyLink = onCopyLink
      )
    }
  }
}

@Composable
fun InteractiveHomeNoteCard(
  note: NoteEntity,
  isSelected: Boolean,
  isListView: Boolean = false,
  isContextHighlighted: Boolean = false,
  isDragging: Boolean,
  swipeEnabled: Boolean,
  canStartDrag: Boolean,
  moveTickedToBottom: Boolean,
  showSelfDestructBadge: Boolean,
  smartLinkSaverEnabled: Boolean = true,
  showNotePills: Boolean = true,
  showLockIconOnLockedCards: Boolean = false,
  precomputedPreview: HomeCardPreviewData? = null,
  precomputedPattern: String? = null,
  precomputedTheme: HomeCardThemeColors? = null,
  onOpenLink: ((String) -> Unit)? = null,
  onCopyLink: ((String) -> Unit)? = null,
  onBoundsMeasured: (Rect) -> Unit,
  onClick: () -> Unit,
  onSwipeArchive: () -> Unit,
  onLongPressSelect: () -> Unit,
  onLongPressDragStart: (initialOffset: Offset) -> Unit,
  onLongPressDrag: (totalOffset: Offset) -> Unit,
  onLongPressDragEnd: (commitOrder: Boolean) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val cardShape = RoundedCornerShape(16.dp)

  val latestSwipeEnabled by rememberUpdatedState(swipeEnabled)
  val latestCanStartDrag by rememberUpdatedState(canStartDrag)
  val latestOnClick by rememberUpdatedState(onClick)
  val latestOnSwipeArchive by rememberUpdatedState(onSwipeArchive)
  val latestOnLongPressSelect by rememberUpdatedState(onLongPressSelect)
  val latestOnDragStart by rememberUpdatedState(onLongPressDragStart)
  val latestOnDrag by rememberUpdatedState(onLongPressDrag)
  val latestOnDragEnd by rememberUpdatedState(onLongPressDragEnd)

  var nodeCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var cardWidthPx by remember { mutableFloatStateOf(1f) }
  val swipeOffsetX = remember(note.id) { Animatable(0f) }

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  var showPressScale by remember { mutableStateOf(false) }
  LaunchedEffect(isPressed) {
    if (isPressed) {
      delay(50L)
      showPressScale = true
    } else {
      showPressScale = false
    }
  }
  val pressScale by animateFloatAsState(
    targetValue = if (showPressScale && !isDragging && !reduceMotion) 0.982f else 1f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
    label = "card_press_scale"
  )

  val cardBg = precomputedTheme?.cardBg ?: colors.noteCardColor(note.color)
  val lightCardBorder = precomputedTheme?.cardBorder ?: colors.noteCardBorderColor(note.color)
  val cardInk = precomputedTheme?.cardInk ?: colors.noteOnSurfaceColor(note.color)
  val isDefaultPlainCard = precomputedTheme?.isDefaultPlainCard
    ?: (note.color.isBlank() || note.color.equals("plain", ignoreCase = true) || note.color.equals("white", ignoreCase = true))
  val bgPattern = precomputedPattern ?: remember(note.id, note.updatedAt) {
    NotePreviewCache.getOrDecodeExtras(note.id, note.updatedAt, note.checklistJson).backgroundPattern
  }

  val currentSwipePx = if (swipeEnabled) swipeOffsetX.value else 0f
  val isSwiping = swipeEnabled && abs(currentSwipePx) > 1f
  val swipeProgress = (abs(currentSwipePx) / (cardWidthPx.coerceAtLeast(1f) * 0.52f)).coerceIn(0f, 1.2f)
  val isPastArchiveThreshold = swipeProgress >= 1f
  LaunchedEffect(isPastArchiveThreshold, isSwiping) {
    if (isSwiping && isPastArchiveThreshold) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  Box(modifier = Modifier.fillMaxWidth()) {
    // Archive reveal layer rendered ONLY when an intentional horizontal swipe is active
    if (isSwiping && swipeEnabled) {
      val align = if (currentSwipePx < 0f) Alignment.CenterEnd else Alignment.CenterStart
      val iconScale by animateFloatAsState(
        targetValue = if (isPastArchiveThreshold) 1.15f else 0.88f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "swipe_archive_icon_scale"
      )
      Box(
        modifier = Modifier
          .matchParentSize()
          .clip(cardShape)
          .background(colors.accentContainer)
          .padding(horizontal = 20.dp),
        contentAlignment = align
      ) {
        Box(
          modifier = Modifier.graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
          }
        ) {
          VeilIcons.Archive(tint = colors.onAccentContainer, size = 22.dp)
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .onGloballyPositioned { coords ->
          nodeCoords = coords
          cardWidthPx = coords.size.width.toFloat().coerceAtLeast(1f)
          if (!isDragging) {
            onBoundsMeasured(coords.boundsInRoot())
          }
        }
        .graphicsLayer {
          translationX = currentSwipePx
          scaleX = pressScale
          scaleY = pressScale
        }
        .then(
          if (isDragging) {
            Modifier
              .clip(cardShape)
              .background(colors.accentSoft.copy(alpha = 0.28f))
              .border(1.5.dp, colors.accent.copy(alpha = 0.4f), cardShape)
          } else {
            val highlightBorder = isSelected || isContextHighlighted
            val darkDefaultCardBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            Modifier
              .shadow(
                elevation = if (colors.isDark) 2.dp else 1.5.dp,
                shape = cardShape,
                ambientColor = colors.shadow,
                spotColor = colors.shadow
              )
              .clip(cardShape)
              .background(cardBg)
              .then(
                when {
                  highlightBorder -> Modifier.border(2.dp, colors.accent, cardShape)
                  !colors.isDark -> Modifier.border(1.dp, lightCardBorder, cardShape)
                  isDefaultPlainCard || colors.isOled -> Modifier.border(1.dp, darkDefaultCardBorder, cardShape)
                  else -> Modifier
                }
              )
              .indication(interactionSource, ripple())
          }
        )
        .semantics {
          semanticsOnClick {
            latestOnClick()
            true
          }
          semanticsOnLongClick {
            latestOnLongPressSelect()
            true
          }
        }
        .pointerInput(note.id) {
          val touchSlop = viewConfiguration.touchSlop
          val horizontalLockSlop = maxOf(touchSlop * 2.0f, 24.dp.toPx())
          val flingVelocityThresholdPx = 1050.dp.toPx()
          val longPressMs = viewConfiguration.longPressTimeoutMillis.coerceIn(360L, 450L)
          val dragStartThreshold = maxOf(touchSlop * 1.25f, 16.dp.toPx())

          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            val downId = down.id
            val downLocal = down.position
            val downRoot = nodeCoords?.takeIf { it.isAttached }?.localToRoot(downLocal) ?: downLocal
            val press = PressInteraction.Press(downLocal)
            interactionSource.tryEmit(press)

            var finishedBeforeLongPress = false
            var enteredHorizontalSwipe = false
            var initialSwipeDx = 0f

            val timedOut = withTimeoutOrNull(longPressMs) {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == downId }
                if (change == null || !change.pressed || change.changedToUpIgnoreConsumed()) {
                  finishedBeforeLongPress = true
                  val upRoot = change?.let {
                    nodeCoords?.takeIf { c -> c.isAttached }?.localToRoot(it.position)
                  } ?: downRoot
                  val movedDist = (upRoot - downRoot).getDistance()
                  if (change != null && !change.isConsumed && movedDist <= touchSlop) {
                    interactionSource.tryEmit(PressInteraction.Release(press))
                    change.consume()
                    latestOnClick()
                  } else {
                    interactionSource.tryEmit(PressInteraction.Cancel(press))
                  }
                  break
                }
                if (change.isConsumed) {
                  finishedBeforeLongPress = true
                  interactionSource.tryEmit(PressInteraction.Cancel(press))
                  break
                }
                val curRoot = nodeCoords?.takeIf { it.isAttached }?.localToRoot(change.position) ?: change.position
                val delta = curRoot - downRoot
                val absX = abs(delta.x)
                val absY = abs(delta.y)

                // Strict vertical-first bailout: immediately yield to vertical scrolling
                if (absY > touchSlop * 0.55f && absY >= absX * 0.35f) {
                  finishedBeforeLongPress = true
                  interactionSource.tryEmit(PressInteraction.Cancel(press))
                  break
                }

                // Strict horizontal axis lock only when swipeEnabled is ON
                if (latestSwipeEnabled && absX > maxOf(horizontalLockSlop, 32.dp.toPx()) && absX > absY * 3.5f) {
                  enteredHorizontalSwipe = true
                  initialSwipeDx = delta.x
                  finishedBeforeLongPress = true
                  interactionSource.tryEmit(PressInteraction.Cancel(press))
                  change.consume()
                  break
                }
              }
            } == null

            if (enteredHorizontalSwipe) {
              val velocityTracker = VelocityTracker()
              velocityTracker.addPosition(System.currentTimeMillis(), Offset(initialSwipeDx, 0f))
              var latestDx = initialSwipeDx
              scope.launch { swipeOffsetX.snapTo(initialSwipeDx) }

              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == downId } ?: break
                if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                  change.consume()
                  break
                }
                change.consume()
                val curRoot = nodeCoords?.takeIf { it.isAttached }?.localToRoot(change.position) ?: continue
                latestDx = curRoot.x - downRoot.x
                velocityTracker.addPosition(change.uptimeMillis, Offset(latestDx, 0f))
                scope.launch { swipeOffsetX.snapTo(latestDx) }
              }

              val vx = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
              val w = cardWidthPx.coerceAtLeast(1f)
              val crossedDistance = abs(latestDx) >= w * 0.52f
              val crossedFling = abs(latestDx) >= w * 0.34f &&
                abs(vx) >= flingVelocityThresholdPx &&
                sign(vx) == sign(latestDx)

              if (crossedDistance || crossedFling) {
                val exitDir = if (latestDx >= 0f) 1f else -1f
                scope.launch {
                  swipeOffsetX.animateTo(
                    targetValue = exitDir * w,
                    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 160)
                  )
                  latestOnSwipeArchive()
                  swipeOffsetX.snapTo(0f)
                }
              } else {
                scope.launch {
                  swipeOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                      dampingRatio = Spring.DampingRatioMediumBouncy,
                      stiffness = Spring.StiffnessMedium
                    )
                  )
                }
              }
              return@awaitEachGesture
            }

            if (!timedOut || finishedBeforeLongPress) {
              return@awaitEachGesture
            }

            interactionSource.tryEmit(PressInteraction.Cancel(press))
            latestOnLongPressSelect()

            var dragStarted = false
            try {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == downId } ?: break
                if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                  change.consume()
                  break
                }
                change.consume()
                val curRoot = nodeCoords?.takeIf { it.isAttached }?.localToRoot(change.position) ?: continue
                val totalOffset = curRoot - downRoot
                if (!dragStarted && totalOffset.getDistance() > dragStartThreshold && latestCanStartDrag) {
                  dragStarted = true
                  latestOnDragStart(totalOffset)
                } else if (dragStarted) {
                  latestOnDrag(totalOffset)
                }
              }
            } finally {
              if (dragStarted) {
                latestOnDragEnd(true)
              }
            }
          }
        }
        .testTag("note_card_${note.id}")
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = if (isDragging) 0f else 1f }
      ) {
        NoteBackgroundPatternOverlay(
          pattern = bgPattern,
          tint = cardInk,
          alphaScale = 0.9f,
          modifier = Modifier.matchParentSize()
        )
        Box(modifier = Modifier.padding(14.dp)) {
          NoteCardContent(
            note = note,
            isHiddenStyle = false,
            isListView = isListView,
            moveTickedToBottom = moveTickedToBottom,
            showSelfDestructBadge = showSelfDestructBadge,
            smartLinkSaverEnabled = smartLinkSaverEnabled,
            showNotePills = showNotePills,
            showLockIconOnLockedCards = showLockIconOnLockedCards,
            precomputedPreview = precomputedPreview,
            precomputedTheme = precomputedTheme,
            onOpenLink = onOpenLink,
            onCopyLink = onCopyLink
          )
        }
      }
    }
  }
}
