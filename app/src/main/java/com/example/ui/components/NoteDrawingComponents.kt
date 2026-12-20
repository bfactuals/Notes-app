package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class EditorDrawTool(val brushTypeId: Int, val minSize: Float, val maxSize: Float, val defaultSize: Float) {
  PEN(0, 1.5f, 16f, 3.4f),
  FOUNTAIN_PEN(1, 0.8f, 7.5f, 2.2f),
  HIGHLIGHTER(2, 8f, 36f, 15f),
  ERASER(3, 8f, 44f, 20f)
}

enum class EditorStrokeStyle(val id: Int, val label: String) {
  SOLID(0, "Solid"),
  DASHED(1, "Dashed"),
  GLOW(2, "Glow")
}

/**
 * Full-page drawing surface with 2-finger pinch-to-zoom/pan, toggleable dot Grid guide,
 * iOS-style Draw & Hold (~450ms) shape recognition with 2.5s '↩ Freehand' revert,
 * Solid/Dashed/Glow stroke styles, and Birthday/New Year vector stamps.
 */
@Composable
fun FullPageDrawingCanvas(
  strokes: List<DoodleStrokeData>,
  selectedTool: EditorDrawTool,
  selectedStrokeStyle: EditorStrokeStyle = EditorStrokeStyle.SOLID,
  selectedColorIndex: Int,
  customColorArgb: Int = 0,
  recentWheelColors: List<Int> = emptyList(),
  toolStrokeSizes: Map<EditorDrawTool, Float>,
  showDotGrid: Boolean = false,
  activeStamp: DrawingStampType? = null,
  stampSizeNorm: Float = 0.16f,
  ocrEnabled: Boolean = true,
  canvasBg: Color = VeilThemeTokens.colors.surface,
  toolbarSurfaceBg: Color = VeilThemeTokens.colors.surface,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  backgroundPattern: String = "none",
  onToggleDotGrid: () -> Unit = {},
  onCanvasAspectRatioChanged: (Float) -> Unit = {},
  onCopyTextFromDrawing: (() -> Unit)? = null,
  onSelectStrokeStyle: (EditorStrokeStyle) -> Unit = {},
  onSelectStamp: (DrawingStampType?) -> Unit = {},
  onStampSizeChange: (Float) -> Unit = {},
  onStrokeSizeChange: (EditorDrawTool, Float) -> Unit,
  onAddStroke: (DoodleStrokeData) -> Unit,
  onReplaceLastStroke: (DoodleStrokeData) -> Unit = {},
  onUpdateStrokeAt: (Int, DoodleStrokeData) -> Unit = { _, _ -> },
  onDeleteStrokeAt: (Int) -> Unit = {},
  onPersistStrokes: () -> Unit = {},
  onSelectTool: (EditorDrawTool) -> Unit,
  onSelectColor: (Int) -> Unit,
  onSelectCustomColor: (Int) -> Unit = {},
  onRecordWheelColor: (Int) -> Unit = {},
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  canUndo: Boolean,
  canRedo: Boolean,
  onBackAndDone: () -> Unit,
  onSwitchToTextNote: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val strokePalette = remember(colors) { colors.drawingPalette() }
  val isDarkCanvas = canvasBg.luminance() < 0.45f
  val pillBorder = if (isDarkCanvas) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

  var canvasSize by remember { mutableStateOf(IntSize.Zero) }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
  var fillPreviewStroke by remember { mutableStateOf<DoodleStrokeData?>(null) }
  var previewStamp by remember { mutableStateOf<DoodleStrokeData?>(null) }
  var selectedStampIndex by remember { mutableStateOf<Int?>(null) }
  var showBrushPopover by remember { mutableStateOf(false) }
  var showStampPicker by remember { mutableStateOf(false) }
  var isToolbarCollapsed by remember { mutableStateOf(false) }

  LaunchedEffect(strokes.size) {
    val idx = selectedStampIndex
    if (idx != null && (idx !in strokes.indices || strokes[idx].stampType.isEmpty())) {
      selectedStampIndex = null
    }
  }

  // 2-second shape sibling toggle + '↩ Freehand' revert state after Draw & Hold snap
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

  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }

  val currentColorIndex = if (selectedTool == EditorDrawTool.ERASER) -1 else selectedColorIndex
  val currentCustomArgb = if (selectedTool == EditorDrawTool.ERASER) 0 else customColorArgb
  val currentWidthDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize
  val currentAlpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.38f else 1f
  val currentBrushType = selectedTool.brushTypeId
  val currentStyleId = if (selectedTool == EditorDrawTool.ERASER) 0 else selectedStrokeStyle.id
  val activeInkColor = if (customColorArgb != 0) Color(customColorArgb)
    else strokePalette.getOrElse(selectedColorIndex) { colors.accent }

  val latestColorIndex by rememberUpdatedState(currentColorIndex)
  val latestCustomArgb by rememberUpdatedState(currentCustomArgb)
  val latestWidthDp by rememberUpdatedState(currentWidthDp)
  val latestAlpha by rememberUpdatedState(currentAlpha)
  val latestBrushType by rememberUpdatedState(currentBrushType)
  val latestStyleId by rememberUpdatedState(currentStyleId)
  val latestActiveStamp by rememberUpdatedState(activeStamp)
  val latestStampSize by rememberUpdatedState(stampSizeNorm)
  val latestCanvasSize by rememberUpdatedState(canvasSize)
  val latestStrokes by rememberUpdatedState(strokes)
  val latestOnAddStroke by rememberUpdatedState(onAddStroke)
  val latestOnUpdateStrokeAt by rememberUpdatedState(onUpdateStrokeAt)
  val latestOnDeleteStrokeAt by rememberUpdatedState(onDeleteStrokeAt)
  val latestZoom by rememberUpdatedState(zoomScale)
  val latestPan by rememberUpdatedState(panOffset)

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp
  val density = LocalDensity.current
  val slideOffsetPx = with(density) { 24.dp.roundToPx() }
  val holdStillRadiusPx = with(density) { 10.dp.toPx() }
  val magneticSnapRadiusBasePx = with(density) { 16.dp.toPx() }

  fun clampPan(rawPan: Offset, scale: Float, size: IntSize): Offset {
    if (scale <= 1.001f || size.width == 0 || size.height == 0) return Offset.Zero
    val minX = -(size.width * (scale - 1f))
    val minY = -(size.height * (scale - 1f))
    return Offset(rawPan.x.coerceIn(minX, 0f), rawPan.y.coerceIn(minY, 0f))
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(canvasBg)
      .testTag("full_page_drawing_canvas")
  ) {
    if (backgroundPattern.isNotBlank() && backgroundPattern != "none") {
      NoteBackgroundPatternOverlay(
        pattern = backgroundPattern,
        tint = contentInk,
        modifier = Modifier.fillMaxSize(),
        alphaScale = 0.65f
      )
    }
    Box(
      modifier = Modifier
        .fillMaxSize()
        .onSizeChanged {
          canvasSize = it
          if (it.width > 0 && it.height > 0) {
            onCanvasAspectRatioChanged(it.width.toFloat() / it.height.toFloat())
          }
        }
        .pointerInput(Unit) {
          awaitEachGesture {
            val firstDown = awaitFirstDown(requireUnconsumed = false)
            if (showBrushPopover) showBrushPopover = false
            if (showStampPicker) showStampPicker = false

            val w = latestCanvasSize.width.coerceAtLeast(1).toFloat()
            val h = latestCanvasSize.height.coerceAtLeast(1).toFloat()

            fun screenToCanvas(pos: Offset): Offset =
              Offset((pos.x - latestPan.x) / latestZoom, (pos.y - latestPan.y) / latestZoom)

            fun screenToNorm(pos: Offset): Pair<Float, Float> {
              val c = screenToCanvas(pos)
              return (c.x / w).coerceIn(0f, 1f) to (c.y / h).coerceIn(0f, 1f)
            }

            val downCanvas = screenToCanvas(firstDown.position)
            val invZoom = 1f / latestZoom.coerceAtLeast(1f)
            val handleHitPx = with(density) { 28.dp.toPx() } * invZoom
            val stampHitPadPx = with(density) { 10.dp.toPx() } * invZoom
            val minStampRadPx = 16f

            // 1. Check if user grabbed the selected stamp's delete badge, rotation handle, or body
            val activeSelIdx = selectedStampIndex?.takeIf { it in latestStrokes.indices && latestStrokes[it].stampType.isNotEmpty() }
            if (activeSelIdx != null) {
              val selStroke = latestStrokes[activeSelIdx]
              val (c, rad, initialRot) = DrawingStampOverlayHelper.stampCenterAndRadius(
                selStroke, w, h, minStampRadPx
              )
              val delPos = DrawingStampOverlayHelper.stampDeleteHandlePos(
                c, rad, initialRot, with(density) { 10.dp.toPx() } * invZoom
              )
              val handlePos = DrawingStampOverlayHelper.stampRotateHandlePos(
                c, rad, initialRot, with(density) { 24.dp.toPx() } * invZoom
              )
              val distToDel = hypot((downCanvas.x - delPos.x).toDouble(), (downCanvas.y - delPos.y).toDouble()).toFloat()
              val distToHandle = hypot((downCanvas.x - handlePos.x).toDouble(), (downCanvas.y - handlePos.y).toDouble()).toFloat()
              val distToBody = hypot((downCanvas.x - c.x).toDouble(), (downCanvas.y - c.y).toDouble()).toFloat()

              if (distToDel <= handleHitPx) {
                firstDown.consume()
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == firstDown.id } ?: break
                  change.consume()
                  if (!change.pressed) break
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedStampIndex = null
                latestOnDeleteStrokeAt(activeSelIdx)
                return@awaitEachGesture
              }

              if (distToHandle <= handleHitPx) {
                firstDown.consume()
                var curStroke = selStroke
                val curSizeNorm = selStroke.points.getOrNull(1)?.first ?: 0.16f
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == firstDown.id } ?: break
                  change.consume()
                  if (!change.pressed) break
                  val pt = screenToCanvas(change.position)
                  val angleDeg = (atan2((pt.y - c.y).toDouble(), (pt.x - c.x).toDouble()) * 180.0 / PI).toFloat() + 90f
                  curStroke = curStroke.copy(points = listOf(curStroke.points.first(), curSizeNorm to angleDeg))
                  latestOnUpdateStrokeAt(activeSelIdx, curStroke)
                }
                return@awaitEachGesture
              }

              if (distToBody <= rad * 1.18f + stampHitPadPx) {
                firstDown.consume()
                var centerX = selStroke.points.first().first
                var centerY = selStroke.points.first().second
                var sizeNorm = selStroke.points.getOrNull(1)?.first ?: 0.16f
                var rotDeg = initialRot
                var prevPos = downCanvas
                while (true) {
                  val event = awaitPointerEvent()
                  val pressed = event.changes.filter { it.pressed }
                  if (pressed.isEmpty()) {
                    event.changes.forEach { it.consume() }
                    break
                  }
                  if (pressed.size >= 2) {
                    val rotDelta = event.calculateRotation()
                    val zoomDelta = event.calculateZoom()
                    val panDelta = event.calculatePan()
                    rotDeg += rotDelta
                    sizeNorm = (sizeNorm * zoomDelta).coerceIn(0.08f, 0.42f)
                    centerX = (centerX + (panDelta.x / latestZoom) / w).coerceIn(0.04f, 0.96f)
                    centerY = (centerY + (panDelta.y / latestZoom) / h).coerceIn(0.04f, 0.96f)
                    latestOnUpdateStrokeAt(
                      activeSelIdx,
                      selStroke.copy(points = listOf(centerX to centerY, sizeNorm to rotDeg))
                    )
                    event.changes.forEach { it.consume() }
                  } else {
                    val change = event.changes.firstOrNull { it.id == firstDown.id } ?: break
                    change.consume()
                    val currCanvas = screenToCanvas(change.position)
                    val dx = (currCanvas.x - prevPos.x) / w
                    val dy = (currCanvas.y - prevPos.y) / h
                    prevPos = currCanvas
                    centerX = (centerX + dx).coerceIn(0.04f, 0.96f)
                    centerY = (centerY + dy).coerceIn(0.04f, 0.96f)
                    latestOnUpdateStrokeAt(
                      activeSelIdx,
                      selStroke.copy(points = listOf(centerX to centerY, sizeNorm to rotDeg))
                    )
                  }
                }
                return@awaitEachGesture
              }
            }

            // 2. Check if touching an existing stamp while stamp mode is active -> select & transform it (never duplicate!)
            val stamp = latestActiveStamp
            if (stamp != null) {
              val hitExistingIdx = DrawingStampOverlayHelper.findHitStampIndex(
                downCanvas = downCanvas,
                strokes = latestStrokes,
                widthPx = w,
                heightPx = h,
                minRadiusPx = minStampRadPx,
                hitPadPx = stampHitPadPx
              )
              if (hitExistingIdx != null) {
                selectedStampIndex = hitExistingIdx
                firstDown.consume()
                val selStroke = latestStrokes[hitExistingIdx]
                var centerX = selStroke.points.first().first
                var centerY = selStroke.points.first().second
                var sizeNorm = selStroke.points.getOrNull(1)?.first ?: 0.16f
                var rotDeg = selStroke.points.getOrNull(1)?.second ?: 0f
                var prevPos = downCanvas
                while (true) {
                  val event = awaitPointerEvent()
                  val pressed = event.changes.filter { it.pressed }
                  if (pressed.isEmpty()) {
                    event.changes.forEach { it.consume() }
                    break
                  }
                  if (pressed.size >= 2) {
                    rotDeg += event.calculateRotation()
                    sizeNorm = (sizeNorm * event.calculateZoom()).coerceIn(0.08f, 0.42f)
                    val panDelta = event.calculatePan()
                    centerX = (centerX + (panDelta.x / latestZoom) / w).coerceIn(0.04f, 0.96f)
                    centerY = (centerY + (panDelta.y / latestZoom) / h).coerceIn(0.04f, 0.96f)
                    latestOnUpdateStrokeAt(
                      hitExistingIdx,
                      selStroke.copy(points = listOf(centerX to centerY, sizeNorm to rotDeg))
                    )
                    event.changes.forEach { it.consume() }
                  } else {
                    val change = event.changes.firstOrNull { it.id == firstDown.id } ?: break
                    change.consume()
                    val currCanvas = screenToCanvas(change.position)
                    centerX = (centerX + (currCanvas.x - prevPos.x) / w).coerceIn(0.04f, 0.96f)
                    centerY = (centerY + (currCanvas.y - prevPos.y) / h).coerceIn(0.04f, 0.96f)
                    prevPos = currCanvas
                    latestOnUpdateStrokeAt(
                      hitExistingIdx,
                      selStroke.copy(points = listOf(centerX to centerY, sizeNorm to rotDeg))
                    )
                  }
                }
                return@awaitEachGesture
              }

              val rawCenter = screenToNorm(firstDown.position)
              val centerNorm = rawCenter.first.coerceIn(0.04f, 0.96f) to rawCenter.second.coerceIn(0.04f, 0.96f)
              var currentSize = latestStampSize
              var currentRot = 0f
              previewStamp = DoodleStrokeData(
                points = listOf(centerNorm, currentSize to currentRot),
                colorIndex = latestColorIndex.coerceAtLeast(0),
                widthDp = latestWidthDp.coerceIn(2f, 5f),
                alpha = 1f,
                strokeStyle = latestStyleId,
                customColorArgb = latestCustomArgb,
                stampType = stamp.id
              )
              firstDown.consume()
              try {
                while (true) {
                  val event = awaitPointerEvent()
                  val pressed = event.changes.filter { it.pressed }
                  if (pressed.isEmpty()) {
                    event.changes.forEach { it.consume() }
                    break
                  }
                  if (pressed.size >= 2) {
                    currentRot += event.calculateRotation()
                    currentSize = (currentSize * event.calculateZoom()).coerceIn(0.08f, 0.42f)
                    previewStamp = previewStamp?.copy(points = listOf(centerNorm, currentSize to currentRot))
                    event.changes.forEach { it.consume() }
                  } else {
                    val change = event.changes.firstOrNull { it.id == firstDown.id } ?: break
                    change.consume()
                    val dragDist = hypot(
                      (change.position.x - firstDown.position.x).toDouble(),
                      (change.position.y - firstDown.position.y).toDouble()
                    ).toFloat()
                    if (dragDist > 18f) {
                      currentSize = (dragDist / minOf(w, h).coerceAtLeast(1f)).coerceIn(0.08f, 0.42f)
                      currentRot = (atan2((change.position.y - firstDown.position.y).toDouble(), (change.position.x - firstDown.position.x).toDouble()) * 180.0 / PI).toFloat() + 90f
                      previewStamp = previewStamp?.copy(points = listOf(centerNorm, currentSize to currentRot))
                    }
                  }
                }
              } finally {
                previewStamp?.let {
                  val newIndex = latestStrokes.size
                  latestOnAddStroke(it)
                  selectedStampIndex = newIndex
                }
                previewStamp = null
              }
              return@awaitEachGesture
            }

            if (selectedStampIndex != null) {
              selectedStampIndex = null
            }

            val tappedStampIdx = if (latestColorIndex >= 0) {
              DrawingStampOverlayHelper.findHitStampIndex(
                downCanvas = downCanvas,
                strokes = latestStrokes,
                widthPx = w,
                heightPx = h,
                minRadiusPx = minStampRadPx,
                hitPadPx = stampHitPadPx
              )
            } else null
            var maxDragScreenPx = 0f

            var isMultiTouch = false
            val magneticStart = if (latestColorIndex >= 0) {
              ShapeRecognizer.findMagneticVertexSnap(
                downPx = downCanvas,
                existingStrokes = latestStrokes,
                canvasWidthPx = w,
                canvasHeightPx = h,
                snapRadiusPx = magneticSnapRadiusBasePx / latestZoom.coerceAtLeast(1f),
                densityPxPerDp = density.density
              )
            } else null
            val initialNorm = if (magneticStart != null) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              (magneticStart.x / w).coerceIn(0f, 1f) to (magneticStart.y / h).coerceIn(0f, 1f)
            } else {
              screenToNorm(firstDown.position)
            }
            val pts = mutableListOf(initialNorm)
            var snappedShape: RecognizedShape? = null
            var autoFilledStroke: DoodleStrokeData? = null
            var holdAnchorScreen = firstDown.position
            var holdJob: Job? = null
            var bendAnchorScreen = Offset.Unspecified
            var bendJob: Job? = null

            fun restartBendTimer() {
              bendJob?.cancel()
              val cur = snappedShape ?: return
              if (cur.kind != RecognizedShapeKind.LINE && cur.kind != RecognizedShapeKind.ARROW) return
              bendJob = scope.launch {
                delay(550L)
                val latestSnap = snappedShape
                if (!isMultiTouch && latestSnap != null && autoFilledStroke == null) {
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
                if (!isMultiTouch && snappedShape == null && autoFilledStroke == null && pts.size >= 5) {
                  val fillMatch = DrawingEffectsHelper.detectEnclosingShapeForAutoFill(
                    scribblePoints = pts.toList(),
                    existingStrokes = latestStrokes,
                    canvasWidthPx = w,
                    canvasHeightPx = h,
                    isAbsoluteDp = false,
                    densityPxPerDp = density.density,
                    strokeWidthPx = (latestWidthDp * density.density).coerceAtLeast(8f)
                  )
                  if (fillMatch != null) {
                    delay(50L)
                    if (!isMultiTouch && snappedShape == null && autoFilledStroke == null) {
                      val filled = DoodleStrokeData(
                        points = fillMatch.boundaryPoints,
                        colorIndex = latestColorIndex,
                        widthDp = latestWidthDp,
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
                      bendAnchorScreen = holdAnchorScreen
                      restartBendTimer()
                    }
                  }
                }
              }
            }

            activePoints = pts.toList()
            firstDown.consume()

            try {
              while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) {
                  event.changes.forEach { it.consume() }
                  break
                }
                if (pressed.size >= 2) {
                  holdJob?.cancel()
                  bendJob?.cancel()
                  if (!isMultiTouch) {
                    isMultiTouch = true
                    pts.clear()
                    activePoints = emptyList()
                    fillPreviewStroke = null
                    snappedShape = null
                    autoFilledStroke = null
                  }
                  val zoomChange = event.calculateZoom()
                  val panChange = event.calculatePan()
                  val centroid = event.calculateCentroid(useCurrent = true)
                  if (zoomChange != 1f || panChange != Offset.Zero) {
                    val oldScale = zoomScale
                    val newScale = (oldScale * zoomChange).coerceIn(1f, 4f)
                    val factor = newScale / oldScale
                    val rawPan = if (centroid != Offset.Unspecified) {
                      Offset(
                        x = centroid.x - (centroid.x - panOffset.x) * factor + panChange.x,
                        y = centroid.y - (centroid.y - panOffset.y) * factor + panChange.y
                      )
                    } else {
                      panOffset + panChange
                    }
                    zoomScale = newScale
                    panOffset = clampPan(rawPan, newScale, latestCanvasSize)
                  }
                  event.changes.forEach { it.consume() }
                } else if (!isMultiTouch) {
                  val change = event.changes.firstOrNull { it.id == firstDown.id } ?: break
                  change.consume()
                  val curSnap = snappedShape
                  if (autoFilledStroke != null) {
                    // Clean auto-fill stays locked inside enclosing boundary until finger lifts
                  } else if (curSnap != null) {
                    // Live endpoint drag/rotate/resize + 550ms hold-and-bend corner lock without lifting
                    val currCanvas = screenToCanvas(change.position)
                    val targetCanvas = if (curSnap.kind == RecognizedShapeKind.LINE || curSnap.kind == RecognizedShapeKind.ARROW) {
                      ShapeRecognizer.findMagneticVertexSnap(
                        downPx = currCanvas,
                        existingStrokes = latestStrokes,
                        canvasWidthPx = w,
                        canvasHeightPx = h,
                        snapRadiusPx = magneticSnapRadiusBasePx / latestZoom.coerceAtLeast(1f),
                        densityPxPerDp = density.density
                      ) ?: currCanvas
                    } else currCanvas
                    val updated = ShapeRecognizer.updateForLiveDrag(curSnap, targetCanvas)
                    snappedShape = updated
                    activePoints = updated.snappedPoints
                    if (curSnap.kind == RecognizedShapeKind.LINE || curSnap.kind == RecognizedShapeKind.ARROW) {
                      val bendMove = if (bendAnchorScreen == Offset.Unspecified) {
                        Float.MAX_VALUE
                      } else {
                        hypot(
                          (change.position.x - bendAnchorScreen.x).toDouble(),
                          (change.position.y - bendAnchorScreen.y).toDouble()
                        ).toFloat()
                      }
                      if (bendMove > holdStillRadiusPx) {
                        bendAnchorScreen = change.position
                        restartBendTimer()
                      } else if (bendJob == null) {
                        restartBendTimer()
                      }
                    }
                  } else {
                    val screenDist = hypot(
                      (change.position.x - firstDown.position.x).toDouble(),
                      (change.position.y - firstDown.position.y).toDouble()
                    ).toFloat()
                    if (screenDist > maxDragScreenPx) maxDragScreenPx = screenDist
                    val moveFromAnchor = hypot(
                      (change.position.x - holdAnchorScreen.x).toDouble(),
                      (change.position.y - holdAnchorScreen.y).toDouble()
                    ).toFloat()
                    val norm = screenToNorm(change.position)
                    val last = pts.lastOrNull()
                    if (last == null || hypot((norm.first - last.first).toDouble(), (norm.second - last.second).toDouble()) > 0.0012) {
                      pts.add(norm)
                      activePoints = pts.toList()
                    }
                    if (moveFromAnchor > holdStillRadiusPx) {
                      holdAnchorScreen = change.position
                      restartHoldTimer()
                    } else if (holdJob == null && pts.size >= 5) {
                      restartHoldTimer()
                    }
                  }
                } else {
                  event.changes.forEach { it.consume() }
                }
              }
            } finally {
              holdJob?.cancel()
              bendJob?.cancel()
              if (!isMultiTouch) {
                val filled = autoFilledStroke
                if (filled != null) {
                  latestOnAddStroke(filled)
                } else if (tappedStampIdx != null && maxDragScreenPx < 14f) {
                  selectedStampIndex = tappedStampIdx
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                } else if (pts.isNotEmpty()) {
                  val snapped = snappedShape
                  val rawStroke = DoodleStrokeData(
                    points = pts.toList(),
                    colorIndex = latestColorIndex,
                    widthDp = latestWidthDp,
                    alpha = latestAlpha,
                    brushType = latestBrushType,
                    customColorArgb = latestCustomArgb,
                    strokeStyle = latestStyleId
                  )
                  if (snapped != null) {
                    latestOnAddStroke(rawStroke.copy(points = snapped.snappedPoints))
                    revertRawStroke = rawStroke
                    lastSnappedShape = snapped
                    revertToken++
                  } else {
                    latestOnAddStroke(rawStroke)
                  }
                }
              }
              fillPreviewStroke = null
              activePoints = emptyList()
            }
          }
        }
    ) {
      // Optional alignment Dot Grid guide (visual only — excluded from saved previews/exports)
      if (showDotGrid) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = zoomScale
              scaleY = zoomScale
              translationX = panOffset.x
              translationY = panOffset.y
              transformOrigin = TransformOrigin(0f, 0f)
            }
        ) {
          val spacing = 22.dp.toPx()
          val dotRadius = 1.25.dp.toPx()
          val dotColor = mutedInk.copy(alpha = 0.24f)
          var y = spacing
          while (y < size.height) {
            var x = spacing
            while (x < size.width) {
              drawCircle(dotColor, radius = dotRadius, center = Offset(x, y))
              x += spacing
            }
            y += spacing
          }
        }
      }

      val stampDeleteRed = androidx.compose.material3.MaterialTheme.colorScheme.error
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            scaleX = zoomScale
            scaleY = zoomScale
            translationX = panOffset.x
            translationY = panOffset.y
            transformOrigin = TransformOrigin(0f, 0f)
          }
      ) {
        val renderStrokes = if (fillPreviewStroke != null) strokes + fillPreviewStroke!! else strokes
        drawNormalizedStrokes(
          strokes = renderStrokes,
          palette = strokePalette,
          eraserColor = Color.Transparent,
          useClearEraser = true,
          isDarkCanvas = isDarkCanvas
        )
        if (activePoints.isNotEmpty()) {
          val activeStroke = DoodleStrokeData(
            points = activePoints,
            colorIndex = currentColorIndex,
            widthDp = currentWidthDp,
            alpha = currentAlpha,
            brushType = currentBrushType,
            customColorArgb = currentCustomArgb,
            strokeStyle = currentStyleId
          )
          drawNormalizedStrokes(
            strokes = listOf(activeStroke),
            palette = strokePalette,
            eraserColor = Color.Transparent,
            useClearEraser = true,
            isDarkCanvas = isDarkCanvas
          )
        }
        previewStamp?.let { st ->
          drawNormalizedStrokes(
            strokes = listOf(st),
            palette = strokePalette,
            eraserColor = Color.Transparent,
            useClearEraser = true,
            isDarkCanvas = isDarkCanvas
          )
        }
        // Selection halo, rotation knob, and '×' delete badge for selected stamp
        val selIdx = selectedStampIndex
        if (selIdx != null && selIdx in strokes.indices) {
          drawStampSelectionOverlay(
            stroke = strokes[selIdx],
            widthPx = size.width,
            heightPx = size.height,
            minRadiusPx = 16f,
            zoomScale = zoomScale,
            accentColor = colors.accent,
            surfaceColor = colors.surface,
            dangerColor = stampDeleteRed
          )
        }
      }
    }

    // Minimalist adaptive Top Bar harmonizing with note background
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = effectiveTopPadding),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      IconButton(
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onBackAndDone()
        },
        modifier = Modifier
          .size(48.dp)
          .semantics { contentDescription = "Save drawing and go back" }
          .testTag("full_draw_back_button")
      ) {
        VeilIcons.ArrowBack(tint = contentInk, size = 24.dp)
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        if (zoomScale > 1.05f) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(18.dp))
              .background(colors.accentContainer)
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true) {
                zoomScale = 1f
                panOffset = Offset.Zero
              }
              .padding(horizontal = 10.dp, vertical = 7.dp)
              .testTag("full_draw_reset_zoom_button"),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "${String.format("%.1f", zoomScale)}x",
              style = VeilTextStyles.labelChip,
              color = colors.onAccentContainer
            )
          }
        }

        // Toggleable Dot Grid button
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (showDotGrid) colors.accentContainer else toolbarSurfaceBg.copy(alpha = 0.90f))
            .border(
              width = 1.dp,
              color = if (showDotGrid) colors.accent else pillBorder,
              shape = RoundedCornerShape(18.dp)
            )
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onToggleDotGrid)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("full_draw_grid_toggle"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          VeilIcons.GridOutline(
            tint = if (showDotGrid) colors.onAccentContainer else contentInk,
            size = 15.dp
          )
          Text(
            text = "Grid",
            style = VeilTextStyles.toolbarLabel,
            color = if (showDotGrid) colors.onAccentContainer else contentInk
          )
        }

        if (ocrEnabled && strokes.isNotEmpty() && onCopyTextFromDrawing != null) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(20.dp))
              .background(toolbarSurfaceBg.copy(alpha = 0.90f))
              .border(1.dp, pillBorder, RoundedCornerShape(20.dp))
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onCopyTextFromDrawing)
              .padding(horizontal = 11.dp, vertical = 8.dp)
              .testTag("full_draw_copy_text_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            VeilIcons.TextScanOutline(tint = colors.accent, size = 15.dp)
            Text("Copy Text", style = VeilTextStyles.toolbarLabel, color = contentInk)
          }
        }

        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(toolbarSurfaceBg.copy(alpha = 0.90f))
            .border(1.dp, pillBorder, RoundedCornerShape(20.dp))
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onSwitchToTextNote)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("switch_to_text_note_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          VeilIcons.NoteDoc(tint = contentInk, size = 15.dp)
          Text("Add text", style = VeilTextStyles.toolbarLabel, color = contentInk)
        }
      }
    }

    // Floating 2-second shape sibling toggle + '↩ Freehand' revert micro-chip
    ShapeRevertPill(
      visible = revertRawStroke != null,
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
        .padding(top = effectiveTopPadding + 52.dp)
    )

    // Ultra-slim Drawing Toolbar (collapses into floating colored pencil button on X tap)
    AnimatedVisibility(
      visible = !isToolbarCollapsed,
      enter = slideInVertically(
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220, easing = VeilEasing),
        initialOffsetY = { slideOffsetPx }
      ) + fadeIn(tween(if (reduceMotion) 0 else 200, easing = VeilEasing)),
      exit = slideOutVertically(
        animationSpec = tween(if (reduceMotion) 0 else 180),
        targetOffsetY = { slideOffsetPx }
      ) + fadeOut(tween(if (reduceMotion) 0 else 160)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .zIndex(12f)
        .navigationBarsPadding()
        .padding(start = 16.dp, end = 16.dp, bottom = 18.dp)
    ) {
      FloatingDrawingToolbar(
        strokePalette = strokePalette,
        selectedColorIndex = selectedColorIndex,
        customColorArgb = customColorArgb,
        recentWheelColors = recentWheelColors,
        selectedTool = selectedTool,
        selectedStrokeStyle = selectedStrokeStyle,
        strokeSizeDp = currentWidthDp,
        activeStamp = activeStamp,
        stampSizeNorm = stampSizeNorm,
        isPopoverExpanded = showBrushPopover,
        isStampPickerExpanded = showStampPicker,
        containerBg = toolbarSurfaceBg,
        contentInk = contentInk,
        mutedInk = mutedInk,
        onTogglePopover = { expanded ->
          showBrushPopover = expanded
          if (expanded) showStampPicker = false
        },
        onToggleStampPicker = { expanded ->
          showStampPicker = expanded
          if (expanded) showBrushPopover = false
        },
        onSelectStrokeStyle = onSelectStrokeStyle,
        onSelectStamp = { stamp ->
          onSelectStamp(stamp)
          if (stamp != null) showStampPicker = false
        },
        onStampSizeChange = onStampSizeChange,
        onStrokeSizeChange = { onStrokeSizeChange(selectedTool, it) },
        canUndo = canUndo,
        canRedo = canRedo,
        onSelectColor = onSelectColor,
        onSelectCustomColor = onSelectCustomColor,
        onRecordWheelColor = onRecordWheelColor,
        onSelectTool = { tool ->
          onSelectStamp(null)
          onSelectTool(tool)
        },
        onUndo = onUndo,
        onRedo = onRedo,
        onClose = {
          isToolbarCollapsed = true
          showBrushPopover = false
          showStampPicker = false
          onSelectStamp(null)
          onPersistStrokes()
        }
      )
    }

    // Compact Floating Colored Pencil Re-Open Button when bottom dock is collapsed
    AnimatedVisibility(
      visible = isToolbarCollapsed,
      enter = scaleIn(tween(if (reduceMotion) 0 else 180)) + fadeIn(tween(if (reduceMotion) 0 else 180)),
      exit = scaleOut(tween(if (reduceMotion) 0 else 140)) + fadeOut(tween(if (reduceMotion) 0 else 140)),
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .zIndex(12f)
        .navigationBarsPadding()
        .padding(end = 18.dp, bottom = 22.dp)
    ) {
      val pencilIconTint = if (activeInkColor.luminance() > 0.52f) Color(0xFF141519) else Color.White
      Box(
        modifier = Modifier
          .size(52.dp)
          .shadow(10.dp, CircleShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
          .clip(CircleShape)
          .background(activeInkColor)
          .border(2.dp, toolbarSurfaceBg.copy(alpha = 0.92f), CircleShape)
          .tactilePress(scaleDown = 0.90f, hapticOnClick = true) {
            isToolbarCollapsed = false
          }
          .semantics { contentDescription = "Open drawing tools" }
          .testTag("floating_pencil_reopen_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Pen(tint = pencilIconTint, size = 22.dp)
      }
    }
  }
}

