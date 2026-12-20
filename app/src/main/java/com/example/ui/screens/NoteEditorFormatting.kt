package com.example.ui.screens

import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.ProFeaturesConfig
import com.example.data.RichSpanData
import com.example.ui.components.RichStyle
import com.example.ui.components.adjustRichFormatOnTextChange
import com.example.ui.components.applyHeadingToSelection
import com.example.ui.components.evaluateInlineMathIfTriggered
import com.example.ui.components.lineIndicesForSelection
import com.example.ui.components.removeHighlightOverRange
import com.example.ui.components.stylesActiveAtCursor
import com.example.ui.components.toggleHighlightColorOverRange
import com.example.ui.components.toggleStyleOverRange
import kotlin.math.abs

data class TextHistorySnapshot(
  val text: String,
  val selection: TextRange,
  val spans: List<RichSpanData>,
  val headings: Map<Int, Int>
)

class NoteEditorFormattingController(
  private val getContentField: () -> TextFieldValue,
  private val setContentField: (TextFieldValue) -> Unit,
  private val getRichSpans: () -> List<RichSpanData>,
  private val setRichSpans: (List<RichSpanData>) -> Unit,
  private val getLineHeadings: () -> Map<Int, Int>,
  private val setLineHeadings: (Map<Int, Int>) -> Unit,
  private val getPendingInlineStyles: () -> Set<String>,
  private val setPendingInlineStyles: (Set<String>) -> Unit,
  private val getTextUndoStack: () -> List<TextHistorySnapshot>,
  private val setTextUndoStack: (List<TextHistorySnapshot>) -> Unit,
  private val getTextRedoStack: () -> List<TextHistorySnapshot>,
  private val setTextRedoStack: (List<TextHistorySnapshot>) -> Unit,
  private val getLastUndoPushTime: () -> Long,
  private val setLastUndoPushTime: (Long) -> Unit,
  private val getLastNonEmptySelection: () -> TextRange,
  private val setLastNonEmptySelection: (TextRange) -> Unit,
  private val getLastNonEmptySelectionMs: () -> Long,
  private val setLastNonEmptySelectionMs: (Long) -> Unit,
  private val haptic: HapticFeedback,
  private val focusManager: FocusManager,
  private val keyboardController: SoftwareKeyboardController?,
  private val textToolbar: TextToolbar,
  private val proFeatures: ProFeaturesConfig,
  private val onSpansOrHeadingsChanged: () -> Unit = {}
) {
  fun pushTextUndoSnapshot(force: Boolean = false, prevText: String = getContentField().text, nextText: String = getContentField().text) {
    val now = System.currentTimeMillis()
    val lenDiff = abs(nextText.length - prevText.length)
    val wordBoundary = nextText.endsWith(" ") || nextText.endsWith("\n") || prevText.endsWith("\n")
    val shouldPush = force ||
      getTextUndoStack().isEmpty() ||
      lenDiff > 1 ||
      wordBoundary ||
      (now - getLastUndoPushTime()) > 650L

    if (shouldPush) {
      val snapshot = TextHistorySnapshot(
        text = getContentField().text,
        selection = getContentField().selection,
        spans = getRichSpans(),
        headings = getLineHeadings()
      )
      if (getTextUndoStack().lastOrNull() != snapshot) {
        setTextUndoStack((getTextUndoStack() + snapshot).takeLast(60))
      }
      setLastUndoPushTime(now)
    }
  }

  fun handleBodyChange(newValue: TextFieldValue) {
    val oldText = getContentField().text
    val newText = newValue.text
    if (oldText != newText) {
      pushTextUndoSnapshot(force = false, prevText = oldText, nextText = newText)
      val activeForTyping = if (getContentField().selection.collapsed) {
        getPendingInlineStyles()
      } else {
        stylesActiveAtCursor(getRichSpans(), getContentField().selection, oldText.length)
      }

      if (proFeatures.inlineCalcEnabled && newValue.selection.collapsed) {
        val calcResult = evaluateInlineMathIfTriggered(oldText, newText, newValue.selection.start)
        if (calcResult != null) {
          val (calcSpans, calcHeadings) = adjustRichFormatOnTextChange(
            oldText = oldText,
            newText = calcResult.updatedText,
            oldSpans = getRichSpans(),
            oldHeadings = getLineHeadings(),
            activeStyles = activeForTyping
          )
          setRichSpans(calcSpans)
          setLineHeadings(calcHeadings)
          setContentField(
            TextFieldValue(
              text = calcResult.updatedText,
              selection = TextRange(calcResult.newCursorPos)
            )
          )
          setTextRedoStack(emptyList())
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          return
        }
      }

      val (nextSpans, nextHeadings) = adjustRichFormatOnTextChange(
        oldText = oldText,
        newText = newText,
        oldSpans = getRichSpans(),
        oldHeadings = getLineHeadings(),
        activeStyles = activeForTyping
      )
      setRichSpans(nextSpans)
      setLineHeadings(nextHeadings)
      setContentField(newValue)
      setLastNonEmptySelection(TextRange.Zero)
      setTextRedoStack(emptyList())
    } else {
      setContentField(newValue)
      if (!newValue.selection.collapsed) {
        setLastNonEmptySelection(newValue.selection)
        setLastNonEmptySelectionMs(System.currentTimeMillis())
      }
      setPendingInlineStyles(stylesActiveAtCursor(getRichSpans(), newValue.selection, newText.length))
    }
  }

  fun dismissKeyboardAndSelection() {
    textToolbar.hide()
    val cur = getContentField()
    if (!cur.selection.collapsed) {
      setContentField(cur.copy(selection = TextRange(cur.selection.end)))
    }
    setLastNonEmptySelection(TextRange.Zero)
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
  }

  fun resolveEffectiveSelection(): TextRange {
    val cur = getContentField().selection
    if (!cur.collapsed) return cur
    val recent = getLastNonEmptySelection()
    val withinWindow = (System.currentTimeMillis() - getLastNonEmptySelectionMs()) < 30_000L
    return if (!recent.collapsed && withinWindow && recent.max <= getContentField().text.length) {
      recent
    } else {
      cur
    }
  }

  fun performTextUndo() {
    val prev = getTextUndoStack().lastOrNull() ?: return
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    val current = TextHistorySnapshot(
      text = getContentField().text,
      selection = getContentField().selection,
      spans = getRichSpans(),
      headings = getLineHeadings()
    )
    setTextRedoStack((getTextRedoStack() + current).takeLast(60))
    setTextUndoStack(getTextUndoStack().dropLast(1))
    setContentField(TextFieldValue(prev.text, selection = prev.selection))
    setRichSpans(prev.spans)
    setLineHeadings(prev.headings)
    setPendingInlineStyles(stylesActiveAtCursor(prev.spans, prev.selection, prev.text.length))
  }

  fun performTextRedo() {
    val next = getTextRedoStack().lastOrNull() ?: return
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    val current = TextHistorySnapshot(
      text = getContentField().text,
      selection = getContentField().selection,
      spans = getRichSpans(),
      headings = getLineHeadings()
    )
    setTextUndoStack((getTextUndoStack() + current).takeLast(60))
    setTextRedoStack(getTextRedoStack().dropLast(1))
    setContentField(TextFieldValue(next.text, selection = next.selection))
    setRichSpans(next.spans)
    setLineHeadings(next.headings)
    setPendingInlineStyles(stylesActiveAtCursor(next.spans, next.selection, next.text.length))
  }

  private fun preserveSelection(targetSel: TextRange) {
    val curField = getContentField()
    if (!targetSel.collapsed && targetSel.max <= curField.text.length) {
      if (curField.selection != targetSel) {
        setContentField(curField.copy(selection = targetSel))
      }
      setLastNonEmptySelection(targetSel)
      setLastNonEmptySelectionMs(System.currentTimeMillis())
    }
  }

  fun applyHeadingLevel(level: Int) {
    val targetSel = resolveEffectiveSelection()
    val lines = lineIndicesForSelection(getContentField().text, targetSel)
    val currentAllMatch = level != 0 && lines.all { (getLineHeadings()[it] ?: 0) == level }
    val resolvedLevel = if (currentAllMatch) 0 else level
    pushTextUndoSnapshot(force = true)
    setLineHeadings(
      applyHeadingToSelection(
        text = getContentField().text,
        selection = targetSel,
        currentHeadings = getLineHeadings(),
        level = resolvedLevel
      )
    )
    preserveSelection(targetSel)
    setTextRedoStack(emptyList())
    onSpansOrHeadingsChanged()
  }

  fun toggleInlineRichStyle(style: String) {
    val targetSel = resolveEffectiveSelection()
    if (!targetSel.collapsed) {
      pushTextUndoSnapshot(force = true)
      val nextSpans = toggleStyleOverRange(
        spans = getRichSpans(),
        range = targetSel,
        style = style,
        textLength = getContentField().text.length
      )
      setRichSpans(nextSpans)
      preserveSelection(targetSel)
      setPendingInlineStyles(stylesActiveAtCursor(nextSpans, targetSel, getContentField().text.length))
      setTextRedoStack(emptyList())
      onSpansOrHeadingsChanged()
    } else {
      setPendingInlineStyles(
        if (style in getPendingInlineStyles()) {
          getPendingInlineStyles() - style
        } else {
          getPendingInlineStyles() + style
        }
      )
    }
  }

  fun toggleHighlightStyle(highlightStyle: String) {
    val targetSel = resolveEffectiveSelection()
    if (!targetSel.collapsed) {
      pushTextUndoSnapshot(force = true)
      val nextSpans = toggleHighlightColorOverRange(
        spans = getRichSpans(),
        range = targetSel,
        highlightStyle = highlightStyle,
        textLength = getContentField().text.length,
        forceApply = false
      )
      setRichSpans(nextSpans)
      preserveSelection(targetSel)
      setPendingInlineStyles(stylesActiveAtCursor(nextSpans, targetSel, getContentField().text.length))
      setTextRedoStack(emptyList())
      onSpansOrHeadingsChanged()
    } else {
      val currentPending = getPendingInlineStyles()
      val withoutHl = currentPending.filterNot { RichStyle.isHighlightStyle(it) }.toSet()
      setPendingInlineStyles(
        if (highlightStyle in currentPending) withoutHl else withoutHl + highlightStyle
      )
    }
  }

  fun applyHighlightColor(highlightStyle: String, explicitSelection: TextRange? = null) {
    val textLen = getContentField().text.length
    val targetSel = if (explicitSelection != null && !explicitSelection.collapsed && explicitSelection.max <= textLen) {
      explicitSelection
    } else {
      resolveEffectiveSelection()
    }
    if (!targetSel.collapsed) {
      pushTextUndoSnapshot(force = true)
      val nextSpans = toggleHighlightColorOverRange(
        spans = getRichSpans(),
        range = targetSel,
        highlightStyle = highlightStyle,
        textLength = textLen,
        forceApply = true
      )
      setRichSpans(nextSpans)
      preserveSelection(targetSel)
      setPendingInlineStyles(stylesActiveAtCursor(nextSpans, targetSel, textLen))
      setTextRedoStack(emptyList())
      onSpansOrHeadingsChanged()
    } else {
      val withoutHl = getPendingInlineStyles().filterNot { RichStyle.isHighlightStyle(it) }.toSet()
      setPendingInlineStyles(withoutHl + highlightStyle)
    }
  }

  fun removeHighlight() {
    val targetSel = resolveEffectiveSelection()
    if (!targetSel.collapsed) {
      pushTextUndoSnapshot(force = true)
      val nextSpans = removeHighlightOverRange(
        spans = getRichSpans(),
        range = targetSel,
        textLength = getContentField().text.length
      )
      setRichSpans(nextSpans)
      preserveSelection(targetSel)
      setPendingInlineStyles(stylesActiveAtCursor(nextSpans, targetSel, getContentField().text.length))
      setTextRedoStack(emptyList())
      onSpansOrHeadingsChanged()
    } else {
      setPendingInlineStyles(getPendingInlineStyles().filterNot { RichStyle.isHighlightStyle(it) }.toSet())
    }
  }
}
