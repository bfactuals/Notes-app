package com.example.data

import java.io.File

data class AppBrandingConfig(
  val appName: String = "Veil Notes",
  val studioName: String = "Veil Studio"
)

data class AboutConfig(
  val creatorName: String = "Veil Studio",
  val bio: String = "Building fast, minimalist, privacy-first tools.",
  val avatarUrl: String = "",
  val changelog: List<String> = DEFAULT_CHANGELOG
) {
  companion object {
    val DEFAULT_CHANGELOG = listOf(
      "Smooth drag-and-drop note reordering persisted across restarts",
      "Fixed Bold, Highlight, H1 & H2 rich-text formatting in the editor",
      "Redesigned Pro Features & Welcome Gift experience with Share Veil",
      "Compact Settings, shorter 3-dot editor menu, and crisper haptic feedback"
    )
  }
}

data class CustomLinkItem(
  val enabled: Boolean = true,
  val label: String = "",
  val url: String = ""
)

data class SocialLinksConfig(
  val instagram: String = "",
  val telegram: String = "https://t.me/bfactuals",
  val youtube: String = "",
  val website: String = "",
  val githubRepo: String = DEFAULT_GITHUB_REPO,
  val customLinks: List<CustomLinkItem> = emptyList()
) {
  companion object {
    const val DEFAULT_GITHUB_REPO = "https://github.com/bfactuals/Notes-app"
  }
}

data class ContactConfig(
  val supportEmail: String = "",
  val bugReportUrl: String = ""
)

data class LegalConfig(
  val privacyPolicyUrl: String = "",
  val termsUrl: String = ""
)

data class SupportConfig(
  val enabled: Boolean = false,
  val title: String = "Support Veil",
  val description: String = "Veil is 100% free, ad-free, and offline-first. Your support keeps development going!",
  val upiEnabled: Boolean = false,
  val upiId: String = "",
  val qrImageUrl: String = "",
  val paymentLinkEnabled: Boolean = false,
  val paymentUrl: String = "",
  val showCustomMessage: Boolean = false,
  val customMessage: String = ""
) {
  val hasAnyActionableMethod: Boolean
    get() = (upiEnabled && (RemoteConfigValidator.isValidUpiId(upiId) || RemoteConfigValidator.isValidHttpsUrl(qrImageUrl))) ||
      (paymentLinkEnabled && RemoteConfigValidator.isValidHttpsUrl(paymentUrl)) ||
      (showCustomMessage && customMessage.isNotBlank())
}

data class AnnouncementConfig(
  val enabled: Boolean = false,
  val id: String = "",
  val title: String = "",
  val message: String = "",
  val link: String = "",
  val buttonText: String = "Learn more"
) {
  val isDisplayable: Boolean
    get() = enabled && (title.isNotBlank() || message.isNotBlank())

  val contentHash: String
    get() = id.ifBlank { RemoteConfigValidator.sha256Short("$title|$message|$link") }
}

data class PromoCardConfig(
  val enabled: Boolean = false,
  val showInDrawer: Boolean = false,
  val showOnHome: Boolean = false,
  val id: String = "",
  val title: String = "",
  val subtitle: String = "",
  val buttonText: String = "Learn More",
  val url: String = ""
) {
  val isValidDisplayable: Boolean
    get() = enabled && title.isNotBlank() && RemoteConfigValidator.isValidHttpsUrl(url)

  val resolvedId: String
    get() = id.ifBlank { RemoteConfigValidator.sha256Short("$title|$subtitle|$url") }
}

data class AppSettingsConfig(
  val maintenanceMode: Boolean = false,
  val maintenanceMessage: String = "Veil is undergoing scheduled maintenance. Please check back shortly."
)

