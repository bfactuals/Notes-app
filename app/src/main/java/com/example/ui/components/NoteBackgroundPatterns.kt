package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NotePatternOrder
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.ui.theme.parseCustomNoteHex
import kotlin.math.PI
import kotlin.math.sin

/**
 * Spring-based tactile press modifier so every button, swatch, and card feels plush and responsive.
 */
fun Modifier.tactilePress(
  scaleDown: Float = 0.94f,
  enabled: Boolean = true,
  hapticOnClick: Boolean = false,
  role: Role? = Role.Button,
  onClick: () -> Unit
): Modifier = composed {
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && !reduceMotion) scaleDown else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium
    ),
    label = "tactile_press_scale"
  )
  this
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clickable(
      enabled = enabled,
      interactionSource = interactionSource,
      indication = ripple(),
      role = role,
      onClick = {
        if (hapticOnClick) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onClick()
      }
    )
}

/**
 * Subtle aesthetic Keep-style vector note backgrounds drawn crisply via Modifier.drawWithCache
 * with zero drawable bloat and zero typing lag.
 */
@Composable
fun NoteBackgroundPatternOverlay(
  pattern: String,
  tint: Color,
  modifier: Modifier = Modifier,
  alphaScale: Float = 1f,
  isFullEditor: Boolean = false
) {
  if (pattern.isBlank() || pattern == "none") return
  Spacer(
    modifier = modifier
      .graphicsLayer {
        if (!isFullEditor) {
          compositingStrategy = CompositingStrategy.Offscreen
        }
      }
      .noteVectorBackground(
        pattern = pattern,
        tint = tint,
        alphaScale = alphaScale,
        isFullEditor = isFullEditor
      )
  )
}

fun patternDisplayName(key: String): String = when (key.lowercase()) {
  "curled_cat" -> "Curled Cat"
  "dots" -> "Dots"
  "grid" -> "Grid"
  "lines" -> "Ruled"
  "waves" -> "Ocean Waves"
  "stars" -> "Cosmos"
  "iso_dots" -> "Iso Dots"
  "cornell" -> "Cornell"
  "honeycomb" -> "Honeycomb"
  "lotus" -> "Lotus"
  "rose" -> "Blooming Rose"
  "tulip" -> "Tulip Bouquet"
  "cherry_blossom" -> "Cherry Blossom"
  "sunflower" -> "Sunflower"
  "lavender" -> "Lavender"
  "monstera" -> "Monstera"
  "fern" -> "Fern Leaf"
  "botanical" -> "Botanical"
  "hearts" -> "Hearts"
  "butterflies" -> "Butterflies"
  "feathers" -> "Feathers"
  "sparkles" -> "Sparkles"
  "moon_stars" -> "Starry Moon"
  "mountains" -> "Mountains"
  "cloudscape" -> "Cloudscape"
  "raindrops" -> "Raindrops"
  "origami" -> "Origami"
  "fireworks" -> "Fireworks"
  "confetti" -> "Confetti"
  else -> "Plain"
}

/**
 * Clean Tinted Color & Background Pattern Picker shared by Note Editor and Home Selection Bar.
 */
@Composable
fun NoteColorAndPatternPickerContent(
  selectedColor: String,
  selectedPattern: String,
  recentNoteTintColors: List<Int> = emptyList(),
  onRecordRecentNoteTintColor: (Int) -> Unit = {},
  onSelectColor: (String) -> Unit,
  onSelectPattern: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val pickerInk = colors.noteOnSurfaceColor(selectedColor)
  val pickerMuted = colors.noteMutedOnSurfaceColor(selectedColor)
  var showTintColorWheel by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = "Tinted",
      style = VeilTextStyles.sectionLabel,
      color = pickerMuted,
      modifier = Modifier.padding(horizontal = 20.dp)
    )
    NoteTintColorPaletteRow(
      selectedColor = selectedColor,
      recentNoteTintColors = recentNoteTintColors,
      pickerInk = pickerInk,
      onSelectColor = onSelectColor,
      onOpenColorWheel = { showTintColorWheel = true }
    )

    Text(
      text = "Background",
      style = VeilTextStyles.sectionLabel,
      color = pickerMuted,
      modifier = Modifier.padding(horizontal = 20.dp)
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      items(NotePatternOrder, key = { it }) { patKey ->
        val isSelected = selectedPattern == patKey
        val previewBg = colors.noteCardColor(selectedColor)
        val previewInk = colors.noteOnSurfaceColor(selectedColor)
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Box(
            modifier = Modifier
              .size(width = 60.dp, height = 46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(previewBg)
              .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) previewInk else pickerInk.copy(alpha = 0.22f),
                shape = RoundedCornerShape(14.dp)
              )
              .tactilePress(scaleDown = 0.92f, hapticOnClick = true) {
                onSelectPattern(patKey)
              }
              .testTag("pattern_swatch_$patKey"),
            contentAlignment = Alignment.Center
          ) {
            NoteBackgroundPatternOverlay(
              pattern = patKey,
              tint = previewInk,
              alphaScale = 1.6f,
              modifier = Modifier.fillMaxSize()
            )
            if (isSelected) {
              VeilIcons.CheckOutline(tint = previewInk, size = 16.dp)
            }
          }
          Text(
            text = patternDisplayName(patKey),
            style = VeilTextStyles.labelChip,
            color = if (isSelected) pickerInk else pickerMuted
          )
        }
      }
    }
  }

  if (showTintColorWheel) {
    val beforeWheelColor = remember(showTintColorWheel) { selectedColor }
    val existingHex = if (beforeWheelColor.startsWith("tint:", ignoreCase = true)) {
      parseCustomNoteHex(beforeWheelColor.substringAfter(":"))
    } else null
    RainbowColorWheelDialog(
      title = "Tinted Color",
      initialColor = existingHex ?: colors.accent,
      showAlpha = false,
      containerColor = colors.noteSheetColor(selectedColor),
      contentColor = pickerInk,
      onLiveColorChange = { live ->
        val rgb = live.toArgb() and 0x00FFFFFF
        onSelectColor(String.format("tint:#%06X", rgb))
      },
      onSelectColor = { chosen ->
        val argb = chosen.toArgb()
        val rgb = argb and 0x00FFFFFF
        val hex = String.format("#%06X", rgb)
        onRecordRecentNoteTintColor(argb)
        onSelectColor("tint:$hex")
        showTintColorWheel = false
      },
      onDismiss = {
        onSelectColor(beforeWheelColor)
        showTintColorWheel = false
      }
    )
  }
}
