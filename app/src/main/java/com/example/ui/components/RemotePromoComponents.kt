package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PromoCardConfig
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun DrawerPromoCard(
  promoCard: PromoCardConfig,
  onOpenUrl: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  if (!promoCard.isValidDisplayable || !promoCard.showInDrawer) return
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(16.dp)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .clip(shape)
      .background(if (colors.isSolidAccent) colors.surface else colors.accentSoft.copy(alpha = if (colors.isDark) 0.65f else 0.88f))
      .border(1.dp, colors.accent.copy(alpha = 0.28f), shape)
      .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button) {
        onOpenUrl(promoCard.url)
      }
      .padding(12.dp)
      .testTag("drawer_promo_card"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(colors.accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.SparklesOutline(tint = colors.accent, size = 16.dp)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = promoCard.title,
          style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (promoCard.subtitle.isNotBlank()) {
          Text(
            text = promoCard.subtitle,
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
            color = colors.muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(colors.accent)
        .padding(horizontal = 12.dp, vertical = 7.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = promoCard.buttonText,
        style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        color = colors.onAccent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun HomePromoBanner(
  promoCard: PromoCardConfig,
  visible: Boolean,
  onOpenLink: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion

  AnimatedVisibility(
    visible = visible && promoCard.isValidDisplayable && promoCard.showOnHome,
    enter = fadeIn(tween(if (reduceMotion) 0 else 200)) +
      expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)),
    exit = fadeOut(tween(if (reduceMotion) 0 else 140)) +
      shrinkVertically(tween(if (reduceMotion) 0 else 160)),
    modifier = modifier
  ) {
    val shape = RoundedCornerShape(14.dp)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .clip(shape)
        .background(colors.surface)
        .border(1.dp, colors.accent.copy(alpha = 0.28f), shape)
        .clickable(role = Role.Button) { onOpenLink(promoCard.url) }
        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp)
        .testTag("home_promo_banner"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      VeilIcons.SparklesOutline(tint = colors.accent, size = 16.dp)
      Text(
        text = promoCard.title,
        style = VeilTextStyles.cardTitle.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        color = colors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(colors.accentContainer)
          .padding(horizontal = 10.dp, vertical = 5.dp)
      ) {
        Text(
          text = promoCard.buttonText,
          style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.onAccentContainer,
          maxLines = 1
        )
      }
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .clickable(
            role = Role.Button,
            onClickLabel = "Dismiss promo",
            onClick = onDismiss
          )
          .semantics { contentDescription = "Dismiss promo" }
          .testTag("dismiss_promo_banner_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Close(tint = colors.muted, size = 14.dp)
      }
    }
  }
}
