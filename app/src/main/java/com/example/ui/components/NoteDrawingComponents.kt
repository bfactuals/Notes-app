package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.hypot

enum class EditorDrawTool(val brushTypeId: Int, val minSize: Float, val maxSize: Float, val defaultSize: Float) {
  PEN(0, 1.5f, 16f, 3.4f),
  FOUNTAIN_PEN(1, 0.8f, 7.5f, 2.2f),
  HIGHLIGHTER(2, 8f, 36f, 15f),
  ERASER(3, 8f, 44f, 20f)
}

/**
 * Full-page drawing surface with slim tap-to-reveal drawing toolbar.
 * Auto-collapses the brush size/color popover as soon as the user touches the canvas.
 */
@Composable
fun FullPageDrawingCanvas(
  strokes: List<DoodleStrokeData>,
  selectedTool: EditorDrawTool,
  selectedColorIndex: Int,
  toolStrokeSizes: Map<EditorDrawTool, Float>,
  onStrokeSizeChange: (EditorDrawTool, Float) -> Unit,
  onAddStroke: (DoodleStrokeData) -> Unit,
  onSelectTool: (EditorDrawTool) -> Unit,
  onSelectColor: (Int) -> Unit,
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
  val strokePalette = remember(colors) { colors.drawingPalette() }

  var canvasSize by remember { mutableStateOf(IntSize.Zero) }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
  var showBrushPopover by remember { mutableStateOf(false) }

  val currentColorIndex = if (selectedTool == EditorDrawTool.ERASER) -1 else selectedColorIndex
  val currentWidthDp = toolStrokeSizes[selectedTool] ?: selectedTool.defaultSize
  val currentAlpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.38f else 1f
  val currentBrushType = selectedTool.brushTypeId

  val latestColorIndex by rememberUpdatedState(currentColorIndex)
  val latestWidthDp by rememberUpdatedState(currentWidthDp)
  val latestAlpha by rememberUpdatedState(currentAlpha)
  val latestBrushType by rememberUpdatedState(currentBrushType)
  val latestCanvasSize by rememberUpdatedState(canvasSize)
  val latestOnAddStroke by rememberUpdatedState(onAddStroke)

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp
  val density = LocalDensity.current
  val slideOffsetPx = with(density) { 24.dp.roundToPx() }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.surface)
      .testTag("full_page_drawing_canvas")
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .onSizeChanged { canvasSize = it }
        .pointerInput(Unit) {
          detectTapGestures(onTap = {
            if (showBrushPopover) showBrushPopover = false
          })
        }
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { offset ->
              // Auto-collapse popover immediately when drawing starts
              showBrushPopover = false
              val w = latestCanvasSize.width.coerceAtLeast(1).toFloat()
              val h = latestCanvasSize.height.coerceAtLeast(1).toFloat()
              activePoints = listOf((offset.x / w).coerceIn(0f, 1f) to (offset.y / h).coerceIn(0f, 1f))
            },
            onDrag = { change, _ ->
              change.consume()
              val w = latestCanvasSize.width.coerceAtLeast(1).toFloat()
              val h = latestCanvasSize.height.coerceAtLeast(1).toFloat()
              activePoints = activePoints + ((change.position.x / w).coerceIn(0f, 1f) to (change.position.y / h).coerceIn(0f, 1f))
            },
            onDragEnd = {
              if (activePoints.isNotEmpty()) {
                latestOnAddStroke(
                  DoodleStrokeData(
                    points = activePoints,
                    colorIndex = latestColorIndex,
                    widthDp = latestWidthDp,
                    alpha = latestAlpha,
                    brushType = latestBrushType
                  )
                )
                activePoints = emptyList()
              }
            },
            onDragCancel = { activePoints = emptyList() }
          )
        }
    ) {
      drawNormalizedStrokes(strokes, strokePalette, colors.surface)
      if (activePoints.isNotEmpty()) {
        val activeStroke = DoodleStrokeData(
          points = activePoints,
          colorIndex = currentColorIndex,
          widthDp = currentWidthDp,
          alpha = currentAlpha,
          brushType = currentBrushType
        )
        drawNormalizedStrokes(listOf(activeStroke), strokePalette, colors.surface)
      }
    }

    // Minimalist transparent Top Bar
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
        VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
      }

      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(20.dp))
          .background(colors.bg.copy(alpha = 0.92f))
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onSwitchToTextNote)
          .padding(horizontal = 14.dp, vertical = 8.dp)
          .testTag("switch_to_text_note_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        VeilIcons.NoteDoc(tint = colors.text, size = 16.dp)
        Text("Add text", style = VeilTextStyles.toolbarLabel, color = colors.text)
      }
    }

    // Ultra-slim Drawing Toolbar with tap-to-reveal brush popover
    AnimatedVisibility(
      visible = true,
      enter = slideInVertically(
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 250, easing = VeilEasing),
        initialOffsetY = { slideOffsetPx }
      ) + fadeIn(tween(if (reduceMotion) 0 else 250, easing = VeilEasing)),
      exit = slideOutVertically(
        animationSpec = tween(if (reduceMotion) 0 else 200),
        targetOffsetY = { slideOffsetPx }
      ) + fadeOut(tween(if (reduceMotion) 0 else 200)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(start = 16.dp, end = 16.dp, bottom = 18.dp)
    ) {
      FloatingDrawingToolbar(
        strokePalette = strokePalette,
        selectedColorIndex = selectedColorIndex,
        selectedTool = selectedTool,
        strokeSizeDp = currentWidthDp,
        isPopoverExpanded = showBrushPopover,
        onTogglePopover = { showBrushPopover = it },
        onStrokeSizeChange = { onStrokeSizeChange(selectedTool, it) },
        canUndo = canUndo,
        canRedo = canRedo,
        onSelectColor = onSelectColor,
        onSelectTool = onSelectTool,
        onUndo = onUndo,
        onRedo = onRedo,
        onClose = onBackAndDone
      )
    }
  }
}

