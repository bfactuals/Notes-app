package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.NoteImageHelper
import com.example.ui.components.EditorDrawTool
import com.example.ui.components.FullPageDrawingCanvas
import com.example.ui.components.OcrTextViewSheet
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch

@Composable
fun NoteEditorFullPageDrawHost(
  state: NoteEditorState,
  ocrEnabled: Boolean = true,
  recentWheelColors: List<Int> = emptyList(),
  canvasBg: androidx.compose.ui.graphics.Color = VeilThemeTokens.colors.surface,
  toolbarSurfaceBg: androidx.compose.ui.graphics.Color = VeilThemeTokens.colors.surface,
  contentInk: androidx.compose.ui.graphics.Color = VeilThemeTokens.colors.text,
  mutedInk: androidx.compose.ui.graphics.Color = VeilThemeTokens.colors.muted,
  backgroundPattern: String = "none",
  onRecordWheelColor: (Int) -> Unit = {},
  onBack: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = VeilThemeTokens.colors
  var isRunningDrawOcr by remember { mutableStateOf(false) }
  var fullDrawOcrText by remember { mutableStateOf<String?>(null) }

  fun exitFullDrawToEditor() {
    state.isFullPageDraw = false
    state.promoteFullPageStrokesToInlineBlock()
    state.persistNote()
  }

  BackHandler {
    if (fullDrawOcrText != null) {
      fullDrawOcrText = null
    } else {
      exitFullDrawToEditor()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    FullPageDrawingCanvas(
      strokes = state.strokes,
      selectedTool = state.selectedTool,
      selectedStrokeStyle = state.selectedStrokeStyle,
      selectedColorIndex = state.selectedColorIndex,
      customColorArgb = state.customDrawColorArgb,
      recentWheelColors = recentWheelColors,
      toolStrokeSizes = state.toolStrokeSizes,
      showDotGrid = state.showFullDrawGrid,
      activeStamp = state.activeStamp,
      stampSizeNorm = state.stampSizeNorm,
      ocrEnabled = ocrEnabled,
      canvasBg = canvasBg,
      toolbarSurfaceBg = toolbarSurfaceBg,
      contentInk = contentInk,
      mutedInk = mutedInk,
      backgroundPattern = backgroundPattern,
      onToggleDotGrid = { state.showFullDrawGrid = !state.showFullDrawGrid },
      onCanvasAspectRatioChanged = { ar ->
        if (ar in 0.25f..2.5f) {
          state.fullPageCanvasAspectRatio = ar
        }
      },
      onCopyTextFromDrawing = {
        if (!isRunningDrawOcr && state.strokes.isNotEmpty()) {
          isRunningDrawOcr = true
          scope.launch {
            val res = NoteImageHelper.extractTextFromDrawingStrokes(
              context = context,
              strokes = state.strokes,
              aspectRatio = state.fullPageCanvasAspectRatio
            )
            isRunningDrawOcr = false
            res.onSuccess { ocr ->
              if (ocr.fullText.isNotBlank()) {
                fullDrawOcrText = ocr.fullText
              } else {
                Toast.makeText(context, "No handwriting detected", Toast.LENGTH_SHORT).show()
              }
            }.onFailure {
              Toast.makeText(context, "No handwriting detected", Toast.LENGTH_SHORT).show()
            }
          }
        }
      },
      onSelectStrokeStyle = { state.selectedStrokeStyle = it },
      onSelectStamp = { state.activeStamp = it },
      onStampSizeChange = { state.stampSizeNorm = it },
      onStrokeSizeChange = { tool, size ->
        state.toolStrokeSizes = state.toolStrokeSizes + (tool to size)
      },
      onAddStroke = { stroke ->
        state.strokes = state.strokes + stroke
        state.undoneStrokes = emptyList()
      },
      onReplaceLastStroke = { raw ->
        if (state.strokes.isNotEmpty()) {
          state.strokes = state.strokes.dropLast(1) + raw
        }
      },
      onUpdateStrokeAt = { index, updated ->
        if (index in state.strokes.indices) {
          state.strokes = state.strokes.toMutableList().apply { this[index] = updated }
        }
      },
      onDeleteStrokeAt = { index ->
        if (index in state.strokes.indices) {
          val removed = state.strokes[index]
          state.strokes = state.strokes.toMutableList().apply { removeAt(index) }
          state.undoneStrokes = state.undoneStrokes + removed
        }
      },
      onPersistStrokes = {
        state.persistNote()
      },
      onSelectTool = {
        state.selectedTool = it
        state.activeStamp = null
      },
      onSelectColor = {
        state.selectedColorIndex = it
        state.customDrawColorArgb = 0
        if (state.selectedTool == EditorDrawTool.ERASER) state.selectedTool = EditorDrawTool.PEN
      },
      onSelectCustomColor = { argb ->
        state.customDrawColorArgb = argb
        if (state.selectedTool == EditorDrawTool.ERASER) state.selectedTool = EditorDrawTool.PEN
      },
      onRecordWheelColor = onRecordWheelColor,
      onUndo = {
        if (state.strokes.isNotEmpty()) {
          val last = state.strokes.last()
          state.strokes = state.strokes.dropLast(1)
          state.undoneStrokes = state.undoneStrokes + last
        }
      },
      onRedo = {
        if (state.undoneStrokes.isNotEmpty()) {
          val restored = state.undoneStrokes.last()
          state.undoneStrokes = state.undoneStrokes.dropLast(1)
          state.strokes = state.strokes + restored
        }
      },
      canUndo = state.strokes.isNotEmpty(),
      canRedo = state.undoneStrokes.isNotEmpty(),
      onBackAndDone = {
        exitFullDrawToEditor()
      },
      onSwitchToTextNote = {
        exitFullDrawToEditor()
      }
    )

    if (isRunningDrawOcr) {
      Row(
        modifier = Modifier
          .align(Alignment.Center)
          .clip(RoundedCornerShape(20.dp))
          .background(colors.surface.copy(alpha = 0.96f))
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          color = colors.accent,
          strokeWidth = 2.dp
        )
        Text("Scanning handwriting…", style = VeilTextStyles.cardTitle, color = colors.text)
      }
    }

    val detected = fullDrawOcrText
    if (detected != null) {
      OcrTextViewSheet(
        initialText = detected,
        onCopy = { text ->
          NoteImageHelper.copyTextToClipboard(context, "Extracted Text", text)
          fullDrawOcrText = null
          Toast.makeText(context, "Extracted text copied", Toast.LENGTH_SHORT).show()
        },
        onInsertIntoNote = { text ->
          fullDrawOcrText = null
          state.isFullPageDraw = false
          state.promoteFullPageStrokesToInlineBlock()
          state.appendTextToActiveBlock(text, doubleNewline = true)
          state.persistNote()
          Toast.makeText(context, "Inserted into note", Toast.LENGTH_SHORT).show()
        },
        onDismiss = { fullDrawOcrText = null }
      )
    }
  }
}
