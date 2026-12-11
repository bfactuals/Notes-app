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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilThemeTokens

/**
 * Viewport-sized transparent freehand annotation canvas bound to the editor's scrollOffsetPx.
 * Captures and draws strokes in document-space DP (y + scrollOffsetPx) so ink stays 1:1
 * under the finger at any scroll position and Offscreen erasing never clips on long notes.
 */
@Composable
fun NoteAnnotationOverlay(
  strokes: List<DoodleStrokeData>,
  isAnnotating: Boolean,
  scrollOffsetPx: Int = 0,
  selectedTool: EditorDrawTool,
  selectedStrokeStyle: EditorStrokeStyle = EditorStrokeStyle.SOLID,
  selectedColorIndex: Int,
  customColorArgb: Int = 0,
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
  val currentCustomArgb = if (selectedTool == EditorDrawTool.ERASER) 0 else customColorArgb
  val currentAlpha = if (selectedTool == EditorDrawTool.HIGHLIGHTER) 0.36f else 1f
  val currentBrushType = selectedTool.brushTypeId
  val currentStyleId = if (selectedTool == EditorDrawTool.ERASER) 0 else selectedStrokeStyle.id

  val latestColorIndex by rememberUpdatedState(currentColorIndex)
  val latestCustomArgb by rememberUpdatedState(currentCustomArgb)
  val latestStrokeSize by rememberUpdatedState(strokeSizeDp)
  val latestAlpha by rememberUpdatedState(currentAlpha)
  val latestBrushType by rememberUpdatedState(currentBrushType)
  val latestStyleId by rememberUpdatedState(currentStyleId)
  val latestScrollOffsetPx by rememberUpdatedState(scrollOffsetPx)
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
              val sy = with(density) { (down.position.y + latestScrollOffsetPx).coerceAtLeast(0f).toDp().value }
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
                  val cy = with(density) { (change.position.y + latestScrollOffsetPx).coerceAtLeast(0f).toDp().value }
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
                      isAbsoluteDp = true,
                      customColorArgb = latestCustomArgb,
                      strokeStyle = latestStyleId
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
    clipRect {
      translate(top = -scrollOffsetPx.toFloat()) {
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
            isAbsoluteDp = true,
            customColorArgb = currentCustomArgb,
            strokeStyle = currentStyleId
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
  }
}
