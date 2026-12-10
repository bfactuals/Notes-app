package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

object AppUpdateDownloader {
  private const val MAX_APK_BYTES = 200L * 1024L * 1024L // 200 MB safety cap
  private const val UPDATES_DIR = "updates"
  private const val APK_FILENAME = "veil_update.apk"
  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 60_000
  private const val MAX_REDIRECTS = 6

  /**
   * Downloads an APK from a validated HTTPS URL into internal cache using native HttpsURLConnection,
   * streams progress, and verifies its SHA-256 digest when expectedSha256 is non-blank.
   */
  suspend fun downloadAndVerifyApk(
    context: Context,
    updateUrl: String,
    expectedSha256: String,
    onStateChange: (UpdateDownloadState) -> Unit
  ) = withContext(Dispatchers.IO) {
    if (!RemoteConfigValidator.isValidHttpsUrl(updateUrl)) {
      onStateChange(UpdateDownloadState.Error("Invalid update URL. Only HTTPS downloads are permitted."))
      return@withContext
    }

    val normalizedExpectedSha = expectedSha256.trim().lowercase()
    if (normalizedExpectedSha.isNotEmpty() && RemoteConfigValidator.sanitizeSha256(normalizedExpectedSha).isEmpty()) {
      onStateChange(UpdateDownloadState.Error("Update integrity metadata is malformed. Download aborted."))
      return@withContext
    }

    val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
    val targetFile = File(updatesDir, APK_FILENAME)
    val tempFile = File(updatesDir, "$APK_FILENAME.tmp")
    val canonicalBase = updatesDir.canonicalPath + File.separator
    if (!targetFile.canonicalPath.startsWith(canonicalBase) || !tempFile.canonicalPath.startsWith(canonicalBase)) {
      onStateChange(UpdateDownloadState.Error("Could not prepare safe download directory."))
      return@withContext
    }

    runCatching {
      tempFile.delete()
      onStateChange(UpdateDownloadState.Downloading(0f, 0L, -1L))

      val conn = openHttpsDownloadConnection(updateUrl)
      try {
        val code = conn.responseCode
        if (code !in 200..299) {
          throw IllegalStateException("Download failed (HTTP $code)")
        }
        val contentLength = conn.contentLengthLong
        if (contentLength > MAX_APK_BYTES) {
          throw IllegalStateException("Update file exceeds maximum supported size.")
        }

        val digest = MessageDigest.getInstance("SHA-256")
        var downloaded = 0L
        var lastEmitMs = 0L

        conn.inputStream.use { input ->
          FileOutputStream(tempFile).use { output ->
            val buf = ByteArray(16 * 1024)
            while (true) {
              currentCoroutineContext().ensureActive()
              val read = input.read(buf)
              if (read == -1) break
              downloaded += read
              if (downloaded > MAX_APK_BYTES) {
                throw IllegalStateException("Update file exceeded maximum supported size.")
              }
              output.write(buf, 0, read)
              digest.update(buf, 0, read)

              val now = System.currentTimeMillis()
              if (now - lastEmitMs >= 100L) {
                lastEmitMs = now
                val progress = if (contentLength > 0L) {
                  (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                } else {
                  -1f
                }
                onStateChange(UpdateDownloadState.Downloading(progress, downloaded, contentLength))
              }
            }
            output.flush()
          }
        }

        if (downloaded <= 0L) {
          throw IllegalStateException("Downloaded APK is empty.")
        }

        onStateChange(UpdateDownloadState.Verifying)
        val actualSha = digest.digest().joinToString("") { "%02x".format(it) }

        if (normalizedExpectedSha.isNotEmpty()) {
          val matches = MessageDigest.isEqual(
            actualSha.toByteArray(Charsets.UTF_8),
            normalizedExpectedSha.toByteArray(Charsets.UTF_8)
          )
          if (!matches) {
            tempFile.delete()
            targetFile.delete()
            throw SecurityException("APK checksum verification failed. Install blocked for your safety.")
          }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
          tempFile.copyTo(targetFile, overwrite = true)
          tempFile.delete()
        }

        onStateChange(UpdateDownloadState.ReadyToInstall(targetFile))
      } finally {
        conn.disconnect()
      }
    }.onFailure { err ->
      tempFile.delete()
      onStateChange(
        UpdateDownloadState.Error(
          err.message?.takeIf { it.isNotBlank() } ?: "Could not download update. Please try again."
        )
      )
    }
  }

  private fun openHttpsDownloadConnection(initialUrl: String): HttpsURLConnection {
    var currentUrl = initialUrl
    repeat(MAX_REDIRECTS + 1) {
      if (!RemoteConfigValidator.isValidHttpsUrl(currentUrl)) {
        throw SecurityException("Blocked non-HTTPS update URL.")
      }
      val conn = (URL(currentUrl).openConnection() as? HttpsURLConnection)
        ?: throw IllegalStateException("HTTPS connection required.")
      conn.requestMethod = "GET"
      conn.connectTimeout = CONNECT_TIMEOUT_MS
      conn.readTimeout = READ_TIMEOUT_MS
      conn.instanceFollowRedirects = false
      conn.useCaches = false
      conn.setRequestProperty("User-Agent", "VeilNotes-Android")

      val code = conn.responseCode
      if (code in 301..308 && code != 304) {
        val location = conn.getHeaderField("Location").orEmpty()
        conn.disconnect()
        if (location.isBlank()) throw IllegalStateException("Empty redirect location")
        val resolved = runCatching { URL(URL(currentUrl), location).toString() }.getOrNull()
          ?: throw SecurityException("Malformed redirect URL")
        if (!RemoteConfigValidator.isValidHttpsUrl(resolved)) {
          throw SecurityException("Redirect blocked: non-HTTPS target.")
        }
        currentUrl = resolved
      } else {
        return conn
      }
    }
    throw IllegalStateException("Too many update redirects.")
  }

  fun launchPackageInstaller(context: Context, apkFile: File): String? {
    if (!apkFile.exists() || apkFile.length() <= 0L) {
      return "Update file not found. Please download again."
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      runCatching {
        val settingsIntent = Intent(
          Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
          Uri.parse("package:${context.packageName}")
        ).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(settingsIntent)
      }
      return "Allow \"Install unknown apps\" for Veil, then tap Install Update again."
    }

    return runCatching {
      val apkUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile
      )
      val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(installIntent)
      null
    }.getOrElse {
      "Could not launch Android installer."
    }
  }
}
