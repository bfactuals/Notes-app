package com.example.share

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ViewOnceExpiredException(
  message: String = VeilViewOnceManager.EXPIRED_MESSAGE
) : IllegalStateException(message)

/**
 * Manages single-use View Once .veil packet IDs using an Android Keystore AES-256-GCM
 * encrypted store so consumed IDs cannot be inspected or trivially cleared.
 */
object VeilViewOnceManager {
  const val EXPIRED_MESSAGE = "This View-Once note has expired"

  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  private const val KEY_ALIAS = "veil_view_once_consumed_key_v1"
  private const val STORE_FILE_NAME = "veil_vo_consumed.bin"
  private const val GCM_TAG_BITS = 128
  private const val GCM_IV_BYTES = 12
  private const val MAX_STORED_IDS = 4096

  private val lock = Any()

  fun generateFreshPacketId(): String = UUID.randomUUID().toString()

  fun isPacketConsumed(context: Context, packetId: String): Boolean {
    val clean = packetId.trim()
    if (clean.isEmpty()) return true
    val digest = hashPacketId(clean)
    synchronized(lock) {
      return readConsumedHashesLocked(context).contains(digest)
    }
  }

  fun markPacketConsumed(context: Context, packetId: String) {
    val clean = packetId.trim()
    if (clean.isEmpty()) return
    val digest = hashPacketId(clean)
    synchronized(lock) {
      val current = readConsumedHashesLocked(context).toMutableList()
      if (!current.contains(digest)) {
        current.add(digest)
        val trimmed = if (current.size > MAX_STORED_IDS) {
          current.takeLast(MAX_STORED_IDS)
        } else {
          current
        }
        writeConsumedHashesLocked(context, trimmed)
      }
    }
  }

  fun clearAllConsumedHistory(context: Context) {
    synchronized(lock) {
      writeConsumedHashesLocked(context.applicationContext, emptyList())
    }
  }

  private fun hashPacketId(packetId: String): String {
    val bytes = MessageDigest.getInstance("SHA-256")
      .digest(packetId.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  private fun readConsumedHashesLocked(context: Context): LinkedHashSet<String> {
    val result = LinkedHashSet<String>()
    val file = File(context.filesDir, STORE_FILE_NAME)
    if (!file.exists() || !file.isFile) return result
    runCatching {
      val raw = file.readBytes()
      if (raw.size <= GCM_IV_BYTES + 16) return result
      val iv = raw.copyOfRange(0, GCM_IV_BYTES)
      val ciphertext = raw.copyOfRange(GCM_IV_BYTES, raw.size)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
      val plain = cipher.doFinal(ciphertext)
      val arr = JSONArray(String(plain, Charsets.UTF_8))
      for (i in 0 until arr.length()) {
        val h = arr.optString(i, "").trim()
        if (h.isNotEmpty()) result.add(h)
      }
    }
    return result
  }

  private fun writeConsumedHashesLocked(context: Context, hashes: List<String>) {
    runCatching {
      val arr = JSONArray()
      hashes.forEach { arr.put(it) }
      val plaintext = arr.toString().toByteArray(Charsets.UTF_8)

      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
      val iv = cipher.iv
      val ciphertext = cipher.doFinal(plaintext)

      val packed = ByteArray(iv.size + ciphertext.size)
      System.arraycopy(iv, 0, packed, 0, iv.size)
      System.arraycopy(ciphertext, 0, packed, iv.size, ciphertext.size)

      val target = File(context.filesDir, STORE_FILE_NAME)
      val tmp = File(context.filesDir, "$STORE_FILE_NAME.tmp")
      FileOutputStream(tmp).use { out ->
        out.write(packed)
        out.fd.sync()
      }
      if (!tmp.renameTo(target)) {
        tmp.copyTo(target, overwrite = true)
        tmp.delete()
      }
    }
  }
}
