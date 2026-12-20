package com.example.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class BackupHeaderPreview(
  val formatVersion: Int,
  val noteCount: Int,
  val exportedAtMs: Long,
  val passwordHint: String
)

data class DecryptedBackupBundle(
  val notes: List<NoteEntity>,
  val savedLabels: List<String>,
  val settings: JSONObject?
)

/**
 * Full-fidelity `.veilbackup` manager (VEILBK02):
 * - Packs normal + Vault notes, attachments (images, voice, music), labels, and safe settings
 * - Supports unencrypted authenticated header (`hint`, `noteCount`, `ts`) bound via AES-GCM AAD
 * - Single-file overwrite in both Google Drive (`CreateDocument`) and device folders (`OpenDocumentTree`)
 * - Smart Merge restore with strict canonical path confinement
 */
object BackupManager {
  const val MAGIC_V2 = "VEILBK02"
  const val AUTO_BACKUP_FILENAME = "Veil_AutoBackup.veilbackup"
  private const val IV_BYTES = 12
  private const val GCM_TAG_BITS = 128
  private const val DEK_BYTES = 32
  private const val SLOT_BYTES = 76
  private const val MAX_DECOMPRESSED_BYTES = 48 * 1024 * 1024

  fun inspectBackupHeader(bytes: ByteArray): BackupHeaderPreview? {
    val obj = CryptoVaultManager.inspectEnvelopeHeader(bytes, MAGIC_V2) ?: return null
    return BackupHeaderPreview(
      formatVersion = obj.optInt("v", 2),
      noteCount = obj.optInt("count", 0),
      exportedAtMs = obj.optLong("ts", 0L),
      passwordHint = obj.optString("hint", "").trim()
    )
  }

