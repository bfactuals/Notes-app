package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.data.LinkPlatform
import com.example.data.NoteImageHelper
import com.example.data.RemoteConfig
import com.example.data.RemoteConfigValidator
import com.example.data.RemoteVersionInfo
import com.example.data.SocialLinksConfig
import com.example.ui.components.LinkPlatformIcons
import com.example.ui.components.VeilIcons
import com.example.ui.components.openSafeSupportEmail
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSupportCreatorCard(
  remoteConfig: RemoteConfig,
  availableUpdate: RemoteVersionInfo?,
  context: Context,
  customLogoPath: String = "",
  onPickCustomLogo: () -> Unit = {},
  onShowChangelog: () -> Unit,
  onReopenUpdate: () -> Unit,
  onOpenUrl: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  var avatarLoadFailed by remember(remoteConfig.about.avatarUrl, customLogoPath) { mutableStateOf(false) }
  val customLogoFile = remember(customLogoPath) {
    customLogoPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
  }
  val cardShape = RoundedCornerShape(20.dp)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(3.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(cardShape)
      .background(colors.surface)
      .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      val avatarUrl = remoteConfig.about.avatarUrl
      Box(
        modifier = Modifier
          .size(56.dp)
          .clip(CircleShape)
          .background(colors.accentSoft)
          .border(1.5.dp, colors.accent.copy(alpha = 0.4f), CircleShape)
          .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
            onPickCustomLogo()
          }
          .semantics { contentDescription = "Change app logo" }
          .testTag("about_custom_logo_button"),
        contentAlignment = Alignment.Center
      ) {
        if (customLogoFile != null && !avatarLoadFailed) {
          AsyncImage(
            model = ImageRequest.Builder(context)
              .data(customLogoFile)
              .crossfade(true)
              .build(),
            contentDescription = "Custom app logo",
            contentScale = ContentScale.Crop,
            onError = { avatarLoadFailed = true },
            modifier = Modifier.fillMaxSize()
          )
        } else if (avatarUrl.isNotEmpty() && !avatarLoadFailed) {
          AsyncImage(
            model = ImageRequest.Builder(context)
              .data(avatarUrl)
              .diskCachePolicy(CachePolicy.ENABLED)
              .memoryCachePolicy(CachePolicy.ENABLED)
              .crossfade(true)
              .build(),
            contentDescription = "${remoteConfig.about.creatorName} avatar",
            contentScale = ContentScale.Crop,
            onError = { avatarLoadFailed = true },
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Text(
            text = remoteConfig.about.creatorName.firstOrNull()?.uppercase() ?: "B",
            style = VeilTextStyles.editorTitle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = colors.accent
          )
        }
      }

      val displayAppName = remoteConfig.appBranding.appName.ifBlank { "Veil Notes" }
      val displayStudioName = remoteConfig.appBranding.studioName.ifBlank { "Veil Studio" }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = displayAppName,
          style = VeilTextStyles.editorTitle.copy(fontSize = 19.sp),
          color = colors.text
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "$displayStudioName · v${BuildConfig.VERSION_NAME}",
          style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
          color = colors.muted
        )
      }
    }

    if (remoteConfig.about.bio.isNotBlank()) {
      Text(
        text = remoteConfig.about.bio,
        style = VeilTextStyles.cardBody,
        color = colors.text
      )
    }

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(14.dp))
          .background(colors.accentContainer)
          .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
            onShowChangelog()
          }
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .testTag("whats_new_changelog_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        VeilIcons.SparklesOutline(tint = colors.onAccentContainer, size = 16.dp)
        Text(
          text = "What's New",
          style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.onAccentContainer
        )
      }

      val hasSoftUpdate = remoteConfig.softUpdate.hasAvailableUpdate(
        installedCode = BuildConfig.VERSION_CODE,
        installedName = BuildConfig.VERSION_NAME
      )
      if (availableUpdate != null || hasSoftUpdate) {
        val pillLabel = when {
          hasSoftUpdate -> remoteConfig.softUpdate.label.ifBlank { "Update available" }
          availableUpdate != null -> "Update v${availableUpdate.latestVersion.ifBlank { availableUpdate.versionCode.toString() }}"
          else -> "Update available"
        }
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accent)
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
              if (availableUpdate != null) {
                onReopenUpdate()
              } else if (hasSoftUpdate) {
                onOpenUrl(remoteConfig.softUpdate.url)
              }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("about_update_available_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          VeilIcons.DownloadOutline(tint = colors.onAccent, size = 15.dp)
          Text(
            text = pillLabel,
            style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(colors.bg.copy(alpha = 0.8f))
        .border(1.dp, colors.accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("privacy_offline_badge"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      VeilIcons.ShieldCheckOutline(tint = colors.accent, size = 20.dp)
      Text(
        text = "100% Offline & Local — Your notes never leave your device",
        style = VeilTextStyles.meta.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp),
        color = colors.text,
        modifier = Modifier.weight(1f)
      )
    }
  }
}

