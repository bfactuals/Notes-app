package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object RemoteConfigParser {

  fun parseConfig(rawJson: String): RemoteConfig? {
    return runCatching {
      val root = JSONObject(rawJson)
      val base = RemoteConfig()

      // 0. App Branding
      val brandingObj = root.optJSONObject("app_branding") ?: root.optJSONObject("appBranding")
      val appBranding = AppBrandingConfig(
        appName = RemoteConfigValidator.sanitizeText(
          brandingObj?.optString("app_name")?.takeIf { it.isNotBlank() }
            ?: brandingObj?.optString("appName"),
          40
        ).ifBlank { base.appBranding.appName },
        studioName = RemoteConfigValidator.sanitizeText(
          brandingObj?.optString("studio_name")?.takeIf { it.isNotBlank() }
            ?: brandingObj?.optString("studioName"),
          60
        ).ifBlank { base.appBranding.studioName }
      )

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
        creatorName = rawCreator.ifBlank { appBranding.studioName },
        bio = rawBio.ifBlank { base.about.bio },
        avatarUrl = avatarUrl,
        changelog = if (changelogList.isNotEmpty()) changelogList else AboutConfig.DEFAULT_CHANGELOG
      )

      // 2. Remote Controls (Master Gist)
      val controlsObj = root.optJSONObject("remote_controls") ?: root.optJSONObject("remoteControls")
      val remoteControls = parseRemoteControls(controlsObj, root)

      // 3. Social links
      val socialObj = root.optJSONObject("socialLinks") ?: root.optJSONObject("social_links")
      val customLinks = mutableListOf<CustomLinkItem>()
      val customArr = root.optJSONArray("customLinks")
        ?: socialObj?.optJSONArray("customLinks")
        ?: socialObj?.optJSONArray("custom_links")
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
      val parsedGithub = remoteControls.githubUrl.ifEmpty {
        parseSocialLinkField(socialObj, "githubRepo")
          .ifEmpty { parseSocialLinkField(socialObj, "github") }
      }
      val parsedTelegram = remoteControls.telegramUrl.ifEmpty {
        parseSocialLinkField(socialObj, "telegram")
      }
      val parsedWebsite = remoteControls.websiteUrl.ifEmpty {
        parseSocialLinkField(socialObj, "website")
      }
      val parsedInstagram = remoteControls.instagramUrl.ifEmpty {
        parseSocialLinkField(socialObj, "instagram")
      }
      val socialLinks = SocialLinksConfig(
        instagram = parsedInstagram,
        telegram = parsedTelegram.ifEmpty { base.socialLinks.telegram },
        youtube = parseSocialLinkField(socialObj, "youtube"),
        website = parsedWebsite,
        githubRepo = parsedGithub.ifEmpty { SocialLinksConfig.DEFAULT_GITHUB_REPO },
        customLinks = customLinks
      )

      // 4. Contact
      val contactObj = root.optJSONObject("contact")
      val contact = ContactConfig(
        supportEmail = remoteControls.supportEmail.ifEmpty {
          RemoteConfigValidator.sanitizeEmail(contactObj?.optString("supportEmail"))
        },
        bugReportUrl = remoteControls.bugReportUrl.ifEmpty {
          RemoteConfigValidator.sanitizeHttpsUrl(contactObj?.optString("bugReportUrl"))
        }
      )

      // 5. Legal
      val legalObj = root.optJSONObject("legal")
      val legal = LegalConfig(
        privacyPolicyUrl = remoteControls.privacyPolicyUrl.ifEmpty {
          RemoteConfigValidator.sanitizeHttpsUrl(legalObj?.optString("privacyPolicyUrl"))
        },
        termsUrl = RemoteConfigValidator.sanitizeHttpsUrl(legalObj?.optString("termsUrl"))
      )

      // 6. Support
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

      // 7. Announcement Banner (Master Gist `announcement_banner` or legacy `announcements`)
      val annObj = root.optJSONObject("announcement_banner")
        ?: root.optJSONObject("announcementBanner")
        ?: root.optJSONObject("announcements")
      val announcements = parseAnnouncement(annObj)

      // 8. Promo card
      val promoObj = root.optJSONObject("promoCard") ?: root.optJSONObject("promo_card")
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

      // 9. App settings (merges maintenance_mode from remote_controls)
      val appSettingsObj = root.optJSONObject("appSettings") ?: root.optJSONObject("app_settings")
      val appSettings = AppSettingsConfig(
        maintenanceMode = remoteControls.maintenanceMode ||
          (appSettingsObj?.optBoolean("maintenanceMode", false) == true) ||
          (appSettingsObj?.optBoolean("maintenance_mode", false) == true),
        maintenanceMessage = RemoteConfigValidator.sanitizeText(
          controlsObj?.optString("maintenance_message")?.takeIf { it.isNotBlank() }
            ?: appSettingsObj?.optString("maintenanceMessage")?.takeIf { it.isNotBlank() }
            ?: appSettingsObj?.optString("maintenance_message"),
          500
        ).ifBlank { AppSettingsConfig().maintenanceMessage }
      )

      // 10. Master Gist blocks: app_update, join_popup, pinned_links
      val appUpdate = parseAppUpdate(
        root.optJSONObject("app_update") ?: root.optJSONObject("appUpdate")
      )
      val telegramPopup = parseJoinPopup(
        root.optJSONObject("join_popup")
          ?: root.optJSONObject("joinPopup")
          ?: root.optJSONObject("telegram_popup")
          ?: root.optJSONObject("telegramPopup")
      )
      val pinnedLinks = parsePinnedLinks(
        root.optJSONArray("pinned_links") ?: root.optJSONArray("pinnedLinks"),
        hasKey = root.has("pinned_links") || root.has("pinnedLinks")
      )
      val softUpdate = parseSoftUpdate(
        root.optJSONObject("soft_update") ?: root.optJSONObject("softUpdate")
      )
      val gistUrl = RemoteConfigValidator.normalizeGistRawUrl(
        root.optString("gist_url").takeIf { it.isNotBlank() } ?: root.optString("gistUrl")
      )
      val appDownloadUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        remoteControls.shareAppUrl.takeIf { it.isNotBlank() }
          ?: root.optString("app_download_url").takeIf { it.isNotBlank() }
          ?: root.optString("appDownloadUrl").takeIf { it.isNotBlank() }
          ?: appSettingsObj?.optString("app_download_url")
      )

      RemoteConfig(
        appBranding = appBranding,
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
        softUpdate = softUpdate,
        appUpdate = appUpdate,
        pinnedLinks = pinnedLinks,
        remoteControls = remoteControls
      )
    }.getOrNull()
  }

  fun mergeGistOverlay(base: RemoteConfig, rawGistJson: String): RemoteConfig {
    return parseConfig(rawGistJson) ?: base
  }

  private fun parseAnnouncement(obj: JSONObject?): AnnouncementConfig {
    if (obj == null) return AnnouncementConfig(enabled = false)
    val url = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("link").takeIf { it.isNotBlank() }
        ?: obj.optString("url").takeIf { it.isNotBlank() }
        ?: obj.optString("cta_url").takeIf { it.isNotBlank() }
        ?: obj.optString("action_url")
    )
    return AnnouncementConfig(
      enabled = obj.optBoolean("enabled", false),
      id = RemoteConfigValidator.sanitizeText(obj.optString("id"), 64),
      title = RemoteConfigValidator.sanitizeText(obj.optString("title"), 120),
      message = RemoteConfigValidator.sanitizeText(obj.optString("message"), 400),
      link = url,
      buttonText = RemoteConfigValidator.sanitizeText(
        obj.optString("button_text").takeIf { it.isNotBlank() }
          ?: obj.optString("cta_text").takeIf { it.isNotBlank() }
          ?: obj.optString("buttonText"),
        36
      ).ifBlank { "Learn more" }
    )
  }

  private fun parseAppUpdate(obj: JSONObject?): AppUpdateConfig {
    if (obj == null) return AppUpdateConfig(enabled = false)
    val apkUrl = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("apk_download_url").takeIf { it.isNotBlank() }
        ?: obj.optString("apkDownloadUrl").takeIf { it.isNotBlank() }
        ?: obj.optString("update_url").takeIf { it.isNotBlank() }
        ?: obj.optString("updateUrl")
    )
    val playUrl = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("play_store_url").takeIf { it.isNotBlank() }
        ?: obj.optString("playStoreUrl")
    )
    val fallbackUrl = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("fallback_browser_url").takeIf { it.isNotBlank() }
        ?: obj.optString("fallbackBrowserUrl").takeIf { it.isNotBlank() }
        ?: obj.optString("release_url")
    )
    val rawSha = obj.optString("sha256", "").trim()
    return AppUpdateConfig(
      enabled = obj.optBoolean("enabled", false),
      latestVersionCode = obj.optInt("latest_version_code", obj.optInt("latestVersionCode", obj.optInt("versionCode", 0))),
      latestVersionName = RemoteConfigValidator.sanitizeText(
        obj.optString("latest_version_name").takeIf { it.isNotBlank() }
          ?: obj.optString("latestVersionName").takeIf { it.isNotBlank() }
          ?: obj.optString("latestVersion"),
        32
      ),
      isForceUpdate = obj.optBoolean("is_force_update", obj.optBoolean("isForceUpdate", obj.optBoolean("forceUpdate", false))),
      title = RemoteConfigValidator.sanitizeText(obj.optString("title"), 100).ifBlank { "Update Available" },
      message = RemoteConfigValidator.sanitizeText(
        obj.optString("message").takeIf { it.isNotBlank() } ?: obj.optString("updateMessage"),
        600
      ),
      whatsNew = parseStringListOrLines(
        obj.opt("whats_new") ?: obj.opt("whatsNew") ?: obj.opt("changelog")
      ),
      apkDownloadUrl = apkUrl,
      playStoreUrl = playUrl,
      fallbackBrowserUrl = fallbackUrl,
      sha256 = if (rawSha.isEmpty()) "" else rawSha.lowercase()
    )
  }

  private fun parseJoinPopup(obj: JSONObject?): TelegramPopupConfig {
    if (obj == null) return TelegramPopupConfig(enabled = false)
    val url = RemoteConfigValidator.sanitizeHttpsUrl(
      obj.optString("telegram_url").takeIf { it.isNotBlank() }
        ?: obj.optString("telegramUrl").takeIf { it.isNotBlank() }
        ?: obj.optString("url")
    )
    val remindHours = obj.optInt(
      "remind_after_hours",
      obj.optInt("remind_hours", obj.optInt("remindHours", 24))
    ).coerceIn(1, 720)
    val milestoneCount = obj.optInt(
      "milestone_notes_count",
      obj.optInt("milestoneNotesCount", 10)
    ).coerceIn(1, 500)
    return TelegramPopupConfig(
      enabled = obj.optBoolean("enabled", false),
      showOnLaunch = obj.optBoolean("show_on_launch", obj.optBoolean("showOnLaunch", true)),
      popupId = RemoteConfigValidator.sanitizeText(
        obj.optString("popup_id").takeIf { it.isNotBlank() }
          ?: obj.optString("popupId").takeIf { it.isNotBlank() }
          ?: obj.optString("id"),
        64
      ),
      title = RemoteConfigValidator.sanitizeText(obj.optString("title"), 100)
        .ifBlank { "Join Veil Studio on Telegram" },
      message = RemoteConfigValidator.sanitizeText(obj.optString("message"), 420),
      buttonText = RemoteConfigValidator.sanitizeText(
        obj.optString("button_text").takeIf { it.isNotBlank() } ?: obj.optString("buttonText"),
        40
      ).ifBlank { "Join Telegram" },
      laterButtonText = RemoteConfigValidator.sanitizeText(
        obj.optString("later_button_text").takeIf { it.isNotBlank() } ?: obj.optString("laterButtonText"),
        40
      ).ifBlank { "Maybe Later" },
      telegramUrl = url,
      remindHours = remindHours,
      milestoneNotesCount = milestoneCount,
      milestoneTitle = RemoteConfigValidator.sanitizeText(
        obj.optString("milestone_title").takeIf { it.isNotBlank() } ?: obj.optString("milestoneTitle"),
        100
      ).ifBlank { "You've reached $milestoneCount+ notes!" },
      milestoneMessage = RemoteConfigValidator.sanitizeText(
        obj.optString("milestone_message").takeIf { it.isNotBlank() } ?: obj.optString("milestoneMessage"),
        420
      ).ifBlank { "Enjoying Veil Notes? Join our official Telegram channel for tips, sneak peeks & release alerts." }
    )
  }

  private fun parsePinnedLinks(arr: JSONArray?, hasKey: Boolean): List<PinnedLinkConfig> {
    if (!hasKey) return listOf(PinnedLinkConfig.DEFAULT_OFFICIAL_TELEGRAM)
    if (arr == null) return emptyList()
    val out = mutableListOf<PinnedLinkConfig>()
    for (i in 0 until minOf(arr.length(), 20)) {
      val item = arr.optJSONObject(i) ?: continue
      val url = RemoteConfigValidator.sanitizeHttpsUrl(item.optString("url"))
      val title = RemoteConfigValidator.sanitizeText(item.optString("title"), 100)
      if (title.isBlank() || url.isEmpty()) continue
      val placement = RemoteConfigValidator.sanitizeText(item.optString("placement"), 32)
        .lowercase()
        .ifBlank { PinnedLinkConfig.PLACEMENT_LINKS_TOP }
      out.add(
        PinnedLinkConfig(
          id = RemoteConfigValidator.sanitizeText(item.optString("id"), 64),
          enabled = item.optBoolean("enabled", true),
          placement = placement,
          allowDelete = item.optBoolean("allow_delete", item.optBoolean("allowDelete", false)),
          badge = RemoteConfigValidator.sanitizeText(item.optString("badge"), 24),
          title = title,
          subtitle = RemoteConfigValidator.sanitizeText(item.optString("subtitle"), 160),
          url = url
        )
      )
    }
    return out
  }

  private fun parseRemoteControls(obj: JSONObject?, root: JSONObject? = null): RemoteControlsConfig {
    val rootPromoCode = RemoteConfigValidator.sanitizeText(
      root?.optString("promo_code")?.takeIf { it.isNotBlank() }
        ?: root?.optString("promoCode"),
      64
    )
    val rootPromoActive = root?.optBoolean("promo_active", root.optBoolean("promoActive", false)) ?: false
    if (obj == null) {
      return RemoteControlsConfig(
        promoCode = rootPromoCode,
        promoActive = rootPromoActive
      )
    }
    val parsedPromoCode = RemoteConfigValidator.sanitizeText(
      obj.optString("promo_code").takeIf { it.isNotBlank() }
        ?: obj.optString("promoCode").takeIf { it.isNotBlank() }
        ?: rootPromoCode,
      64
    )
    val parsedPromoActive = if (obj.has("promo_active") || obj.has("promoActive")) {
      obj.optBoolean("promo_active", obj.optBoolean("promoActive", false))
    } else {
      rootPromoActive
    }
    return RemoteControlsConfig(
      proFreeForAll = obj.optBoolean("pro_free_for_all", obj.optBoolean("proFreeForAll", false)),
      pcWorkspaceEnabled = obj.optBoolean("pc_workspace_enabled", obj.optBoolean("pcWorkspaceEnabled", true)),
      driveBackupEnabled = obj.optBoolean("drive_backup_enabled", obj.optBoolean("driveBackupEnabled", true)),
      qrScannerEnabled = obj.optBoolean("qr_scanner_enabled", obj.optBoolean("qrScannerEnabled", true)),
      imageCardShareEnabled = obj.optBoolean("image_card_share_enabled", obj.optBoolean("imageCardShareEnabled", true)),
      ocrEnabled = obj.optBoolean("ocr_enabled", obj.optBoolean("ocrEnabled", true)),
      drawingEnabled = obj.optBoolean("drawing_enabled", obj.optBoolean("drawingEnabled", true)),
      maintenanceMode = obj.optBoolean("maintenance_mode", obj.optBoolean("maintenanceMode", false)),
      maintenanceMessage = RemoteConfigValidator.sanitizeText(
        obj.optString("maintenance_message").takeIf { it.isNotBlank() } ?: obj.optString("maintenanceMessage"),
        500
      ).ifBlank { AppSettingsConfig().maintenanceMessage },
      shareAppUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("share_app_url").takeIf { it.isNotBlank() }
          ?: obj.optString("app_download_url").takeIf { it.isNotBlank() }
          ?: obj.optString("download_url")
      ),
      shareAppText = RemoteConfigValidator.sanitizeText(
        obj.optString("share_app_text").takeIf { it.isNotBlank() } ?: obj.optString("shareAppText"),
        400
      ),
      telegramUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("telegram_channel_url").takeIf { it.isNotBlank() }
          ?: obj.optString("telegram_url").takeIf { it.isNotBlank() }
          ?: obj.optString("telegramUrl")
      ),
      instagramUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("instagram_url").takeIf { it.isNotBlank() } ?: obj.optString("instagramUrl")
      ),
      githubUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("github_url").takeIf { it.isNotBlank() }
          ?: obj.optString("github_repo_url").takeIf { it.isNotBlank() }
          ?: obj.optString("githubUrl")
      ),
      websiteUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("website_url").takeIf { it.isNotBlank() }
          ?: obj.optString("about_url").takeIf { it.isNotBlank() }
          ?: obj.optString("websiteUrl")
      ),
      privacyPolicyUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("privacy_policy_url").takeIf { it.isNotBlank() } ?: obj.optString("privacyPolicyUrl")
      ),
      bugReportUrl = RemoteConfigValidator.sanitizeHttpsUrl(
        obj.optString("bug_report_url").takeIf { it.isNotBlank() } ?: obj.optString("bugReportUrl")
      ),
      supportEmail = RemoteConfigValidator.sanitizeEmail(
        obj.optString("support_email").takeIf { it.isNotBlank() } ?: obj.optString("supportEmail")
      ),
      promoCode = parsedPromoCode,
      promoActive = parsedPromoActive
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
      val playStoreUrl = RemoteConfigValidator.sanitizeHttpsUrl(root.optString("playStoreUrl"))
      val fallbackBrowserUrl = RemoteConfigValidator.sanitizeHttpsUrl(root.optString("fallbackBrowserUrl"))
      val rawSha = root.optString("sha256", "").trim()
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
        playStoreUrl = playStoreUrl,
        fallbackBrowserUrl = fallbackBrowserUrl,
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
