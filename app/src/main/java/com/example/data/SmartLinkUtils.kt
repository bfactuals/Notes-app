package com.example.data

import android.net.Uri
import java.util.Calendar
import java.util.Locale

enum class LinkPlatform(
  val id: String,
  val label: String,
  val filterBucket: String
) {
  INSTAGRAM("instagram", "Instagram", "instagram"),
  YOUTUBE("youtube", "YouTube", "youtube"),
  DRIVE("drive", "Google Drive", "drive"),
  TELEGRAM("telegram", "Telegram", "telegram"),
  WHATSAPP("whatsapp", "WhatsApp", "whatsapp"),
  GITHUB("github", "GitHub", "github"),
  AMAZON("amazon", "Amazon", "web"),
  SHOP("shop", "Shop", "web"),
  DOC("doc", "Document", "web"),
  WEB("web", "Web", "web");

  companion object {
    fun fromId(id: String?): LinkPlatform {
      return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WEB
    }
  }
}

enum class LinkPlatformFilter(val id: String, val label: String) {
  ALL("all", "All"),
  INSTAGRAM("instagram", "Instagram"),
  YOUTUBE("youtube", "YouTube"),
  DRIVE("drive", "Drive"),
  TELEGRAM("telegram", "Telegram"),
  WHATSAPP("whatsapp", "WhatsApp"),
  GITHUB("github", "GitHub"),
  WEB("web", "Web")
}

data class SavedLinkData(
  val cleanUrl: String,
  val domain: String,
  val platformId: String,
  val reason: String = "",
  val intentTag: String = ""
)

fun NoteEntity.isEffectiveLinkCard(decodedExtras: NoteExtrasData? = null): Boolean {
  if (isLinkCard) return true
  val extras = decodedExtras ?: NoteExtrasCodec.decode(checklistJson)
  return extras.savedLink != null
}

fun NoteEntity.toSavedLinkData(decodedExtras: NoteExtrasData? = null): SavedLinkData? {
  val extras = decodedExtras ?: NoteExtrasCodec.decode(checklistJson)
  val fallback = extras.savedLink
  if (!isLinkCard && fallback == null) return null
  val resolvedUrl = cleanUrl.ifBlank { fallback?.cleanUrl.orEmpty() }
  if (resolvedUrl.isBlank()) return fallback
  val resolvedPlatform = sourcePlatform.ifBlank {
    fallback?.platformId?.takeIf { it.isNotBlank() } ?: SmartLinkUtils.detectPlatform(resolvedUrl).id
  }
  val resolvedDomain = SmartLinkUtils.extractCleanDomain(resolvedUrl)
    .ifBlank { fallback?.domain.orEmpty() }
    .ifBlank { LinkPlatform.fromId(resolvedPlatform).label }
  val resolvedReason = reasonNote.ifBlank { fallback?.reason.orEmpty() }
  val resolvedIntent = intentTag.ifBlank { fallback?.intentTag.orEmpty() }
  return SavedLinkData(
    cleanUrl = resolvedUrl,
    domain = resolvedDomain,
    platformId = resolvedPlatform,
    reason = resolvedReason,
    intentTag = resolvedIntent
  )
}

object SmartLinkUtils {
  val QUICK_INTENT_TAGS = listOf("Watch", "Idea", "Buy", "Work")

  private val URL_EXTRACT_REGEX = Regex(
    "(?i)(?:https?://|www\\.)[^\\s<>\"'()\\]]+|[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.(?:com|org|net|io|dev|app|co|edu|gov|ai|me|in|uk|be|gg|ly|gl)(?:/[^\\s<>\"'()\\]]*)?"
  )

  private val TRACKING_EXACT_PARAMS = setOf(
    "igsh",
    "igshid",
    "si",
    "fbclid",
    "gclid",
    "dclid",
    "msclkid",
    "mc_cid",
    "mc_eid",
    "ref_src",
    "ref_url",
    "share_id",
    "spm",
    "_hsenc",
    "_hsmi"
  )

  fun extractFirstUrl(rawText: String): String? {
    if (rawText.isBlank()) return null
    val match = URL_EXTRACT_REGEX.find(rawText) ?: return null
    var raw = match.value.trim()
    while (raw.isNotEmpty() && raw.last() in charArrayOf('.', ',', ';', ':', '!', '?', ')', ']')) {
      raw = raw.dropLast(1)
    }
    if (raw.length < 4) return null
    return normalizeScheme(raw)
  }

