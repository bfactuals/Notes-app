package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RemoteConfig
import com.example.data.RemoteConfigValidator
import com.example.data.SocialLinksConfig
import com.example.ui.components.GiftProMilestoneCard
import com.example.ui.components.GitHubStarNudgeCard
import com.example.ui.components.HomeAnnouncementBanner
import com.example.ui.components.HomePromoBanner
import com.example.ui.components.VeilIcons
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.theme.VeilThemeTokens

@Composable
fun HomeBanners(
  selectedIdsEmpty: Boolean,
  remoteConfig: RemoteConfig,
  activeNotesCount: Int,
  totalNotesCreated: Int,
  dismissedAnnouncementHash: String,
  dismissedPromoId: String,
  starNudgeDismissed: Boolean,
  giftProMilestoneDismissed: Boolean,
  currentDrawerScreen: String,
  selectedLabelFilter: String?,
  reduceMotion: Boolean,
  onDismissAnnouncement: (String) -> Unit,
  onDismissPromoCard: (String) -> Unit,
  onDismissGiftProMilestone: () -> Unit,
  onDismissStarNudge: () -> Unit,
  onClearLabelFilter: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current

  val announcement = remoteConfig.announcements
  val showAnnouncementBanner = selectedIdsEmpty &&
    announcement.isDisplayable &&
    dismissedAnnouncementHash != announcement.contentHash

  HomeAnnouncementBanner(
    announcement = announcement,
    visible = showAnnouncementBanner,
    onOpenLink = { url -> openSafeExternalUrl(context, url) },
    onDismiss = { onDismissAnnouncement(announcement.contentHash) }
  )

  val promo = remoteConfig.promoCard
  val showHomePromo = selectedIdsEmpty &&
    promo.isValidDisplayable &&
    promo.showOnHome &&
    dismissedPromoId != promo.resolvedId

  HomePromoBanner(
    promoCard = promo,
    visible = showHomePromo,
    onOpenLink = { url -> openSafeExternalUrl(context, url) },
    onDismiss = { onDismissPromoCard(promo.resolvedId) }
  )

  val shareDownloadUrl = remember(remoteConfig.socialLinks.githubRepo) {
    val repo = remoteConfig.socialLinks.githubRepo
      .takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: SocialLinksConfig.DEFAULT_GITHUB_REPO
    "${repo.trimEnd('/')}/releases/latest"
  }
  val showGiftProMilestone = selectedIdsEmpty &&
    maxOf(activeNotesCount, totalNotesCreated) >= 10 &&
    !giftProMilestoneDismissed

  GiftProMilestoneCard(
    visible = showGiftProMilestone,
    onShareGift = {
      val shareText = "I've been using Veil Notes — a fast, offline-first, ad-free notes app with Pro features completely free forever. Try it here:\n$shareDownloadUrl"
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Try Veil Notes (Free Pro)")
        putExtra(Intent.EXTRA_TEXT, shareText)
      }
      runCatching {
        context.startActivity(Intent.createChooser(intent, "Share Gift"))
      }
    },
    onDismiss = onDismissGiftProMilestone
  )

  val githubRepoUrl = remoteConfig.socialLinks.githubRepo
  val showStarNudge = selectedIdsEmpty &&
    !showGiftProMilestone &&
    totalNotesCreated >= 5 &&
    !starNudgeDismissed &&
    RemoteConfigValidator.isValidHttpsUrl(githubRepoUrl)

  GitHubStarNudgeCard(
    visible = showStarNudge,
    onStarNow = {
      onDismissStarNudge()
      openSafeExternalUrl(context, githubRepoUrl)
    },
    onMaybeLater = onDismissStarNudge
  )

  AnimatedVisibility(
    visible = currentDrawerScreen == "reminders" || selectedLabelFilter != null || currentDrawerScreen == "labels",
    enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
      expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)),
    exit = fadeOut(tween(if (reduceMotion) 0 else 140)) +
      shrinkVertically(tween(if (reduceMotion) 0 else 150))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (currentDrawerScreen == "reminders") {
          VeilIcons.Bell(tint = colors.accent, size = 16.dp)
          Text("REMINDERS", style = VeilThemeTokens.sectionLabelStyle, color = colors.accent)
        } else {
          VeilIcons.Tag(tint = colors.accent, size = 16.dp)
          Text(
            text = (selectedLabelFilter ?: "ALL LABELED").uppercase(),
            style = VeilThemeTokens.sectionLabelStyle,
            color = colors.accent
          )
        }
      }
      Text(
        text = "Show all",
        style = VeilThemeTokens.metaStyle.copy(fontWeight = FontWeight.Medium),
        color = colors.muted,
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onClearLabelFilter)
          .padding(horizontal = 8.dp, vertical = 4.dp)
      )
    }
  }
}
