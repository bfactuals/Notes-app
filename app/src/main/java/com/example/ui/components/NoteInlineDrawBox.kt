package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Compact inline Draw Box inside interleaved note blocks:
 * - Header bar with clear 36dp Delete button for effortless 1-tap removal.
 * - Bottom-right 40dp x 40dp resize handle above the stroke pointerInput layer in z-order
 *   (and excluded from stroke capture in the bottom-right 44dp corner) so resizing between
 *   140dp and 520dp works smoothly even after drawing strokes.
 */
@Composable
fun ResizableInlineDrawBox(
  strokes: List<DoodleStrokeData>,
  heightDp: Float,
  widthFraction: Float,
  isDrawActive: Boolean,
  isResizeMode: Boolean,
  isEditable: Boolean = true,
  selectedTool: EditorDrawTool,
  selectedColorIndex: Int,
  strokeSizeDp: Float,
  onGestureLockChanged: (Boolean) -> Unit,
  onDrawStart: () -> Unit,
  onEnterDrawMode: () -> Unit,
  onEnterResizeMode: () -> Unit,
  onResize: (newHeightDp: Float, newWidthFraction: Float) -> Unit,
  onAddStroke: (DoodleStrokeData) -> Unit,
  onDeleteDrawBox: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val strokePalette = remember(colors) { colors.drawingPalette() }

  var parentMaxWidthPx by remember { mutableFloatStateOf(1f) }
  var boxSize by remember { mutableStateOf(IntSize.Zero) }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

  var localHeightDp by remember { mutableFloatStateOf(heightDp.coerceIn(140f, 520f)) }
  var localWidthFrac by remember { mutableFloatStateOf(widthFraction.coerceIn(0.45f, 1f)) }
  var isActivelyResizing by remember { mutableStateOf(false) }

  LaunchedEffect(heightDp, widthFraction, isActivelyResizing) {
    if (!isActivelyResizing) {
      localHeightDp = heightDp.coerceIn(140f, 520f)
      localWidthFrac = widthFraction.coerceIn(0.45f, 1f)
    }
  }

  val currentColorIndex = if (selectedTool == EditorDrawTool.ERASER) -1 else selectedColorIndex
  val currentAlpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.38f else 1f
  val currentBrushType = selectedTool.brushTypeId

  val latestColorIndex by rememberUpdatedState(currentColorIndex)
  val latestStrokeSize by rememberUpdatedState(strokeSizeDp)
  val latestAlpha by rememberUpdatedState(currentAlpha)
  val latestBrushType by rememberUpdatedState(currentBrushType)
  val latestParentWidth by rememberUpdatedState(parentMaxWidthPx)
  val latestOnResize by rememberUpdatedState(onResize)
  val latestOnAddStroke by rememberUpdatedState(onAddStroke)
  val latestOnGestureLock by rememberUpdatedState(onGestureLockChanged)
  val latestOnDrawStart by rememberUpdatedState(onDrawStart)
  val latestIsDrawActive by rememberUpdatedState(isDrawActive)
  val latestIsResizeMode by rememberUpdatedState(isResizeMode)

  val blockShape = RoundedCornerShape(16.dp)
  val resizeScale by animateFloatAsState(
    targetValue = if (isActivelyResizing && !reduceMotion) 1.008f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "draw_box_resize_scale"
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .onSizeChanged { parentMaxWidthPx = it.width.coerceAtLeast(1).toFloat() }
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth(localWidthFrac.coerceIn(0.45f, 1f))
        .height(localHeightDp.coerceIn(140f, 520f).dp)
        .graphicsLayer {
          scaleX = resizeScale
          scaleY = resizeScale
        }
        .shadow(
          elevation = if (isResizeMode || isActivelyResizing) 8.dp else 3.dp,
          shape = blockShape,
          ambientColor = colors.shadow,
          spotColor = colors.shadow
        )
        .clip(blockShape)
        .background(colors.surface)
        .then(
          if (isResizeMode || isActivelyResizing) {
            Modifier.border(2.dp, colors.accent, blockShape)
          } else if (isDrawActive) {
            Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.65f), blockShape)
          } else {
            Modifier.border(1.dp, colors.cardBorder, blockShape)
          }
        )
        .onSizeChanged { boxSize = it }
        .pointerInput(isEditable) {
          if (!isEditable) return@pointerInput
          detectTapGestures(
            onLongPress = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onEnterResizeMode()
            },
            onTap = {
              if (!latestIsResizeMode && !latestIsDrawActive) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEnterDrawMode()
              } else {
                latestOnDrawStart()
              }
            }
          )
        }
        .testTag("inline_doodle_block")
    ) {
      // Stroke Canvas layer (below header delete button and below bottom-right resize handle in z-order)
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .padding(8.dp)
          .zIndex(1f)
          .pointerInput(isDrawActive, isResizeMode) {
            if (!isDrawActive || isResizeMode) return@pointerInput
            val cornerExcludePx = with(density) { 44.dp.toPx() }
            val topHeaderExcludePx = with(density) { 42.dp.toPx() }
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
              val inBottomRightCorner =
                down.position.x >= (size.width - cornerExcludePx) &&
                  down.position.y >= (size.height - cornerExcludePx)
              val inTopHeaderBar = down.position.y <= topHeaderExcludePx
              if (inBottomRightCorner || inTopHeaderBar) {
                return@awaitEachGesture
              }

              latestOnDrawStart()
              latestOnGestureLock(true)
              val startX = with(density) { down.position.x.coerceAtLeast(0f).toDp().value }
              val startY = with(density) { down.position.y.coerceAtLeast(0f).toDp().value }
              val pts = mutableListOf(startX to startY)
              activePoints = pts.toList()
              down.consume()

              try {
                while (true) {
                  val event = awaitPointerEvent(pass = PointerEventPass.Main)
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  if (!change.pressed) {
                    change.consume()
                    break
                  }
                  change.consume()
                  val cx = with(density) { change.position.x.coerceAtLeast(0f).toDp().value }
                  val cy = with(density) { change.position.y.coerceAtLeast(0f).toDp().value }
                  pts.add(cx to cy)
                  activePoints = pts.toList()
                }
              } finally {
                if (pts.isNotEmpty()) {
                  latestOnAddStroke(
                    DoodleStrokeData(
                      points = pts.toList(),
                      colorIndex = latestColorIndex,
                      widthDp = latestStrokeSize,
                      alpha = latestAlpha,
                      brushType = latestBrushType,
                      isAbsoluteDp = true
                    )
                  )
                }
                activePoints = emptyList()
                latestOnGestureLock(false)
              }
            }
          }
      ) {
        drawNormalizedStrokes(strokes, strokePalette, colors.surface)
        if (activePoints.isNotEmpty()) {
          val s = DoodleStrokeData(
            points = activePoints,
            colorIndex = currentColorIndex,
            widthDp = strokeSizeDp,
            alpha = currentAlpha,
            brushType = currentBrushType,
            isAbsoluteDp = true
          )
          drawNormalizedStrokes(listOf(s), strokePalette, colors.surface)
        }
      }

      if (strokes.isEmpty() && activePoints.isEmpty() && !isResizeMode) {
        Text(
          text = if (isDrawActive) "Sketch here" else "Tap to sketch · Drag corner to resize",
          style = VeilTextStyles.meta,
          color = colors.muted.copy(alpha = 0.6f),
          modifier = Modifier
            .align(Alignment.Center)
            .zIndex(2f)
        )
      }

      // Header bar with status pill and clear 36dp Delete button (always above canvas)
      if (isEditable) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .zIndex(8f)
            .padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (isDrawActive) colors.accentContainer else colors.bg.copy(alpha = 0.78f))
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                if (!isDrawActive) onEnterDrawMode() else latestOnDrawStart()
              }
              .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            VeilIcons.Pen(
              tint = if (isDrawActive) colors.onAccentContainer else colors.muted,
              size = 12.dp
            )
            Text(
              text = if (isDrawActive) "Sketching" else "Draw",
              style = VeilTextStyles.meta.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
              color = if (isDrawActive) colors.onAccentContainer else colors.muted
            )
          }

          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(colors.bg.copy(alpha = 0.92f))
              .border(1.dp, colors.cardBorder, CircleShape)
              .tactilePress(scaleDown = 0.88f, hapticOnClick = true, role = Role.Button, onClick = onDeleteDrawBox)
              .semantics { contentDescription = "Delete drawing box" }
              .testTag("delete_inline_draw_box_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Trash(tint = colors.doodlePink, size = 17.dp)
          }
        }
      }

      // Optional bottom center resize bar in resize mode
      if (isResizeMode && isEditable) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .zIndex(9f)
            .padding(bottom = 2.dp)
            .size(width = 84.dp, height = 36.dp)
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                down.consume()
                isActivelyResizing = true
                latestOnGestureLock(true)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                try {
                  while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val deltaY = change.positionChange().y
                    if (deltaY != 0f) {
                      val deltaDp = with(density) { deltaY.toDp().value }
                      localHeightDp = (localHeightDp + deltaDp).coerceIn(140f, 520f)
                      latestOnResize(localHeightDp, localWidthFrac)
                    }
                  }
                } finally {
                  isActivelyResizing = false
                  latestOnGestureLock(false)
                }
              }
            }
            .testTag("doodle_bottom_resize_handle"),
          contentAlignment = Alignment.Center
        ) {
          Box(
            modifier = Modifier
              .size(width = 42.dp, height = 5.dp)
              .clip(CircleShape)
              .background(colors.accent)
          )
        }
      }

      // Bottom-right 40dp x 40dp resize handle strictly above drawing stroke layer in z-order
      if (isEditable) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .zIndex(10f)
            .size(40.dp)
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                down.consume()
                isActivelyResizing = true
                latestOnGestureLock(true)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                try {
                  while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val delta = change.positionChange()
                    if (delta != Offset.Zero) {
                      val deltaHDp = with(density) { delta.y.toDp().value }
                      val deltaWFrac = delta.x / latestParentWidth.coerceAtLeast(1f)
                      localHeightDp = (localHeightDp + deltaHDp).coerceIn(140f, 520f)
                      localWidthFrac = (localWidthFrac + deltaWFrac).coerceIn(0.45f, 1f)
                      latestOnResize(localHeightDp, localWidthFrac)
                    }
                  }
                } finally {
                  isActivelyResizing = false
                  latestOnGestureLock(false)
                }
              }
            }
            .semantics { contentDescription = "Resize drawing box" }
            .testTag("doodle_corner_resize_handle"),
          contentAlignment = Alignment.BottomEnd
        ) {
          Box(
            modifier = Modifier
              .padding(8.dp)
              .size(18.dp)
              .clip(RoundedCornerShape(5.dp))
              .background(colors.accentSoft)
              .border(1.8.dp, colors.accent, RoundedCornerShape(5.dp))
          )
        }
      }
    }
  }
}