  fun normalizeScheme(url: String): String {
    val trimmed = url.trim()
    return when {
      trimmed.startsWith("https://", ignoreCase = true) -> trimmed
      trimmed.startsWith("http://", ignoreCase = true) -> trimmed
      else -> "https://$trimmed"
    }
  }

  fun cleanTrackingUrl(rawUrl: String): String {
    val normalized = normalizeScheme(rawUrl)
    return try {
      val uri = Uri.parse(normalized)
      val host = uri.host ?: return normalized
      val queryNames = uri.queryParameterNames
      if (queryNames.isEmpty()) {
        // Also ensure no trailing stray '?'
        val qIdx = normalized.indexOf('?')
        return if (qIdx == normalized.length - 1) normalized.substring(0, qIdx) else normalized
      }
      val keptPairs = mutableListOf<Pair<String, String>>()
      for (name in queryNames) {
        val lower = name.lowercase(Locale.ROOT)
        val isUtm = lower.startsWith("utm_")
        val isTracking = lower in TRACKING_EXACT_PARAMS
        val isShareFeature = lower == "feature" &&
          uri.getQueryParameter(name).equals("share", ignoreCase = true)
        if (!isUtm && !isTracking && !isShareFeature) {
          val values = uri.getQueryParameters(name)
          if (values.isEmpty()) {
            keptPairs.add(name to "")
          } else {
            values.forEach { v -> keptPairs.add(name to v) }
          }
        }
      }
      val builder = Uri.Builder()
        .scheme(uri.scheme ?: "https")
        .encodedAuthority(uri.encodedAuthority ?: host)
        .encodedPath(uri.encodedPath ?: "")
      keptPairs.forEach { (k, v) ->
        builder.appendQueryParameter(k, v)
      }
      if (!uri.encodedFragment.isNullOrEmpty()) {
        builder.encodedFragment(uri.encodedFragment)
      }
      builder.build().toString()
    } catch (_: Exception) {
      normalized
    }
  }

  fun extractCleanDomain(url: String): String {
    val normalized = normalizeScheme(url)
    return try {
      val host = Uri.parse(normalized).host.orEmpty().lowercase(Locale.ROOT)
      when {
        host.startsWith("www.") -> host.removePrefix("www.")
        host.startsWith("m.") -> host.removePrefix("m.")
        else -> host
      }
    } catch (_: Exception) {
      ""
    }
  }

  fun detectPlatform(url: String): LinkPlatform {
    val host = extractCleanDomain(url)
    val lowerUrl = url.lowercase(Locale.ROOT)
    return when {
      host == "instagr.am" || host.endsWith("instagram.com") -> LinkPlatform.INSTAGRAM
      host == "youtu.be" || host.endsWith("youtube.com") -> LinkPlatform.YOUTUBE
      host == "drive.google.com" || host == "docs.google.com" -> LinkPlatform.DRIVE
      host == "t.me" || host.endsWith("telegram.me") || host.endsWith("telegram.org") -> LinkPlatform.TELEGRAM
      host == "wa.me" || host.endsWith("whatsapp.com") -> LinkPlatform.WHATSAPP
      host == "gist.github.com" || host.endsWith("github.com") || host.endsWith("github.io") -> LinkPlatform.GITHUB
      host == "amzn.to" || host == "amzn.in" || host == "a.co" || host.contains("amazon.") -> LinkPlatform.AMAZON
      host.contains("flipkart.") || host.contains("ebay.") || host.contains("walmart.") ||
        host.contains("etsy.") || host.contains("myntra.") || host.contains("ajio.") ||
        host.contains("shopify.") || host.contains("meesho.") -> LinkPlatform.SHOP
      host.endsWith("notion.so") || host.endsWith("notion.site") || host.endsWith("medium.com") ||
        host.endsWith("substack.com") || host.endsWith("arxiv.org") || host.endsWith("dropbox.com") ||
        lowerUrl.contains(".pdf") || lowerUrl.contains(".docx") || lowerUrl.contains(".doc") ||
        lowerUrl.contains(".xlsx") || lowerUrl.contains(".pptx") -> LinkPlatform.DOC
      else -> LinkPlatform.WEB
    }
  }

