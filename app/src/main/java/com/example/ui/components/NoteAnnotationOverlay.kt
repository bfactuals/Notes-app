package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilThemeTokens

/**
 * Transparent freehand annotation canvas rendered directly on top of a note's text, images,
 * and checklists. Stores coordinates in absolute DP so strokes stay aligned with content.
 * Uses Offscreen compositing + BlendMode.Clear so erasing clears only ink without obscuring text.
 */
@Composable
fun NoteAnnotationOverlay(
  strokes: List<DoodleStrokeData>,
  isAnnotating: Boolean,
  selectedTool: EditorDrawTool,
  selectedColorIndex: Int,
  strokeSizeDp: Float,
  onGestureLockChanged: (Boolean) -> Unit,
  onDrawStart: () -> Unit,
  onAddStroke: (DoodleStrokeData) -> Unit,
  modifier: Modifier = Modifier
) {
  if (strokes.isEmpty() && !isAnnotating) return

  val colors = VeilThemeTokens.colors
  val density = LocalDensity.current
  val strokePalette = remember(colors) { colors.drawingPalette() }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

  val currentColorIndex = if (selectedTool == EditorDrawTool.ERASER) -1 else selectedColorIndex
  val currentAlpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.36f else 1f
  val currentBrushType = selectedTool.brushTypeId

  val latestColorIndex by rememberUpdatedState(currentColorIndex)
  val latestStrokeSize by rememberUpdatedState(strokeSizeDp)
  val latestAlpha by rememberUpdatedState(currentAlpha)
  val latestBrushType by rememberUpdatedState(currentBrushType)
  val latestOnAddStroke by rememberUpdatedState(onAddStroke)
  val latestOnGestureLock by rememberUpdatedState(onGestureLockChanged)
  val latestOnDrawStart by rememberUpdatedState(onDrawStart)

  Canvas(
    modifier = modifier
      .fillMaxSize()
      .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
      .then(
        if (isAnnotating) {
          Modifier.pointerInput(Unit) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
              latestOnDrawStart()
              latestOnGestureLock(true)
              val sx = with(density) { down.position.x.coerceAtLeast(0f).toDp().value }
              val sy = with(density) { down.position.y.coerceAtLeast(0f).toDp().value }
              val pts = mutableListOf(sx to sy)
              activePoints = pts.toList()
              down.consume()

              try {
                while (true) {
                  val event = awaitPointerEvent(pass = PointerEventPass.Initial)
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
        } else {
          Modifier
        }
      )
      .testTag("note_annotation_overlay")
  ) {
    drawNormalizedStrokes(
      strokes = strokes,
      palette = strokePalette,
      eraserColor = Color.Transparent,
      useClearEraser = true
    )
    if (activePoints.isNotEmpty()) {
      val s = DoodleStrokeData(
        points = activePoints,
        colorIndex = currentColorIndex,
        widthDp = strokeSizeDp,
        alpha = currentAlpha,
        brushType = currentBrushType,
        isAbsoluteDp = true
      )
      drawNormalizedStrokes(
        strokes = listOf(s),
        palette = strokePalette,
        eraserColor = Color.Transparent,
        useClearEraser = true
      )
    }
  }
}
