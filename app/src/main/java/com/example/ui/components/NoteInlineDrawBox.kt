package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Clean inline Draw Box inside interleaved note blocks:
 * - Zero edge dead zones in Edit mode: Canvas fills 100% of box bounds with 0f..1f mapping.
 * - Top-level sibling 44dp bottom-right resize handle (zIndex 10f) using root-space deltas so
 *   smooth dragging (120dp–520dp) never fights its own layout shift and persists cleanly.
 * - Frameless toggle lets drawings blend directly onto the note background like a greeting card.
 * - Supports iOS Draw & Hold (~450ms) shape snapping with 2.5s '↩ Freehand' revert,
 *   Solid/Dashed/Glow styles, and Birthday/New Year vector stamps.
 */
@Composable
fun ResizableInlineDrawBox(
  strokes: List<DoodleStrokeData>,
  heightDp: Float,
  widthFraction: Float,
  sourceAspectRatio: Float = 0f,
  isFrameless: Boolean = false,
  isDrawActive: Boolean,
  isResizeMode: Boolean,
  isSelected: Boolean = false,
  isEditable: Boolean = true,
  surfaceBgColor: Color = VeilThemeTokens.colors.surface,
  selectedTool: EditorDrawTool,
  selectedStrokeStyle: EditorStrokeStyle = EditorStrokeStyle.SOLID,
  selectedColorIndex: Int,
  customColorArgb: Int = 0,
  strokeSizeDp: Float,
  activeStamp: DrawingStampType? = null,
  stampSizeNorm: Float = 0.18f,
  onGestureLockChanged: (Boolean) -> Unit,
  onDrawStart: () -> Unit,
  onSelectBlock: () -> Unit = {},
  onOpenMenu: () -> Unit = {},
  onEnterDrawMode: () -> Unit,
  onEnterResizeMode: () -> Unit,
  onResize: (newHeightDp: Float, newWidthFraction: Float) -> Unit,
  onResizeEnd: () -> Unit = {},
  onAddStroke: (DoodleStrokeData) -> Unit,
  onReplaceLastStroke: (DoodleStrokeData) -> Unit = {},
  onUpdateStrokeAt: (Int, DoodleStrokeData) -> Unit = { _, _ -> },
  onDeleteStrokeAt: (Int) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val strokePalette = remember(colors) { colors.drawingPalette() }

  var parentMaxWidthPx by remember { mutableFloatStateOf(1f) }
  var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
  var fillPreviewStroke by remember { mutableStateOf<DoodleStrokeData?>(null) }
  var previewStamp by remember { mutableStateOf<DoodleStrokeData?>(null) }
  var selectedStampIndex by remember { mutableStateOf<Int?>(null) }
  var inferredAspectRatio by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(strokes.size, isDrawActive) {
    val idx = selectedStampIndex
    if (!isDrawActive || (idx != null && (idx !in strokes.indices || strokes[idx].stampType.isEmpty()))) {
      selectedStampIndex = null
    }
  }

  var revertRawStroke by remember { mutableStateOf<DoodleStrokeData?>(null) }
  var lastSnappedShape by remember { mutableStateOf<RecognizedShape?>(null) }
  var revertToken by remember { mutableIntStateOf(0) }
  LaunchedEffect(revertToken) {
    if (revertRawStroke != null) {
      delay(2000L)
      revertRawStroke = null
      lastSnappedShape = null
    }
  }

  var localHeightDp by remember { mutableFloatStateOf(heightDp.coerceIn(120f, 520f)) }
  var localWidthFrac by remember { mutableFloatStateOf(widthFraction.coerceIn(0.45f, 1f)) }
  var isActivelyResizing by remember { mutableStateOf(false) }

  LaunchedEffect(heightDp, widthFraction, isActivelyResizing) {
    if (!isActivelyResizing) {
      localHeightDp = heightDp.coerceIn(120f, 520f)
      localWidthFrac = widthFraction.coerceIn(0.45f, 1f)
    }
  }

  val isDarkCanvas = surfaceBgColor.luminance() < 0.45f
  val currentColorIndex = if (selectedTool == EditorDrawTool.ERASER) -1 else selectedColorIndex
  val currentCustomArgb = if (selectedTool == EditorDrawTool.ERASER) 0 else customColorArgb
  val currentAlpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.38f else 1f
  val currentBrushType = selectedTool.brushTypeId
  val currentStyleId = if (selectedTool == EditorDrawTool.ERASER) 0 else selectedStrokeStyle.id

  val latestColorIndex by rememberUpdatedState(currentColorIndex)
  val latestCustomArgb by rememberUpdatedState(currentCustomArgb)
  val latestStrokeSize by rememberUpdatedState(strokeSizeDp)
  val latestAlpha by rememberUpdatedState(currentAlpha)
  val latestBrushType by rememberUpdatedState(currentBrushType)
  val latestStyleId by rememberUpdatedState(currentStyleId)
  val latestActiveStamp by rememberUpdatedState(activeStamp)
  val latestStampSize by rememberUpdatedState(stampSizeNorm)
  val latestParentWidth by rememberUpdatedState(parentMaxWidthPx)
  val latestOnResize by rememberUpdatedState(onResize)
  val latestOnResizeEnd by rememberUpdatedState(onResizeEnd)
  val latestOnAddStroke by rememberUpdatedState(onAddStroke)
  val latestOnUpdateStrokeAt by rememberUpdatedState(onUpdateStrokeAt)
  val latestOnDeleteStrokeAt by rememberUpdatedState(onDeleteStrokeAt)
  val latestStrokes by rememberUpdatedState(strokes)
  val latestOnGestureLock by rememberUpdatedState(onGestureLockChanged)
  val latestOnDrawStart by rememberUpdatedState(onDrawStart)
  val latestIsDrawActive by rememberUpdatedState(isDrawActive)
  val latestIsResizeMode by rememberUpdatedState(isResizeMode)
  val latestHasStrokes by rememberUpdatedState(strokes.isNotEmpty())
  val latestOnSelectBlock by rememberUpdatedState(onSelectBlock)
  val latestOnEnterDrawMode by rememberUpdatedState(onEnterDrawMode)
  val holdStillRadiusPx = with(density) { 10.dp.toPx() }
  val magneticSnapRadiusPx = with(density) { 16.dp.toPx() }
  val refWidthPx = with(density) { 320.dp.toPx() }.coerceAtLeast(1f)

  val blockShape = RoundedCornerShape(16.dp)
  val showFramelessClean = isFrameless && !isDrawActive && !isResizeMode && !isSelected && !isActivelyResizing
  val resizeScale by animateFloatAsState(
    targetValue = if (isActivelyResizing && !reduceMotion) 1.006f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "draw_box_resize_scale"
  )

  val effectiveAspectRatio = remember(sourceAspectRatio, inferredAspectRatio) {
    when {
      sourceAspectRatio > 0.05f -> sourceAspectRatio
      inferredAspectRatio > 0.05f -> inferredAspectRatio
      else -> 0f
    }
  }
  val latestEffectiveAspect by rememberUpdatedState(effectiveAspectRatio)

  /**
   * Lossless uniform Fit scaling centered inside the box so resizing NEVER crops,
   * rasterizes, or distorts vector strokes—during or after resize.
   */
  fun fittedCanvasRect(w: Float, h: Float, aspect: Float): Triple<Float, Float, Pair<Float, Float>> {
    if (aspect <= 0.05f || w <= 0f || h <= 0f) {
      return Triple(0f, 0f, w to h)
    }
    val boxAspect = w / h
    val drawW: Float
    val drawH: Float
    if (aspect > boxAspect) {
      drawW = w
      drawH = w / aspect
    } else {
      drawH = h
      drawW = h * aspect
    }
    return Triple((w - drawW) * 0.5f, (h - drawH) * 0.5f, drawW to drawH)
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .onSizeChanged { parentMaxWidthPx = it.width.coerceAtLeast(1).toFloat() }
  ) {
    // Outer drawing container holding the clipped canvas box AND top-level sibling controls
    Box(
      modifier = Modifier
        .fillMaxWidth(localWidthFrac.coerceIn(0.45f, 1f))
        .height(localHeightDp.coerceIn(120f, 520f).dp)
        .graphicsLayer {
          scaleX = resizeScale
          scaleY = resizeScale
        }
        .testTag("inline_doodle_block")
    ) {
      // Visual surface & drawing canvas
      Box(
        modifier = Modifier
          .fillMaxSize()
          .then(
            if (showFramelessClean) Modifier
            else Modifier.shadow(
              elevation = if (isResizeMode || isActivelyResizing) 6.dp else 2.dp,
              shape = blockShape,
              ambientColor = colors.shadow,
              spotColor = colors.shadow
            )
          )
          .clip(blockShape)
          .background(if (showFramelessClean) Color.Transparent else surfaceBgColor)
          .then(
            when {
              isResizeMode || isActivelyResizing -> Modifier.border(2.dp, colors.accent, blockShape)
              isDrawActive -> Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.72f), blockShape)
              isSelected -> Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.55f), blockShape)
              showFramelessClean -> Modifier
              else -> Modifier.border(1.dp, colors.cardBorder.copy(alpha = 0.65f), blockShape)
            }
          )
          .pointerInput(isEditable, isDrawActive) {
            if (!isEditable || isDrawActive) return@pointerInput
            detectTapGestures(
              onDoubleTap = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestOnEnterDrawMode()
              },
              onLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEnterResizeMode()
              },
              onTap = {
                if (!latestIsResizeMode && !latestIsDrawActive) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (!latestHasStrokes) latestOnEnterDrawMode() else latestOnSelectBlock()
                }
              }
            )
          }
      ) {
        val stampDeleteRed = androidx.compose.material3.MaterialTheme.colorScheme.error
        // Full-bleed 100% bounds Canvas (zero edge dead zones in Edit mode!)
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .zIndex(1f)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .pointerInput(isDrawActive, isResizeMode) {
              if (!isDrawActive || isResizeMode) return@pointerInput
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
                val boxW = size.width.coerceAtLeast(1).toFloat()
                val boxH = size.height.coerceAtLeast(1).toFloat()
                if (inferredAspectRatio <= 0.05f && sourceAspectRatio <= 0.05f && boxW > 0f && boxH > 0f) {
                  inferredAspectRatio = boxW / boxH
                }
                val (fitOx, fitOy, fitDims) = fittedCanvasRect(boxW, boxH, latestEffectiveAspect)
                val w = fitDims.first.coerceAtLeast(1f)
                val h = fitDims.second.coerceAtLeast(1f)
                fun localToFit(pos: Offset): Offset = Offset(pos.x - fitOx, pos.y - fitOy)

                latestOnDrawStart()
                latestOnGestureLock(true)
                down.consume()

                val minStampRadPx = 14f
                val handleHitPx = with(density) { 26.dp.toPx() }
                val stampHitPadPx = with(density) { 10.dp.toPx() }

                // 1. Transform or delete currently selected stamp (× badge, rotate knob, or 1/2-finger move/rotate/scale)
                val downFit = localToFit(down.position)
                val selIdx = selectedStampIndex?.takeIf { it in latestStrokes.indices && latestStrokes[it].stampType.isNotEmpty() }
                if (selIdx != null) {
                  val selStroke = latestStrokes[selIdx]
                  val (c, rad, initRot) = DrawingStampOverlayHelper.stampCenterAndRadius(
                    selStroke, w, h, minStampRadPx
                  )
                  val delPos = DrawingStampOverlayHelper.stampDeleteHandlePos(
                    c, rad, initRot, with(density) { 10.dp.toPx() }
                  )
                  val handlePos = DrawingStampOverlayHelper.stampRotateHandlePos(
                    c, rad, initRot, with(density) { 24.dp.toPx() }
                  )
                  val hitDel = hypot((downFit.x - delPos.x).toDouble(), (downFit.y - delPos.y).toDouble()).toFloat() <= handleHitPx
                  val hitHandle = hypot((downFit.x - handlePos.x).toDouble(), (downFit.y - handlePos.y).toDouble()).toFloat() <= handleHitPx
                  val hitBody = hypot((downFit.x - c.x).toDouble(), (downFit.y - c.y).toDouble()).toFloat() <= rad * 1.18f + stampHitPadPx

                  if (hitDel) {
                    try {
                      while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                      }
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      selectedStampIndex = null
                      latestOnDeleteStrokeAt(selIdx)
                    } finally {
                      latestOnGestureLock(false)
                    }
                    return@awaitEachGesture
                  }

                  if (hitHandle) {
                    val sn = selStroke.points.getOrNull(1)?.first ?: 0.18f
                    try {
                      while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        val curFit = localToFit(change.position)
                        val rotDeg = (atan2((curFit.y - c.y).toDouble(), (curFit.x - c.x).toDouble()) * 180.0 / PI).toFloat() + 90f
                        latestOnUpdateStrokeAt(selIdx, selStroke.copy(points = listOf(selStroke.points.first(), sn to rotDeg)))
                      }
                    } finally {
                      latestOnGestureLock(false)
                    }
                    return@awaitEachGesture
                  }

                  if (hitBody) {
                    var cx = selStroke.points.first().first
                    var cy = selStroke.points.first().second
                    var sn = selStroke.points.getOrNull(1)?.first ?: 0.18f
                    var rot = initRot
                    var prev = down.position
                    try {
                      while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                          event.changes.forEach { it.consume() }
                          break
                        }
                        if (pressed.size >= 2) {
                          rot += event.calculateRotation()
                          sn = (sn * event.calculateZoom()).coerceIn(0.10f, 0.44f)
                          val pan = event.calculatePan()
                          cx = (cx + pan.x / w).coerceIn(0.05f, 0.95f)
                          cy = (cy + pan.y / h).coerceIn(0.05f, 0.95f)
                          latestOnUpdateStrokeAt(selIdx, selStroke.copy(points = listOf(cx to cy, sn to rot)))
                          event.changes.forEach { it.consume() }
                        } else {
                          val change = event.changes.firstOrNull { it.id == down.id } ?: break
                          change.consume()
                          cx = (cx + (change.position.x - prev.x) / w).coerceIn(0.05f, 0.95f)
                          cy = (cy + (change.position.y - prev.y) / h).coerceIn(0.05f, 0.95f)
                          prev = change.position
                          latestOnUpdateStrokeAt(selIdx, selStroke.copy(points = listOf(cx to cy, sn to rot)))
                        }
                      }
                    } finally {
                      latestOnGestureLock(false)
                    }
                    return@awaitEachGesture
                  }
                }

                // 2. Check existing stamps BEFORE placing a new stamp (prevents duplicate spawn on tap/drag!)
                val stamp = latestActiveStamp
                if (stamp != null) {
                  val hitExistingIdx = DrawingStampOverlayHelper.findHitStampIndex(
                    downCanvas = downFit,
                    strokes = latestStrokes,
                    widthPx = w,
                    heightPx = h,
                    minRadiusPx = minStampRadPx,
                    hitPadPx = stampHitPadPx
                  )
                  if (hitExistingIdx != null) {
                    selectedStampIndex = hitExistingIdx
                    val selStroke = latestStrokes[hitExistingIdx]
                    var cx = selStroke.points.first().first
                    var cy = selStroke.points.first().second
                    var sn = selStroke.points.getOrNull(1)?.first ?: 0.18f
                    var rot = selStroke.points.getOrNull(1)?.second ?: 0f
                    var prev = down.position
                    try {
                      while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                          event.changes.forEach { it.consume() }
                          break
                        }
                        if (pressed.size >= 2) {
                          rot += event.calculateRotation()
                          sn = (sn * event.calculateZoom()).coerceIn(0.10f, 0.44f)
                          val pan = event.calculatePan()
                          cx = (cx + pan.x / w).coerceIn(0.05f, 0.95f)
                          cy = (cy + pan.y / h).coerceIn(0.05f, 0.95f)
                          latestOnUpdateStrokeAt(hitExistingIdx, selStroke.copy(points = listOf(cx to cy, sn to rot)))
                          event.changes.forEach { it.consume() }
                        } else {
                          val change = event.changes.firstOrNull { it.id == down.id } ?: break
                          change.consume()
                          cx = (cx + (change.position.x - prev.x) / w).coerceIn(0.05f, 0.95f)
                          cy = (cy + (change.position.y - prev.y) / h).coerceIn(0.05f, 0.95f)
                          prev = change.position
                          latestOnUpdateStrokeAt(hitExistingIdx, selStroke.copy(points = listOf(cx to cy, sn to rot)))
                        }
                      }
                    } finally {
                      latestOnGestureLock(false)
                    }
                    return@awaitEachGesture
                  }

                  val centerNorm = (downFit.x / w).coerceIn(0.04f, 0.96f) to (downFit.y / h).coerceIn(0.04f, 0.96f)
                  var currentSize = latestStampSize
                  var currentRot = 0f
                  previewStamp = DoodleStrokeData(
                    points = listOf(centerNorm, currentSize to currentRot),
                    colorIndex = latestColorIndex.coerceAtLeast(0),
                    widthDp = latestStrokeSize.coerceIn(2f, 5f),
                    alpha = 1f,
                    strokeStyle = latestStyleId,
                    customColorArgb = latestCustomArgb,
                    stampType = stamp.id
                  )
                  try {
                    while (true) {
                      val event = awaitPointerEvent(pass = PointerEventPass.Main)
                      val pressed = event.changes.filter { it.pressed }
                      if (pressed.isEmpty()) {
                        event.changes.forEach { it.consume() }
                        break
                      }
                      if (pressed.size >= 2) {
                        currentRot += event.calculateRotation()
                        currentSize = (currentSize * event.calculateZoom()).coerceIn(0.10f, 0.44f)
                        previewStamp = previewStamp?.copy(points = listOf(centerNorm, currentSize to currentRot))
                        event.changes.forEach { it.consume() }
                      } else {
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        val dragDist = hypot(
                          (change.position.x - down.position.x).toDouble(),
                          (change.position.y - down.position.y).toDouble()
                        ).toFloat()
                        if (dragDist > 14f) {
                          currentSize = (dragDist / minOf(w, h).coerceAtLeast(1f)).coerceIn(0.10f, 0.44f)
                          currentRot = (atan2((change.position.y - down.position.y).toDouble(), (change.position.x - down.position.x).toDouble()) * 180.0 / PI).toFloat() + 90f
                          previewStamp = previewStamp?.copy(points = listOf(centerNorm, currentSize to currentRot))
                        }
                      }
                    }
                  } finally {
                    previewStamp?.let {
                      val newIdx = latestStrokes.size
                      latestOnAddStroke(it)
                      selectedStampIndex = newIdx
                    }
                    previewStamp = null
                    latestOnGestureLock(false)
                  }
                  return@awaitEachGesture
                }

                if (selectedStampIndex != null) {
                  selectedStampIndex = null
                }

                val tappedStampIdx = if (latestColorIndex >= 0) {
                  DrawingStampOverlayHelper.findHitStampIndex(
                    downCanvas = downFit,
                    strokes = latestStrokes,
                    widthPx = w,
                    heightPx = h,
                    minRadiusPx = minStampRadPx,
                    hitPadPx = stampHitPadPx
                  )
                } else null
                var maxDragPx = 0f

                val magneticStart = if (latestColorIndex >= 0) {
                  ShapeRecognizer.findMagneticVertexSnap(
                    downPx = downFit,
                    existingStrokes = latestStrokes,
                    canvasWidthPx = w,
                    canvasHeightPx = h,
                    snapRadiusPx = magneticSnapRadiusPx,
                    densityPxPerDp = density.density
                  )
                } else null
                val startFit = if (magneticStart != null) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  magneticStart
                } else downFit
                val startX = (startFit.x / w).coerceIn(0f, 1f)
                val startY = (startFit.y / h).coerceIn(0f, 1f)
                val pts = mutableListOf(startX to startY)
                var snappedShape: RecognizedShape? = null
                var autoFilledStroke: DoodleStrokeData? = null
                var holdAnchor = down.position
                var holdJob: Job? = null
                var bendAnchor = Offset.Unspecified
                var bendJob: Job? = null

                fun restartBendTimer() {
                  bendJob?.cancel()
                  val cur = snappedShape ?: return
                  if (cur.kind != RecognizedShapeKind.LINE && cur.kind != RecognizedShapeKind.ARROW) return
                  bendJob = scope.launch {
                    delay(550L)
                    val latestSnap = snappedShape
                    if (latestSnap != null && autoFilledStroke == null) {
                      val bent = ShapeRecognizer.lockCornerAndBend(latestSnap)
                      if (bent != null) {
                        snappedShape = bent
                        activePoints = bent.snappedPoints
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      }
                    }
                  }
                }

                fun restartHoldTimer() {
                  holdJob?.cancel()
                  if (latestColorIndex < 0 || snappedShape != null || autoFilledStroke != null) return
                  holdJob = scope.launch {
                    delay(300L)
                    if (snappedShape == null && autoFilledStroke == null && pts.size >= 5) {
                      val fillMatch = DrawingEffectsHelper.detectEnclosingShapeForAutoFill(
                        scribblePoints = pts.toList(),
                        existingStrokes = latestStrokes,
                        canvasWidthPx = w,
                        canvasHeightPx = h,
                        isAbsoluteDp = false,
                        densityPxPerDp = density.density,
                        strokeWidthPx = (latestStrokeSize * density.density).coerceAtLeast(8f)
                      )
                      if (fillMatch != null) {
                        delay(50L)
                        if (snappedShape == null && autoFilledStroke == null) {
                          val filled = DoodleStrokeData(
                            points = fillMatch.boundaryPoints,
                            colorIndex = latestColorIndex,
                            widthDp = latestStrokeSize,
                            alpha = latestAlpha,
                            brushType = 0,
                            isAbsoluteDp = fillMatch.isAbsoluteDp,
                            customColorArgb = latestCustomArgb,
                            strokeStyle = 0,
                            isFilled = true
                          )
                          autoFilledStroke = filled
                          fillPreviewStroke = filled
                          activePoints = emptyList()
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          return@launch
                        }
                      }
                      val rec = ShapeRecognizer.recognize(pts.toList(), w, h, isAbsoluteDp = false)
                      if (rec != null) {
                        snappedShape = rec
                        activePoints = rec.snappedPoints
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (rec.kind == RecognizedShapeKind.LINE || rec.kind == RecognizedShapeKind.ARROW) {
                          bendAnchor = holdAnchor
                          restartBendTimer()
                        }
                      }
                    }
                  }
                }

                activePoints = pts.toList()
                try {
                  while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val curSnap = snappedShape
                    if (autoFilledStroke != null) {
                      // Keep interior auto-fill locked cleanly until finger lifts
                    } else if (curSnap != null) {
                      val currFit = localToFit(change.position)
                      val targetFit = if (curSnap.kind == RecognizedShapeKind.LINE || curSnap.kind == RecognizedShapeKind.ARROW) {
                        ShapeRecognizer.findMagneticVertexSnap(
                          downPx = currFit,
                          existingStrokes = latestStrokes,
                          canvasWidthPx = w,
                          canvasHeightPx = h,
                          snapRadiusPx = magneticSnapRadiusPx,
                          densityPxPerDp = density.density
                        ) ?: currFit
                      } else currFit
                      val updated = ShapeRecognizer.updateForLiveDrag(curSnap, targetFit)
                      snappedShape = updated
                      activePoints = updated.snappedPoints
                      if (curSnap.kind == RecognizedShapeKind.LINE || curSnap.kind == RecognizedShapeKind.ARROW) {
                        val bendMove = if (bendAnchor == Offset.Unspecified) {
                          Float.MAX_VALUE
                        } else {
                          hypot(
                            (change.position.x - bendAnchor.x).toDouble(),
                            (change.position.y - bendAnchor.y).toDouble()
                          ).toFloat()
                        }
                        if (bendMove > holdStillRadiusPx) {
                          bendAnchor = change.position
                          restartBendTimer()
                        } else if (bendJob == null) {
                          restartBendTimer()
                        }
                      }
                    } else {
                      val currFit = localToFit(change.position)
                      val cx = (currFit.x / w).coerceIn(0f, 1f)
                      val cy = (currFit.y / h).coerceIn(0f, 1f)
                      pts.add(cx to cy)
                      activePoints = pts.toList()
                      val dragSpan = hypot(
                        (change.position.x - down.position.x).toDouble(),
                        (change.position.y - down.position.y).toDouble()
                      ).toFloat()
                      if (dragSpan > maxDragPx) maxDragPx = dragSpan
                      val moveDist = hypot(
                        (change.position.x - holdAnchor.x).toDouble(),
                        (change.position.y - holdAnchor.y).toDouble()
                      ).toFloat()
                      if (moveDist > holdStillRadiusPx) {
                        holdAnchor = change.position
                        restartHoldTimer()
                      } else if (holdJob == null && pts.size >= 5) {
                        restartHoldTimer()
                      }
                    }
                  }
                } finally {
                  holdJob?.cancel()
                  bendJob?.cancel()
                  val filled = autoFilledStroke
                  if (filled != null) {
                    latestOnAddStroke(filled)
                  } else if (tappedStampIdx != null && maxDragPx < 14f) {
                    selectedStampIndex = tappedStampIdx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  } else if (pts.isNotEmpty()) {
                    val rawStroke = DoodleStrokeData(
                      points = pts.toList(),
                      colorIndex = latestColorIndex,
                      widthDp = latestStrokeSize,
                      alpha = latestAlpha,
                      brushType = latestBrushType,
                      isAbsoluteDp = false,
                      customColorArgb = latestCustomArgb,
                      strokeStyle = latestStyleId
                    )
                    val snapped = snappedShape
                    if (snapped != null) {
                      latestOnAddStroke(rawStroke.copy(points = snapped.snappedPoints))
                      revertRawStroke = rawStroke
                      lastSnappedShape = snapped
                      revertToken++
                    } else {
                      latestOnAddStroke(rawStroke)
                    }
                  }
                  fillPreviewStroke = null
                  activePoints = emptyList()
                  latestOnGestureLock(false)
                }
              }
            }
        ) {
          if (inferredAspectRatio <= 0.05f && sourceAspectRatio <= 0.05f && strokes.isNotEmpty() && size.width > 0f && size.height > 0f) {
            inferredAspectRatio = size.width / size.height
          }
          val (ox, oy, dims) = fittedCanvasRect(size.width, size.height, effectiveAspectRatio)
          val drawW = dims.first
          val drawH = dims.second
          // Proportional stroke-width scaling during and after resize (lossless pure vector!)
          val scaleFactor = (drawW / refWidthPx).coerceIn(0.45f, 1.85f)
          withTransform({
            if (ox != 0f || oy != 0f) translate(left = ox, top = oy)
          }) {
            val renderStrokes = if (fillPreviewStroke != null) strokes + fillPreviewStroke!! else strokes
            drawNormalizedStrokes(
              strokes = renderStrokes,
              palette = strokePalette,
              eraserColor = Color.Transparent,
              widthScale = scaleFactor,
              useClearEraser = true,
              targetWidthPx = drawW,
              targetHeightPx = drawH,
              isDarkCanvas = isDarkCanvas
            )
            if (activePoints.isNotEmpty()) {
              val s = DoodleStrokeData(
                points = activePoints,
                colorIndex = currentColorIndex,
                widthDp = strokeSizeDp,
                alpha = currentAlpha,
                brushType = currentBrushType,
                isAbsoluteDp = false,
                customColorArgb = currentCustomArgb,
                strokeStyle = currentStyleId
              )
              drawNormalizedStrokes(
                strokes = listOf(s),
                palette = strokePalette,
                eraserColor = Color.Transparent,
                widthScale = scaleFactor,
                useClearEraser = true,
                targetWidthPx = drawW,
                targetHeightPx = drawH,
                isDarkCanvas = isDarkCanvas
              )
            }
            previewStamp?.let { st ->
              drawNormalizedStrokes(
                strokes = listOf(st),
                palette = strokePalette,
                eraserColor = Color.Transparent,
                widthScale = scaleFactor,
                useClearEraser = true,
                targetWidthPx = drawW,
                targetHeightPx = drawH,
                isDarkCanvas = isDarkCanvas
              )
            }
            val selIdx = selectedStampIndex
            if (isDrawActive && selIdx != null && selIdx in strokes.indices) {
              drawStampSelectionOverlay(
                stroke = strokes[selIdx],
                widthPx = drawW,
                heightPx = drawH,
                minRadiusPx = 14f,
                zoomScale = 1f,
                accentColor = colors.accent,
                surfaceColor = colors.surface,
                dangerColor = stampDeleteRed
              )
            }
          }
        }

        if (strokes.isEmpty() && activePoints.isEmpty() && !isResizeMode) {
          Text(
            text = if (isDrawActive) "Sketch here" else "Tap to sketch",
            style = VeilTextStyles.meta,
            color = colors.muted.copy(alpha = 0.58f),
            modifier = Modifier
              .align(Alignment.Center)
              .zIndex(2f)
          )
        }
      }

      // Floating 2-second sibling toggle + '↩ Freehand' revert micro-chip
      ShapeRevertPill(
        visible = revertRawStroke != null && isDrawActive,
        shapeLabel = lastSnappedShape?.shapeName.orEmpty(),
        siblingToggleLabel = lastSnappedShape?.siblingToggleText,
        onToggleSibling = {
          val cur = lastSnappedShape ?: return@ShapeRevertPill
          val toggled = ShapeRecognizer.toggleSibling(cur) ?: return@ShapeRevertPill
          val base = revertRawStroke ?: return@ShapeRevertPill
          lastSnappedShape = toggled
          onReplaceLastStroke(base.copy(points = toggled.snappedPoints))
          revertToken++
        },
        onRevertToFreehand = {
          revertRawStroke?.let { onReplaceLastStroke(it) }
          revertRawStroke = null
          lastSnappedShape = null
        },
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 8.dp)
          .zIndex(9f)
      )

      // Compact top-level sibling '⋮' action button when selected
      if (isSelected && !isDrawActive && !isResizeMode && isEditable) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
            .zIndex(9f)
            .size(28.dp)
            .shadow(3.dp, CircleShape, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = 0.94f))
            .border(1.dp, colors.cardBorder, CircleShape)
            .tactilePress(scaleDown = 0.88f, hapticOnClick = true, role = Role.Button, onClick = onOpenMenu)
            .semantics { contentDescription = "Drawing options" }
            .testTag("inline_draw_more_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.MoreVert(tint = colors.text, size = 16.dp)
        }
      }

      // Top-level sibling 44dp bottom-right resize handle (root-coordinate deltas prevent feedback jitter!)
      if (isEditable && (isSelected || isDrawActive || isResizeMode)) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .zIndex(10f)
            .size(44.dp)
            .onGloballyPositioned { handleCoords = it }
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                down.consume()
                val startRoot = handleCoords?.takeIf { it.isAttached }?.localToRoot(down.position)
                  ?: down.position
                val startHeightDp = localHeightDp
                val startWidthFrac = localWidthFrac
                isActivelyResizing = true
                latestOnGestureLock(true)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                try {
                  while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val currRoot = handleCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                      ?: change.position
                    val totalDeltaY = currRoot.y - startRoot.y
                    val totalDeltaX = currRoot.x - startRoot.x
                    val deltaHDp = with(density) { totalDeltaY.toDp().value }
                    val deltaWFrac = totalDeltaX / latestParentWidth.coerceAtLeast(1f)
                    localHeightDp = (startHeightDp + deltaHDp).coerceIn(120f, 520f)
                    localWidthFrac = (startWidthFrac + deltaWFrac).coerceIn(0.45f, 1f)
                    latestOnResize(localHeightDp, localWidthFrac)
                  }
                } finally {
                  isActivelyResizing = false
                  latestOnGestureLock(false)
                  latestOnResizeEnd()
                }
              }
            }
            .semantics { contentDescription = "Resize drawing box" }
            .testTag("doodle_corner_resize_handle"),
          contentAlignment = Alignment.BottomEnd
        ) {
          ResizeCornerGripBadge(
            accentColor = colors.accent,
            bgColor = colors.surface.copy(alpha = 0.94f),
            modifier = Modifier.padding(6.dp)
          )
        }
      }
    }
  }
}

@Composable
fun ResizeCornerGripBadge(
  accentColor: Color,
  bgColor: Color,
  modifier: Modifier = Modifier
) {
  val shape = RoundedCornerShape(8.dp)
  Box(
    modifier = modifier
      .size(26.dp)
      .shadow(3.dp, shape)
      .clip(shape)
      .background(bgColor)
      .border(1.5.dp, accentColor, shape),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.size(14.dp)) {
      val sw = 1.8.dp.toPx()
      drawLine(
        color = accentColor,
        start = Offset(size.width * 0.2f, size.height * 0.85f),
        end = Offset(size.width * 0.85f, size.height * 0.2f),
        strokeWidth = sw,
        cap = StrokeCap.Round
      )
      drawLine(
        color = accentColor,
        start = Offset(size.width * 0.55f, size.height * 0.85f),
        end = Offset(size.width * 0.85f, size.height * 0.55f),
        strokeWidth = sw,
        cap = StrokeCap.Round
      )
    }
  }
}
