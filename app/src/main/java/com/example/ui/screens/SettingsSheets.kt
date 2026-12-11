package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VeilPreferences
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.NoteColorOrder
import com.example.ui.theme.VeilAccentOption
import com.example.ui.theme.VeilMonoFontFamily
import com.example.ui.theme.VeilSansFontFamily
import com.example.ui.theme.VeilSerifFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.ui.theme.VeilTypographyPrefs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAppearanceSheet(
  themeMode: String,
  accentColor: String,
  isIndigoSolid: Boolean,
  defaultColor: String,
  isGridView: Boolean,
  onSetThemeMode: (String) -> Unit,
  onSetAccentColor: (String) -> Unit,
  onSetIndigoSolid: (Boolean) -> Unit,
  onSetDefaultColor: (String) -> Unit,
  onSetGridView: (Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Text(
        text = "Appearance",
        style = VeilThemeTokens.cardTitleStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("THEME", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          SegmentedOptionPill(
            label = "System",
            active = themeMode == "system",
            onClick = { onSetThemeMode("system") },
            tag = "theme_option_system",
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "Light",
            active = themeMode == "light",
            onClick = { onSetThemeMode("light") },
            tag = "theme_option_light",
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "Dark",
            active = themeMode == "dark",
            onClick = { onSetThemeMode("dark") },
            tag = "theme_option_dark",
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "OLED Black",
            active = themeMode == "oled",
            onClick = { onSetThemeMode("oled") },
            tag = "theme_option_oled",
            modifier = Modifier.weight(1.25f)
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ACCENT COLOR", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        val rows = remember { VeilAccentOption.entries.chunked(4) }
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          rows.forEach { rowOptions ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              rowOptions.forEach { option ->
                val isIndigo = option == VeilAccentOption.INDIGO
                val selected = option.key.equals(accentColor, ignoreCase = true)
                val showSolidIndigo = isIndigo && selected && isIndigoSolid
                val swatchFill = option.swatchFill(isDark = colors.isDark, isIndigoSolid = showSolidIndigo)
                val checkTint = option.onAccent(isDark = colors.isDark, isIndigoSolid = showSolidIndigo)
                val swatchModifier = if (isIndigo) {
                  Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .pointerInput(selected, isIndigoSolid) {
                      detectTapGestures(
                        onTap = {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          if (selected) {
                            onSetIndigoSolid(!isIndigoSolid)
                          } else {
                            onSetAccentColor(option.key)
                            onSetIndigoSolid(false)
                          }
                        },
                        onDoubleTap = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          if (selected) {
                            onSetIndigoSolid(!isIndigoSolid)
                          } else {
                            onSetAccentColor(option.key)
                            onSetIndigoSolid(true)
                          }
                        }
                      )
                    }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                } else {
                  Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .tactilePress(
                      scaleDown = 0.90f,
                      hapticOnClick = true,
                      role = Role.RadioButton
                    ) { onSetAccentColor(option.key) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                }

                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(5.dp),
                  modifier = swatchModifier
                    .semantics {
                      contentDescription = if (showSolidIndigo) {
                        "Indigo Solid accent color"
                      } else {
                        "${option.label} accent color"
                      }
                    }
                    .testTag("accent_color_${option.key}")
                ) {
                  Box(
                    modifier = Modifier.size(42.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    if (showSolidIndigo) {
                      Box(
                        modifier = Modifier
                          .size(42.dp)
                          .border(1.75.dp, swatchFill, CircleShape)
                      )
                    }
                    val circleSize = if (showSolidIndigo) 34.dp else 36.dp
                    val ringColor = when {
                      showSolidIndigo -> colors.surface
                      selected -> colors.text
                      option == VeilAccentOption.MONO -> colors.muted.copy(alpha = 0.45f)
                      else -> swatchFill.copy(alpha = 0.4f)
                    }
                    Box(
                      modifier = Modifier
                        .size(circleSize)
                        .clip(CircleShape)
                        .background(swatchFill)
                        .border(
                          width = if (selected && !showSolidIndigo) 2.5.dp else 1.25.dp,
                          color = ringColor,
                          shape = CircleShape
                        ),
                      contentAlignment = Alignment.Center
                    ) {
                      if (selected) {
                        VeilIcons.CheckOutline(tint = checkTint, size = 16.dp)
                      }
                    }
                  }
                  Text(
                    text = if (showSolidIndigo) "Indigo Solid" else option.label,
                    style = VeilThemeTokens.labelChipStyle.copy(
                      fontSize = 11.sp,
                      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (selected) colors.text else colors.muted,
                    maxLines = 1
                  )
                }
              }
            }
          }
        }
        Text(
          text = "Tip: Double-tap Indigo to toggle Solid fill",
          style = VeilThemeTokens.metaStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
          color = colors.muted,
          modifier = Modifier.padding(top = 2.dp)
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LAYOUT", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          SegmentedOptionPill(
            label = "2-Column Grid",
            active = isGridView,
            onClick = { onSetGridView(true) },
            tag = "layout_option_grid",
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "List View",
            active = !isGridView,
            onClick = { onSetGridView(false) },
            tag = "layout_option_list",
            modifier = Modifier.weight(1f)
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("DEFAULT NOTE COLOR", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        LazyRow(
          contentPadding = PaddingValues(vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          items(NoteColorOrder, key = { it }) { colKey ->
            val swatch = colors.noteCardColor(colKey)
            val selected = defaultColor == colKey || (colKey == "plain" && defaultColor == "white")
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(
                  width = if (selected) 2.5.dp else 1.dp,
                  color = if (selected) colors.accent else colors.hiddenBorder,
                  shape = CircleShape
                )
                .tactilePress(scaleDown = 0.88f, hapticOnClick = true) { onSetDefaultColor(colKey) }
                .testTag("default_color_$colKey"),
              contentAlignment = Alignment.Center
            ) {
              if (selected) {
                VeilIcons.CheckOutline(tint = colors.accent, size = 16.dp)
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTypographySheet(
  fontSize: String,
  fontStyle: String,
  onSetFontSize: (String) -> Unit,
  onSetFontStyle: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Text(
        text = "Typography",
        style = VeilThemeTokens.cardTitleStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )

      val normalizedSize = VeilPreferences.normalizeFontSize(fontSize)
      val normalizedStyle = VeilPreferences.normalizeFontStyle(fontStyle)

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("TEXT SIZE", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          SegmentedOptionPill(
            label = "Small",
            active = normalizedSize == VeilPreferences.FONT_SIZE_SMALL,
            onClick = { onSetFontSize(VeilPreferences.FONT_SIZE_SMALL) },
            tag = "font_size_small",
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "Medium",
            active = normalizedSize == VeilPreferences.FONT_SIZE_MEDIUM,
            onClick = { onSetFontSize(VeilPreferences.FONT_SIZE_MEDIUM) },
            tag = "font_size_medium",
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "Large",
            active = normalizedSize == VeilPreferences.FONT_SIZE_LARGE,
            onClick = { onSetFontSize(VeilPreferences.FONT_SIZE_LARGE) },
            tag = "font_size_large",
            modifier = Modifier.weight(1f)
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("FONT STYLE", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          SegmentedOptionPill(
            label = "Sans",
            active = normalizedStyle == VeilPreferences.FONT_STYLE_SANS,
            onClick = { onSetFontStyle(VeilPreferences.FONT_STYLE_SANS) },
            tag = "font_style_sans",
            fontFamily = VeilSansFontFamily,
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "Serif",
            active = normalizedStyle == VeilPreferences.FONT_STYLE_SERIF,
            onClick = { onSetFontStyle(VeilPreferences.FONT_STYLE_SERIF) },
            tag = "font_style_serif",
            fontFamily = VeilSerifFontFamily,
            modifier = Modifier.weight(1f)
          )
          SegmentedOptionPill(
            label = "Mono",
            active = normalizedStyle == VeilPreferences.FONT_STYLE_MONO,
            onClick = { onSetFontStyle(VeilPreferences.FONT_STYLE_MONO) },
            tag = "font_style_mono",
            fontFamily = VeilMonoFontFamily,
            modifier = Modifier.weight(1f)
          )
        }
      }

      val activeFontFamily = LocalVeilFontFamily.current
      val previewPrefs = remember(normalizedSize, normalizedStyle) {
        VeilTypographyPrefs(fontSize = normalizedSize, fontStyle = normalizedStyle)
      }
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LIVE PREVIEW", style = VeilThemeTokens.sectionLabelStyle, color = colors.muted)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bg)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("typography_live_preview"),
          verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Text(
            text = "Evening Ideas",
            fontFamily = activeFontFamily,
            style = VeilTextStyles.cardTitle.copy(
              fontFamily = activeFontFamily,
              fontSize = (15f * previewPrefs.scale).sp,
              lineHeight = (20f * previewPrefs.scale).sp,
              fontWeight = FontWeight.SemiBold
            ),
            color = colors.text
          )
          Text(
            text = "Quiet thoughts settle cleanly when typography breathes.",
            fontFamily = activeFontFamily,
            style = VeilTextStyles.cardBody.copy(
              fontFamily = activeFontFamily,
              fontSize = (14f * previewPrefs.scale).sp,
              lineHeight = (20.3f * previewPrefs.scale).sp,
              fontWeight = FontWeight.Normal
            ),
            color = colors.muted
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
