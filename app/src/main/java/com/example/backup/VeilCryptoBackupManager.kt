package com.example.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.NoteEntity
import com.example.data.VeilBackupCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class EmptyDatabaseBackupException : IllegalStateException("Local database has no notes to back up.")

data class BackupSetupResult(
  val recoveryKeyFormatted: String,
  val keystoreWrappedDekB64: String,
  val envelopeHeaderB64: String
)

/**
 * Zero-knowledge `.veilbackup` encryption engine.
 *
 * Format (`VEILBK01`):
 * - [0..7]     ASCII magic header "VEILBK01" (8 bytes)
 * - [8]        Format version = 1 (1 byte)
 * - [9..160]   152-byte dual-slot key envelope:
 *              pwSalt(16) + pwWrapIv(12) + pwWrappedDek(48) +
 *              recSalt(16) + recWrapIv(12) + recWrappedDek(48)
 * - [161..172] dataIv (12 bytes)
 * - [173..end] AES-256-GCM(DEK, dataIv, GZIP(jsonPayload), AAD = bytes[0..160])
 *
 * Neither the user's Backup Master Password nor their 24-character Recovery Key is ever stored.
 * Unattended auto-backup uses the 32-byte DEK sealed locally in Android Keystore.
 */
object VeilCryptoBackupManager {
  private val MAGIC_BYTES = "VEILBK01".toByteArray(Charsets.US_ASCII)
  private const val FORMAT_VERSION: Byte = 1
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val KEYSTORE_ALIAS = "veil_drive_backup_dek_key_v1"

  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val DEK_BYTES = 32
  private const val GCM_TAG_BYTES = 16
  private const val GCM_TAG_BITS = 128
  private const val WRAPPED_DEK_BYTES = DEK_BYTES + GCM_TAG_BYTES // 48
  private const val SLOT_BYTES = SALT_BYTES + IV_BYTES + WRAPPED_DEK_BYTES // 76
  private const val ENVELOPE_BYTES = SLOT_BYTES * 2 // 152
  private const val PREFIX_BYTES = 8 + 1 + ENVELOPE_BYTES // 161
  private const val MIN_FILE_BYTES = PREFIX_BYTES + IV_BYTES + GCM_TAG_BYTES

  private const val PBKDF2_ITERATIONS = 120_000
  private const val KEY_BITS = 256
  private const val MAX_DECOMPRESSED_BYTES = 16 * 1024 * 1024 // 16 MB safety cap
  private const val TEMP_BACKUP_FILENAME = "veil_backup_tmp.veilbackup"
  private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

  fun setupBackupCredentials(password: String): BackupSetupResult {
    require(password.length >= 4) { "Backup password must be at least 4 characters." }
    val rng = SecureRandom()
    val dek = ByteArray(DEK_BYTES).also { rng.nextBytes(it) }
    val recoveryRaw = generateRecoveryKeyRaw(rng)
    val recoveryFormatted = formatRecoveryKey(recoveryRaw)

    try {
      val pwSlot = buildKeySlot(secret = password, dek = dek, rng = rng)
      val recSlot = buildKeySlot(secret = recoveryRaw, dek = dek, rng = rng)
      val envelope = ByteArray(ENVELOPE_BYTES)
      System.arraycopy(pwSlot, 0, envelope, 0, SLOT_BYTES)
      System.arraycopy(recSlot, 0, envelope, SLOT_BYTES, SLOT_BYTES)

      val keystoreWrappedDek = wrapDekWithKeystore(dek)
      return BackupSetupResult(
        recoveryKeyFormatted = recoveryFormatted,
        keystoreWrappedDekB64 = Base64.encodeToString(keystoreWrappedDek, Base64.NO_WRAP),
        envelopeHeaderB64 = Base64.encodeToString(envelope, Base64.NO_WRAP)
      )
    } finally {
      dek.fill(0)
    }
  }

