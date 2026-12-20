package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Card-free edge-to-edge Material You docked Note Editor Bottom Bar:
 * Each action icon sits inside its own individual soft circular tonal button (44.dp)
 * paired dynamically to the active note's color in Light and Dark modes.
 * Left: "+", [optional Timer], Color Palette, "Aa"
 * Right: "⋮" (Three-Dot Menu)
 */
@Composable
fun NoteEditorBottomBar(
  barBgColor: Color,
  tonalColor: Color,
  contentInk: Color = VeilThemeTokens.colors.text,
  isColoredNote: Boolean = false,
  isInsertOpen: Boolean,
  isPaletteOpen: Boolean,
  isFormatBarOpen: Boolean,
  isOverflowOpen: Boolean,
  isReadOnlyMode: Boolean,
  isReceivedProtected: Boolean = false,
  showTimerButton: Boolean = false,
  isTimerOpen: Boolean = false,
  hasActiveTimer: Boolean = false,
  onToggleInsert: () -> Unit,
  onToggleTimer: () -> Unit = {},
  onTogglePalette: () -> Unit,
  onToggleFormatBar: () -> Unit,
  onToggleOverflow: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isLightBar = barBgColor.luminance() > 0.45f
  Row(
    modifier = modifier
      .fillMaxWidth()
      .focusProperties { canFocus = false }
      .background(barBgColor)
      .pointerInput(Unit) { detectTapGestures { } }
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    // Left side: 1) "+", [optional Timer], 2) Color Palette, 3) "Aa"
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      EditorBottomTonalButton(
        active = isInsertOpen,
        enabled = !isReadOnlyMode,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        isLightBar = isLightBar,
        description = "Insert attachment or tool",
        tag = "editor_insert_plus_button",
        onClick = onToggleInsert
      ) { tint ->
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.7.dp, tint, RoundedCornerShape(6.dp)),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Plus(tint = tint, size = 14.dp)
        }
      }

      if (showTimerButton) {
        EditorBottomTonalButton(
          active = isTimerOpen || hasActiveTimer,
          enabled = true,
          tonalColor = tonalColor,
          contentInk = contentInk,
          isColoredNote = isColoredNote,
          isLightBar = isLightBar,
          description = "Self-destruct timer",
          tag = "editor_self_destruct_button",
          onClick = onToggleTimer
        ) { tint ->
          VeilIcons.HourglassOutline(tint = tint, size = 20.dp)
        }
      }

      EditorBottomTonalButton(
        active = isPaletteOpen,
        enabled = !isReceivedProtected,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        isLightBar = isLightBar,
        description = "Note colors and backgrounds",
        tag = "editor_color_button",
        onClick = onTogglePalette
      ) { tint ->
        VeilIcons.PaletteOutline(tint = tint, size = 20.dp)
      }

      EditorBottomTonalButton(
        active = isFormatBarOpen,
        enabled = !isReadOnlyMode && !isReceivedProtected,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        isLightBar = isLightBar,
        description = "Rich text formatting",
        tag = "editor_format_aa_button",
        onClick = onToggleFormatBar
      ) { tint ->
        Text(
          text = "Aa",
          style = VeilTextStyles.cardTitle.copy(
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp
          ),
          color = tint
        )
      }
    }

    // Right side: 4) "⋮" Three-Dot Menu
    EditorBottomTonalButton(
      active = isOverflowOpen,
      enabled = true,
      tonalColor = tonalColor,
      contentInk = contentInk,
      isColoredNote = isColoredNote,
      isLightBar = isLightBar,
      description = "More note options",
      tag = "editor_overflow_menu_button",
      onClick = onToggleOverflow
    ) { tint ->
      VeilIcons.MoreVert(tint = tint, size = 20.dp)
    }
  }
}

@Composable
private fun EditorBottomTonalButton(
  active: Boolean,
  enabled: Boolean = true,
  tonalColor: Color,
  contentInk: Color = VeilThemeTokens.colors.text,
  isColoredNote: Boolean = false,
  isLightBar: Boolean = true,
  description: String,
  tag: String,
  onClick: () -> Unit,
  content: @Composable (Color) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val activeBg = if (isColoredNote) {
    if (isLightBar) Color(0xFF1B1B2F) else Color(0xFFEDEDF7)
  } else {
    colors.accent
  }
  val activeFg = if (isColoredNote) {
    if (isLightBar) Color.White else Color(0xFF1B1B2F)
  } else {
    colors.onAccent
  }
  val containerBg = when {
    !enabled -> tonalColor.copy(alpha = 0.45f)
    active -> activeBg
    else -> tonalColor
  }
  val tint = when {
    !enabled -> contentInk.copy(alpha = 0.35f)
    active -> activeFg
    else -> contentInk
  }
  Box(
    modifier = Modifier
      .size(44.dp)
      .clip(CircleShape)
      .background(containerBg)
      .focusProperties { canFocus = false }
      .tactilePress(scaleDown = 0.88f, enabled = enabled, hapticOnClick = true, onClick = onClick)
      .semantics { contentDescription = description }
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    content(tint)
  }
}