  fun buildSavedLink(
    rawTextOrUrl: String,
    reason: String = "",
    intentTag: String = ""
  ): Pair<SavedLinkData, Boolean>? {
    val extracted = extractFirstUrl(rawTextOrUrl) ?: return null
    val cleaned = cleanTrackingUrl(extracted)
    val hadTracking = cleaned != extracted
    val platform = detectPlatform(cleaned)
    val domain = extractCleanDomain(cleaned).ifBlank { platform.label }
    return SavedLinkData(
      cleanUrl = cleaned,
      domain = domain,
      platformId = platform.id,
      reason = reason.trim(),
      intentTag = intentTag.trim()
    ) to hadTracking
  }

  fun computeWatchLaterMillis(preset: String, nowMs: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    return when (preset.lowercase(Locale.ROOT)) {
      "tonight" -> {
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        when {
          hour < 19 || (hour == 19 && minute < 45) -> {
            cal.set(Calendar.HOUR_OF_DAY, 20)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
          }
          hour < 23 -> nowMs + 60 * 60_000L
          else -> {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, 20)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
          }
        }
      }
      "tomorrow" -> {
        cal.add(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 9)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
      }
      "weekend" -> {
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        var daysUntilSat = (Calendar.SATURDAY - dow + 7) % 7
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (daysUntilSat == 0 && hour >= 9) {
          daysUntilSat = 7
        }
        cal.add(Calendar.DAY_OF_YEAR, daysUntilSat)
        cal.set(Calendar.HOUR_OF_DAY, 10)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
      }
      else -> 0L
    }
  }

  fun formatCompactLinkPreview(cleanUrl: String, domain: String): String {
    val cleanDomain = domain.trim().ifBlank { extractCleanDomain(cleanUrl) }
    val raw = cleanUrl.trim()
    if (raw.isBlank()) return cleanDomain
    val withoutScheme = raw
      .removePrefix("https://")
      .removePrefix("http://")
      .let {
        when {
          it.startsWith("www.", ignoreCase = true) -> it.substring(4)
          it.startsWith("m.", ignoreCase = true) -> it.substring(2)
          else -> it
        }
      }
      .trimEnd('/')
    return withoutScheme.ifBlank { cleanDomain }
  }

  fun detectLegacyUrlOnlyLink(note: NoteEntity, extras: NoteExtrasData): SavedLinkData? {
    if (note.isLinkCard || extras.savedLink != null) return null
    if (note.isTrashed) return null
    if (extras.isChecklistMode ||
      extras.checklist.isNotEmpty() ||
      extras.images.isNotEmpty() ||
      extras.codeBlocks.isNotEmpty() ||
      extras.doodle != null ||
      extras.overlayStrokes.isNotEmpty()
    ) {
      return null
    }
    val trimmedContent = note.content.trim()
    val trimmedTitle = note.title.trim()

    fun isPureSingleUrl(text: String): Boolean {
      if (text.isBlank() || text.contains('\n') || text.any { it.isWhitespace() }) return false
      val extracted = extractFirstUrl(text) ?: return false
      val match = URL_EXTRACT_REGEX.find(text) ?: return false
      if (match.range.first != 0) return false
      val trailing = text.substring(match.range.last + 1).trimEnd('.', ',', ';', ':', '!', '?', ')', ']')
      return trailing.isEmpty() && extracted.isNotBlank()
    }

    val rawUrlSource = when {
      isPureSingleUrl(trimmedContent) -> trimmedContent
      trimmedContent.isEmpty() && isPureSingleUrl(trimmedTitle) -> trimmedTitle
      else -> return null
    }

    val built = buildSavedLink(rawUrlSource)?.first ?: return null
    val titleIsMetaOnly = trimmedTitle.isEmpty() ||
      isPureSingleUrl(trimmedTitle) ||
      trimmedTitle.equals(built.domain, ignoreCase = true) ||
      trimmedTitle.equals(LinkPlatform.fromId(built.platformId).label, ignoreCase = true)

    val preservedReason = if (!titleIsMetaOnly && trimmedTitle.length <= 160 && !trimmedTitle.contains("http", ignoreCase = true)) {
      trimmedTitle
    } else {
      ""
    }
    return built.copy(reason = preservedReason)
  }
}
