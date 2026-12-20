package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class ProUnlockState(
  val isPromoProUnlocked: Boolean = false,
  val isCreatorProMode: Boolean = false,
  val isBypassIncomingViewOnce: Boolean = false,
  val failedPinAttempts: Int = 0,
  val lockoutUntilMs: Long = 0L,
  val hasCreatorPinConfigured: Boolean = false
) {
  val isAnyProUnlocked: Boolean get() = isPromoProUnlocked || isCreatorProMode
}

sealed class PinVerifyResult {
  data object Success : PinVerifyResult()
  data object SetupComplete : PinVerifyResult()
  data class Invalid(val failedAttempts: Int, val lockoutUntilMs: Long) : PinVerifyResult()
  data class Locked(val remainingMs: Long) : PinVerifyResult()
}

/**
 * Hardware-backed Android Keystore (AES-256-GCM) store for:
 * - Promo Code / Deep-Link Pro Unlock state
 * - Offline Creator PIN verification (salted SHA-256 only, zero plaintext PIN)
 * - Persistent escalating brute-force lockout (survives app restarts)
 * - Hidden Creator Options flags (Creator Pro Mode, Bypass Incoming View Once)
 */
object ProUnlockManager {
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val KEY_ALIAS = "veil_pro_unlock_aes_v1"
  private const val STORE_FILE_NAME = "veil_pro_unlock_v1.enc"
  private const val GCM_IV_LENGTH = 12
  private const val GCM_TAG_BITS = 128

  private const val CREATOR_PIN_SALT = "veil_creator_pin_salt_v1_9f3c7a2e"

  // Build-time salted SHA-256 digest for offline Creator Options verification (never stored in plaintext).
  private const val BUILT_IN_CREATOR_PIN_SHA256 =
    "59c050c3754e684d28ab10e93f44b57eb5e4ef66690c80cfd668e02acfc86d1b"

  private val _state = MutableStateFlow(ProUnlockState())
  val state: StateFlow<ProUnlockState> = _state.asStateFlow()

  @Volatile private var initialized = false
  private var cachedPinHashHex: String = ""

  @Synchronized
  fun init(context: Context) {
    if (initialized) return
    initialized = true
    val obj = readDecryptedJson(context.applicationContext)
    cachedPinHashHex = obj.optString("pin_hash", "").trim().lowercase()
    val hasConfigured = BUILT_IN_CREATOR_PIN_SHA256.isNotBlank() || cachedPinHashHex.isNotBlank()
    _state.value = ProUnlockState(
      isPromoProUnlocked = obj.optBoolean("promo_unlocked", false),
      isCreatorProMode = obj.optBoolean("creator_pro", false),
      isBypassIncomingViewOnce = obj.optBoolean("bypass_view_once", false),
      failedPinAttempts = obj.optInt("failed_attempts", 0).coerceAtLeast(0),
      lockoutUntilMs = obj.optLong("lockout_until", 0L).coerceAtLeast(0L),
      hasCreatorPinConfigured = hasConfigured
    )
  }

  fun isBypassIncomingViewOnce(context: Context): Boolean {
    init(context)
    return _state.value.isBypassIncomingViewOnce
  }

  fun remainingLockoutMs(nowMs: Long = System.currentTimeMillis()): Long {
    val until = _state.value.lockoutUntilMs
    return (until - nowMs).coerceAtLeast(0L)
  }

  @Synchronized
  fun verifyOrSetupCreatorPin(context: Context, enteredPin: String): PinVerifyResult {
    init(context)
    val now = System.currentTimeMillis()
    val lockedRemaining = remainingLockoutMs(now)
    if (lockedRemaining > 0L) {
      return PinVerifyResult.Locked(lockedRemaining)
    }

    val cleanPin = enteredPin.trim()
    val expectedHash = BUILT_IN_CREATOR_PIN_SHA256.trim().lowercase().ifBlank { cachedPinHashHex }

    // First-time Creator PIN claim when no hash is provisioned yet
    if (expectedHash.isBlank()) {
      if (cleanPin.length < 4 || cleanPin.length > 12) {
        return PinVerifyResult.Invalid(_state.value.failedPinAttempts, 0L)
      }
      val newHash = computeSaltedSha256Hex(cleanPin)
      cachedPinHashHex = newHash
      val next = _state.value.copy(
        failedPinAttempts = 0,
        lockoutUntilMs = 0L,
        hasCreatorPinConfigured = true
      )
      _state.value = next
      persist(context.applicationContext, next, newHash)
      return PinVerifyResult.SetupComplete
    }

    val candidateHash = computeSaltedSha256Hex(cleanPin)
    val matched = MessageDigest.isEqual(
      candidateHash.toByteArray(Charsets.UTF_8),
      expectedHash.toByteArray(Charsets.UTF_8)
    )
    if (matched) {
      val next = _state.value.copy(failedPinAttempts = 0, lockoutUntilMs = 0L)
      _state.value = next
      persist(context.applicationContext, next, cachedPinHashHex)
      return PinVerifyResult.Success
    }

    // Persistent escalating cooldown schedule:
    // 5th fail -> 30s, 6th fail -> 2m, 7th fail -> 15m, 8th+ fails -> 1h each
    val nextAttempts = _state.value.failedPinAttempts + 1
    val lockDurationMs = when {
      nextAttempts < 5 -> 0L
      nextAttempts == 5 -> 30_000L
      nextAttempts == 6 -> 2 * 60_000L
      nextAttempts == 7 -> 15 * 60_000L
      else -> 60 * 60_000L
    }
    val nextLockUntil = if (lockDurationMs > 0L) now + lockDurationMs else 0L
    val next = _state.value.copy(failedPinAttempts = nextAttempts, lockoutUntilMs = nextLockUntil)
    _state.value = next
    persist(context.applicationContext, next, cachedPinHashHex)
    return PinVerifyResult.Invalid(nextAttempts, nextLockUntil)
  }

