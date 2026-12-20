package com.example.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.NoteExtrasCodec
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Isolated Keystore + PBKDF2 / AES-256-GCM helper for password-locked packages,
 * Vault media encryption at rest, and canonical path confinement.
 */
object CryptoVaultManager {
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val VAULT_MEDIA_KEY_ALIAS = "veil_vault_media_aes_v1"
  private val VAULT_MEDIA_MAGIC = byteArrayOf('V'.code.toByte(), 'E'.code.toByte(), 'N'.code.toByte(), 'C'.code.toByte())
  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val GCM_TAG_BITS = 128
  private const val PBKDF2_ITERATIONS = 120_000
  private const val KEY_BITS = 256
  private const val MAX_HEADER_LINE_BYTES = 16 * 1024
  private const val TEMP_DECRYPT_DIR = "vault_media_tmp"

  @Volatile private var cachedAppContext: Context? = null

  fun initAppContext(context: Context) {
    if (cachedAppContext == null) cachedAppContext = context.applicationContext
  }

  fun derivePbkdf2Key(password: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
    val chars = password.toCharArray()
    val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
    return try {
      val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
      SecretKeySpec(skf.generateSecret(spec).encoded, "AES")
    } finally {
      spec.clearPassword()
      chars.fill('\u0000')
    }
  }

  fun encryptPayloadWithPassword(
    payload: ByteArray,
    password: String,
    magic: String,
    headerMeta: JSONObject
  ): ByteArray {
    require(password.isNotEmpty()) { "Password cannot be empty." }
    val rng = SecureRandom()
    val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
    val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
    val fullHeader = JSONObject(headerMeta.toString()).apply {
      put("magic", magic)
      if (!has("v")) put("v", 1)
    }
    val headerLineBytes = (fullHeader.toString() + "\n").toByteArray(Charsets.UTF_8)
    val key = derivePbkdf2Key(password, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.updateAAD(headerLineBytes)
    val ciphertext = cipher.doFinal(payload)

    return ByteArrayOutputStream(headerLineBytes.size + SALT_BYTES + IV_BYTES + ciphertext.size).apply {
      write(headerLineBytes); write(salt); write(iv); write(ciphertext)
    }.toByteArray()
  }

  fun inspectEnvelopeHeader(bytes: ByteArray, expectedMagic: String): JSONObject? {
    val newlineIdx = findHeaderNewlineIndex(bytes) ?: return null
    return runCatching {
      val obj = JSONObject(String(bytes, 0, newlineIdx, Charsets.UTF_8))
      if (obj.optString("magic") == expectedMagic) obj else null
    }.getOrNull()
  }

  fun decryptPayloadWithPassword(
    bytes: ByteArray,
    password: String,
    expectedMagic: String
  ): Pair<JSONObject, ByteArray> {
    if (password.isEmpty() || bytes.isEmpty()) throw IllegalArgumentException("Incorrect password or invalid file.")
    val newlineIdx = findHeaderNewlineIndex(bytes) ?: throw IllegalArgumentException("Invalid or unsupported file format.")
    val headerLineEnd = newlineIdx + 1
    val headerLineBytes = bytes.copyOfRange(0, headerLineEnd)
    val headerObj = runCatching { JSONObject(String(bytes, 0, newlineIdx, Charsets.UTF_8)) }
      .getOrElse { throw IllegalArgumentException("Corrupted file header.") }
    if (headerObj.optString("magic") != expectedMagic) throw IllegalArgumentException("Unsupported file format.")
    if (bytes.size < headerLineEnd + SALT_BYTES + IV_BYTES + 16) {
      throw IllegalArgumentException("Corrupted or truncated encrypted file.")
    }
    val salt = bytes.copyOfRange(headerLineEnd, headerLineEnd + SALT_BYTES)
    val iv = bytes.copyOfRange(headerLineEnd + SALT_BYTES, headerLineEnd + SALT_BYTES + IV_BYTES)
    val ciphertext = bytes.copyOfRange(headerLineEnd + SALT_BYTES + IV_BYTES, bytes.size)

    val key = derivePbkdf2Key(password, salt)
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD(headerLineBytes)
      headerObj to cipher.doFinal(ciphertext)
    } catch (_: Exception) {
      throw IllegalArgumentException("Wrong password or the file has been modified.")
    }
  }

  private fun findHeaderNewlineIndex(bytes: ByteArray): Int? {
    val limit = minOf(bytes.size, MAX_HEADER_LINE_BYTES)
    for (i in 0 until limit) if (bytes[i] == '\n'.code.toByte()) return i
    return null
  }

  fun sha256ConstantTimeEqual(a: String, b: String): Boolean =
    MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

