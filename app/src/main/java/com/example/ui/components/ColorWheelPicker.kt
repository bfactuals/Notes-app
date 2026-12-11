package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilThemeTokens

/**
 * Reusable Drawing Color Palette Row:
 * 1. Keeps all existing preset drawing colors untouched in their exact order.
 * 2. Places the multi-color Rainbow Color Wheel swatch (no '+' sign) at the right end of presets.
 * 3. Appends 4 dynamic custom color slots at the very end for the 4 most recent wheel picks.
 */
@Composable
fun DrawingColorPaletteRow(
  strokePalette: List<Color>,
  selectedColorIndex: Int,
  customColorArgb: Int,
  recentWheelColors: List<Int>,
  onSelectPresetIndex: (Int) -> Unit,
  onSelectRecentColor: (Int) -> Unit,
  onOpenColorWheel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val slots = List(4) { slotIdx -> recentWheelColors.getOrNull(slotIdx) }
  val isWheelColorNotInSlots = customColorArgb != 0 && !recentWheelColors.contains(customColorArgb)

  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .testTag("drawing_color_palette_row"),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // 1. Existing preset drawing colors in exact original order
    itemsIndexed(strokePalette) { idx, dotColor ->
      val isSelected = customColorArgb == 0 && selectedColorIndex == idx
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .then(if (isSelected) Modifier.border(2.5.dp, colors.accent, CircleShape) else Modifier)
          .tactilePress(scaleDown = 0.86f, hapticOnClick = true, role = Role.Button) {
            onSelectPresetIndex(idx)
          }
          .semantics { contentDescription = "Preset ink color ${idx + 1}" }
          .testTag("draw_preset_color_$idx"),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(dotColor)
            .border(0.8.dp, colors.hiddenBorder.copy(alpha = 0.6f), CircleShape)
        )
      }
    }

    // 2. Rainbow Color Wheel swatch (no '+') right after presets
    item(key = "rainbow_wheel_swatch") {
      RainbowColorWheelSwatch(
        selected = isWheelColorNotInSlots,
        customColor = if (isWheelColorNotInSlots) Color(customColorArgb) else null,
        size = 30.dp,
        testTag = "draw_rainbow_color_wheel",
        onClick = onOpenColorWheel
      )
    }

    // 3. 4 dynamic custom color slots at the very end
    itemsIndexed(slots, key = { idx, _ -> "wheel_slot_$idx" }) { slotIdx, slotArgb ->
      val isFilled = slotArgb != null && slotArgb != 0
      val isSelected = isFilled && customColorArgb == slotArgb
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .then(if (isSelected) Modifier.border(2.5.dp, colors.accent, CircleShape) else Modifier)
          .tactilePress(scaleDown = 0.86f, hapticOnClick = true, role = Role.Button) {
            if (isFilled) {
              onSelectRecentColor(slotArgb!!)
            } else {
              onOpenColorWheel()
            }
          }
          .semantics {
            contentDescription = if (isFilled) "Recent custom color ${slotIdx + 1}" else "Empty custom color slot ${slotIdx + 1}"
          }
          .testTag("draw_recent_wheel_slot_$slotIdx"),
        contentAlignment = Alignment.Center
      ) {
        if (isFilled) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(Color(slotArgb!!))
              .border(0.8.dp, colors.hiddenBorder.copy(alpha = 0.6f), CircleShape)
          )
        } else {
          Canvas(modifier = Modifier.size(22.dp)) {
            drawCircle(
              color = colors.muted.copy(alpha = 0.35f),
              radius = size.minDimension * 0.45f,
              style = Stroke(
                width = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()), 0f)
              )
            )
          }
        }
      }
    }
  }
}

/**
 * Reusable Note Tinted Color Palette Row:
 * 1. Keeps all existing Tinted glass swatches untouched in exact order.
 * 2. Places the multi-color Rainbow Color Wheel swatch (no '+' sign) right after presets.
 * 3. Appends 4 dynamic custom tint slots at the very end persisted in VeilPreferences.
 */
