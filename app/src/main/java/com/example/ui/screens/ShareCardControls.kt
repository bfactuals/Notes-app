package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ShareCardAlign
import com.example.ui.components.ShareCardFrameStyle
import com.example.ui.components.ShareCardHandlePosition
import com.example.ui.components.ShareCardHandleSize
import com.example.ui.components.ShareCardRenderer
import com.example.ui.components.ShareCardTextContrast
import com.example.ui.components.ShareCardTheme
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun ShareCardThemeRow(
  selectedTheme: ShareCardTheme,
  useCustomImage: Boolean,
  customImageBitmap: Bitmap?,
  originalBg: Color,
  borderColor: Color,
  onSelectTheme: (ShareCardTheme) -> Unit,
  onTapImageSwatch: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  ShareCardOptionRow(label = "THEME", mutedColor = colors.muted) {
    items(ShareCardTheme.entries, key = { it.id }) { theme ->
      val selected = !useCustomImage && selectedTheme == theme
      val swatch = if (theme == ShareCardTheme.ORIGINAL) originalBg else theme.bg
      Row(
        modifier = Modifier
          .height(38.dp)
          .clip(RoundedCornerShape(19.dp))
          .background(if (selected) colors.accentContainer else colors.surface)
          .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else borderColor, RoundedCornerShape(19.dp))
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectTheme(theme)
          }
          .padding(horizontal = 12.dp)
          .testTag("share_card_theme_${theme.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Box(
          modifier = Modifier
            .size(15.dp)
            .clip(CircleShape)
            .background(swatch)
            .border(1.dp, colors.text.copy(alpha = 0.24f), CircleShape)
        )
        Text(
          text = theme.label,
          style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
          color = if (selected) colors.onAccentContainer else colors.text
        )
      }
    }

    item(key = "image_picker_swatch") {
      Row(
        modifier = Modifier
          .height(38.dp)
          .clip(RoundedCornerShape(19.dp))
          .background(if (useCustomImage) colors.accentContainer else colors.surface)
          .border(if (useCustomImage) 1.5.dp else 1.dp, if (useCustomImage) colors.accent else borderColor, RoundedCornerShape(19.dp))
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTapImageSwatch()
          }
          .padding(horizontal = 12.dp)
          .testTag("share_card_theme_image"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        if (customImageBitmap != null) {
          Image(
            bitmap = customImageBitmap.asImageBitmap(),
            contentDescription = "Custom background image",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(16.dp)
              .clip(CircleShape)
              .border(1.dp, colors.text.copy(alpha = 0.24f), CircleShape)
          )
        } else {
          VeilIcons.ImageOutline(
            tint = if (useCustomImage) colors.onAccentContainer else colors.text,
            size = 15.dp
          )
        }
        Text(
          text = "Image",
          style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = if (useCustomImage) FontWeight.SemiBold else FontWeight.Medium),
          color = if (useCustomImage) colors.onAccentContainer else colors.text
        )
      }
    }
  }
}

@Composable
fun ShareCardImageContrastBar(
  visible: Boolean,
  selectedContrast: ShareCardTextContrast,
  borderColor: Color,
  onSelectContrast: (ShareCardTextContrast) -> Unit,
  onChangePhoto: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  AnimatedVisibility(visible = visible) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surface)
        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
        .padding(horizontal = 12.dp, vertical = 9.dp)
        .testTag("share_card_contrast_bar"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text(
        text = "Text",
        style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp),
        color = colors.muted
      )
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        ShareCardTextContrast.entries.forEach { mode ->
          val active = selectedContrast == mode
          Box(
            modifier = Modifier
              .weight(1f)
              .height(34.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (active) colors.accent else colors.bg)
              .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectContrast(mode)
              }
              .testTag("share_card_contrast_${mode.id}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = mode.label,
              style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
              color = if (active) colors.onAccent else colors.text
            )
          }
        }
      }
      Box(
        modifier = Modifier
          .height(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(10.dp))
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChangePhoto()
          }
          .padding(horizontal = 10.dp)
          .testTag("share_card_change_image_btn"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Change",
          style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.accent
        )
      }
    }
  }
}

