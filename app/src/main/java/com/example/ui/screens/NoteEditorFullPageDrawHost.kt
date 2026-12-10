package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.ui.components.FullPageDrawingCanvas

@Composable
fun NoteEditorFullPageDrawHost(
  state: NoteEditorState,
  onBack: () -> Unit
) {
  FullPageDrawingCanvas(
    strokes = state.strokes,
    selectedTool = state.selectedTool,
    selectedColorIndex = state.selectedColorIndex,
    toolStrokeSizes = state.toolStrokeSizes,
    onStrokeSizeChange = { tool, size ->
      state.toolStrokeSizes = state.toolStrokeSizes + (tool to size)
    },
    onAddStroke = { stroke ->
      state.strokes = state.strokes + stroke
      state.undoneStrokes = emptyList()
    },
    onSelectTool = { state.selectedTool = it },
    onSelectColor = { state.selectedColorIndex = it },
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
      if (state.combinedBodyText().isNotBlank() || state.checklistItems.isNotEmpty() || state.imagePaths.isNotEmpty()) {
        state.isFullPageDraw = false
        state.promoteFullPageStrokesToInlineBlock()
      } else {
        state.persistNote()
        onBack()
      }
    },
    onSwitchToTextNote = {
      state.isFullPageDraw = false
      state.promoteFullPageStrokesToInlineBlock()
    }
  )
}