/**
 * Seamless docked WYSIWYG Rich Text Formatting Bar toggled by "Aa" right above the bottom bar / keyboard.
 * Active buttons highlight with accent fill so users always see current heading & inline styles.
 */
@Composable
fun RichTextFormattingBar(
  sheetBg: Color,
  tonalColor: Color,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  activeHeadingLevel: Int,
  activeInlineStyles: Set<String>,
  activeHighlightStyle: String = RichStyle.HIGHLIGHT,
  onHeading1: () -> Unit,
  onHeading2: () -> Unit,
  onNormalText: () -> Unit,
  onBold: () -> Unit,
  onItalic: () -> Unit,
  onUnderline: () -> Unit,
  onStrikethrough: () -> Unit,
  onHighlight: () -> Unit,
  onSelectHighlightColor: (String) -> Unit = {},
  onOpenHighlightColorWheel: () -> Unit = {},
  onRemoveHighlight: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(18.dp)
  val borderColor = if (sheetBg.luminance() < 0.45f) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)
  var showHighlightPalette by remember { mutableStateOf(false) }
  val activeHighlightInSelection = activeInlineStyles.firstOrNull { RichStyle.isHighlightStyle(it) }
  val displayedHighlightStyle = activeHighlightInSelection ?: activeHighlightStyle

  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .focusProperties { canFocus = false }
      .shadow(
        elevation = 5.dp,
        shape = shape,
        ambientColor = colors.toolbarShadow,
        spotColor = colors.toolbarShadow
      )
      .clip(shape)
      .background(sheetBg)
      .border(1.dp, borderColor, shape)
      .pointerInput(Unit) { detectTapGestures { } }
      .padding(horizontal = 12.dp, vertical = 9.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    item {
      FormatChip(
        label = "H1",
        active = activeHeadingLevel == 1,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        weight = FontWeight.Bold,
        onClick = onHeading1,
        tag = "fmt_h1"
      )
    }
    item {
      FormatChip(
        label = "H2",
        active = activeHeadingLevel == 2,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        weight = FontWeight.SemiBold,
        onClick = onHeading2,
        tag = "fmt_h2"
      )
    }
    item {
      FormatChip(
        label = "Normal",
        active = activeHeadingLevel == 0,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        weight = FontWeight.Medium,
        onClick = onNormalText,
        tag = "fmt_normal"
      )
    }
    item {
      Box(
        modifier = Modifier
          .width(1.dp)
          .height(22.dp)
          .background(mutedInk.copy(alpha = 0.28f))
      )
    }
    item {
      FormatChip(
        label = "B",
        active = RichStyle.BOLD in activeInlineStyles,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        weight = FontWeight.Bold,
        onClick = onBold,
        tag = "fmt_bold"
      )
    }
    item {
      FormatChip(
        label = "I",
        active = RichStyle.ITALIC in activeInlineStyles,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        style = FontStyle.Italic,
        weight = FontWeight.SemiBold,
        onClick = onItalic,
        tag = "fmt_italic"
      )
    }
    item {
      FormatChip(
        label = "U",
        active = RichStyle.UNDERLINE in activeInlineStyles,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        decoration = TextDecoration.Underline,
        weight = FontWeight.SemiBold,
        onClick = onUnderline,
        tag = "fmt_underline"
      )
    }
    item {
      FormatChip(
        label = "S",
        active = RichStyle.STRIKE in activeInlineStyles,
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        decoration = TextDecoration.LineThrough,
        weight = FontWeight.SemiBold,
        onClick = onStrikethrough,
        tag = "fmt_strike"
      )
    }
    item {
      HighlightFormatChip(
        active = activeHighlightInSelection != null,
        highlightStyleKey = displayedHighlightStyle,
        tonalColor = tonalColor,
        contentInk = contentInk,
        popupSurfaceBg = sheetBg,
        showPalette = showHighlightPalette,
        onTap = {
          showHighlightPalette = false
          onHighlight()
        },
        onLongPress = { showHighlightPalette = true },
        onSelectColor = { styleKey ->
          showHighlightPalette = false
          onSelectHighlightColor(styleKey)
        },
        onOpenColorWheel = {
          showHighlightPalette = false
          onOpenHighlightColorWheel()
        },
        onRemoveHighlight = {
          showHighlightPalette = false
          onRemoveHighlight()
        },
        onDismissPalette = { showHighlightPalette = false }
      )
    }
  }
}

