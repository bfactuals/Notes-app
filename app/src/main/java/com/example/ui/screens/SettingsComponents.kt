package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.tactilePress
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilThemeTokens

@Composable
fun SettingsCardGroup(content: @Composable ColumnScope.() -> Unit) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(16.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (colors.isDark) 2.dp else 1.5.dp,
        shape = shape,
        ambientColor = colors.shadow,
        spotColor = colors.shadow
      )
      .clip(shape)
      .background(colors.surface)
      .then(
        if (!colors.isDark) Modifier.border(1.dp, colors.cardBorder, shape) else Modifier
      )
  ) {
    content()
  }
}

@Composable
fun SettingsRow(
  title: String,
  subtitle: String,
  icon: @Composable () -> Unit,
  onClick: (() -> Unit)?,
  tag: String,
  trailing: (@Composable () -> Unit)? = null
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(
        if (onClick != null) {
          Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
          Modifier
        }
      )
      .padding(horizontal = 14.dp, vertical = 14.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    icon()
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = VeilThemeTokens.cardTitleStyle.copy(fontWeight = FontWeight.Medium),
        color = colors.text
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        subtitle,
        style = VeilThemeTokens.metaStyle.copy(fontWeight = FontWeight.Normal),
        color = colors.muted
      )
    }
    trailing?.invoke()
  }
}

@Composable
fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  icon: @Composable () -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(role = Role.Switch) { onCheckedChange(!checked) }
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    icon()
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = VeilThemeTokens.cardTitleStyle.copy(fontWeight = FontWeight.Medium),
        color = colors.text
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        subtitle,
        style = VeilThemeTokens.metaStyle.copy(fontWeight = FontWeight.Normal),
        color = colors.muted
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = colors.onAccent,
        checkedTrackColor = colors.accent,
        uncheckedThumbColor = colors.muted,
        uncheckedTrackColor = colors.bg
      ),
      modifier = Modifier.testTag(tag)
    )
  }
}

@Composable
fun SegmentedOptionPill(
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
  fontFamily: FontFamily? = null
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(14.dp)
  Box(
    modifier = modifier
      .height(38.dp)
      .clip(shape)
      .background(if (active) colors.accentContainer else colors.bg.copy(alpha = 0.72f))
      .then(
        if (active) Modifier.border(1.dp, colors.accent.copy(alpha = 0.6f), shape) else Modifier
      )
      .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 4.dp)
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    val resolvedFont = fontFamily ?: LocalVeilFontFamily.current
    Text(
      text = label,
      fontFamily = resolvedFont,
      style = VeilThemeTokens.cardBodyStyle.copy(
        fontSize = 12.5.sp,
        fontFamily = resolvedFont,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
      ),
      color = if (active) colors.onAccentContainer else colors.text,
      maxLines = 1,
      softWrap = false
    )
  }
}

@Composable
fun SettingsProFeaturesCard(
  proGiftClaimed: Boolean,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val proCardShape = RoundedCornerShape(18.dp)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(3.dp, proCardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(proCardShape)
      .background(if (colors.isSolidAccent) colors.surface else colors.accentSoft.copy(alpha = if (colors.isDark) 0.58f else 0.78f))
      .border(1.dp, colors.accent.copy(alpha = 0.4f), proCardShape)
      .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 15.dp)
      .testTag("settings_pro_features_card"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(if (colors.isSolidAccent) colors.accentContainer else colors.accent.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center
    ) {
      com.example.ui.components.VeilIcons.CrownOutline(
        tint = if (colors.isSolidAccent) colors.onAccentContainer else colors.accent,
        size = 21.dp
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Pro Features",
        style = VeilThemeTokens.cardTitleStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text,
        maxLines = 1
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = if (proGiftClaimed) "Pro Unlocked · Early Supporter" else "Unlock via invite link or promo code",
        style = VeilThemeTokens.metaStyle.copy(fontWeight = FontWeight.Normal),
        color = if (proGiftClaimed) colors.accent else colors.muted,
        maxLines = 1
      )
    }
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(colors.accentContainer)
        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
        .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
      Text(
        text = if (proGiftClaimed) "EARLY SUPPORTER" else "UNLOCK",
        style = VeilThemeTokens.labelChipStyle.copy(
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.5.sp
        ),
        color = colors.onAccentContainer
      )
    }
  }
}
