package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
internal fun CustomTimerDurationDialog(
  initialSeconds: Int,
  sheetBgColor: Color,
  surfaceBgColor: Color,
  contentInk: Color,
  mutedInk: Color,
  onApply: (Int) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val initialUnit = when {
    initialSeconds >= 86_400 && initialSeconds % 86_400 == 0 -> 2
    initialSeconds >= 3_600 && initialSeconds % 3_600 == 0 -> 1
    else -> 0
  }
  val initialValue = when (initialUnit) {
    2 -> (initialSeconds / 86_400).coerceIn(1, 7)
    1 -> (initialSeconds / 3_600).coerceIn(1, 168)
    else -> (initialSeconds / 60).coerceIn(1, 10_080)
  }

  var selectedUnit by remember { mutableIntStateOf(initialUnit) }
  var rawInput by remember { mutableStateOf(initialValue.toString()) }

  val maxForUnit = when (selectedUnit) {
    2 -> 7
    1 -> 168
    else -> 10_080
  }
  val parsed = (rawInput.toIntOrNull() ?: 1).coerceIn(1, maxForUnit)
  val computedSeconds = when (selectedUnit) {
    2 -> parsed * 86_400
    1 -> parsed * 3_600
    else -> parsed * 60
  }.coerceIn(1, MAX_TIMER_SECONDS)

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = sheetBgColor,
    titleContentColor = contentInk,
    textContentColor = contentInk,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text("Custom timer", style = VeilTextStyles.cardTitle)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Maximum allowed duration is 7 days.",
          style = VeilTextStyles.meta.copy(fontSize = 12.sp),
          color = mutedInk
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf("Minutes", "Hours", "Days").forEachIndexed { idx, label ->
            val active = selectedUnit == idx
            Box(
              modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) colors.accentContainer else surfaceBgColor)
                .border(
                  width = 1.dp,
                  color = if (active) colors.accent else contentInk.copy(alpha = 0.12f),
                  shape = RoundedCornerShape(10.dp)
                )
                .clickable(role = Role.Button) {
                  selectedUnit = idx
                  val nextMax = when (idx) {
                    2 -> 7
                    1 -> 168
                    else -> 10_080
                  }
                  val cur = rawInput.toIntOrNull() ?: 1
                  rawInput = cur.coerceIn(1, nextMax).toString()
                },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                style = VeilTextStyles.labelChip.copy(
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (active) colors.onAccentContainer else contentInk
              )
            }
          }
        }
        OutlinedTextField(
          value = rawInput,
          onValueChange = { next ->
            rawInput = next.filter { it.isDigit() }.take(5)
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          label = {
            Text(
              when (selectedUnit) {
                2 -> "Days (1–7)"
                1 -> "Hours (1–168)"
                else -> "Minutes (1–10080)"
              }
            )
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_timer_input")
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onApply(computedSeconds) },
        modifier = Modifier.testTag("custom_timer_apply")
      ) {
        Text("Set ${formatCompactTimerLabel(computedSeconds)}", color = colors.accent)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = mutedInk)
      }
    }
  )
}
