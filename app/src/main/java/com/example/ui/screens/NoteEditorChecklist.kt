package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItemData
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NoteEditorChecklistSection(
  checklistItems: List<ChecklistItemData>,
  moveTickedToBottom: Boolean,
  isReadOnlyMode: Boolean,
  onToggleChecklistItem: (Long) -> Unit,
  onUpdateChecklistItem: (Long, String) -> Unit,
  onDeleteChecklistItem: (Long) -> Unit,
  onAddChecklistItem: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val activeFontFamily = LocalVeilFontFamily.current
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  // Briefly holds newly ticked items in their original slot so the smooth strike-through
  // + subtle fade animation plays before sliding the item to the bottom of the list.
  var holdingInPlaceIds by remember { mutableStateOf(emptySet<Long>()) }

  val orderedChecklist = remember(checklistItems, moveTickedToBottom, holdingInPlaceIds) {
    if (moveTickedToBottom) {
      val topGroup = checklistItems.filter { !it.checked || holdingInPlaceIds.contains(it.id) }
      val bottomGroup = checklistItems.filter { it.checked && !holdingInPlaceIds.contains(it.id) }
      topGroup + bottomGroup
    } else {
      checklistItems
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    orderedChecklist.forEach { item ->
      key(item.id) {
        val translationYAnim = remember { Animatable(0f) }
        var lastParentY by remember { mutableStateOf<Float?>(null) }

        val strikeProgress by animateFloatAsState(
          targetValue = if (item.checked) 1f else 0f,
          animationSpec = tween(durationMillis = if (reduceMotion) 0 else 210, easing = VeilEasing),
          label = "checklist_strike_progress"
        )
        val itemAlpha by animateFloatAsState(
          targetValue = if (item.checked) 0.54f else 1f,
          animationSpec = tween(durationMillis = if (reduceMotion) 0 else 210, easing = VeilEasing),
          label = "checklist_fade_alpha"
        )
        var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .onPlaced { coords ->
              val currentY = coords.positionInParent().y
              val previousY = lastParentY
              if (!reduceMotion && previousY != null && previousY != currentY) {
                val deltaY = previousY - currentY
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                  translationYAnim.snapTo(translationYAnim.value + deltaY)
                  translationYAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                      dampingRatio = Spring.DampingRatioNoBouncy,
                      stiffness = Spring.StiffnessMediumLow
                    )
                  )
                }
              }
              lastParentY = currentY
            }
            .graphicsLayer {
              translationY = translationYAnim.value
              alpha = itemAlpha
            },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .tactilePress(
                scaleDown = 0.85f,
                enabled = !isReadOnlyMode,
                hapticOnClick = true,
                role = Role.Checkbox
              ) {
                val becomingChecked = !item.checked
                if (becomingChecked && moveTickedToBottom && !reduceMotion) {
                  holdingInPlaceIds = holdingInPlaceIds + item.id
                  onToggleChecklistItem(item.id)
                  scope.launch {
                    delay(250L)
                    holdingInPlaceIds = holdingInPlaceIds - item.id
                  }
                } else {
                  holdingInPlaceIds = holdingInPlaceIds - item.id
                  onToggleChecklistItem(item.id)
                }
              },
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.ChecklistCircle(
              checked = item.checked,
              tint = colors.muted,
              accent = colors.accent
            )
          }

          val textColor = if (item.checked) colors.muted else colors.text
          val strikeModifier = Modifier.drawWithContent {
            drawContent()
            if (strikeProgress > 0f) {
              val layout = textLayout
              if (layout != null && layout.lineCount > 0) {
                val strokeWidth = 1.6.dp.toPx()
                for (line in 0 until layout.lineCount) {
                  val startX = layout.getLineLeft(line)
                  val endX = layout.getLineRight(line)
                  val centerY = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
                  val animatedEndX = startX + ((endX - startX) * strikeProgress)
                  if (animatedEndX > startX) {
                    drawLine(
                      color = textColor,
                      start = Offset(startX, centerY),
                      end = Offset(animatedEndX, centerY),
                      strokeWidth = strokeWidth,
                      cap = StrokeCap.Round
                    )
                  }
                }
              }
            }
          }

          if (isReadOnlyMode) {
            Text(
              text = item.text,
              fontFamily = activeFontFamily,
              style = VeilThemeTokens.editorBodyStyle.copy(
                color = textColor,
                fontFamily = activeFontFamily
              ),
              onTextLayout = { textLayout = it },
              modifier = Modifier
                .weight(1f)
                .then(strikeModifier)
            )
          } else {
            BasicTextField(
              value = item.text,
              onValueChange = { onUpdateChecklistItem(item.id, it) },
              textStyle = VeilThemeTokens.editorBodyStyle.copy(
                color = textColor,
                fontFamily = activeFontFamily
              ),
              cursorBrush = SolidColor(colors.accent),
              onTextLayout = { textLayout = it },
              decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                  if (item.text.isEmpty()) {
                    Text(
                      text = "List item",
                      fontFamily = activeFontFamily,
                      style = VeilThemeTokens.editorBodyStyle.copy(fontFamily = activeFontFamily),
                      color = colors.muted.copy(alpha = 0.5f)
                    )
                  }
                  inner()
                }
              },
              modifier = Modifier
                .weight(1f)
                .then(strikeModifier)
                .testTag("checklist_item_input_${item.id}")
            )

            Box(
              modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onDeleteChecklistItem(item.id)
                },
              contentAlignment = Alignment.Center
            ) {
              VeilIcons.Close(tint = colors.muted, size = 15.dp)
            }
          }
        }
      }
    }

    if (!isReadOnlyMode) {
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onAddChecklistItem)
          .padding(vertical = 8.dp, horizontal = 4.dp)
          .testTag("add_checklist_item_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        VeilIcons.Plus(tint = colors.accent, size = 18.dp)
        Text(
          text = "Add item",
          fontFamily = activeFontFamily,
          style = VeilThemeTokens.cardBodyStyle.copy(fontFamily = activeFontFamily),
          color = colors.accent
        )
      }
    }
  }
}
