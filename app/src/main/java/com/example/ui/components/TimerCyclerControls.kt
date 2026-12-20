package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

const val MAX_TIMER_SECONDS = 7 * 24 * 3600 // 604,800s = 7 days
const val MAX_TIMER_MILLIS = 7L * 24L * 60L * 60L * 1000L

private val SEC_CYCLE = listOf(10, 15, 30)
private val MIN_CYCLE = listOf(60, 120, 300)
private val HOUR_CYCLE = listOf(3600, 7200, 21600)

fun formatCompactTimerLabel(seconds: Int): String {
  if (seconds <= 0) return "Off"
  val clamped = seconds.coerceIn(1, MAX_TIMER_SECONDS)
  return when {
    clamped % 86_400 == 0 -> "${clamped / 86_400}d"
    clamped % 3_600 == 0 -> "${clamped / 3_600}h"
    clamped % 60 == 0 -> "${clamped / 60}m"
    clamped < 60 -> "${clamped}s"
    else -> "${clamped / 60}m"
  }
}

@Composable
fun CyclingTimerAndScreenshotControls(
  timerSeconds: Int,
  preventScreenshot: Boolean,
  title: String,
  inactiveSubtitle: String,
  contentInk: Color,
  mutedInk: Color,
  surfaceBgColor: Color,
  sheetBgColor: Color = VeilThemeTokens.colors.surface,
  testTagPrefix: String = "timer",
  onChange: (newTimerSeconds: Int, newPreventScreenshot: Boolean) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  var showCustomDialog by remember { mutableStateOf(false) }

  val clampedSec = timerSeconds.coerceIn(0, MAX_TIMER_SECONDS)
  val effectivePreventSs = preventScreenshot || clampedSec > 0

  val inSecSlot = clampedSec in SEC_CYCLE
  val inMinSlot = clampedSec in MIN_CYCLE
  val inHourSlot = clampedSec in HOUR_CYCLE
  val isCustomActive = clampedSec > 0 && !inSecSlot && !inMinSlot && !inHourSlot

  val slot2Label = if (inSecSlot) formatCompactTimerLabel(clampedSec) else "10s"
  val slot3Label = if (inMinSlot) formatCompactTimerLabel(clampedSec) else "1m"
  val slot4Label = when {
    inHourSlot -> formatCompactTimerLabel(clampedSec)
    isCustomActive -> formatCompactTimerLabel(clampedSec)
    else -> "1h"
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = title,
          style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
          color = contentInk
        )
        Text(
          text = if (clampedSec > 0) "Auto-deletes in ${formatCompactTimerLabel(clampedSec)} · Tap to cycle" else inactiveSubtitle,
          style = VeilTextStyles.meta.copy(fontSize = 11.sp),
          color = mutedInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        TimerSlotPill(
          label = "Off",
          active = clampedSec == 0,
          contentInk = contentInk,
          surfaceBgColor = surfaceBgColor,
          modifier = Modifier
            .weight(1f)
            .testTag("${testTagPrefix}_slot_off"),
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(0, preventScreenshot)
          }
        )

        TimerSlotPill(
          label = slot2Label,
          active = inSecSlot,
          contentInk = contentInk,
          surfaceBgColor = surfaceBgColor,
          modifier = Modifier
            .weight(1f)
            .testTag("${testTagPrefix}_slot_sec"),
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val next = if (inSecSlot) {
              val idx = SEC_CYCLE.indexOf(clampedSec)
              SEC_CYCLE[(idx + 1) % SEC_CYCLE.size]
            } else {
              SEC_CYCLE.first()
            }
            onChange(next, true)
          }
        )

        TimerSlotPill(
          label = slot3Label,
          active = inMinSlot,
          contentInk = contentInk,
          surfaceBgColor = surfaceBgColor,
          modifier = Modifier
            .weight(1f)
            .testTag("${testTagPrefix}_slot_min"),
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val next = if (inMinSlot) {
              val idx = MIN_CYCLE.indexOf(clampedSec)
              MIN_CYCLE[(idx + 1) % MIN_CYCLE.size]
            } else {
              MIN_CYCLE.first()
            }
            onChange(next, true)
          }
        )

        TimerSlotPill(
          label = slot4Label,
          active = inHourSlot || isCustomActive,
          contentInk = contentInk,
          surfaceBgColor = surfaceBgColor,
          modifier = Modifier
            .weight(1f)
            .testTag("${testTagPrefix}_slot_hour"),
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            when {
              clampedSec == HOUR_CYCLE[0] -> onChange(HOUR_CYCLE[1], true)
              clampedSec == HOUR_CYCLE[1] -> onChange(HOUR_CYCLE[2], true)
              clampedSec == HOUR_CYCLE[2] || isCustomActive -> showCustomDialog = true
              else -> onChange(HOUR_CYCLE[0], true)
            }
          }
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(surfaceBgColor.copy(alpha = 0.72f))
        .clickable(enabled = clampedSec == 0) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onChange(0, !effectivePreventSs)
        }
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("${testTagPrefix}_prevent_screenshot_row"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        VeilIcons.ShieldCheckOutline(
          tint = if (effectivePreventSs) colors.accent else mutedInk,
          size = 18.dp
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Prevent Screenshot",
            style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = contentInk
          )
          Text(
            text = if (clampedSec > 0) "Required while timer is active" else "Block screenshots & screen capture",
            style = VeilTextStyles.meta.copy(fontSize = 11.sp),
            color = mutedInk
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Switch(
        checked = effectivePreventSs,
        onCheckedChange = { checked ->
          if (clampedSec == 0) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(0, checked)
          }
        },
        enabled = clampedSec == 0,
        colors = SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = colors.accent,
          disabledCheckedThumbColor = Color.White.copy(alpha = 0.9f),
          disabledCheckedTrackColor = colors.accent.copy(alpha = 0.6f)
        ),
        modifier = Modifier.testTag("${testTagPrefix}_prevent_screenshot_switch")
      )
    }
  }

  if (showCustomDialog) {
    CustomTimerDurationDialog(
      initialSeconds = clampedSec.takeIf { it > 0 } ?: 3600,
      sheetBgColor = sheetBgColor,
      surfaceBgColor = surfaceBgColor,
      contentInk = contentInk,
      mutedInk = mutedInk,
      onApply = { chosenSec ->
        showCustomDialog = false
        onChange(chosenSec.coerceIn(1, MAX_TIMER_SECONDS), true)
      },
      onDismiss = { showCustomDialog = false }
    )
  }
}

@Composable
private fun TimerSlotPill(
  label: String,
  active: Boolean,
  contentInk: Color,
  surfaceBgColor: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  Box(
    modifier = modifier
      .height(36.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (active) colors.accentContainer else surfaceBgColor)
      .border(
        width = 1.dp,
        color = if (active) colors.accent.copy(alpha = 0.7f) else contentInk.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp)
      )
      .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(
        fontSize = 12.5.sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
      ),
      color = if (active) colors.onAccentContainer else contentInk,
      maxLines = 1
    )
  }
}
