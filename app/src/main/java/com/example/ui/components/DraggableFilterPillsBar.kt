package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

@Composable
fun DraggableFilterPillsBar(
  orderedPills: List<HomeFilterPillItem>,
  persistedOrder: List<String>,
  selectedCategory: NoteSmartCategory,
  selectedLabel: String?,
  onSelectCategory: (NoteSmartCategory) -> Unit,
  onSelectLabel: (String?) -> Unit,
  onReorderPills: (List<String>) -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val scrollState = rememberScrollState()
  val pillBounds = remember { mutableStateMapOf<String, Rect>() }

  var draggingPillId by remember { mutableStateOf<String?>(null) }
  var dragStartSlotLeft by remember { mutableFloatStateOf(0f) }
  var dragTotalDeltaX by remember { mutableFloatStateOf(0f) }
  var lastSwapId by remember { mutableStateOf<String?>(null) }
  var lastSwapTimeMs by remember { mutableLongStateOf(0L) }
  var liveOrderIds by remember { mutableStateOf<List<String>>(emptyList()) }

  val currentIds = remember(orderedPills) { orderedPills.map { it.id } }
  LaunchedEffect(currentIds, draggingPillId) {
    if (draggingPillId == null) {
      liveOrderIds = currentIds
    }
  }

  val displayedPills = remember(orderedPills, liveOrderIds, draggingPillId) {
    if (draggingPillId != null && liveOrderIds.isNotEmpty()) {
      val map = orderedPills.associateBy { it.id }
      liveOrderIds.mapNotNull { map[it] } + orderedPills.filter { it.id !in liveOrderIds }
    } else {
      orderedPills
    }
  }

  val latestOrderedPills by rememberUpdatedState(orderedPills)
  val latestPersistedOrder by rememberUpdatedState(persistedOrder)
  val latestOnReorder by rememberUpdatedState(onReorderPills)
  val hasActiveLabel = !selectedLabel.isNullOrBlank()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .horizontalScroll(scrollState, enabled = draggingPillId == null)
      .padding(horizontal = 16.dp)
      .testTag("smart_category_filter_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    displayedPills.forEach { pill ->
      key(pill.id) {
        val isDragging = draggingPillId == pill.id
        val currentRect = pillBounds[pill.id]
        val active = when (pill) {
          is HomeFilterPillItem.CategoryPill -> !hasActiveLabel && selectedCategory == pill.category
          is HomeFilterPillItem.LabelPill -> selectedLabel?.equals(pill.label, ignoreCase = true) == true
        }

        val shiftAnim = remember(pill.id) { Animatable(0f) }
        var previousLeft by remember(pill.id) { mutableStateOf<Float?>(null) }

        val targetOffsetX = if (isDragging && currentRect != null) {
          (dragStartSlotLeft + dragTotalDeltaX) - currentRect.left
        } else {
          0f
        }
        val liftScale by animateFloatAsState(
          targetValue = if (isDragging) 1.05f else 1f,
          animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
          label = "pill_drag_scale"
        )

        val chipShape = RoundedCornerShape(16.dp)
        val isCategory = pill is HomeFilterPillItem.CategoryPill
        val bgColor = when {
          isCategory && active -> colors.accentContainer
          isCategory -> colors.surface.copy(alpha = 0.85f)
          active -> colors.accentContainer
          else -> colors.accentContainer.copy(alpha = 0.38f)
        }
        val borderColor = when {
          isCategory && active -> colors.accent.copy(alpha = 0.55f)
          isCategory -> colors.hiddenBorder.copy(alpha = 0.35f)
          active -> colors.accent.copy(alpha = 0.65f)
          else -> colors.accent.copy(alpha = 0.24f)
        }
        val tag = when (pill) {
          is HomeFilterPillItem.CategoryPill -> "smart_cat_${pill.category.name.lowercase()}"
          is HomeFilterPillItem.LabelPill -> "smart_label_${pill.label.lowercase().replace(" ", "_")}"
        }

        Box(
          modifier = Modifier
            .zIndex(if (isDragging) 10f else 0f)
            .onGloballyPositioned { coords ->
              val bounds = coords.boundsInParent()
              val prev = previousLeft
              if (!isDragging && prev != null && abs(prev - bounds.left) > 1f) {
                val delta = prev - bounds.left
                previousLeft = bounds.left
                scope.launch {
                  shiftAnim.snapTo(delta)
                  shiftAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                  )
                }
              } else if (!isDragging) {
                previousLeft = bounds.left
              }
              pillBounds[pill.id] = bounds
            }
            .graphicsLayer {
              translationX = if (isDragging) targetOffsetX else shiftAnim.value
              scaleX = liftScale
              scaleY = liftScale
            }
            .then(
              if (isDragging) {
                Modifier.shadow(6.dp, chipShape, ambientColor = colors.shadow, spotColor = colors.shadow)
              } else {
                Modifier
              }
            )
            .height(32.dp)
            .clip(chipShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = chipShape)
            .pointerInput(pill.id) {
              val touchSlop = viewConfiguration.touchSlop
              val holdMs = 250L
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downId = down.id
                val downPos = down.position
                var finishedEarly = false
                val timedOut = withTimeoutOrNull(holdMs) {
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == downId }
                    if (change == null || !change.pressed || change.changedToUpIgnoreConsumed()) {
                      finishedEarly = true
                      if (change != null && !change.isConsumed && (change.position - downPos).getDistance() <= touchSlop) {
                        change.consume()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (pill) {
                          is HomeFilterPillItem.CategoryPill -> onSelectCategory(pill.category)
                          is HomeFilterPillItem.LabelPill -> onSelectLabel(if (active) null else pill.label)
                        }
                      }
                      break
                    }
                    if ((change.position - downPos).getDistance() > touchSlop) {
                      finishedEarly = true
                      break
                    }
                  }
                } == null

                if (!timedOut || finishedEarly) return@awaitEachGesture

                val initBounds = pillBounds[pill.id] ?: return@awaitEachGesture
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                liveOrderIds = latestOrderedPills.map { it.id }
                dragStartSlotLeft = initBounds.left
                dragTotalDeltaX = 0f
                lastSwapId = null
                lastSwapTimeMs = 0L
                draggingPillId = pill.id

                try {
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == downId } ?: break
                    if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                      change.consume()
                      break
                    }
                    val stepDx = change.position.x - change.previousPosition.x
                    change.consume()
                    dragTotalDeltaX += stepDx

                    val draggedCenter = dragStartSlotLeft + initBounds.width * 0.5f + dragTotalDeltaX
                    val nowMs = System.currentTimeMillis()
                    val candidateId = liveOrderIds.firstOrNull { cand ->
                      if (cand == pill.id) return@firstOrNull false
                      val rect = pillBounds[cand] ?: return@firstOrNull false
                      draggedCenter in (rect.left + rect.width * 0.15f)..(rect.right - rect.width * 0.15f)
                    }
                    if (candidateId != null && (candidateId != lastSwapId || nowMs - lastSwapTimeMs >= 160L)) {
                      val fromIdx = liveOrderIds.indexOf(pill.id)
                      val toIdx = liveOrderIds.indexOf(candidateId)
                      if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                        liveOrderIds = liveOrderIds.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                        lastSwapId = candidateId
                        lastSwapTimeMs = nowMs
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                    }
                  }
                } finally {
                  val committed = liveOrderIds.toList()
                  draggingPillId = null
                  dragTotalDeltaX = 0f
                  lastSwapId = null
                  if (committed.isNotEmpty()) {
                    latestOnReorder(mergePersistedPillOrder(latestPersistedOrder, committed))
                  }
                }
              }
            }
            .padding(horizontal = if (isCategory) 12.dp else 11.dp)
            .testTag(tag),
          contentAlignment = Alignment.Center
        ) {
          when (pill) {
            is HomeFilterPillItem.CategoryPill -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Text(
                  text = pill.category.label,
                  style = VeilTextStyles.labelChip.copy(
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                  ),
                  color = if (active) colors.onAccentContainer else colors.text,
                  maxLines = 1
                )
                if (pill.category != NoteSmartCategory.ALL && pill.count > 0) {
                  Text(
                    text = pill.count.toString(),
                    style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp),
                    color = if (active) colors.onAccentContainer else colors.muted,
                    maxLines = 1
                  )
                }
              }
            }
            is HomeFilterPillItem.LabelPill -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                VeilIcons.Tag(
                  tint = if (active) colors.onAccentContainer else colors.accent,
                  size = 12.dp
                )
                Text(
                  text = pill.label,
                  style = VeilTextStyles.labelChip.copy(
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                  ),
                  color = if (active) colors.onAccentContainer else colors.text,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }
    }
  }
}
