package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class AboutConfig(
  val creatorName: String = "Bfactuals",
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
  val telegram: String = "",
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
  val title: String = "",
  val message: String = "",
  val link: String = ""
) {
  val isDisplayable: Boolean
    get() = enabled && (title.isNotBlank() || message.isNotBlank())

  val contentHash: String
    get() = RemoteConfigValidator.sha256Short("$title|$message|$link")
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
  val popupId: String = "",
  val title: String = "Join Veil on Telegram",
  val message: String = "",
  val telegramUrl: String = "",
  val remindHours: Int = 24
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

data class RemoteConfig(
  val about: AboutConfig = AboutConfig(),
  val socialLinks: SocialLinksConfig = SocialLinksConfig(),
  val contact: ContactConfig = ContactConfig(),
  val legal: LegalConfig = LegalConfig(),
  val support: SupportConfig = SupportConfig(),
  val announcements: AnnouncementConfig = AnnouncementConfig(),
  val promoCard: PromoCardConfig = PromoCardConfig(),
  val appSettings: AppSettingsConfig = AppSettingsConfig(),
  val appDownloadUrl: String = "",
  val gistUrl: String = "",
  val telegramPopup: TelegramPopupConfig = TelegramPopupConfig(),
  val softUpdate: SoftUpdateConfig = SoftUpdateConfig()
) {
  fun resolvedDownloadUrl(): String {
    if (RemoteConfigValidator.isValidHttpsUrl(appDownloadUrl)) return appDownloadUrl
    val repo = socialLinks.githubRepo
      .takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
      ?: SocialLinksConfig.DEFAULT_GITHUB_REPO
    return "${repo.trimEnd('/')}/releases/latest"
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
  val sha256: String = "",
  val forceUpdate: Boolean = false
)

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

object RemoteConfigParser {
  fun parseConfig(rawJson: String): RemoteConfig? {
    return runCatching {
      val root = JSONObject(rawJson)

      // 1. About
      val aboutObj = root.optJSONObject("about")
      val rawCreator = RemoteConfigValidator.sanitizeText(
        aboutObj?.optString("creatorName")?.takeIf { it.isNotBlank() }
          ?: aboutObj?.optString("name"),
        80
      )
      val rawBio = RemoteConfigValidator.sanitizeText(aboutObj?.optString("bio"), 400)
      val avatarUrl = RemoteConfigValidator.sanitizeHttpsUrl(aboutObj?.optString("avatarUrl"))
      val changelogList = parseStringListOrLines(aboutObj?.opt("changelog"))
      val about = AboutConfig(
        creatorName = rawCreator.ifBlank { "Bfactuals" },
        bio = rawBio.ifBlank { AboutConfig().bio },
        avatarUrl = avatarUrl,
        changelog = if (changelogList.isNotEmpty()) changelogList else AboutConfig.DEFAULT_CHANGELOG
      )

      // 2. Social links (each standard link supports either plain URL string or { enabled, url } object)
      val socialObj = root.optJSONObject("socialLinks")
      val customLinks = mutableListOf<CustomLinkItem>()
      val customArr = root.optJSONArray("customLinks") ?: socialObj?.optJSONArray("customLinks")
      if (customArr != null) {
        for (i in 0 until minOf(customArr.length(), 20)) {
          val itemObj = customArr.optJSONObject(i) ?: continue
          val enabled = itemObj.optBoolean("enabled", true)
          val label = RemoteConfigValidator.sanitizeText(itemObj.optString("label"), 60)
          val url = RemoteConfigValidator.sanitizeHttpsUrl(itemObj.optString("url"))
          if (enabled && label.isNotBlank() && url.isNotEmpty()) {
            customLinks.add(CustomLinkItem(enabled = true, label = label, url = url))
          }
        }
      }
      val parsedGithub = parseSocialLinkField(socialObj, "githubRepo")
        .ifEmpty { parseSocialLinkField(socialObj, "github") }
      val socialLinks = SocialLinksConfig(
        instagram = parseSocialLinkField(socialObj, "instagram"),
        telegram = parseSocialLinkField(socialObj, "telegram"),
        youtube = parseSocialLinkField(socialObj, "youtube"),
        website = parseSocialLinkField(socialObj, "website"),
        githubRepo = parsedGithub.ifEmpty { SocialLinksConfig.DEFAULT_GITHUB_REPO },
        customLinks = customLinks
      )

      // 3. Contact
      val contactObj = root.optJSONObject("contact")
      val contact = ContactConfig(
        supportEmail = RemoteConfigValidator.sanitizeEmail(contactObj?.optString("supportEmail")),
        bugReportUrl = RemoteConfigValidator.sanitizeHttpsUrl(contactObj?.optString("bugReportUrl"))
      )

      // 4. Legal
      val legalObj = root.optJSONObject("legal")
      val legal = LegalConfig(
        privacyPolicyUrl = RemoteConfigValidator.sanitizeHttpsUrl(legalObj?.optString("privacyPolicyUrl")),
        termsUrl = RemoteConfigValidator.sanitizeHttpsUrl(legalObj?.optString("termsUrl"))
      )

      // 5. Support
      val supportObj = root.optJSONObject("support")
      val support = if (supportObj != null) {
        SupportConfig(
          enabled = supportObj.optBoolean("enabled", false),
          title = RemoteConfigValidator.sanitizeText(supportObj.optString("title"), 100)
            .ifBlank { SupportConfig().title },
          description = RemoteConfigValidator.sanitizeText(supportObj.optString("description"), 500)
            .ifBlank { SupportConfig().description },
          upiEnabled = supportObj.optBoolean("upiEnabled", false),
          upiId = RemoteConfigValidator.sanitizeUpiId(supportObj.optString("upiId")),
          qrImageUrl = RemoteConfigValidator.sanitizeHttpsUrl(supportObj.optString("qrImageUrl")),
          paymentLinkEnabled = supportObj.optBoolean("paymentLinkEnabled", false),
          paymentUrl = RemoteConfigValidator.sanitizeHttpsUrl(supportObj.optString("paymentUrl")),
          showCustomMessage = supportObj.optBoolean("showCustomMessage", false),
          customMessage = RemoteConfigValidator.sanitizeText(supportObj.optString("customMessage"), 400)
        )
      } else {
        SupportConfig()
      }

      // 6. Announcements
      val annObj = root.optJSONObject("announcements")
      val announcements = if (annObj != null) {
        AnnouncementConfig(
          enabled = annObj.optBoolean("enabled", false),
          title = RemoteConfigValidator.sanitizeText(annObj.optString("title"), 120),
          message = RemoteConfigValidator.sanitizeText(annObj.optString("message"), 400),
          link = RemoteConfigValidator.sanitizeHttpsUrl(annObj.optString("link"))
        )
      } else {
        AnnouncementConfig()
      }

      // 7. Promo card
      val promoObj = root.optJSONObject("promoCard")
      val promoCard = if (promoObj != null) {
        PromoCardConfig(
          enabled = promoObj.optBoolean("enabled", false),
          showInDrawer = promoObj.optBoolean("showInDrawer", false),
          showOnHome = promoObj.optBoolean("showOnHome", false),
          id = RemoteConfigValidator.sanitizeText(promoObj.optString("id"), 64),
          title = RemoteConfigValidator.sanitizeText(promoObj.optString("title"), 80),
          subtitle = RemoteConfigValidator.sanitizeText(promoObj.optString("subtitle"), 160),
          buttonText = RemoteConfigValidator.sanitizeText(promoObj.optString("buttonText"), 32)
            .ifBlank { "Learn More" },
          url = RemoteConfigValidator.sanitizeHttpsUrl(promoObj.optString("url"))
        )
      } else {
        PromoCardConfig()
      }

      // 8. App settings
      val appSettingsObj = root.optJSONObject("appSettings")
      val appSettings = if (appSettingsObj != null) {
        AppSettingsConfig(
          maintenanceMode = appSettingsObj.optBoolean("maintenanceMode", false),
          maintenanceMessage = RemoteConfigValidator.sanitizeText(
            appSettingsObj.optString("maintenanceMessage"),
            500
          ).ifBlank { AppSettingsConfig().maintenanceMessage }
        )
      } else {
        AppSettingsConfig()
      }

      // 9. Optional Gist URL, download URL, Telegram popup & soft update notice
      val gistUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        root.optString("gist_url").takeIf { it.isNotBlank() } ?: root.optString("gistUrl")
      )
      val appDownloadUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        root.optString("app_download_url").takeIf { it.isNotBlank() }
          ?: root.optString("appDownloadUrl").takeIf { it.isNotBlank() }
          ?: appSettingsObj?.optString("app_download_url")
      )
      val telegramPopup = parseTelegramPopup(
        root.optJSONObject("telegram_popup") ?: root.optJSONObject("telegramPopup")
      )
      val softUpdate = parseSoftUpdate(
        root.optJSONObject("soft_update") ?: root.optJSONObject("softUpdate")
      )

      RemoteConfig(
        about = about,
        socialLinks = socialLinks,
        contact = contact,
        legal = legal,
        support = support,
        announcements = announcements,
        promoCard = promoCard,
        appSettings = appSettings,
        appDownloadUrl = appDownloadUrl,
        gistUrl = gistUrl,
        telegramPopup = telegramPopup,
        softUpdate = softUpdate
      )
    }.getOrNull()
  }

  fun mergeGistOverlay(base: RemoteConfig, rawGistJson: String): RemoteConfig {
    return runCatching {
      val root = JSONObject(rawGistJson)
      val gistDownload = RemoteConfigValidator.sanitizeHttpsUrl(
        root.optString("app_download_url").takeIf { it.isNotBlank() } ?: root.optString("appDownloadUrl")
      )
      val tgObj = root.optJSONObject("telegram_popup") ?: root.optJSONObject("telegramPopup")
      val suObj = root.optJSONObject("soft_update") ?: root.optJSONObject("softUpdate")
      base.copy(
        appDownloadUrl = gistDownload.ifEmpty { base.appDownloadUrl },
        telegramPopup = if (tgObj != null) parseTelegramPopup(tgObj) else base.telegramPopup,
        softUpdate = if (suObj != null) parseSoftUpdate(suObj) else base.softUpdate
      )
    }.getOrDefault(base)
  }

  private fun parseTelegramPopup(obj: JSONObject?): TelegramPopupConfig {
    if (obj == null) return TelegramPopupConfig()
    val url = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("telegram_url").takeIf { it.isNotBlank() } ?: obj.optString("telegramUrl")
    )
    return TelegramPopupConfig(
      enabled = obj.optBoolean("enabled", false),
      popupId = RemoteConfigValidator.sanitizeText(
        obj.optString("popup_id").takeIf { it.isNotBlank() } ?: obj.optString("popupId"),
        64
      ),
      title = RemoteConfigValidator.sanitizeText(obj.optString("title"), 100)
        .ifBlank { "Join Veil on Telegram" },
      message = RemoteConfigValidator.sanitizeText(obj.optString("message"), 420),
      telegramUrl = url,
      remindHours = obj.optInt("remind_hours", obj.optInt("remindHours", 24)).coerceIn(1, 720)
    )
  }

  private fun parseSoftUpdate(obj: JSONObject?): SoftUpdateConfig {
    if (obj == null) return SoftUpdateConfig()
    val url = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("url").takeIf { it.isNotBlank() } ?: obj.optString("update_url")
    )
    return SoftUpdateConfig(
      enabled = obj.optBoolean("enabled", false),
      versionCode = obj.optInt("version_code", obj.optInt("versionCode", 0)),
      versionName = RemoteConfigValidator.sanitizeText(
        obj.optString("version_name").takeIf { it.isNotBlank() } ?: obj.optString("versionName"),
        32
      ),
      label = RemoteConfigValidator.sanitizeText(obj.optString("label"), 48)
        .ifBlank { "Update available" },
      message = RemoteConfigValidator.sanitizeText(obj.optString("message"), 300),
      url = url
    )
  }

  fun parseVersionInfo(rawJson: String): RemoteVersionInfo? {
    return runCatching {
      val root = JSONObject(rawJson)
      val versionCode = root.optInt("versionCode", 0)
      val latestVersion = RemoteConfigValidator.sanitizeText(root.optString("latestVersion"), 32)
      val minVersion = RemoteConfigValidator.sanitizeText(root.optString("minVersion"), 32)
      val title = RemoteConfigValidator.sanitizeText(root.optString("title"), 100)
        .ifBlank { "Update Available" }
      val updateMessage = RemoteConfigValidator.sanitizeText(root.optString("updateMessage"), 600)
      val whatsNew = parseStringListOrLines(root.opt("whatsNew"))
      val updateUrl = RemoteConfigValidator.sanitizeHttpsUrl(root.optString("updateUrl"))
      val rawSha = root.optString("sha256", "").trim()
      // Preserve non-empty raw SHA256 if present so invalid/tampered checksums fail safely rather than silently bypassing verification
      val sha256 = if (rawSha.isEmpty()) "" else rawSha.lowercase()
      val forceUpdate = root.optBoolean("forceUpdate", false)

      if (versionCode <= 0 && latestVersion.isEmpty()) return@runCatching null

      RemoteVersionInfo(
        versionCode = versionCode,
        latestVersion = latestVersion,
        minVersion = minVersion,
        title = title,
        updateMessage = updateMessage,
        whatsNew = whatsNew,
        updateUrl = updateUrl,
        sha256 = sha256,
        forceUpdate = forceUpdate
      )
    }.getOrNull()
  }

  private fun parseSocialLinkField(obj: JSONObject?, key: String): String {
    if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
    val value = obj.opt(key)
    return when (value) {
      is String -> RemoteConfigValidator.sanitizeHttpsUrl(value)
      is JSONObject -> {
        val enabled = value.optBoolean("enabled", true)
        if (!enabled) "" else RemoteConfigValidator.sanitizeHttpsUrl(value.optString("url"))
      }
      else -> ""
    }
  }

  private fun parseStringListOrLines(raw: Any?): List<String> {
    return when (raw) {
      is JSONArray -> {
        val out = mutableListOf<String>()
        for (i in 0 until minOf(raw.length(), 30)) {
          val line = RemoteConfigValidator.sanitizeText(raw.optString(i), 240)
          if (line.isNotBlank()) out.add(line)
        }
        out
      }
      is String -> {
        raw.lines()
          .map { RemoteConfigValidator.sanitizeText(it.removePrefix("•").removePrefix("-"), 240) }
          .filter { it.isNotBlank() }
          .take(30)
      }
      else -> emptyList()
    }
  }
}