  fun resolveConfinedFile(baseDir: File, relativeName: String): File {
    val sanitized = relativeName.trim().replace('\\', '/').substringAfterLast('/')
      .replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "file_${System.currentTimeMillis()}" }
    val candidate = File(baseDir, sanitized)
    val baseCanon = baseDir.canonicalPath
    val candCanon = candidate.canonicalPath
    if (candCanon != baseCanon && !candCanon.startsWith(baseCanon + File.separator)) {
      throw SecurityException("Invalid destination path outside app sandbox.")
    }
    return candidate
  }

  fun isEncryptedVaultFile(file: File): Boolean {
    if (!file.exists() || !file.isFile || file.length() < VAULT_MEDIA_MAGIC.size + 1 + IV_BYTES + 16) return false
    return runCatching {
      FileInputStream(file).use { fis ->
        val head = ByteArray(VAULT_MEDIA_MAGIC.size)
        fis.read(head) == VAULT_MEDIA_MAGIC.size && head.contentEquals(VAULT_MEDIA_MAGIC)
      }
    }.getOrDefault(false)
  }

  fun encryptVaultFileAtRest(context: Context, path: String): String {
    if (path.isBlank()) return path
    val src = File(path)
    if (!src.exists() || !src.isFile || isEncryptedVaultFile(src)) return src.absolutePath.takeIf { isEncryptedVaultFile(src) } ?: path
    val filesRoot = context.applicationContext.filesDir.canonicalPath
    if (!src.canonicalPath.startsWith(filesRoot + File.separator)) return path

    val destFile = if (src.name.endsWith(".venc")) src else File(src.parentFile, "${src.name}.venc")
    val tmpFile = File(src.parentFile, "${destFile.name}.tmp")
    return runCatching {
      val plain = src.readBytes()
      val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, getOrCreateVaultMediaKey()) }
      val iv = cipher.iv
      val ciphertext = cipher.doFinal(plain)
      FileOutputStream(tmpFile).use { fos ->
        fos.write(VAULT_MEDIA_MAGIC); fos.write(iv.size); fos.write(iv); fos.write(ciphertext); fos.flush()
      }
      if (destFile.exists()) destFile.delete()
      if (!tmpFile.renameTo(destFile)) { tmpFile.copyTo(destFile, overwrite = true); tmpFile.delete() }
      if (src.absolutePath != destFile.absolutePath && src.exists()) src.delete()
      destFile.absolutePath
    }.getOrElse {
      runCatching { tmpFile.delete() }
      path
    }
  }

  fun decryptVaultFileToPlainAtRest(context: Context, path: String): String {
    if (path.isBlank()) return path
    val src = File(path)
    if (!src.exists() || !src.isFile || !isEncryptedVaultFile(src)) return path
    val targetName = if (src.name.endsWith(".venc")) src.name.removeSuffix(".venc") else "${src.name}.dec"
    val destFile = File(src.parentFile, targetName)
    return runCatching {
      val plain = decryptVaultFileBytes(src) ?: return path
      FileOutputStream(destFile).use { fos -> fos.write(plain); fos.flush() }
      if (src.absolutePath != destFile.absolutePath) src.delete()
      destFile.absolutePath
    }.getOrElse { path }
  }

  fun readMediaBytes(context: Context?, path: String): ByteArray? {
    if (path.isBlank()) return null
    val f = File(path)
    if (!f.exists() || !f.isFile) return null
    return if (isEncryptedVaultFile(f)) decryptVaultFileBytes(f) else runCatching { f.readBytes() }.getOrNull()
  }

  fun resolveReadableFile(context: Context?, path: String): File {
    if (path.isBlank()) return File(path)
    val src = File(path)
    if (!src.exists() || !src.isFile || !isEncryptedVaultFile(src)) return src
    val appCtx = (context ?: cachedAppContext) ?: return src
    val tmpDir = File(appCtx.cacheDir, TEMP_DECRYPT_DIR).apply { if (!exists()) mkdirs() }
    val digest = MessageDigest.getInstance("SHA-256")
      .digest("${src.absolutePath}:${src.lastModified()}:${src.length()}".toByteArray())
      .joinToString("") { "%02x".format(it) }.take(16)
    val ext = src.name.removeSuffix(".venc").substringAfterLast('.', "bin").ifBlank { "bin" }
    val outFile = File(tmpDir, "v_${digest}.$ext")
    if (outFile.exists() && outFile.length() > 0L) return outFile
    val plain = decryptVaultFileBytes(src) ?: return src
    runCatching { FileOutputStream(outFile).use { fos -> fos.write(plain); fos.flush() } }
    return if (outFile.exists()) outFile else src
  }

  fun resolveReadablePath(path: String): String = resolveReadableFile(cachedAppContext, path).absolutePath

  fun wipeTempDecryptedVaultMedia(context: Context? = cachedAppContext) {
    val tmpDir = context?.applicationContext?.let { File(it.cacheDir, TEMP_DECRYPT_DIR) } ?: return
    if (tmpDir.exists()) runCatching { tmpDir.deleteRecursively() }
  }

  fun syncNoteMediaEncryption(context: Context, checklistJson: String, isHidden: Boolean): String {
    if (checklistJson.isBlank()) return checklistJson
    val extras = NoteExtrasCodec.decode(checklistJson)
    val transform: (String) -> String = { p ->
      if (isHidden) encryptVaultFileAtRest(context, p) else decryptVaultFileToPlainAtRest(context, p)
    }
    val pathCache = HashMap<String, String>()
    var changed = false
    fun mapPath(old: String): String {
      if (old.isBlank()) return old
      return pathCache.getOrPut(old) {
        transform(old).also { if (it != old) changed = true }
      }
    }

    fun syncImages(imgs: List<String>): List<String> = imgs.map(::mapPath)
    fun syncFits(fits: Set<String>): Set<String> = fits.map(::mapPath).toSet()
    fun syncBiases(biases: Map<String, Float>): Map<String, Float> =
      biases.entries.associate { (old, v) -> mapPath(old) to v }
    fun syncPans(pans: Map<String, com.example.data.ImagePanData>): Map<String, com.example.data.ImagePanData> =
      pans.entries.associate { (old, v) -> mapPath(old) to v }
    fun syncVoices(voices: List<com.example.data.VoiceNoteData>): List<com.example.data.VoiceNoteData> =
      voices.map { vn -> vn.copy(filePath = mapPath(vn.filePath)) }
    fun syncScratches(scratches: List<com.example.data.ScratchCardData>): List<com.example.data.ScratchCardData> =
      scratches.map { sc ->
        if (sc.contentType == "image" && sc.imagePath.isNotBlank()) {
          sc.copy(imagePath = mapPath(sc.imagePath))
        } else sc
      }
    fun syncBlocks(blocks: List<com.example.data.NoteBodyBlock>): List<com.example.data.NoteBodyBlock> =
      blocks.map { blk ->
        when (blk) {
          is com.example.data.NoteBodyBlock.ImageBlock -> blk.copy(imagePath = mapPath(blk.imagePath))
          is com.example.data.NoteBodyBlock.VoiceBlock -> blk.copy(
            voiceNote = blk.voiceNote.copy(filePath = mapPath(blk.voiceNote.filePath))
          )
          is com.example.data.NoteBodyBlock.ScratchBlock -> if (
            blk.scratchCard.contentType == "image" && blk.scratchCard.imagePath.isNotBlank()
          ) {
            blk.copy(scratchCard = blk.scratchCard.copy(imagePath = mapPath(blk.scratchCard.imagePath)))
          } else blk
          else -> blk
        }
      }

    val nextImages = syncImages(extras.images)
    val nextFits = syncFits(extras.imageFitModes)
    val nextBiases = syncBiases(extras.imageCropBiases)
    val nextPans = syncPans(extras.imagePans)
    val nextVoices = syncVoices(extras.voiceNotes)
    val nextMusic = extras.attachedMusic?.let { m ->
      if (m.mode == "my_song" && m.songPath.isNotBlank()) {
        m.copy(songPath = mapPath(m.songPath))
      } else m
    }
    val nextScratches = syncScratches(extras.scratchCards)
    val nextBodyBlocks = syncBlocks(extras.bodyBlocks)
    val nextPages = extras.pages.map { pg ->
      pg.copy(
        images = syncImages(pg.images),
        imageFitModes = syncFits(pg.imageFitModes),
        imageCropBiases = syncBiases(pg.imageCropBiases),
        imagePans = syncPans(pg.imagePans),
        voiceNotes = syncVoices(pg.voiceNotes),
        scratchCards = syncScratches(pg.scratchCards),
        bodyBlocks = syncBlocks(pg.bodyBlocks)
      )
    }

    if (!changed) return checklistJson
    return NoteExtrasCodec.encode(
      extras.copy(
        images = nextImages,
        imageFitModes = nextFits,
        imageCropBiases = nextBiases,
        imagePans = nextPans,
        voiceNotes = nextVoices,
        attachedMusic = nextMusic,
        scratchCards = nextScratches,
        bodyBlocks = nextBodyBlocks,
        pages = nextPages
      )
    )
  }

  private fun decryptVaultFileBytes(file: File): ByteArray? = runCatching {
    val raw = file.readBytes()
    if (raw.size <= VAULT_MEDIA_MAGIC.size + 1 + IV_BYTES + 16) return null
    val ivLen = raw[VAULT_MEDIA_MAGIC.size].toInt() and 0xFF
    if (ivLen !in 12..16 || raw.size <= VAULT_MEDIA_MAGIC.size + 1 + ivLen + 16) return null
    val ivStart = VAULT_MEDIA_MAGIC.size + 1
    val iv = raw.copyOfRange(ivStart, ivStart + ivLen)
    val ct = raw.copyOfRange(ivStart + ivLen, raw.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateVaultMediaKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.doFinal(ct)
  }.getOrNull()

  private fun getOrCreateVaultMediaKey(): SecretKey {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    (ks.getKey(VAULT_MEDIA_KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    kg.init(
      KeyGenParameterSpec.Builder(VAULT_MEDIA_KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    )
    return kg.generateKey()
  }

  fun decodeBase64(b64: String): ByteArray? = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
}