@Composable
private fun HighlightFormatChip(
  active: Boolean,
  highlightStyleKey: String,
  tonalColor: Color,
  contentInk: Color = VeilThemeTokens.colors.text,
  popupSurfaceBg: Color,
  showPalette: Boolean,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
  onSelectColor: (String) -> Unit,
  onOpenColorWheel: () -> Unit,
  onRemoveHighlight: () -> Unit,
  onDismissPalette: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val indicatorColor = HighlightColorOption.resolveIndicatorColor(highlightStyleKey, colors.isDark)
  val activeFill = HighlightColorOption.resolveFillColor(highlightStyleKey, colors.isDark, colors.highlight)
  val bg = if (active) activeFill else tonalColor
  val fg = if (active) {
    if (activeFill.luminance() > 0.45f) Color(0xFF171726) else Color.White
  } else {
    contentInk
  }

  val latestOnTap by rememberUpdatedState(onTap)
  val latestOnLongPress by rememberUpdatedState(onLongPress)

  Box(
    modifier = Modifier
      .focusProperties { canFocus = false }
      .height(36.dp)
      .defaultMinSize(minWidth = 42.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bg)
      .pointerInput(Unit) {
        detectTapGestures(
          onTap = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnTap()
          },
          onLongPress = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            latestOnLongPress()
          }
        )
      }
      .padding(horizontal = 11.dp)
      .semantics { contentDescription = "Highlight" }
      .testTag("fmt_highlight"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Text(
        text = "HL",
        style = VeilTextStyles.cardTitle.copy(
          fontSize = 13.5.sp,
          fontWeight = FontWeight.SemiBold,
          lineHeight = 15.sp
        ),
        color = fg
      )
      Spacer(modifier = Modifier.height(2.dp))
      Box(
        modifier = Modifier
          .width(18.dp)
          .height(3.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(indicatorColor)
      )
    }

    if (showPalette) {
      FloatingHighlightSwatchPopup(
        activeHighlightStyle = highlightStyleKey,
        surfaceBg = popupSurfaceBg,
        onSelectColor = onSelectColor,
        onOpenColorWheel = onOpenColorWheel,
        onRemoveHighlight = onRemoveHighlight,
        onDismiss = onDismissPalette
      )
    }
  }
}

@Composable
private fun FormatChip(
  label: String,
  active: Boolean,
  tonalColor: Color,
  contentInk: Color = VeilThemeTokens.colors.text,
  isColoredNote: Boolean = false,
  weight: FontWeight = FontWeight.Medium,
  style: FontStyle = FontStyle.Normal,
  decoration: TextDecoration = TextDecoration.None,
  onClick: () -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val reduceMotion = VeilThemeTokens.reduceMotion
  val bg = when {
    active && isColoredNote -> contentInk
    active -> colors.accent
    else -> tonalColor
  }
  val fg = when {
    active && isColoredNote -> if (contentInk.luminance() > 0.45f) Color(0xFF181826) else Color.White
    active -> colors.onAccent
    else -> contentInk
  }
  var isPressed by remember { mutableStateOf(false) }
  val chipScale by animateFloatAsState(
    targetValue = if (isPressed && !reduceMotion) 0.90f else 1f,
    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
    label = "format_chip_scale"
  )

  val latestOnClick by rememberUpdatedState(onClick)

  Box(
    modifier = Modifier
      .focusProperties { canFocus = false }
      .graphicsLayer {
        scaleX = chipScale
        scaleY = chipScale
      }
      .height(36.dp)
      .defaultMinSize(minWidth = 38.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bg)
      .pointerInput(Unit) {
        detectTapGestures(
          onPress = {
            isPressed = true
            tryAwaitRelease()
            isPressed = false
          },
          onTap = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnClick()
          }
        )
      }
      .padding(horizontal = 12.dp)
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      style = VeilTextStyles.cardTitle.copy(
        fontSize = 14.sp,
        fontWeight = weight,
        fontStyle = style,
        textDecoration = decoration
      ),
      color = fg
    )
  }
}