  /**
   * Encrypts all notes (including Stealth Vault & biometric-locked flags), writes and verifies
   * atomically in `cacheDir`, streams to the linked SAF Drive URI, and always deletes the temp file.
   */
  fun createAndWriteBackupToUri(
    context: Context,
    notes: List<NoteEntity>,
    targetUri: Uri,
    keystoreWrappedDekB64: String,
    envelopeHeaderB64: String
  ): Int {
    if (notes.isEmpty()) throw EmptyDatabaseBackupException()

    val envelope = Base64.decode(envelopeHeaderB64, Base64.NO_WRAP)
    require(envelope.size == ENVELOPE_BYTES) { "Invalid backup key envelope." }

    val dek = unwrapDekFromKeystore(Base64.decode(keystoreWrappedDekB64, Base64.NO_WRAP))
    val tempFile = File(context.cacheDir, TEMP_BACKUP_FILENAME)
    try {
      val jsonBytes = serializeNotesJson(notes)
      val compressedBytes = gzipCompress(jsonBytes)

      val prefix = ByteArray(PREFIX_BYTES)
      System.arraycopy(MAGIC_BYTES, 0, prefix, 0, MAGIC_BYTES.size)
      prefix[MAGIC_BYTES.size] = FORMAT_VERSION
      System.arraycopy(envelope, 0, prefix, MAGIC_BYTES.size + 1, ENVELOPE_BYTES)

      val dataIv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, dataIv))
      cipher.updateAAD(prefix)
      val ciphertext = cipher.doFinal(compressedBytes)

      FileOutputStream(tempFile).use { fos ->
        fos.write(prefix)
        fos.write(dataIv)
        fos.write(ciphertext)
        fos.flush()
        runCatching { fos.fd.sync() }
      }

      verifyTempBackupFile(tempFile)

      val outStream = context.contentResolver.openOutputStream(targetUri, "wt")
        ?: context.contentResolver.openOutputStream(targetUri, "w")
        ?: throw IllegalStateException("Cannot write to linked Drive backup file. Re-link the file in Settings.")

