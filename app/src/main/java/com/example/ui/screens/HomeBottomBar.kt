package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

@Composable
fun VeilBottomBar(
  @Suppress("UNUSED_PARAMETER") showFloatingPill: Boolean = true,
  isLinksMode: Boolean = false,
  drawingEnabled: Boolean = true,
  @Suppress("UNUSED_PARAMETER") onChecklistClick: () -> Unit = {},
  onDrawClick: () -> Unit,
  onVoiceClick: () -> Unit,
  onCameraClick: () -> Unit = {},
  onCreateNote: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  val latestIsLinksMode by rememberUpdatedState(isLinksMode)
  val latestDrawingEnabled by rememberUpdatedState(drawingEnabled)
  val latestOnCreateNote by rememberUpdatedState(onCreateNote)
  val latestOnVoiceClick by rememberUpdatedState(onVoiceClick)
  val latestOnCameraClick by rememberUpdatedState(onCameraClick)
  val latestOnDrawClick by rememberUpdatedState(onDrawClick)

  val initialSavedDp = remember(context) { HomeFabPositionHelper.loadSavedOffsetDp(context) }
  var savedOffsetXDp by remember { mutableFloatStateOf(initialSavedDp.first) }
  var savedOffsetYDp by remember { mutableFloatStateOf(initialSavedDp.second) }
  var containerWidthPx by remember { mutableIntStateOf(0) }

  val minOffsetXPx = remember(containerWidthPx, density) {
    if (containerWidthPx <= 0) -with(density) { 260.dp.toPx() }
    else {
      val usableSpan = (containerWidthPx - with(density) { (62.dp + 32.dp).toPx() }).coerceAtLeast(0f)
      -usableSpan
    }
  }
  val minOffsetYPx = with(density) { (-200).dp.toPx() }
  val maxOffsetYPx = with(density) { 10.dp.toPx() }

  var isFabPressed by remember { mutableStateOf(false) }
  var isRadialOpen by remember { mutableStateOf(false) }
  var isDragRepositioning by remember { mutableStateOf(false) }
  var hoveredIndex by remember { mutableIntStateOf(-1) }
  var liveDragOffsetPx by remember { mutableStateOf(Offset.Zero) }
  var fabCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

  val targetFabOffsetPx = remember(
    savedOffsetXDp, savedOffsetYDp, isDragRepositioning, liveDragOffsetPx,
    minOffsetXPx, minOffsetYPx, maxOffsetYPx, density
  ) {
    val baseX = with(density) { savedOffsetXDp.dp.toPx() }
    val baseY = with(density) { savedOffsetYDp.dp.toPx() }
    val rawX = if (isDragRepositioning) liveDragOffsetPx.x else baseX
    val rawY = if (isDragRepositioning) liveDragOffsetPx.y else baseY
    IntOffset(
      x = rawX.coerceIn(minOffsetXPx, 0f).roundToInt(),
      y = rawY.coerceIn(minOffsetYPx, maxOffsetYPx).roundToInt()
    )
  }

  val animatedFabOffset by animateIntOffsetAsState(
    targetValue = targetFabOffsetPx,
    animationSpec = spring(
      dampingRatio = if (reduceMotion) Spring.DampingRatioNoBouncy else 0.78f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "fab_position_offset"
  )
  val effectiveFabOffset = if (isDragRepositioning) targetFabOffsetPx else animatedFabOffset

  val fanRightward = remember(targetFabOffsetPx, minOffsetXPx) {
    minOffsetXPx < 0f && targetFabOffsetPx.x < (minOffsetXPx * 0.55f)
  }
  val radialSpecs = remember(drawingEnabled, fanRightward) {
    HomeFabPositionHelper.buildRadialSpecs(drawingEnabled, fanRightward)
  }
  val latestRadialSpecs by rememberUpdatedState(radialSpecs)
  val latestBaseOffsetPx by rememberUpdatedState(
    Offset(targetFabOffsetPx.x.toFloat(), targetFabOffsetPx.y.toFloat())
  )
  val latestMinOffsetXPx by rememberUpdatedState(minOffsetXPx)

  val fabScale by animateFloatAsState(
    targetValue = when {
      isDragRepositioning && !reduceMotion -> 1.10f
      isRadialOpen && !reduceMotion -> 0.90f
      isFabPressed && !reduceMotion -> 0.88f
      else -> 1f
    },
    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
    label = "fab_spring_scale"
  )
  val fabRotation by animateFloatAsState(
    targetValue = if (isRadialOpen && !reduceMotion) 45f else 0f,
    animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
    label = "fab_radial_rotation"
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .onSizeChanged { containerWidthPx = it.width }
      .navigationBarsPadding()
      .padding(start = 16.dp, end = 16.dp, bottom = 26.dp)
  ) {
    radialSpecs.forEachIndexed { index, spec ->
      val isHovered = isRadialOpen && hoveredIndex == index
      val radialDeltaPx = with(density) {
        if (isRadialOpen) {
          IntOffset(
            targetFabOffsetPx.x + spec.offsetXDp.toPx().roundToInt(),
            targetFabOffsetPx.y + spec.offsetYDp.toPx().roundToInt()
          )
        } else {
          targetFabOffsetPx
        }
      }
      val animatedOffset by animateIntOffsetAsState(
        targetValue = radialDeltaPx,
        animationSpec = spring(
          dampingRatio = if (reduceMotion) Spring.DampingRatioNoBouncy else 0.68f,
          stiffness = if (reduceMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow
        ),
        label = "radial_offset_$index"
      )
      val pillScale by animateFloatAsState(
        targetValue = when {
          !isRadialOpen -> 0.35f
          isHovered && !reduceMotion -> 1.16f
          else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMedium),
        label = "radial_scale_$index"
      )
      val pillAlpha by animateFloatAsState(
        targetValue = if (isRadialOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "radial_alpha_$index"
      )

      if (isRadialOpen || pillAlpha > 0.02f) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 6.dp, bottom = 6.dp)
            .offset { animatedOffset }
            .size(50.dp)
            .graphicsLayer {
              scaleX = pillScale
              scaleY = pillScale
              alpha = pillAlpha
            }
            .shadow(
              elevation = if (isHovered) 14.dp else 8.dp,
              shape = CircleShape,
              ambientColor = if (isHovered) colors.fabShadow else colors.bottomBarShadow,
              spotColor = if (isHovered) colors.fabShadow else colors.bottomBarShadow
            )
            .clip(CircleShape)
            .background(if (isHovered) colors.accent else colors.surface)
            .border(
              width = if (isHovered) 1.5.dp else 1.dp,
              color = if (isHovered) colors.accent else colors.hiddenBorder.copy(alpha = if (colors.isDark) 0.45f else 0.28f),
              shape = CircleShape
            )
            .testTag(spec.testTag),
          contentAlignment = Alignment.Center
        ) {
          val iconTint = if (isHovered) colors.onAccent else colors.text
          when (spec.action) {
            RadialQuickAction.VOICE -> VeilIcons.Mic(tint = iconTint, size = 21.dp)
            RadialQuickAction.CAMERA -> VeilIcons.CameraOutline(tint = iconTint, size = 21.dp)
            RadialQuickAction.DRAW -> VeilIcons.Pen(tint = iconTint, size = 21.dp)
          }
        }
      }
    }

    // Draggable floating '+' button: Tap = direct body note, 230ms Hold+Slide = 3 radial pills, 3000ms stationary hold = drag to reposition
    Box(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .offset { effectiveFabOffset }
        .onGloballyPositioned { fabCoords = it }
        .size(62.dp)
        .graphicsLayer {
          scaleX = fabScale
          scaleY = fabScale
        }
        .shadow(
          elevation = if (isDragRepositioning) 22.dp else 16.dp,
          shape = CircleShape,
          ambientColor = colors.fabShadow,
          spotColor = colors.fabShadow
        )
        .clip(CircleShape)
        .background(colors.accent)
        .border(
          width = if (isDragRepositioning) 2.5.dp else 1.25.dp,
          color = if (isDragRepositioning) {
            colors.onAccent.copy(alpha = 0.88f)
          } else {
            Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.44f)
          },
          shape = CircleShape
        )
        .semantics(mergeDescendants = true) {
          role = Role.Button
          contentDescription = if (isLinksMode) "Save new link" else "Create new note"
          semanticsOnClick {
            latestOnCreateNote()
            true
          }
        }
        .pointerInput(Unit) {
          val touchSlop = viewConfiguration.touchSlop
          val radialHoldMs = 230L
          val dragUnlockTotalMs = 3000L
          val hitRadiusPx = with(density) { 44.dp.toPx() }

          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            val downId = down.id
            val pressStartNs = System.nanoTime()
            val fabCenter = Offset(size.width / 2f, size.height / 2f)
            isFabPressed = true
            hoveredIndex = -1

            var liftedEarly = false
            var cancelledBeforeHold = false

            val reachedRadial = withTimeoutOrNull(radialHoldMs) {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == downId }
                if (change == null || !change.pressed || change.changedToUpIgnoreConsumed()) {
                  liftedEarly = true
                  val moved = change?.let { (it.position - down.position).getDistance() } ?: 0f
                  if (change != null && !change.isConsumed && moved <= touchSlop * 1.5f) {
                    change.consume()
                  } else {
                    cancelledBeforeHold = true
                  }
                  break
                }
                if ((change.position - down.position).getDistance() > touchSlop * 1.6f) {
                  cancelledBeforeHold = true
                  break
                }
              }
            } == null

            if (liftedEarly) {
              isFabPressed = false
              if (!cancelledBeforeHold) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestOnCreateNote()
              }
              return@awaitEachGesture
            }
            if (!reachedRadial || cancelledBeforeHold) {
              isFabPressed = false
              return@awaitEachGesture
            }

            if (latestIsLinksMode) {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == downId } ?: break
                if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                  change.consume()
                  break
                }
              }
              isFabPressed = false
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              latestOnCreateNote()
              return@awaitEachGesture
            }

            isRadialOpen = true
            hoveredIndex = -1
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

            val specs = latestRadialSpecs
            val pillCenters = with(density) {
              specs.map { spec -> Offset(fabCenter.x + spec.offsetXDp.toPx(), fabCenter.y + spec.offsetYDp.toPx()) }
            }
            val startBaseOffset = latestBaseOffsetPx
            var enteredDragMode = false
            var fingerMovedAway = false
            var dragAnchorWindow = Offset.Zero
            var lastKnownPos = down.position

            try {
              while (true) {
                val totalElapsedMs = (System.nanoTime() - pressStartNs) / 1_000_000L
                val remainingToDragMs = (dragUnlockTotalMs - totalElapsedMs).coerceAtLeast(0L)
                val event = if (!enteredDragMode && !fingerMovedAway && hoveredIndex < 0 && remainingToDragMs > 0L) {
                  withTimeoutOrNull(remainingToDragMs) {
                    awaitPointerEvent(PointerEventPass.Main)
                  }
                } else {
                  awaitPointerEvent(PointerEventPass.Main)
                }

                if (event == null) {
                  if (!enteredDragMode && !fingerMovedAway && hoveredIndex < 0) {
                    val coords = fabCoords
                    dragAnchorWindow = if (coords != null && coords.isAttached) coords.localToWindow(lastKnownPos) else lastKnownPos
                    enteredDragMode = true
                    isRadialOpen = false
                    isDragRepositioning = true
                    liveDragOffsetPx = startBaseOffset
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  }
                  continue
                }

                val change = event.changes.firstOrNull { it.id == downId } ?: break
                if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                  change.consume()
                  break
                }
                change.consume()
                val p = change.position
                lastKnownPos = p

                if (enteredDragMode) {
                  val coords = fabCoords
                  val currentWin = if (coords != null && coords.isAttached) coords.localToWindow(p) else p
                  val totalDelta = currentWin - dragAnchorWindow
                  liveDragOffsetPx = Offset(
                    x = (startBaseOffset.x + totalDelta.x).coerceIn(latestMinOffsetXPx, 0f),
                    y = (startBaseOffset.y + totalDelta.y).coerceIn(minOffsetYPx, maxOffsetYPx)
                  )
                } else {
                  if ((p - down.position).getDistance() > touchSlop * 1.8f) {
                    fingerMovedAway = true
                  }
                  var bestIdx = -1
                  var bestDist = hitRadiusPx
                  pillCenters.forEachIndexed { idx, center ->
                    val dist = (p - center).getDistance()
                    if (dist <= bestDist) {
                      bestDist = dist
                      bestIdx = idx
                    }
                  }
                  if (bestIdx != hoveredIndex) {
                    hoveredIndex = bestIdx
                    if (bestIdx >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                  val elapsedFromPressMs = (System.nanoTime() - pressStartNs) / 1_000_000L
                  if (!fingerMovedAway && bestIdx < 0 && elapsedFromPressMs >= dragUnlockTotalMs) {
                    val coords = fabCoords
                    dragAnchorWindow = if (coords != null && coords.isAttached) coords.localToWindow(p) else p
                    enteredDragMode = true
                    isRadialOpen = false
                    isDragRepositioning = true
                    liveDragOffsetPx = startBaseOffset
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  }
                }
              }
            } finally {
              val chosenIdx = if (enteredDragMode) -1 else hoveredIndex
              isRadialOpen = false
              isFabPressed = false
              hoveredIndex = -1
              if (enteredDragMode) {
                isDragRepositioning = false
                val savedDp = with(density) {
                  HomeFabPositionHelper.saveOffsetDp(
                    context = context,
                    rawXDp = liveDragOffsetPx.x.toDp().value,
                    rawYDp = liveDragOffsetPx.y.toDp().value
                  )
                }
                savedOffsetXDp = savedDp.first
                savedOffsetYDp = savedDp.second
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              } else if (chosenIdx in specs.indices) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                when (specs[chosenIdx].action) {
                  RadialQuickAction.VOICE -> latestOnVoiceClick()
                  RadialQuickAction.CAMERA -> latestOnCameraClick()
                  RadialQuickAction.DRAW -> if (latestDrawingEnabled) latestOnDrawClick()
                }
              }
            }
          }
        }
        .testTag("fab_create_note"),
      contentAlignment = Alignment.Center
    ) {
      VeilIcons.Plus(
        tint = colors.onAccent,
        size = 28.dp,
        modifier = Modifier.graphicsLayer { rotationZ = fabRotation }
      )
    }
  }
}