private data class AboutSocialChip(
  val label: String,
  val url: String,
  val platform: LinkPlatform? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSupportConnectCard(
  remoteConfig: RemoteConfig,
  context: Context,
  haptic: HapticFeedback,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  onOpenUrl: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val telegramUrl = remoteConfig.remoteControls.telegramUrl
    .ifBlank { remoteConfig.socialLinks.telegram }
    .ifBlank { "https://t.me/bfactuals" }
  val instagramUrl = remoteConfig.remoteControls.instagramUrl
    .ifBlank { remoteConfig.socialLinks.instagram }
    .ifBlank { "https://instagram.com/bfactuals" }
  val githubUrl = remoteConfig.remoteControls.githubUrl
    .ifBlank { remoteConfig.socialLinks.githubRepo }
    .ifBlank { SocialLinksConfig.DEFAULT_GITHUB_REPO }
  val websiteUrl = remoteConfig.remoteControls.websiteUrl
    .ifBlank { remoteConfig.socialLinks.website }

  val socialChips = remember(telegramUrl, instagramUrl, githubUrl, websiteUrl, remoteConfig.socialLinks) {
    buildList {
      add(AboutSocialChip("Telegram", telegramUrl, LinkPlatform.TELEGRAM))
      add(AboutSocialChip("Instagram", instagramUrl, LinkPlatform.INSTAGRAM))
      add(AboutSocialChip("GitHub", githubUrl, LinkPlatform.GITHUB))
      if (websiteUrl.isNotEmpty()) add(AboutSocialChip("Website", websiteUrl, LinkPlatform.WEB))
      if (remoteConfig.socialLinks.youtube.isNotEmpty()) {
        add(AboutSocialChip("YouTube", remoteConfig.socialLinks.youtube, LinkPlatform.YOUTUBE))
      }
      remoteConfig.socialLinks.customLinks.forEach { item ->
        if (item.enabled && item.label.isNotBlank() && item.url.isNotEmpty()) {
          add(AboutSocialChip(item.label.trim(), item.url, null))
        }
      }
    }.distinctBy { it.label.trim().lowercase() }
  }

  if (socialChips.isNotEmpty()) {
    val primarySocials = socialChips.take(3)
    val extraSocials = socialChips.drop(3)

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = if (extraSocials.isEmpty()) 14.dp else 8.dp)
    ) {
      primarySocials.forEach { chip ->
        Row(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.accentSoft, RoundedCornerShape(14.dp))
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
              onOpenUrl(chip.url)
            }
            .padding(horizontal = 8.dp)
            .testTag("social_link_${chip.label.lowercase().replace(" ", "_")}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
          if (chip.platform != null) {
            LinkPlatformIcons.PlatformIcon(
              platform = chip.platform,
              tint = colors.accent,
              size = 15.dp
            )
          }
          Text(
            text = chip.label,
            style = VeilTextStyles.cardTitle.copy(fontSize = 12.5.sp),
            color = colors.text,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }

    if (extraSocials.isNotEmpty()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
      ) {
        extraSocials.forEach { chip ->
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(colors.surface)
              .border(1.dp, colors.accentSoft, RoundedCornerShape(14.dp))
              .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                onOpenUrl(chip.url)
              }
              .padding(horizontal = 13.dp, vertical = 10.dp)
              .testTag("social_link_${chip.label.lowercase().replace(" ", "_")}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
          ) {
            if (chip.platform != null) {
              LinkPlatformIcons.PlatformIcon(
                platform = chip.platform,
                tint = colors.accent,
                size = 16.dp
              )
            }
            Text(
              text = chip.label,
              style = VeilTextStyles.cardTitle.copy(fontSize = 13.sp),
              color = colors.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            VeilIcons.ExternalLinkOutline(tint = colors.muted, size = 13.dp)
          }
        }
      }
    }
  }

  val groupShape = RoundedCornerShape(16.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(2.dp, groupShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(groupShape)
      .background(colors.surface)
  ) {
    val bugUrl = remoteConfig.contact.bugReportUrl
    val supportEmail = remoteConfig.contact.supportEmail

    if (bugUrl.isNotEmpty() || supportEmail.isNotEmpty()) {
      AboutActionRow(
        title = "Report a Bug",
        subtitle = if (bugUrl.isNotEmpty()) "Open issue tracker" else "Send diagnostic email",
        icon = { VeilIcons.BugOutline(tint = colors.text, size = 21.dp) },
        onClick = {
          if (bugUrl.isNotEmpty()) {
            onOpenUrl(bugUrl)
          } else if (!openSafeSupportEmail(context, supportEmail, "Veil Notes v${BuildConfig.VERSION_NAME} Bug Report")) {
            scope.launch { snackbarHostState.showSnackbar("No email app found.") }
          }
        },
        tag = "about_report_bug_row"
      )
    }

    if (supportEmail.isNotEmpty()) {
      AboutActionRow(
        title = "Contact Support",
        subtitle = supportEmail,
        icon = { VeilIcons.MailOutline(tint = colors.text, size = 21.dp) },
        onClick = {
          if (!openSafeSupportEmail(context, supportEmail, "Veil Notes Support")) {
            NoteImageHelper.copyTextToClipboard(context, "Support Email", supportEmail)
            scope.launch { snackbarHostState.showSnackbar("Email copied: $supportEmail") }
          }
        },
        tag = "about_contact_email_row"
      )
    }

    AboutActionRow(
      title = "Share App",
      subtitle = "Share Veil Notes with friends",
      icon = { VeilIcons.ShareOutline(tint = colors.text, size = 21.dp) },
      onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val appName = remoteConfig.appBranding.appName.ifBlank { "Veil Notes" }
        val downloadUrl = remoteConfig.resolvedDownloadUrl()
        val customShareText = remoteConfig.remoteControls.shareAppText.trim()
        val shareText = buildString {
          if (customShareText.isNotEmpty()) {
            append(customShareText)
            if (RemoteConfigValidator.isValidHttpsUrl(downloadUrl) && !customShareText.contains(downloadUrl)) {
              append("\n$downloadUrl")
            }
          } else {
            append("Check out $appName — a fast, minimalist, 100% offline notes app!")
            if (RemoteConfigValidator.isValidHttpsUrl(downloadUrl)) {
              append("\n$downloadUrl")
            }
          }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, appName)
          putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
          context.startActivity(Intent.createChooser(shareIntent, "Share $appName"))
        }
      },
      tag = "about_share_app_row"
    )
  }
}