  fun buildEncryptedBackupBytes(
    context: Context,
    notes: List<NoteEntity>,
    savedLabels: List<String>,
    settingsJson: JSONObject,
    keystoreWrappedDekB64: String,
    envelopeHeaderB64: String,
    passwordHint: String
  ): ByteArray {
    if (notes.isEmpty()) throw EmptyDatabaseBackupException()
    val envelope = Base64.decode(envelopeHeaderB64, Base64.NO_WRAP)
    require(envelope.size == SLOT_BYTES * 2) { "Invalid backup key material." }
    val pwSlotB64 = Base64.encodeToString(envelope.copyOfRange(0, SLOT_BYTES), Base64.NO_WRAP)
    val recSlotB64 = Base64.encodeToString(envelope.copyOfRange(SLOT_BYTES, SLOT_BYTES * 2), Base64.NO_WRAP)
    val dek = VeilCryptoBackupManager.unwrapDekFromKeystoreB64(keystoreWrappedDekB64)
    return try {
      val payloadJson = serializeBundleJson(context, notes, savedLabels, settingsJson)
      val compressed = gzipCompress(payloadJson)
      val header = JSONObject().apply {
        put("magic", MAGIC_V2)
        put("v", 2)
        put("count", notes.size)
        put("ts", System.currentTimeMillis())
        if (passwordHint.isNotBlank()) put("hint", passwordHint.trim().take(80))
        put("pwSlot", pwSlotB64)
        put("recSlot", recSlotB64)
      }
      val headerBytes = (header.toString() + "\n").toByteArray(Charsets.UTF_8)
      val dataIv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, dataIv))
      cipher.updateAAD(headerBytes)
      val ciphertext = cipher.doFinal(compressed)
      ByteArrayOutputStream(headerBytes.size + IV_BYTES + ciphertext.size).apply {
        write(headerBytes)
        write(dataIv)
        write(ciphertext)
      }.toByteArray()
    } finally {
      dek.fill(0)
    }
  }

  fun writeBackupBytesToDestination(
    context: Context,
    linkedUri: Uri,
    isFolderTree: Boolean,
    backupBytes: ByteArray
  ) {
    val tmpFile = File(context.cacheDir, "veil_bk_stage_${System.currentTimeMillis()}.veilbackup")
    try {
      FileOutputStream(tmpFile).use { fos ->
        fos.write(backupBytes)
        fos.flush()
        runCatching { fos.fd.sync() }
      }
      val targetDocUri = if (isFolderTree) {
        resolveOrCreateSingleFolderFile(context, linkedUri)
      } else {
        linkedUri
      }
      val outStream = context.contentResolver.openOutputStream(targetDocUri, "wt")
        ?: context.contentResolver.openOutputStream(targetDocUri, "w")
        ?: throw IllegalStateException("Cannot write to backup destination. Re-pick destination in Settings.")
      outStream.use { dst ->
        FileInputStream(tmpFile).use { src -> src.copyTo(dst, bufferSize = 16 * 1024) }
        dst.flush()
      }
    } finally {
      if (tmpFile.exists()) runCatching { tmpFile.delete() }
    }
  }

  fun createShareableBackupUri(context: Context, backupBytes: ByteArray): Uri {
    val exportDir = File(context.cacheDir, "backup_export").apply { if (!exists()) mkdirs() }
    exportDir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 3_600_000L }?.forEach { it.delete() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    val outFile = File(exportDir, "Veil_Backup_$stamp.veilbackup")
    FileOutputStream(outFile).use { it.write(backupBytes); it.flush() }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
  }

  fun decryptBackupBundle(
    context: Context,
    encryptedBytes: ByteArray,
    passwordOrRecoveryKey: String
  ): DecryptedBackupBundle {
    if (passwordOrRecoveryKey.isBlank() || encryptedBytes.isEmpty()) {
      throw IllegalArgumentException("Incorrect password or backup file.")
    }
    val v2Header = CryptoVaultManager.inspectEnvelopeHeader(encryptedBytes, MAGIC_V2)
    if (v2Header == null) {
      val legacyNotes = VeilCryptoBackupManager.decryptBackupBytes(encryptedBytes, passwordOrRecoveryKey)
      return DecryptedBackupBundle(notes = legacyNotes, savedLabels = emptyList(), settings = null)
    }
    val newlineIdx = encryptedBytes.indexOf('\n'.code.toByte())
    if (newlineIdx <= 0) throw IllegalArgumentException("Corrupted backup file.")
    val headerLineBytes = encryptedBytes.copyOfRange(0, newlineIdx + 1)
    val bodyOffset = newlineIdx + 1
    if (encryptedBytes.size < bodyOffset + IV_BYTES + 16) {
      throw IllegalArgumentException("Corrupted or incomplete backup file.")
    }
    val pwSlot = CryptoVaultManager.decodeBase64(v2Header.optString("pwSlot"))
    val recSlot = CryptoVaultManager.decodeBase64(v2Header.optString("recSlot"))
    val normalizedRec = VeilCryptoBackupManager.normalizeRecoveryKey(passwordOrRecoveryKey)
    val dek = (pwSlot?.let { VeilCryptoBackupManager.tryUnwrapSlotBytes(it, passwordOrRecoveryKey) })
      ?: (if (normalizedRec.length == 24 && recSlot != null) VeilCryptoBackupManager.tryUnwrapSlotBytes(recSlot, normalizedRec) else null)
      ?: throw IllegalArgumentException("Wrong password or recovery key.")

    val dataIv = encryptedBytes.copyOfRange(bodyOffset, bodyOffset + IV_BYTES)
    val ciphertext = encryptedBytes.copyOfRange(bodyOffset + IV_BYTES, encryptedBytes.size)
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, dataIv))
      cipher.updateAAD(headerLineBytes)
      val compressed = cipher.doFinal(ciphertext)
      val jsonBytes = gzipDecompressSafely(compressed)
      parseBundleAndRestoreMedia(context, jsonBytes)
    } catch (e: IllegalArgumentException) {
      throw e
    } catch (_: Exception) {
      throw IllegalArgumentException("Backup file is corrupted or has been modified.")
    } finally {
      dek.fill(0)
    }
  }

  private fun resolveOrCreateSingleFolderFile(context: Context, treeUri: Uri): Uri {
    val cr = context.contentResolver
    val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
    cr.query(
      childrenUri,
      arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
      null,
      null,
      null
    )?.use { cursor ->
      val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
      val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
      while (cursor.moveToNext()) {
        val name = if (nameCol >= 0) cursor.getString(nameCol) else ""
        if (name == AUTO_BACKUP_FILENAME && idCol >= 0) {
          val docId = cursor.getString(idCol)
          return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        }
      }
    }
    val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
    return DocumentsContract.createDocument(cr, parentDocUri, "application/octet-stream", AUTO_BACKUP_FILENAME)
      ?: throw IllegalStateException("Could not create backup file inside selected folder.")
  }

  private fun serializeBundleJson(
    context: Context,
    notes: List<NoteEntity>,
    savedLabels: List<String>,
    settingsJson: JSONObject
  ): ByteArray {
    val mediaArr = JSONArray()
    val seenMedia = HashSet<String>()
    fun recordMedia(path: String, subDir: String, fallbackExt: String) {
      if (path.isBlank() || !seenMedia.add(path)) return
      val bytes = CryptoVaultManager.readMediaBytes(context, path) ?: return
      if (bytes.isEmpty() || bytes.size > 12 * 1024 * 1024) return
      val ext = File(path).name.removeSuffix(".venc").substringAfterLast('.', fallbackExt)
        .lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { fallbackExt }
      mediaArr.put(
        JSONObject().apply {
          put("id", path)
          put("sub", subDir)
          put("ext", ext)
          put("b64", Base64.encodeToString(bytes, Base64.NO_WRAP))
        }
      )
    }

    val notesArr = JSONArray()
    notes.forEach { n ->
      val ex = NoteExtrasCodec.decode(n.checklistJson)
      ex.allImages().forEach { recordMedia(it, "note_images", "jpg") }
      ex.allVoiceNotes().forEach { recordMedia(it.filePath, "note_voice", "m4a") }
      ex.attachedMusic?.let { m -> if (m.mode == "my_song") recordMedia(m.songPath, "note_music", "mp3") }
      ex.allScratchCards().forEach { sc -> if (sc.contentType == "image") recordMedia(sc.imagePath, "note_images", "jpg") }
      notesArr.put(
        JSONObject().apply {
          put("title", n.title); put("content", n.content); put("color", n.color)
          put("isPinned", n.isPinned); put("isArchived", n.isArchived); put("isTrashed", n.isTrashed)
          put("isHidden", n.isHidden); put("labels", n.labels); put("checklistJson", n.checklistJson)
          put("reminderTime", n.reminderTime); put("sortOrder", n.sortOrder)
          put("createdAt", n.createdAt); put("updatedAt", n.updatedAt)
          put("isLinkCard", n.isLinkCard); put("sourcePlatform", n.sourcePlatform)
          put("cleanUrl", n.cleanUrl); put("intentTag", n.intentTag); put("reasonNote", n.reasonNote)
        }
      )
    }
    val labelsArr = JSONArray().apply { savedLabels.forEach { put(it) } }
    val safeSettings = sanitizeNonProSettings(settingsJson) ?: JSONObject()
    return JSONObject().apply {
      put("format", MAGIC_V2); put("v", 2); put("exportedAt", System.currentTimeMillis())
      put("notes", notesArr); put("media", mediaArr); put("labels", labelsArr); put("settings", safeSettings)
    }.toString().toByteArray(Charsets.UTF_8)
  }

  private fun parseBundleAndRestoreMedia(context: Context, jsonBytes: ByteArray): DecryptedBackupBundle {
    val root = JSONObject(String(jsonBytes, Charsets.UTF_8))
    val pathMap = HashMap<String, String>()
    val mediaArr = root.optJSONArray("media")
    if (mediaArr != null) {
      val allowedDirs = setOf("note_images", "note_voice", "note_music")
      for (i in 0 until mediaArr.length()) {
        val mObj = mediaArr.optJSONObject(i) ?: continue
        val oldPath = mObj.optString("id", "")
        val sub = mObj.optString("sub", "note_images").takeIf { it in allowedDirs } ?: "note_images"
        val ext = mObj.optString("ext", "bin").lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "bin" }
        val bytes = CryptoVaultManager.decodeBase64(mObj.optString("b64", "")) ?: continue
        val dir = File(context.filesDir, sub).apply { if (!exists()) mkdirs() }
        val safeName = "rest_${System.currentTimeMillis()}_${i}_${UUID.randomUUID().toString().take(5)}.$ext"
        val destFile = CryptoVaultManager.resolveConfinedFile(dir, safeName)
        FileOutputStream(destFile).use { it.write(bytes); it.flush() }
        if (oldPath.isNotBlank()) pathMap[oldPath] = destFile.absolutePath
      }
    }

    val notesArr = root.getJSONArray("notes")
    val notes = ArrayList<NoteEntity>(notesArr.length())
    val fallbackNow = System.currentTimeMillis()
    for (i in 0 until notesArr.length()) {
      val o = notesArr.getJSONObject(i)
      var rawChecklist = o.optString("checklistJson", "")
      pathMap.forEach { (oldPath, newPath) ->
        if (rawChecklist.contains(oldPath)) rawChecklist = rawChecklist.replace(oldPath, newPath)
      }
      val isHidden = o.optBoolean("isHidden", false)
      if (isHidden && rawChecklist.isNotBlank()) {
        rawChecklist = CryptoVaultManager.syncNoteMediaEncryption(context, rawChecklist, isHidden = true)
      }
      notes.add(
        NoteEntity(
          id = 0L, title = o.optString("title", ""), content = o.optString("content", ""),
          color = o.optString("color", "plain"), isPinned = o.optBoolean("isPinned", false),
          isArchived = o.optBoolean("isArchived", false), isTrashed = o.optBoolean("isTrashed", false),
          isHidden = isHidden, labels = o.optString("labels", ""), checklistJson = rawChecklist,
          reminderTime = o.optLong("reminderTime", 0L), sortOrder = o.optInt("sortOrder", 0),
          createdAt = o.optLong("createdAt", fallbackNow), updatedAt = o.optLong("updatedAt", fallbackNow),
          isLinkCard = o.optBoolean("isLinkCard", false), sourcePlatform = o.optString("sourcePlatform", ""),
          cleanUrl = o.optString("cleanUrl", ""), intentTag = o.optString("intentTag", ""),
          reasonNote = o.optString("reasonNote", "")
        )
      )
    }

    val labels = mutableListOf<String>()
    root.optJSONArray("labels")?.let { arr ->
      for (i in 0 until arr.length()) arr.optString(i, "").trim().takeIf { it.isNotEmpty() }?.let { labels.add(it) }
    }
    val restoredSettings = sanitizeNonProSettings(root.optJSONObject("settings"))
    return DecryptedBackupBundle(notes = notes, savedLabels = labels, settings = restoredSettings)
  }

  private fun sanitizeNonProSettings(src: JSONObject?): JSONObject? {
    if (src == null) return null
    val out = JSONObject()
    val keys = src.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val low = k.trim().lowercase(Locale.US)
      val isForbiddenProKey = low == "pro_unlocked" ||
        low == "promo_unlocked" ||
        low == "pro_gift_claimed" ||
        low == "pro_gift_resolved" ||
        low == "pro_tools_initialized" ||
        low == "creator_pro" ||
        low == "bypass_view_once" ||
        low.startsWith("pro_") ||
        low.startsWith("pro") && (low.contains("unlock") || low.contains("gift") || low.contains("feature"))
      if (!isForbiddenProKey) {
        out.put(k, src.get(k))
      }
    }
    return out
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
        if (total > MAX_DECOMPRESSED_BYTES) throw IllegalArgumentException("Backup payload exceeds safe size.")
        out.write(buf, 0, count)
      }
    }
    return out.toByteArray()
  }
}