@Composable
fun NoteTintColorPaletteRow(
  selectedColor: String,
  recentNoteTintColors: List<Int>,
  pickerInk: Color,
  onSelectColor: (String) -> Unit,
  onOpenColorWheel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val slots = List(4) { idx -> recentNoteTintColors.getOrNull(idx) }
  val slotKeys = slots.map { argb ->
    if (argb != null && argb != 0) String.format("tint:#%06X", argb and 0x00FFFFFF) else null
  }
  val isCustomTinted = selectedColor.startsWith("tint:", ignoreCase = true)
  val isWheelColorNotInSlots = isCustomTinted && slotKeys.none { it != null && it.equals(selectedColor, ignoreCase = true) }

  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .testTag("note_tint_color_palette_row"),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // 1. Existing Tinted swatches untouched
    items(
      count = com.example.ui.theme.NoteTintedColorOrder.size,
      key = { idx -> com.example.ui.theme.NoteTintedColorOrder[idx] }
    ) { idx ->
      val colKey = com.example.ui.theme.NoteTintedColorOrder[idx]
      val swatch = colors.noteCardColor(colKey)
      val checkTint = colors.noteOnSurfaceColor(colKey)
      val isSelected = selectedColor.equals(colKey, ignoreCase = true) ||
        (colKey == "plain" && selectedColor.equals("white", ignoreCase = true))
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(swatch)
          .border(
            width = if (isSelected) 2.5.dp else 1.dp,
            color = if (isSelected) colors.accent else pickerInk.copy(alpha = 0.22f),
            shape = CircleShape
          )
          .tactilePress(scaleDown = 0.88f, hapticOnClick = true) {
            onSelectColor(colKey)
          }
          .semantics { contentDescription = "Tinted color $colKey" }
          .testTag("color_swatch_$colKey"),
        contentAlignment = Alignment.Center
      ) {
        if (isSelected) {
          VeilIcons.CheckOutline(tint = checkTint, size = 15.dp)
        }
      }
    }

    // 2. Rainbow Color Wheel swatch (no '+') right after presets — equal 36.dp diameter
    item(key = "custom_tint_wheel") {
      RainbowColorWheelSwatch(
        selected = isWheelColorNotInSlots,
        customColor = if (isWheelColorNotInSlots) colors.noteCardColor(selectedColor) else null,
        size = 36.dp,
        fillFullCircle = true,
        testTag = "color_swatch_custom_tint",
        onClick = onOpenColorWheel
      )
    }

    // 3. 4 dynamic custom tint slots at the very end — equal 36.dp diameter
    itemsIndexed(slotKeys, key = { idx, _ -> "note_tint_slot_$idx" }) { slotIdx, slotKey ->
      val isFilled = slotKey != null
      val isSelected = isFilled && selectedColor.equals(slotKey, ignoreCase = true)
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .then(
            if (isFilled) {
              Modifier
                .background(colors.noteCardColor(slotKey!!))
                .border(
                  width = if (isSelected) 2.5.dp else 1.dp,
                  color = if (isSelected) colors.accent else pickerInk.copy(alpha = 0.22f),
                  shape = CircleShape
                )
            } else {
              Modifier
            }
          )
          .tactilePress(scaleDown = 0.88f, hapticOnClick = true) {
            if (isFilled) onSelectColor(slotKey!!) else onOpenColorWheel()
          }
          .semantics {
            contentDescription = if (isFilled) "Recent note tint ${slotIdx + 1}" else "Empty note tint slot ${slotIdx + 1}"
          }
          .testTag("note_recent_tint_slot_$slotIdx"),
        contentAlignment = Alignment.Center
      ) {
        if (isFilled) {
          if (isSelected) {
            VeilIcons.CheckOutline(tint = colors.noteOnSurfaceColor(slotKey!!), size = 15.dp)
          }
        } else {
          Canvas(modifier = Modifier.size(36.dp)) {
            val strokePx = 1.3.dp.toPx()
            drawCircle(
              color = pickerInk.copy(alpha = 0.30f),
              radius = size.minDimension * 0.5f - strokePx,
              style = Stroke(
                width = strokePx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5.dp.toPx(), 3.dp.toPx()), 0f)
              )
            )
          }
        }
      }
    }
  }
}
