package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Crisp vector Full-Screen Drawing Viewer with Pinch-to-Zoom, Pan, Double-Tap Zoom,
 * and top actions for Copy Text (OCR) and Edit. Works for both InlineDrawBox and Full drawing.
 */
@Composable
fun FullScreenDrawingViewer(
  strokes: List<DoodleStrokeData>,
  sourceAspectRatio: Float,
  canvasBgColor: Color,
  ocrEnabled: Boolean = true,
  isRunningOcr: Boolean = false,
  allowEdit: Boolean = true,
  onCopyText: () -> Unit,
  onEdit: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val strokePalette = remember(colors) { colors.drawingPalette() }
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topPad = if (statusBarTop > 36.dp) statusBarTop + 8.dp else 44.dp

  var zoom by remember { mutableFloatStateOf(1f) }
  var pan by remember { mutableStateOf(Offset.Zero) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }

  fun clampPan(raw: Offset, scale: Float, size: IntSize): Offset {
    if (scale <= 1.01f || size.width == 0 || size.height == 0) return Offset.Zero
    val maxX = (size.width * (scale - 1f)) * 0.5f
    val maxY = (size.height * (scale - 1f)) * 0.5f
    return Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY))
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    BackHandler { onDismiss() }
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(canvasBgColor)
        .onSizeChanged { viewportSize = it }
        .pointerInput(Unit) {
          detectTapGestures(
            onDoubleTap = {
              if (zoom > 1.15f) {
                zoom = 1f
                pan = Offset.Zero
              } else {
                zoom = 2.4f
              }
            }
          )
        }
        .pointerInput(Unit) {
          detectTransformGestures { _, panChange, zoomChange, _ ->
            val nextZoom = (zoom * zoomChange).coerceIn(1f, 5f)
            val nextPan = if (nextZoom <= 1.01f) Offset.Zero else clampPan(pan + panChange, nextZoom, viewportSize)
            zoom = nextZoom
            pan = nextPan
          }
        }
        .testTag("full_screen_drawing_viewer")
    ) {
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = topPad + 56.dp, bottom = 32.dp, start = 12.dp, end = 12.dp)
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            scaleX = zoom
            scaleY = zoom
            translationX = pan.x
            translationY = pan.y
          }
      ) {
        val aspect = sourceAspectRatio.takeIf { it > 0.1f } ?: 1.0f
        val cw = size.width
        val ch = size.height
        if (cw <= 0f || ch <= 0f) return@Canvas
        val boxAspect = cw / ch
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
        withTransform({ translate(ox, oy) }) {
          drawNormalizedStrokes(
            strokes = strokes,
            palette = strokePalette,
            eraserColor = Color.Transparent,
            widthScale = 1f,
            useClearEraser = true,
            targetWidthPx = drawW,
            targetHeightPx = drawH
          )
        }
      }

      // Top bar: Close, Copy Text (OCR), Edit
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 14.dp, top = topPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = 0.88f))
            .semantics { contentDescription = "Close full screen drawing" }
            .testTag("fullscreen_draw_close_button")
        ) {
          VeilIcons.Close(tint = colors.text, size = 20.dp)
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (zoom > 1.08f) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accentContainer)
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true) {
                  zoom = 1f
                  pan = Offset.Zero
                }
                .padding(horizontal = 11.dp, vertical = 8.dp)
                .testTag("fullscreen_draw_reset_zoom"),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${String.format("%.1f", zoom)}x",
                style = VeilTextStyles.labelChip,
                color = colors.onAccentContainer
              )
            }
          }

          if (ocrEnabled && strokes.isNotEmpty()) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = 0.92f))
                .tactilePress(scaleDown = 0.94f, enabled = !isRunningOcr, hapticOnClick = true, onClick = onCopyText)
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag("fullscreen_draw_copy_text_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              if (isRunningOcr) {
                CircularProgressIndicator(
                  modifier = Modifier.size(15.dp),
                  color = colors.accent,
                  strokeWidth = 2.dp
                )
              } else {
                VeilIcons.TextScanOutline(tint = colors.accent, size = 16.dp)
              }
              Text("Copy Text", style = VeilTextStyles.toolbarLabel, color = colors.text)
            }
          }

          if (allowEdit) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.accentContainer)
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onEdit)
                .padding(horizontal = 13.dp, vertical = 9.dp)
                .testTag("fullscreen_draw_edit_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              VeilIcons.FountainPen(tint = colors.onAccentContainer, size = 15.dp)
              Text("Edit", style = VeilTextStyles.toolbarLabel, color = colors.onAccentContainer)
            }
          }
        }
      }
    }
  }
}
