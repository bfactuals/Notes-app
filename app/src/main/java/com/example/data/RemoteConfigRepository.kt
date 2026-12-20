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
    private const val COPIED_MASTER_GIST_RAW_URL =
      "githubusercontent.com/bfactuals/a5cb4da843bf0e2e28edaf3fb155a6ed/raw/a88eac3082cf0c830d6934723479a2f3e9cf9fb9/veil_remote_config.json"

    // Automatically normalized to:
    // https://gist.githubusercontent.com/bfactuals/a5cb4da843bf0e2e28edaf3fb155a6ed/raw/veil_remote_config.json
    val MASTER_GIST_CONFIG_URL: String =
      RemoteConfigValidator.normalizeGistRawUrl(COPIED_MASTER_GIST_RAW_URL)

    const val AUTO_REFRESH_COOLDOWN_MS = 15L * 60L * 1000L // 15-minute cache TTL
    private const val MAX_JSON_BYTES = 256 * 1024 // 256 KB safety cap
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_REDIRECTS = 4
  }

  suspend fun loadCachedConfig(): RemoteConfig {
    val cachedGist = preferences.getCachedGistConfigJson()
    if (cachedGist.isNotBlank()) {
      RemoteConfigParser.parseConfig(cachedGist)?.let { return it }
    }
    val cachedRaw = preferences.getCachedRemoteConfigJson()
    if (cachedRaw.isNotBlank()) {
      RemoteConfigParser.parseConfig(cachedRaw)?.let { return it }
    }
    return RemoteConfig()
  }

  /**
   * Fetches the master GitHub Gist JSON (commit-hash stripped so it always fetches latest revision)
   * with a 15-minute cache TTL (bypassed when force = true on app launch or manual refresh).
   * On error/offline, silently falls back to local cache or built-in offline defaults.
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

    val masterUrl = MASTER_GIST_CONFIG_URL
    val gistRaw = if (masterUrl.isNotEmpty()) fetchUtf8Safely(masterUrl) else null
    if (gistRaw != null) {
      val parsed = RemoteConfigParser.parseConfig(gistRaw)
      if (parsed != null) {
        preferences.saveCachedGistConfig(gistRaw)
        preferences.saveCachedRemoteConfig(gistRaw, now)
        return@withContext parsed to true
      }
    }

    cached to false
  }

  /**
   * Resolves update info from the CI-published update.json in the repo (written by GitHub Actions
   * on every release) and the master Gist's `app_update` block, returning whichever is newer.
   */
  suspend fun fetchVersionInfo(cfg: RemoteConfig): RemoteVersionInfo? = withContext(Dispatchers.IO) {
    val repoUpdate = fetchUtf8Safely(AppIntegrityGuard.versionEndpoint())
      ?.let { RemoteConfigParser.parseVersionInfo(it) }
    listOfNotNull(repoUpdate, cfg.appUpdate.toRemoteVersionInfo()).maxByOrNull { it.versionCode }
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