data class TelegramPopupConfig(
  val enabled: Boolean = false,
  val showOnLaunch: Boolean = true,
  val popupId: String = "tg_bfactuals_v1",
  val title: String = "Join Veil Studio on Telegram",
  val message: String = "Get updates, tips & new release alerts directly.",
  val buttonText: String = "Join Telegram",
  val laterButtonText: String = "Maybe Later",
  val telegramUrl: String = "https://t.me/bfactuals",
  val remindHours: Int = 24,
  val milestoneNotesCount: Int = 10,
  val milestoneTitle: String = "You've reached 10+ notes!",
  val milestoneMessage: String = "Enjoying Veil Notes? Stay tuned on our official Telegram channel for new features and tips."
) {
  val resolvedId: String
    get() = popupId.ifBlank { RemoteConfigValidator.sha256Short("$title|$message|$telegramUrl") }

  val isDisplayable: Boolean
    get() = enabled && title.isNotBlank() && RemoteConfigValidator.isValidHttpsUrl(telegramUrl)
}

data class SoftUpdateConfig(
  val enabled: Boolean = false,
  val versionCode: Int = 0,
  val versionName: String = "",
  val label: String = "Update available",
  val message: String = "",
  val url: String = ""
) {
  fun hasAvailableUpdate(installedCode: Int, installedName: String): Boolean {
    if (!enabled || !RemoteConfigValidator.isValidHttpsUrl(url)) return false
    val newerCode = versionCode > 0 && versionCode > installedCode
    val newerName = versionName.isNotBlank() &&
      RemoteConfigValidator.compareVersions(versionName, installedName) > 0
    return newerCode || newerName || (versionCode == 0 && versionName.isBlank())
  }
}

data class AppUpdateConfig(
  val enabled: Boolean = false,
  val latestVersionCode: Int = 0,
  val latestVersionName: String = "",
  val isForceUpdate: Boolean = false,
  val title: String = "Update Available",
  val message: String = "",
  val whatsNew: List<String> = emptyList(),
  val apkDownloadUrl: String = "",
  val playStoreUrl: String = "",
  val fallbackBrowserUrl: String = "",
  val sha256: String = ""
) {
  fun toRemoteVersionInfo(): RemoteVersionInfo? {
    if (!enabled || latestVersionCode <= 0) return null
    val hasValidTarget = RemoteConfigValidator.isValidHttpsUrl(apkDownloadUrl) ||
      RemoteConfigValidator.isValidHttpsUrl(playStoreUrl) ||
      RemoteConfigValidator.isValidHttpsUrl(fallbackBrowserUrl)
    if (!hasValidTarget) return null
    return RemoteVersionInfo(
      versionCode = latestVersionCode,
      latestVersion = latestVersionName,
      minVersion = "",
      title = title.ifBlank { "Update Available" },
      updateMessage = message,
      whatsNew = whatsNew,
      updateUrl = apkDownloadUrl,
      playStoreUrl = playStoreUrl,
      fallbackBrowserUrl = fallbackBrowserUrl,
      sha256 = sha256,
      forceUpdate = isForceUpdate
    )
  }
}

data class PinnedLinkConfig(
  val id: String = "",
  val enabled: Boolean = true,
  val placement: String = PLACEMENT_LINKS_TOP,
  val allowDelete: Boolean = false,
  val badge: String = "OFFICIAL",
  val title: String = "",
  val subtitle: String = "",
  val url: String = ""
) {
  companion object {
    const val PLACEMENT_LINKS_TOP = "links_top"
    const val PLACEMENT_LINKS_BOTTOM = "links_bottom"
    const val PLACEMENT_DRAWER = "drawer"
    const val PLACEMENT_NOTES_TOP = "notes_top"

    val DEFAULT_OFFICIAL_TELEGRAM = PinnedLinkConfig(
      id = "tg_links_top",
      enabled = true,
      placement = PLACEMENT_LINKS_TOP,
      allowDelete = false,
      badge = "OFFICIAL",
      title = "bfactuals — Official Telegram",
      subtitle = "Updates, tips & release alerts",
      url = "https://t.me/bfactuals"
    )
  }

  val resolvedId: String
    get() = id.ifBlank { RemoteConfigValidator.sha256Short("$placement|$title|$url") }

  val isDisplayable: Boolean
    get() = enabled && title.isNotBlank() && RemoteConfigValidator.isValidHttpsUrl(url)
}

