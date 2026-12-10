package com.example.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProFeaturesConfig
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun ProFeaturesHeroCard(
  haptic: HapticFeedback,
  proGiftClaimed: Boolean,
  proFeatures: ProFeaturesConfig,
  enabledCount: Int,
  onClaimClick: () -> Unit,
  onToggleAll: (Boolean) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val heroShape = RoundedCornerShape(22.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(6.dp, heroShape, ambientColor = colors.fabShadow, spotColor = colors.fabShadow)
      .clip(heroShape)
      .background(colors.accent)
      .clickable(role = Role.Switch) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!proGiftClaimed) {
          onClaimClick()
        } else {
          onToggleAll(!proFeatures.allEnabled)
        }
      }
      .padding(horizontal = 18.dp, vertical = 18.dp)
      .testTag("pro_hero_card"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(colors.onAccent.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.CrownOutline(tint = colors.onAccent, size = 22.dp)
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "All Pro features",
          style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
          color = colors.onAccent
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = if (proGiftClaimed) {
            "$enabledCount tools on · free forever"
          } else {
            "7 power tools · 100% free gift"
          },
          style = VeilTextStyles.meta.copy(fontSize = 13.sp),
          color = colors.onAccent.copy(alpha = 0.86f)
        )
      }

      if (proGiftClaimed) {
        Switch(
          checked = proFeatures.allEnabled,
          onCheckedChange = { enabled ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleAll(enabled)
          },
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.accent,
            checkedTrackColor = colors.onAccent,
            uncheckedThumbColor = colors.onAccent,
            uncheckedTrackColor = colors.onAccent.copy(alpha = 0.28f),
            uncheckedBorderColor = colors.onAccent.copy(alpha = 0.5f)
          ),
          modifier = Modifier.testTag("pro_enable_all_switch")
        )
      }
    }

    if (!proGiftClaimed) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(44.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(colors.onAccent)
          .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
            onClaimClick()
          }
          .testTag("pro_hero_claim_button"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Claim free Pro",
          style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
          color = colors.accent
        )
      }
    }
  }
}

@Composable
fun ProToolDivider() {
  val colors = VeilThemeTokens.colors
  HorizontalDivider(
    modifier = Modifier.padding(start = 66.dp, end = 16.dp),
    color = colors.accentSoft.copy(alpha = 0.65f),
    thickness = 1.dp
  )
}

@Composable
fun ProFeatureToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  icon: @Composable (Color) -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(role = Role.Switch) { onCheckedChange(!checked) }
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(if (checked) colors.accentContainer else colors.bg),
      contentAlignment = Alignment.Center
    ) {
      icon(if (checked) colors.onAccentContainer else colors.muted)
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp),
        color = colors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = VeilTextStyles.meta,
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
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
fun ProFeaturesGiftFriendCard(
  context: Context,
  downloadUrl: String
) {
  val colors = VeilThemeTokens.colors
  val shareCardShape = RoundedCornerShape(20.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(2.dp, shareCardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(shareCardShape)
      .background(colors.surface)
      .border(1.dp, colors.accent.copy(alpha = 0.28f), shareCardShape)
      .padding(16.dp)
      .testTag("gift_friend_pro_card"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(colors.accentContainer),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.CrownOutline(tint = colors.onAccentContainer, size = 22.dp)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Gift Free Pro to a Friend",
          style = VeilTextStyles.cardTitle.copy(fontSize = 15.5.sp),
          color = colors.text
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "Enjoying Veil? Pass this free ad-free Pro app to a friend.",
          style = VeilTextStyles.meta.copy(lineHeight = 17.sp),
          color = colors.muted
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(colors.accent)
        .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
          val shareText = "I've been using Veil Notes — a fast, offline-first, ad-free notes app with Pro features completely free forever. Try it here:\n$downloadUrl"
          val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Try Veil Notes (Free Pro)")
            putExtra(Intent.EXTRA_TEXT, shareText)
          }
          runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Veil"))
          }
        }
        .testTag("share_veil_friend_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
      VeilIcons.ShareOutline(tint = colors.onAccent, size = 18.dp)
      Text(
        text = "Share Veil",
        style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
        color = colors.onAccent
      )
    }
  }
}