      outStream.use { dest ->
        FileInputStream(tempFile).use { src ->
          src.copyTo(dest, bufferSize = 16 * 1024)
        }
        dest.flush()
      }
      return notes.size
    } finally {
      dek.fill(0)
      if (tempFile.exists()) {
        runCatching { tempFile.delete() }
      }
    }
  }

  /**
   * Decrypts a `.veilbackup` file using either the Backup Master Password OR the 24-character
   * Recovery Key. Automatically falls back to legacy `.veil` backups if the magic header differs.
   */
  fun decryptBackupBytes(encryptedBytes: ByteArray, passwordOrRecoveryKey: String): List<NoteEntity> {
    if (passwordOrRecoveryKey.isBlank() || encryptedBytes.isEmpty()) {
      throw IllegalArgumentException("Incorrect password or invalid backup file.")
    }
    if (!hasVeilBackupMagic(encryptedBytes)) {
      return VeilBackupCrypto.decryptNotes(encryptedBytes, passwordOrRecoveryKey)
    }
    if (encryptedBytes.size < MIN_FILE_BYTES || encryptedBytes[MAGIC_BYTES.size] != FORMAT_VERSION) {
      throw IllegalArgumentException("Corrupted or unsupported backup file.")
    }

    val prefix = encryptedBytes.copyOfRange(0, PREFIX_BYTES)
    val pwSlot = encryptedBytes.copyOfRange(MAGIC_BYTES.size + 1, MAGIC_BYTES.size + 1 + SLOT_BYTES)
    val recSlot = encryptedBytes.copyOfRange(MAGIC_BYTES.size + 1 + SLOT_BYTES, PREFIX_BYTES)
    val dataIv = encryptedBytes.copyOfRange(PREFIX_BYTES, PREFIX_BYTES + IV_BYTES)
    val ciphertext = encryptedBytes.copyOfRange(PREFIX_BYTES + IV_BYTES, encryptedBytes.size)

    val normalizedRecovery = normalizeRecoveryKeyInput(passwordOrRecoveryKey)
    val dek = tryUnwrapSlot(pwSlot, passwordOrRecoveryKey)
      ?: (if (normalizedRecovery.length == 24) tryUnwrapSlot(recSlot, normalizedRecovery) else null)
      ?: throw IllegalArgumentException("Incorrect password or recovery key.")

    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, dataIv))
      cipher.updateAAD(prefix)
      val compressed = cipher.doFinal(ciphertext)
      val jsonBytes = gzipDecompressSafely(compressed)
      parseNotesJson(jsonBytes)
    } finally {
      dek.fill(0)
    }
  }

  fun hasVeilBackupMagic(bytes: ByteArray): Boolean {
    if (bytes.size < MAGIC_BYTES.size) return false
    for (i in MAGIC_BYTES.indices) {
      if (bytes[i] != MAGIC_BYTES[i]) return false
    }
    return true
  }

  fun queryDisplayName(context: Context, uri: Uri): String {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull().orEmpty().ifBlank { "Veil_AutoBackup.veilbackup" }
  }

  fun hasPersistedWritePermission(context: Context, uriString: String): Boolean {
    if (uriString.isBlank()) return false
    val target = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
    return context.contentResolver.persistedUriPermissions.any { perm ->
      perm.uri == target && perm.isWritePermission
    }
  }

  internal fun unwrapDekFromKeystoreB64(b64: String): ByteArray {
    return unwrapDekFromKeystore(Base64.decode(b64, Base64.NO_WRAP))
  }

  internal fun tryUnwrapSlotBytes(slot: ByteArray, secret: String): ByteArray? =
    tryUnwrapSlot(slot, secret)

  internal fun normalizeRecoveryKey(input: String): String =
    normalizeRecoveryKeyInput(input)

  private fun verifyTempBackupFile(file: File) {
    if (!file.exists() || file.length() < MIN_FILE_BYTES) {
      throw IllegalStateException("Temporary backup verification failed.")
    }
    val header = ByteArray(MAGIC_BYTES.size + 1)
    FileInputStream(file).use { fis ->
      val read = fis.read(header)
      if (read < header.size || !hasVeilBackupMagic(header) || header[MAGIC_BYTES.size] != FORMAT_VERSION) {
        throw IllegalStateException("Temporary backup header verification failed.")
      }
    }
  }

  private fun buildKeySlot(secret: String, dek: ByteArray, rng: SecureRandom): ByteArray {
    val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
    val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
    val kek = derivePbkdf2Key(secret, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
    val wrapped = cipher.doFinal(dek)
    val slot = ByteArray(SLOT_BYTES)
    System.arraycopy(salt, 0, slot, 0, SALT_BYTES)
    System.arraycopy(iv, 0, slot, SALT_BYTES, IV_BYTES)
    System.arraycopy(wrapped, 0, slot, SALT_BYTES + IV_BYTES, WRAPPED_DEK_BYTES)
    return slot
  }

  private fun tryUnwrapSlot(slot: ByteArray, secret: String): ByteArray? {
    return runCatching {
      val salt = slot.copyOfRange(0, SALT_BYTES)
      val iv = slot.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
      val wrapped = slot.copyOfRange(SALT_BYTES + IV_BYTES, SLOT_BYTES)
      val kek = derivePbkdf2Key(secret, salt)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
      val unwrapped = cipher.doFinal(wrapped)
      if (unwrapped.size == DEK_BYTES) unwrapped else null
    }.getOrNull()
  }

  private fun derivePbkdf2Key(secret: String, salt: ByteArray): SecretKeySpec {
    val chars = secret.toCharArray()
    val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_BITS)
    return try {
      val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
      SecretKeySpec(skf.generateSecret(spec).encoded, "AES")
    } finally {
      spec.clearPassword()
      chars.fill('\u0000')
    }
  }

  private fun getOrCreateKeystoreSecretKey(): SecretKey {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = runCatching { ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey }.getOrNull()
    if (existing != null) return existing
    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    val spec = KeyGenParameterSpec.Builder(
      KEYSTORE_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  private fun wrapDekWithKeystore(dek: ByteArray): ByteArray {
    val ksKey = getOrCreateKeystoreSecretKey()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, ksKey)
    val iv = cipher.iv
    val wrapped = cipher.doFinal(dek)
    val packed = ByteArray(1 + iv.size + wrapped.size)
    packed[0] = iv.size.toByte()
    System.arraycopy(iv, 0, packed, 1, iv.size)
    System.arraycopy(wrapped, 0, packed, 1 + iv.size, wrapped.size)
    return packed
  }

  private fun unwrapDekFromKeystore(packed: ByteArray): ByteArray {
    require(packed.size > 1 + IV_BYTES + GCM_TAG_BYTES) { "Backup key material missing. Set backup password again." }
    val ivLen = packed[0].toInt() and 0xFF
    require(ivLen in 12..16 && packed.size > 1 + ivLen + GCM_TAG_BYTES) { "Corrupted local backup key." }
    val iv = packed.copyOfRange(1, 1 + ivLen)
    val wrapped = packed.copyOfRange(1 + ivLen, packed.size)
    val ksKey = getOrCreateKeystoreSecretKey()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, ksKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    return cipher.doFinal(wrapped)
  }

  private fun generateRecoveryKeyRaw(rng: SecureRandom): String {
    val sb = StringBuilder(24)
    repeat(24) {
      sb.append(RECOVERY_ALPHABET[rng.nextInt(RECOVERY_ALPHABET.length)])
    }
    return sb.toString()
  }

  private fun formatRecoveryKey(raw24: String): String {
    return raw24.chunked(4).joinToString("-")
  }

  private fun normalizeRecoveryKeyInput(input: String): String {
    return input.trim().uppercase().replace("-", "").replace(" ", "")
  }

  private fun gzipCompress(raw: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    GZIPOutputStream(out).use { it.write(raw) }
    return out.toByteArray()
  }

  private fun gzipDecompressSafely(compressed: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    GZIPInputStream(ByteArrayInputStream(compressed)).use { gis ->
      val buf = ByteArray(8 * 1024)
      var total = 0
      while (true) {
        val count = gis.read(buf)
        if (count < 0) break
        total += count
        if (total > MAX_DECOMPRESSED_BYTES) {
          throw IllegalArgumentException("Backup payload exceeds maximum safe size.")
        }
        out.write(buf, 0, count)
      }
    }
    return out.toByteArray()
  }

  private fun serializeNotesJson(notes: List<NoteEntity>): ByteArray {
    val arr = JSONArray()
    notes.forEach { n ->
      arr.put(
        JSONObject().apply {
          put("title", n.title)
          put("content", n.content)
          put("color", n.color)
          put("isPinned", n.isPinned)
          put("isArchived", n.isArchived)
          put("isTrashed", n.isTrashed)
          put("isHidden", n.isHidden)
          put("labels", n.labels)
          put("checklistJson", n.checklistJson)
          put("reminderTime", n.reminderTime)
          put("sortOrder", n.sortOrder)
          put("createdAt", n.createdAt)
          put("updatedAt", n.updatedAt)
          put("isLinkCard", n.isLinkCard)
          put("sourcePlatform", n.sourcePlatform)
          put("cleanUrl", n.cleanUrl)
          put("intentTag", n.intentTag)
          put("reasonNote", n.reasonNote)
        }
      )
    }
    return JSONObject().apply {
      put("format", "VEILBK01")
      put("version", 1)
      put("exportedAt", System.currentTimeMillis())
      put("notes", arr)
    }.toString().toByteArray(Charsets.UTF_8)
  }

  private fun parseNotesJson(jsonBytes: ByteArray): List<NoteEntity> {
    val root = JSONObject(String(jsonBytes, Charsets.UTF_8))
    val arr = root.getJSONArray("notes")
    val list = ArrayList<NoteEntity>(arr.length())
    val fallbackNow = System.currentTimeMillis()
    for (i in 0 until arr.length()) {
      val obj = arr.getJSONObject(i)
      list.add(
        NoteEntity(
          id = 0L,
          title = obj.optString("title", ""),
          content = obj.optString("content", ""),
          color = obj.optString("color", "plain"),
          isPinned = obj.optBoolean("isPinned", false),
          isArchived = obj.optBoolean("isArchived", false),
          isTrashed = obj.optBoolean("isTrashed", false),
          isHidden = obj.optBoolean("isHidden", false),
          labels = obj.optString("labels", ""),
          checklistJson = obj.optString("checklistJson", ""),
          reminderTime = obj.optLong("reminderTime", 0L),
          sortOrder = obj.optInt("sortOrder", 0),
          createdAt = obj.optLong("createdAt", fallbackNow),
          updatedAt = obj.optLong("updatedAt", fallbackNow),
          isLinkCard = obj.optBoolean("isLinkCard", false),
          sourcePlatform = obj.optString("sourcePlatform", ""),
          cleanUrl = obj.optString("cleanUrl", ""),
          intentTag = obj.optString("intentTag", ""),
          reasonNote = obj.optString("reasonNote", "")
        )
      )
    }
    return list
  }
}
