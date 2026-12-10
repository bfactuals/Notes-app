package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class RemoteConfigRepository(
  private val preferences: VeilPreferences
) {
  companion object {
    const val AUTO_REFRESH_COOLDOWN_MS = 5L * 60L * 1000L // 5 minutes rate limit
    private const val MAX_JSON_BYTES = 256 * 1024 // 256 KB safety cap
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_REDIRECTS = 4
  }

  suspend fun loadCachedConfig(): RemoteConfig {
    val cachedRaw = preferences.getCachedRemoteConfigJson()
    var cfg = if (cachedRaw.isNotBlank()) {
      RemoteConfigParser.parseConfig(cachedRaw) ?: RemoteConfig()
    } else {
      RemoteConfig()
    }
    val cachedGist = preferences.getCachedGistConfigJson()
    if (cachedGist.isNotBlank()) {
      cfg = RemoteConfigParser.mergeGistOverlay(cfg, cachedGist)
    }
    return cfg
  }

  /**
   * Fetches config.json (plus optional lightweight Gist JSON) with rate-limiting (bypassed when force = true).
   * On success, validates & caches locally. On error/offline, silently falls back to cache or safe defaults.
   */
  suspend fun fetchConfig(force: Boolean): Pair<RemoteConfig, Boolean> = withContext(Dispatchers.IO) {
    val cached = loadCachedConfig()
    val now = System.currentTimeMillis()
    if (!force) {
      val lastFetch = preferences.getLastConfigFetchMs()
      if (lastFetch > 0L && (now - lastFetch) < AUTO_REFRESH_COOLDOWN_MS) {
        return@withContext cached to false
      }
    }

    val raw = fetchUtf8Safely(AppIntegrityGuard.configEndpoint())
    var parsed = if (raw != null) {
      val p = RemoteConfigParser.parseConfig(raw)
      if (p != null) {
        preferences.saveCachedRemoteConfig(raw, now)
        p
      } else cached
    } else cached

    var gistUpdated = false
    if (parsed.gistUrl.isNotEmpty()) {
      val gistRaw = fetchUtf8Safely(parsed.gistUrl)
      if (gistRaw != null) {
        preferences.saveCachedGistConfig(gistRaw)
        parsed = RemoteConfigParser.mergeGistOverlay(parsed, gistRaw)
        gistUpdated = true
      } else {
        val cachedGist = preferences.getCachedGistConfigJson()
        if (cachedGist.isNotBlank()) {
          parsed = RemoteConfigParser.mergeGistOverlay(parsed, cachedGist)
        }
      }
    } else {
      val cachedGist = preferences.getCachedGistConfigJson()
      if (cachedGist.isNotBlank()) {
        parsed = RemoteConfigParser.mergeGistOverlay(parsed, cachedGist)
      }
    }

    parsed to (raw != null || gistUpdated)
  }

  /**
   * Fetches version.json separately. Returns null silently if offline, rate-limited, or malformed.
   */
  suspend fun fetchVersionInfo(force: Boolean): RemoteVersionInfo? = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    if (!force) {
      val lastFetch = preferences.getLastVersionFetchMs()
      if (lastFetch > 0L && (now - lastFetch) < AUTO_REFRESH_COOLDOWN_MS) {
        val cachedRaw = preferences.getCachedVersionJson()
        return@withContext if (cachedRaw.isNotBlank()) RemoteConfigParser.parseVersionInfo(cachedRaw) else null
      }
    }

    val raw = fetchUtf8Safely(AppIntegrityGuard.versionEndpoint())
    if (raw != null) {
      val parsed = RemoteConfigParser.parseVersionInfo(raw)
      if (parsed != null) {
        preferences.saveCachedVersionInfo(raw, now)
        return@withContext parsed
      }
    }
    val cachedRaw = preferences.getCachedVersionJson()
    if (cachedRaw.isNotBlank()) RemoteConfigParser.parseVersionInfo(cachedRaw) else null
  }

  /**
   * Checks whether a validated HTTPS image URL (e.g., UPI QR image) is reachable and returns an image response.
   */
  suspend fun isImageUrlReachable(url: String): Boolean = withContext(Dispatchers.IO) {
    if (!RemoteConfigValidator.isValidHttpsUrl(url)) return@withContext false
    runCatching {
      openHttpsConnection(
        initialUrl = url,
        method = "HEAD",
        headers = mapOf("User-Agent" to "VeilNotes-Android")
      )?.let { conn ->
        try {
          val code = conn.responseCode
          if (code in 200..299) {
            val ct = conn.getHeaderField("Content-Type").orEmpty().lowercase()
            return@runCatching ct.isEmpty() || ct.startsWith("image/") || ct.contains("octet-stream")
          }
        } finally {
          conn.disconnect()
        }
      }

      openHttpsConnection(
        initialUrl = url,
        method = "GET",
        headers = mapOf(
          "Range" to "bytes=0-32",
          "User-Agent" to "VeilNotes-Android"
        )
      )?.let { conn ->
        try {
          val code = conn.responseCode
          if (code !in 200..299) return@runCatching false
          val ct = conn.getHeaderField("Content-Type").orEmpty().lowercase()
          ct.isEmpty() || ct.startsWith("image/") || ct.contains("octet-stream")
        } finally {
          conn.disconnect()
        }
      } ?: false
    }.getOrDefault(false)
  }

  private fun fetchUtf8Safely(url: String): String? {
    if (!RemoteConfigValidator.isValidHttpsUrl(url)) return null
    return runCatching {
      val conn = openHttpsConnection(
        initialUrl = url,
        method = "GET",
        headers = mapOf(
          "Accept" to "application/json",
          "Cache-Control" to "no-cache",
          "User-Agent" to "VeilNotes-Android"
        )
      ) ?: return@runCatching null

      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val declaredLen = conn.contentLengthLong
        if (declaredLen > MAX_JSON_BYTES) return@runCatching null
        conn.inputStream.use { stream ->
          val buffer = ByteArray(8192)
          val out = ByteArrayOutputStream()
          var total = 0
          while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > MAX_JSON_BYTES) {
              throw IOException("Payload exceeded safety limit")
            }
            out.write(buffer, 0, read)
          }
          out.toString(Charsets.UTF_8.name())
        }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }

  private fun openHttpsConnection(
    initialUrl: String,
    method: String,
    headers: Map<String, String>
  ): HttpsURLConnection? {
    var currentUrl = initialUrl
    repeat(MAX_REDIRECTS + 1) {
      if (!RemoteConfigValidator.isValidHttpsUrl(currentUrl)) return null
      val conn = (URL(currentUrl).openConnection() as? HttpsURLConnection) ?: return null
      conn.requestMethod = method
      conn.connectTimeout = CONNECT_TIMEOUT_MS
      conn.readTimeout = READ_TIMEOUT_MS
      conn.instanceFollowRedirects = false
      conn.useCaches = false
      headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }

      val code = conn.responseCode
      if (code in 301..308 && code != 304) {
        val location = conn.getHeaderField("Location").orEmpty()
        conn.disconnect()
        if (location.isBlank()) return null
        val resolved = runCatching { URL(URL(currentUrl), location).toString() }.getOrNull() ?: return null
        if (!RemoteConfigValidator.isValidHttpsUrl(resolved)) return null
        currentUrl = resolved
      } else {
        return conn
      }
    }
    return null
  }
}