data class RemoteControlsConfig(
  val proFreeForAll: Boolean = false,
  val pcWorkspaceEnabled: Boolean = true,
  val driveBackupEnabled: Boolean = true,
  val qrScannerEnabled: Boolean = true,
  val imageCardShareEnabled: Boolean = true,
  val ocrEnabled: Boolean = true,
  val drawingEnabled: Boolean = true,
  val maintenanceMode: Boolean = false,
  val maintenanceMessage: String = AppSettingsConfig().maintenanceMessage,
  val shareAppUrl: String = "",
  val shareAppText: String = "",
  val telegramUrl: String = "",
  val instagramUrl: String = "",
  val githubUrl: String = "",
  val websiteUrl: String = "",
  val privacyPolicyUrl: String = "",
  val bugReportUrl: String = "",
  val supportEmail: String = "",
  val promoCode: String = "",
  val promoActive: Boolean = false
)

data class RemoteConfig(
  val appBranding: AppBrandingConfig = AppBrandingConfig(),
  val about: AboutConfig = AboutConfig(),
  val socialLinks: SocialLinksConfig = SocialLinksConfig(),
  val contact: ContactConfig = ContactConfig(),
  val legal: LegalConfig = LegalConfig(),
  val support: SupportConfig = SupportConfig(),
  val announcements: AnnouncementConfig = AnnouncementConfig(enabled = false),
  val promoCard: PromoCardConfig = PromoCardConfig(),
  val appSettings: AppSettingsConfig = AppSettingsConfig(),
  val appDownloadUrl: String = "",
  val gistUrl: String = "",
  val telegramPopup: TelegramPopupConfig = TelegramPopupConfig(enabled = false),
  val softUpdate: SoftUpdateConfig = SoftUpdateConfig(enabled = false),
  val appUpdate: AppUpdateConfig = AppUpdateConfig(enabled = false),
  val pinnedLinks: List<PinnedLinkConfig> = listOf(PinnedLinkConfig.DEFAULT_OFFICIAL_TELEGRAM),
  val remoteControls: RemoteControlsConfig = RemoteControlsConfig(proFreeForAll = false)
) {
  fun resolvedDownloadUrl(): String {
    if (RemoteConfigValidator.isValidHttpsUrl(remoteControls.shareAppUrl)) {
      return remoteControls.shareAppUrl
    }
    if (RemoteConfigValidator.isValidHttpsUrl(appDownloadUrl)) return appDownloadUrl
    if (RemoteConfigValidator.isValidHttpsUrl(appUpdate.fallbackBrowserUrl)) {
      return appUpdate.fallbackBrowserUrl
    }
    val repo = remoteControls.githubUrl
      .takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: socialLinks.githubRepo.takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: SocialLinksConfig.DEFAULT_GITHUB_REPO
    return "${repo.trimEnd('/')}/releases/latest"
  }

  fun activePinnedLinksFor(placement: String, dismissedIds: Set<String>): List<PinnedLinkConfig> {
    return pinnedLinks.filter { link ->
      link.isDisplayable &&
        link.placement.equals(placement, ignoreCase = true) &&
        (!link.allowDelete || !dismissedIds.contains(link.resolvedId))
    }
  }
}

data class RemoteVersionInfo(
  val versionCode: Int = 0,
  val latestVersion: String = "",
  val minVersion: String = "",
  val title: String = "Update Available",
  val updateMessage: String = "",
  val whatsNew: List<String> = emptyList(),
  val updateUrl: String = "",
  val playStoreUrl: String = "",
  val fallbackBrowserUrl: String = "",
  val sha256: String = "",
  val forceUpdate: Boolean = false
) {
  fun resolvedFallbackUrl(): String {
    return fallbackBrowserUrl
      .takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: playStoreUrl.takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: updateUrl.takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: ""
  }
}

sealed class UpdateDownloadState {
  data object Idle : UpdateDownloadState()
  data class Downloading(
    val progress: Float,
    val downloadedBytes: Long,
    val totalBytes: Long
  ) : UpdateDownloadState()
  data object Verifying : UpdateDownloadState()
  data class ReadyToInstall(val apkFile: File) : UpdateDownloadState()
  data class Error(val message: String) : UpdateDownloadState()
}
