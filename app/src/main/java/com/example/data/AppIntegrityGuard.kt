package com.example.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import java.security.MessageDigest

object AppIntegrityGuard {
  private const val XOR_KEY = 0x5A

  // Obfuscated remote config endpoint (decoded at runtime; avoids plain URL literals in DEX)
  private val CFG_BYTES = intArrayOf(
    0x32, 0x2E, 0x2E, 0x2A, 0x29, 0x60, 0x75, 0x75,
    0x28, 0x3B, 0x2D, 0x74,
    0x3D, 0x33, 0x2E, 0x32, 0x2F, 0x38, 0x2F, 0x29, 0x3F, 0x28, 0x39, 0x35, 0x34, 0x2E, 0x3F, 0x34, 0x2E, 0x74, 0x39, 0x35, 0x37, 0x75,
    0x38, 0x3C, 0x3B, 0x39, 0x2E, 0x2F, 0x3B, 0x36, 0x29, 0x75,
    0x14, 0x35, 0x2E, 0x3F, 0x29, 0x77, 0x3B, 0x2A, 0x2A, 0x75,
    0x37, 0x3B, 0x33, 0x34, 0x75,
    0x39, 0x35, 0x34, 0x3C, 0x33, 0x3D, 0x74, 0x30, 0x29, 0x35, 0x34
  )

  // Obfuscated update.json endpoint: the asset CI attaches to the latest GitHub Release
  // (decoded at runtime; avoids plain URL literals in DEX)
  private val VER_BYTES = intArrayOf(
    0x32, 0x2E, 0x2E, 0x2A, 0x29, 0x60, 0x75, 0x75, 0x3D, 0x33, 0x2E, 0x32,
    0x2F, 0x38, 0x74, 0x39, 0x35, 0x37, 0x75, 0x38, 0x3C, 0x3B, 0x39, 0x2E,
    0x2F, 0x3B, 0x36, 0x29, 0x75, 0x14, 0x35, 0x2E, 0x3F, 0x29, 0x77, 0x3B,
    0x2A, 0x2A, 0x75, 0x28, 0x3F, 0x36, 0x3F, 0x3B, 0x29, 0x3F, 0x29, 0x75,
    0x36, 0x3B, 0x2E, 0x3F, 0x29, 0x2E, 0x75, 0x3E, 0x35, 0x2D, 0x34, 0x36,
    0x35, 0x3B, 0x3E, 0x75, 0x2F, 0x2A, 0x3E, 0x3B, 0x2E, 0x3F, 0x74, 0x30,
    0x29, 0x35, 0x34
  )

  fun configEndpoint(): String = decodeEndpoint(CFG_BYTES)

  fun versionEndpoint(): String = decodeEndpoint(VER_BYTES)

  private fun decodeEndpoint(encoded: IntArray): String {
    val chars = CharArray(encoded.size)
    for (i in encoded.indices) {
      chars[i] = (encoded[i] xor XOR_KEY).toChar()
    }
    return String(chars)
  }

  data class IntegrityStatus(
    val packageMatches: Boolean,
    val hasValidSignature: Boolean,
    val primaryCertSha256: String
  ) {
    val isTrusted: Boolean
      get() = packageMatches && hasValidSignature
  }

  @Suppress("DEPRECATION")
  fun verifyAppIntegrity(context: Context): IntegrityStatus {
    val pkgOk = context.packageName == BuildConfig.APPLICATION_ID &&
      context.applicationInfo.packageName == BuildConfig.APPLICATION_ID
    if (!pkgOk) {
      return IntegrityStatus(packageMatches = false, hasValidSignature = false, primaryCertSha256 = "")
    }

    val certDigests = runCatching {
      val pm = context.packageManager
      val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
      } else {
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
      }

      val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val signingInfo = pkgInfo.signingInfo
        if (signingInfo == null) emptyArray()
        else if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
        else signingInfo.signingCertificateHistory
      } else {
        pkgInfo.signatures ?: emptyArray()
      }

      val md = MessageDigest.getInstance("SHA-256")
      rawSignatures.orEmpty().mapNotNull { sig ->
        val bytes = sig.toByteArray()
        if (bytes.isEmpty()) null
        else md.digest(bytes).joinToString("") { "%02x".format(it) }
      }
    }.getOrDefault(emptyList())

    return IntegrityStatus(
      packageMatches = true,
      hasValidSignature = certDigests.isNotEmpty(),
      primaryCertSha256 = certDigests.firstOrNull().orEmpty()
    )
  }
}