fun DrawScope.drawNormalizedStrokes(
  strokes: List<DoodleStrokeData>,
  palette: List<Color>,
  eraserColor: Color,
  widthScale: Float = 1f,
  useClearEraser: Boolean = false,
  targetWidthPx: Float = size.width,
  targetHeightPx: Float = size.height,
  isDarkCanvas: Boolean = true
) {
  val w = targetWidthPx
  val h = targetHeightPx

  fun renderStroke(s: DoodleStrokeData) {
    val isEraser = s.colorIndex < 0 && s.stampType.isEmpty()
    val baseColor = if (isEraser) {
      if (useClearEraser) Color.Transparent else eraserColor
    } else if (s.customColorArgb != 0) {
      Color(s.customColorArgb)
    } else {
      palette.getOrElse(s.colorIndex) { palette.first() }
    }
    val strokeColor = if (isEraser) baseColor else baseColor.copy(alpha = s.alpha)
    val blendMode = if (isEraser && useClearEraser) BlendMode.Clear else BlendMode.SrcOver
    val basePx = (s.widthDp * widthScale).coerceAtLeast(1.1f).dp.toPx()

    fun toOffset(pt: Pair<Float, Float>): Offset =
      if (s.isAbsoluteDp) Offset(pt.first.dp.toPx(), pt.second.dp.toPx())
      else Offset(pt.first * w, pt.second * h)

    // Vector stamp rendering
    if (s.stampType.isNotEmpty() && s.points.isNotEmpty()) {
      val center = toOffset(s.points.first())
      val sizeNorm = s.points.getOrNull(1)?.first ?: 0.16f
      val rotDeg = s.points.getOrNull(1)?.second ?: 0f
      val radPx = if (s.isAbsoluteDp) (sizeNorm * 220f).dp.toPx() else (sizeNorm * minOf(w, h)).coerceAtLeast(12f)
      drawVectorStamp(
        stampId = s.stampType,
        center = center,
        radiusPx = radPx,
        tint = strokeColor,
        strokeWidthPx = (basePx * 0.72f).coerceAtLeast(1.4.dp.toPx()),
        strokeStyle = s.strokeStyle,
        rotationDeg = rotDeg
      )
      return
    }

    // Clean interior auto-fill inside closed shapes (zero spill outside boundary)
    if (s.isFilled && !isEraser && s.points.size >= 3) {
      val fillPath = DrawingEffectsHelper.buildVectorStrokePath(s.points, ::toOffset, closePath = true)
      drawPath(path = fillPath, color = strokeColor, style = Fill)
      return
    }

    if (s.points.size == 1) {
      val pt = toOffset(s.points.first())
      if (s.strokeStyle == EditorStrokeStyle.GLOW.id && !isEraser) {
        DrawingEffectsHelper.drawLuminousNeonDot(this, pt, baseColor, s.alpha, basePx, isDarkCanvas)
      } else {
        drawCircle(color = strokeColor, radius = basePx / 2f, center = pt, blendMode = blendMode)
      }
    } else if (s.points.size > 1) {
      val hasArrowTipPattern = s.points.size >= 5 && s.points[s.points.lastIndex - 1] == s.points[s.points.lastIndex - 3]
      if (s.brushType == EditorDrawTool.FOUNTAIN_PEN.brushTypeId && !isEraser && s.strokeStyle == EditorStrokeStyle.SOLID.id && s.points.size > 12 && !hasArrowTipPattern) {
        var smoothWidth = basePx
        var prevPt = toOffset(s.points[0])
        var prevMid = prevPt
        for (i in 1 until s.points.size) {
          val curr = toOffset(s.points[i])
          val mid = if (i == s.points.lastIndex) curr else Offset((prevPt.x + curr.x) * 0.5f, (prevPt.y + curr.y) * 0.5f)
          val segDist = hypot((curr.x - prevPt.x).toDouble(), (curr.y - prevPt.y).toDouble()).toFloat()
          val targetWidth = (basePx * (1.20f - (segDist / 40f).coerceIn(0f, 0.56f))).coerceAtLeast(1f)
          smoothWidth = smoothWidth * 0.65f + targetWidth * 0.35f
          val curve = androidx.compose.ui.graphics.Path().apply {
            moveTo(prevMid.x, prevMid.y)
            quadraticTo(prevPt.x, prevPt.y, mid.x, mid.y)
          }
          drawPath(
            path = curve,
            color = strokeColor,
            style = Stroke(width = smoothWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = blendMode
          )
          prevPt = curr
          prevMid = mid
        }
      } else {
        val path = DrawingEffectsHelper.buildVectorStrokePath(s.points, ::toOffset)
        when {
          !isEraser && s.strokeStyle == EditorStrokeStyle.GLOW.id -> {
            DrawingEffectsHelper.drawLuminousNeonPath(this, path, baseColor, s.alpha, basePx, isDarkCanvas)
          }
          !isEraser && s.strokeStyle == EditorStrokeStyle.DASHED.id -> {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(basePx * 3.2f, basePx * 2.2f), 0f)
            drawPath(
              path = path,
              color = strokeColor,
              style = Stroke(width = basePx, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashEffect)
            )
          }
          else -> {
            drawPath(
              path = path,
              color = strokeColor,
              style = Stroke(width = basePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
              blendMode = blendMode
            )
          }
        }
      }
    }
  }

  // Render filled interiors underneath enclosing outlines within each non-eraser segment so outlines stay razor-sharp
  val pendingSegment = mutableListOf<DoodleStrokeData>()
  fun flushSegment() {
    if (pendingSegment.isEmpty()) return
    pendingSegment.forEach { if (it.isFilled) renderStroke(it) }
    pendingSegment.forEach { if (!it.isFilled) renderStroke(it) }
    pendingSegment.clear()
  }
  strokes.forEach { s ->
    val isEraser = s.colorIndex < 0 && s.stampType.isEmpty()
    if (isEraser) {
      flushSegment()
      renderStroke(s)
    } else {
      pendingSegment.add(s)
    }
  }
  flushSegment()
}

fun DrawScope.drawFittedThumbnailStrokes(
  strokes: List<DoodleStrokeData>,
  palette: List<Color>,
  sourceAspectRatio: Float = 0f,
  widthScale: Float = 0.45f,
  isDarkCanvas: Boolean = false
) {
  if (strokes.isEmpty() || size.width <= 0f || size.height <= 0f) return
  val hasAbsolute = strokes.any { it.isAbsoluteDp }
  if (hasAbsolute) {
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = Float.MIN_VALUE
    var maxY = Float.MIN_VALUE
    strokes.forEach { s ->
      s.points.forEach { (x, y) ->
        if (x < minX) minX = x
        if (y < minY) minY = y
        if (x > maxX) maxX = x
        if (y > maxY) maxY = y
      }
    }
    if (minX == Float.MAX_VALUE) return
    val padDp = 16f
    val spanX = (maxX - minX + padDp * 2f).coerceAtLeast(80f)
    val spanY = (maxY - minY + padDp * 2f).coerceAtLeast(60f)
    val originX = minX - padDp
    val originY = minY - padDp
    val normalized = strokes.map { s ->
      if (s.stampType.isNotEmpty() && s.points.isNotEmpty()) {
        val c = s.points[0]
        val normC = ((c.first - originX) / spanX).coerceIn(0f, 1f) to ((c.second - originY) / spanY).coerceIn(0f, 1f)
        s.copy(isAbsoluteDp = false, points = listOf(normC, s.points.getOrElse(1) { 0.16f to 0f }))
      } else {
        s.copy(
          isAbsoluteDp = false,
          points = s.points.map { (x, y) ->
            ((x - originX) / spanX).coerceIn(0f, 1f) to ((y - originY) / spanY).coerceIn(0f, 1f)
          }
        )
      }
    }
    val contentAspect = (spanX / spanY).coerceIn(0.35f, 3.0f)
    drawAspectFittedNormalized(normalized, palette, contentAspect, widthScale, isDarkCanvas)
  } else if (sourceAspectRatio > 0.05f) {
    drawAspectFittedNormalized(strokes, palette, sourceAspectRatio, widthScale, isDarkCanvas)
  } else {
    drawNormalizedStrokes(
      strokes = strokes,
      palette = palette,
      eraserColor = Color.Transparent,
      widthScale = widthScale,
      useClearEraser = true,
      isDarkCanvas = isDarkCanvas
    )
  }
}

private fun DrawScope.drawAspectFittedNormalized(
  strokes: List<DoodleStrokeData>,
  palette: List<Color>,
  aspect: Float,
  widthScale: Float,
  isDarkCanvas: Boolean = false
) {
  val cw = size.width
  val ch = size.height
  val boxAspect = cw / ch.coerceAtLeast(1f)
  val drawW: Float
  val drawH: Float
  if (aspect > boxAspect) {
    drawW = cw
    drawH = cw / aspect
  } else {
    drawH = ch
    drawW = ch * aspect
  }
  val ox = (cw - drawW) * 0.5f
  val oy = (ch - drawH) * 0.5f
  withTransform({
    if (ox != 0f || oy != 0f) translate(left = ox, top = oy)
  }) {
    drawNormalizedStrokes(
      strokes = strokes,
      palette = palette,
      eraserColor = Color.Transparent,
      widthScale = widthScale,
      useClearEraser = true,
      targetWidthPx = drawW,
      targetHeightPx = drawH,
      isDarkCanvas = isDarkCanvas
    )
  }
}