fun DrawScope.drawNormalizedStrokes(
  strokes: List<DoodleStrokeData>,
  palette: List<Color>,
  eraserColor: Color,
  widthScale: Float = 1f,
  useClearEraser: Boolean = false
) {
  val w = size.width
  val h = size.height
  strokes.forEach { s ->
    val isEraser = s.colorIndex < 0
    val strokeColor = if (isEraser) {
      if (useClearEraser) Color.Transparent else eraserColor
    } else {
      palette.getOrElse(s.colorIndex) { palette.first() }.copy(alpha = s.alpha)
    }
    val blendMode = if (isEraser && useClearEraser) {
      androidx.compose.ui.graphics.BlendMode.Clear
    } else {
      androidx.compose.ui.graphics.BlendMode.SrcOver
    }
    val basePx = (s.widthDp * widthScale).coerceAtLeast(1.1f).dp.toPx()

    fun toOffset(pt: Pair<Float, Float>): Offset {
      return if (s.isAbsoluteDp) {
        Offset(pt.first.dp.toPx(), pt.second.dp.toPx())
      } else {
        Offset(pt.first * w, pt.second * h)
      }
    }

    if (s.points.size == 1) {
      val pt = toOffset(s.points.first())
      drawCircle(
        color = strokeColor,
        radius = basePx / 2f,
        center = pt,
        blendMode = blendMode
      )
    } else if (s.points.size > 1) {
      if (s.brushType == EditorDrawTool.FOUNTAIN_PEN.brushTypeId && !isEraser) {
        for (i in 1 until s.points.size) {
          val p0 = toOffset(s.points[i - 1])
          val p1 = toOffset(s.points[i])
          val dist = hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble()).toFloat()
          val speedFactor = (1.18f - (dist / 42f).coerceIn(0f, 0.58f))
          drawLine(
            color = strokeColor,
            start = p0,
            end = p1,
            strokeWidth = (basePx * speedFactor).coerceAtLeast(1f),
            cap = StrokeCap.Round,
            blendMode = blendMode
          )
        }
      } else {
        val first = toOffset(s.points[0])
        val path = Path().apply {
          moveTo(first.x, first.y)
          for (i in 1 until s.points.size) {
            val pt = toOffset(s.points[i])
            lineTo(pt.x, pt.y)
          }
        }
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