  @Synchronized
  fun verifyAndUnlockPromoCode(
    context: Context,
    rawCode: String,
    controls: RemoteControlsConfig
  ): Boolean {
    init(context)
    val cleanCode = rawCode.trim()
    val expected = controls.promoCode.trim()
    if (!controls.promoActive || expected.isEmpty() || cleanCode.isEmpty() || cleanCode.length > 64) {
      return false
    }
    val matched = MessageDigest.isEqual(
      cleanCode.lowercase().toByteArray(Charsets.UTF_8),
      expected.lowercase().toByteArray(Charsets.UTF_8)
    )
    if (!matched) return false
    val next = _state.value.copy(isPromoProUnlocked = true)
    _state.value = next
    persist(context.applicationContext, next, cachedPinHashHex)
    return true
  }

  /**
   * Permanently persists local Pro unlock in hardware-backed Keystore storage.
   * Never revoked even if remote GitHub Gist promo_code rotates, changes, or clears.
   */
  @Synchronized
  fun grantLocalPromoUnlock(context: Context) {
    init(context)
    if (_state.value.isPromoProUnlocked) return
    val next = _state.value.copy(isPromoProUnlocked = true)
    _state.value = next
    persist(context.applicationContext, next, cachedPinHashHex)
  }

  @Synchronized
  fun setCreatorProMode(context: Context, enabled: Boolean) {
    init(context)
    val next = _state.value.copy(isCreatorProMode = enabled)
    _state.value = next
    persist(context.applicationContext, next, cachedPinHashHex)
  }

  @Synchronized
  fun setBypassIncomingViewOnce(context: Context, enabled: Boolean) {
    init(context)
    val next = _state.value.copy(isBypassIncomingViewOnce = enabled)
    _state.value = next
    persist(context.applicationContext, next, cachedPinHashHex)
  }

  fun computeSaltedSha256Hex(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
      .digest("$CREATOR_PIN_SALT:$pin".toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    kg.init(
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    )
    return kg.generateKey()
  }

  private fun readDecryptedJson(context: Context): JSONObject {
    return runCatching {
      val file = File(context.filesDir, STORE_FILE_NAME)
      if (!file.exists() || file.length() <= GCM_IV_LENGTH + 16) return@runCatching JSONObject()
      val raw = file.readBytes()
      val iv = raw.copyOfRange(0, GCM_IV_LENGTH)
      val cipherBytes = raw.copyOfRange(GCM_IV_LENGTH, raw.size)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
      JSONObject(String(cipher.doFinal(cipherBytes), Charsets.UTF_8))
    }.getOrDefault(JSONObject())
  }

  private fun persist(context: Context, state: ProUnlockState, pinHashHex: String) {
    runCatching {
      val obj = JSONObject().apply {
        put("promo_unlocked", state.isPromoProUnlocked)
        put("creator_pro", state.isCreatorProMode)
        put("bypass_view_once", state.isBypassIncomingViewOnce)
        put("failed_attempts", state.failedPinAttempts)
        put("lockout_until", state.lockoutUntilMs)
        if (pinHashHex.isNotBlank()) put("pin_hash", pinHashHex)
      }
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
      val iv = cipher.iv
      val encrypted = cipher.doFinal(obj.toString().toByteArray(Charsets.UTF_8))
      val out = ByteArray(iv.size + encrypted.size)
      System.arraycopy(iv, 0, out, 0, iv.size)
      System.arraycopy(encrypted, 0, out, iv.size, encrypted.size)
      File(context.filesDir, STORE_FILE_NAME).writeBytes(out)
    }
  }
}