@Composable
fun ShareCardFrameRow(
  selectedFrame: ShareCardFrameStyle,
  borderColor: Color,
  onSelectFrame: (ShareCardFrameStyle) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  ShareCardOptionRow(label = "FRAME", mutedColor = colors.muted) {
    items(ShareCardFrameStyle.entries, key = { it.id }) { frame ->
      val selected = selectedFrame == frame
      Box(
        modifier = Modifier
          .height(38.dp)
          .clip(RoundedCornerShape(19.dp))
          .background(if (selected) colors.accentContainer else colors.surface)
          .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else borderColor, RoundedCornerShape(19.dp))
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectFrame(frame)
          }
          .padding(horizontal = 14.dp)
          .testTag("share_card_frame_${frame.id}"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = frame.label,
          style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
          color = if (selected) colors.onAccentContainer else colors.text
        )
      }
    }
  }
}

@Composable
fun ShareCardAlignAndQuoteRow(
  selectedAlign: ShareCardAlign,
  showQuoteMarks: Boolean,
  borderColor: Color,
  onSelectAlign: (ShareCardAlign) -> Unit,
  onToggleQuoteMarks: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Column(
      modifier = Modifier
        .weight(1f)
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surface)
        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text(text = "Align", style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp), color = colors.muted)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShareCardAlign.entries.forEach { opt ->
          val isSel = selectedAlign == opt
          Box(
            modifier = Modifier
              .weight(1f)
              .height(36.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (isSel) colors.accent else colors.bg)
              .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectAlign(opt)
              }
              .testTag("share_card_align_${opt.name.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Text(opt.label, style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = if (isSel) colors.onAccent else colors.text)
          }
        }
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .clip(RoundedCornerShape(16.dp))
        .background(colors.surface)
        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text(text = "Quote Mark", style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp), color = colors.muted)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(if (showQuoteMarks) colors.accent else colors.bg)
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleQuoteMarks()
          }
          .testTag("share_card_quote_toggle"),
        contentAlignment = Alignment.Center
      ) {
        Text(if (showQuoteMarks) "“ ” On" else "“ ” Off", style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = if (showQuoteMarks) colors.onAccent else colors.text)
      }
    }
  }
}

@Composable
fun ShareCardBrandingAndHandleCard(
  showVeilBranding: Boolean,
  igHandleInput: String,
  handlePosition: ShareCardHandlePosition,
  handleSize: ShareCardHandleSize,
  borderColor: Color,
  onToggleVeilBranding: (Boolean) -> Unit,
  onHandleInputChange: (String) -> Unit,
  onCycleHandlePosition: () -> Unit,
  onToggleHandleSize: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(colors.surface)
      .border(1.dp, borderColor, RoundedCornerShape(18.dp))
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text("Veil Branding", style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = colors.text)
      Switch(
        checked = showVeilBranding,
        onCheckedChange = onToggleVeilBranding,
        colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent),
        modifier = Modifier.testTag("share_card_branding_switch")
      )
    }
    HorizontalDivider(color = borderColor)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text("Handle", style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = colors.text)
      Box(
        modifier = Modifier
          .weight(1f)
          .height(42.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(12.dp))
          .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
      ) {
        BasicTextField(
          value = igHandleInput,
          onValueChange = onHandleInputChange,
          singleLine = true,
          textStyle = VeilTextStyles.cardBody.copy(fontSize = 14.sp, color = colors.text),
          cursorBrush = SolidColor(colors.accent),
          decorationBox = { inner ->
            if (igHandleInput.isEmpty()) {
              Text(ShareCardRenderer.DEFAULT_HANDLE, style = VeilTextStyles.cardBody.copy(fontSize = 14.sp), color = colors.muted.copy(alpha = 0.6f))
            }
            inner()
          },
          modifier = Modifier.fillMaxWidth().testTag("share_card_ig_handle_input")
        )
      }
    }

    // Compact position & size toggles for the movable @veilnotes handle
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .weight(1.45f)
          .height(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(10.dp))
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCycleHandlePosition()
          }
          .padding(horizontal = 10.dp)
          .testTag("share_card_handle_pos_toggle"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Pos: ${handlePosition.label}",
          style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Box(
        modifier = Modifier
          .weight(1f)
          .height(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(10.dp))
          .clickable(role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleHandleSize()
          }
          .padding(horizontal = 10.dp)
          .testTag("share_card_handle_size_toggle"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Size: ${handleSize.label}",
          style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text,
          maxLines = 1
        )
      }
    }
  }
}

@Composable
private fun ShareCardOptionRow(
  label: String,
  mutedColor: Color,
  content: LazyListScope.() -> Unit
) {
  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(text = label, style = VeilTextStyles.sectionLabel, color = mutedColor)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
  }
}
