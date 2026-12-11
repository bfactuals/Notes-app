package com.example.data

import android.net.Uri
import java.security.MessageDigest

object RemoteConfigValidator {
  private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]{1,64}@[A-Za-z0-9.\\-]{1,253}\\.[A-Za-z]{2,24}$")
  private val UPI_ID_REGEX = Regex("^[A-Za-z0-9._\\-]{2,128}@[A-Za-z0-9.\\-]{2,64}$")
  private val SHA256_HEX_REGEX = Regex("^[a-fA-F0-9]{64}$")

  fun sanitizeText(raw: String?, maxLen: Int = 600): String {
    if (raw == null) return ""
    val cleaned = raw
      .replace("\u0000", "")
      .trim()
    return if (cleaned.length > maxLen) cleaned.take(maxLen) else cleaned
  }

  /**
   * Strictly permits only valid HTTPS URLs with a non-blank host (blocks javascript:, file:, data:, http:, etc.).
   */
  fun isValidHttpsUrl(raw: String?): Boolean {
    val cleaned = raw?.trim().orEmpty()
    if (cleaned.isEmpty() || cleaned.length > 2048) return false
    if (!cleaned.startsWith("https://", ignoreCase = true)) return false
    val uri = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    val host = uri.host?.trim().orEmpty()
    if (scheme != "https" || host.isEmpty() || !host.contains(".")) return false
    if (host.equals("localhost", ignoreCase = true) || host == "127.0.0.1") return false
    return true
  }

  fun sanitizeHttpsUrl(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (isValidHttpsUrl(trimmed)) trimmed else ""
  }

  /**
   * Normalizes a copied GitHub Gist raw URL:
   * - Ensures strict https://gist.githubusercontent.com scheme/host when copied without scheme
   * - Automatically strips any commit-hash segment between `/raw/` and the filename
   *   so the endpoint always resolves to the latest Gist revision.
   */
  private val GIST_COMMIT_HASH_REGEX = Regex("(/raw)/[0-9a-fA-F]{7,64}/([^/?#]+)")

  fun normalizeGistRawUrl(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    val withScheme = when {
      trimmed.startsWith("https://", ignoreCase = true) -> trimmed
      trimmed.startsWith("gist.githubusercontent.com/", ignoreCase = true) -> "https://$trimmed"
      trimmed.startsWith("githubusercontent.com/", ignoreCase = true) -> "https://gist.$trimmed"
      else -> return ""
    }
    val cleaned = withScheme
      .replace(Regex("^https://githubusercontent\\.com/", RegexOption.IGNORE_CASE), "https://gist.githubusercontent.com/")
      .replace(GIST_COMMIT_HASH_REGEX, "$1/$2")
    return sanitizeHttpsUrl(cleaned)
  }

  fun isValidEmail(raw: String?): Boolean {
    val trimmed = raw?.trim().orEmpty()
    return trimmed.isNotEmpty() && EMAIL_REGEX.matches(trimmed)
  }

  fun sanitizeEmail(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (isValidEmail(trimmed)) trimmed else ""
  }

  fun isValidUpiId(raw: String?): Boolean {
    val trimmed = raw?.trim().orEmpty()
    return trimmed.isNotEmpty() && UPI_ID_REGEX.matches(trimmed)
  }

  fun sanitizeUpiId(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (isValidUpiId(trimmed)) trimmed else ""
  }

  fun sanitizeSha256(raw: String?): String {
    val trimmed = raw?.trim()?.lowercase().orEmpty()
    return if (SHA256_HEX_REGEX.matches(trimmed)) trimmed else ""
  }

  fun buildUpiPaymentUri(upiId: String, payeeName: String): Uri? {
    val safeUpi = sanitizeUpiId(upiId)
    if (safeUpi.isEmpty()) return null
    val safeName = sanitizeText(payeeName, 80).ifBlank { "Bfactuals" }
    return Uri.Builder()
      .scheme("upi")
      .authority("pay")
      .appendQueryParameter("pa", safeUpi)
      .appendQueryParameter("pn", safeName)
      .appendQueryParameter("tn", "Support Veil Notes")
      .appendQueryParameter("cu", "INR")
      .build()
  }

  fun sha256Short(input: String): String {
    return runCatching {
      val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
      digest.take(12).joinToString("") { "%02x".format(it) }
    }.getOrDefault(input.hashCode().toString())
  }

  /**
   * Compares two dot-separated version strings (e.g. "1.0" vs "1.2.0").
   * Returns > 0 if v1 > v2, < 0 if v1 < v2, 0 if equal.
   */
  fun compareVersions(v1: String, v2: String): Int {
    val p1 = v1.trim().removePrefix("v").removePrefix("V")
      .split(".")
      .map { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    val p2 = v2.trim().removePrefix("v").removePrefix("V")
      .split(".")
      .map { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    val maxLen = maxOf(p1.size, p2.size)
    for (i in 0 until maxLen) {
      val v1Part = p1.getOrElse(i) { 0 }
      val v2Part = p2.getOrElse(i) { 0 }
      if (v1Part != v2Part) {
        return v1Part.compareTo(v2Part)
      }
    }
    return 0
  }
}
