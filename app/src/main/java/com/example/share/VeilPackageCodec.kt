package com.example.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.example.backup.CryptoVaultManager
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.DoodleBlockData
import com.example.data.DoodleStrokeData
import com.example.data.ImagePanData
import com.example.data.NoteBodyBlock
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.NoteMusicData
import com.example.data.NotePageData
import com.example.data.ProUnlockManager
import com.example.data.RichSpanData
import com.example.data.SavedLinkData
import com.example.data.ScratchCardData
import com.example.data.SmartLinkUtils
import com.example.data.VoiceNoteData
import com.example.data.toSavedLinkData
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Binary .veil package codec with strict magic-header verification and anti-malware guards.
 * Format: [11-byte ASCII "VEIL_PKG_V1"] + [1-byte '\n'] + [GZIP UTF-8 strict JSON schema]
 */
object VeilPackageCodec {
  private val MAGIC_HEADER = "VEIL_PKG_V1".toByteArray(Charsets.US_ASCII)
  const val ENCRYPTED_VEIL_MAGIC = "VEIL_PKG_ENC1"
  const val MAX_VEIL_FILE_BYTES = 24 * 1024 * 1024
  private const val MAX_DECOMPRESSED_BYTES = 36 * 1024 * 1024
  private const val MAX_IMAGE_COUNT = 10
  private const val MAX_SINGLE_IMAGE_DECODED_BYTES = 4 * 1024 * 1024
  private const val MAX_VOICE_NOTE_COUNT = 6
  private const val MAX_SINGLE_VOICE_BYTES = 3 * 1024 * 1024
  private const val MAX_MUSIC_STANDARD_BYTES = 4 * 1024 * 1024
  private const val MAX_MUSIC_HIGH_BYTES = 8 * 1024 * 1024
  private val ALLOWED_AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus")
  private const val MAX_IMAGE_DIMENSION_PX = 1280
  private const val JPEG_QUALITY = 80
  private const val MAGIC_SNIFF_BYTES = 512
  const val INCOMING_CACHE_FILE_NAME = "incoming_import.veil"
  const val INVALID_VEIL_FILE_MESSAGE = "Only valid .veil note files can be opened"
  private const val UNSAFE_ERROR = INVALID_VEIL_FILE_MESSAGE

  /**
   * Checks the first bytes against standard "VEIL_PKG_V1" or encrypted "VEIL_PKG_ENC1" JSON header.
   */
  fun hasValidMagicHeader(firstBytes: ByteArray, length: Int): Boolean {
    if (length >= MAGIC_HEADER.size + 2) {
      var matchesPlain = true
      for (i in MAGIC_HEADER.indices) {
        if (firstBytes[i] != MAGIC_HEADER[i]) {
          matchesPlain = false
          break
        }
      }
      if (matchesPlain) {
        val next = firstBytes[MAGIC_HEADER.size]
        if (next == '\n'.code.toByte() || next == '\r'.code.toByte()) return true
      }
    }
    if (length > 16 && firstBytes[0] == '{'.code.toByte()) {
      return CryptoVaultManager.inspectEnvelopeHeader(firstBytes.copyOf(length), ENCRYPTED_VEIL_MAGIC) != null
    }
    return false
  }

  fun isPasswordLockedVeilFile(file: File): Boolean {
    if (!file.exists() || !file.isFile) return false
    return runCatching {
      FileInputStream(file).use { fis ->
        val head = ByteArray(MAGIC_SNIFF_BYTES)
        val n = fis.read(head)
        n > 16 && head[0] == '{'.code.toByte() &&
          CryptoVaultManager.inspectEnvelopeHeader(head.copyOf(n), ENCRYPTED_VEIL_MAGIC) != null
      }
    }.getOrDefault(false)
  }

  fun inspectPasswordHint(file: File): String {
    if (!file.exists() || !file.isFile) return ""
    return runCatching {
      FileInputStream(file).use { fis ->
        val head = ByteArray(MAGIC_SNIFF_BYTES)
        val n = fis.read(head)
        if (n <= 16) return@use ""
        CryptoVaultManager.inspectEnvelopeHeader(head.copyOf(n), ENCRYPTED_VEIL_MAGIC)
          ?.optString("hint", "")
          .orEmpty()
          .trim()
      }
    }.getOrDefault("")
  }

  /**
   * Reads ONLY the first 16 bytes of a content/file URI first to verify the exact VEIL_PKG_V1
   * magic header. Immediately closes the stream and fails without loading non-Veil files.
   * Never calls takePersistableUriPermission() so ColorOS / MIUI / WhatsApp / Telegram URIs work cleanly.
   */
  fun stageValidatedVeilUriToCache(
    context: Context,
    uri: Uri,
    cacheFileName: String = INCOMING_CACHE_FILE_NAME
  ): Result<File> = runCatching {
    val input = context.contentResolver.openInputStream(uri)
      ?: throw IllegalArgumentException(INVALID_VEIL_FILE_MESSAGE)
    val tempFile = File(context.cacheDir, "${cacheFileName}.tmp")
    val targetFile = File(context.cacheDir, cacheFileName)

    input.use { src ->
      val headBuf = ByteArray(MAGIC_SNIFF_BYTES)
      var headRead = 0
      while (headRead < MAGIC_SNIFF_BYTES) {
        val n = src.read(headBuf, headRead, MAGIC_SNIFF_BYTES - headRead)
        if (n < 0) break
        headRead += n
      }
      if (!hasValidMagicHeader(headBuf, headRead)) {
        throw IllegalArgumentException(INVALID_VEIL_FILE_MESSAGE)
      }

      try {
        FileOutputStream(tempFile).use { dst ->
          dst.write(headBuf, 0, headRead)
          var total = headRead
          val buf = ByteArray(16 * 1024)
          while (true) {
            val n = src.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_VEIL_FILE_BYTES) {
              throw IllegalArgumentException(INVALID_VEIL_FILE_MESSAGE)
            }
            dst.write(buf, 0, n)
          }
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
          tempFile.copyTo(targetFile, overwrite = true)
          tempFile.delete()
        }
      } catch (t: Throwable) {
        runCatching { tempFile.delete() }
        throw t
      }
    }
    targetFile
  }

  fun decodeAndValidateFile(context: Context, file: File): NoteEntity {
    val rawBytes = readValidatedFileBytes(file)
    return decodeAndValidatePackage(context, rawBytes)
  }

  fun decodePasswordLockedFile(context: Context, file: File, password: String): NoteEntity {
    val rawBytes = readValidatedFileBytes(file)
    val (_, plainPackageBytes) = CryptoVaultManager.decryptPayloadWithPassword(
      bytes = rawBytes,
      password = password,
      expectedMagic = ENCRYPTED_VEIL_MAGIC
    )
    val decoded = decodeAndValidatePackage(context, plainPackageBytes)
    val extras = NoteExtrasCodec.decode(decoded.checklistJson)
    val enforced = extras.copy(
      preventScreenshot = true,
      isBiometricLocked = true
    )
    return decoded.copy(
      isHidden = true,
      checklistJson = NoteExtrasCodec.encode(enforced)
    )
  }

  private fun readValidatedFileBytes(file: File): ByteArray {
    if (!file.exists() || !file.isFile || file.length() > MAX_VEIL_FILE_BYTES) {
      throw IllegalArgumentException(INVALID_VEIL_FILE_MESSAGE)
    }
    return FileInputStream(file).use { src ->
      val headBuf = ByteArray(MAGIC_SNIFF_BYTES)
      var headRead = 0
      while (headRead < MAGIC_SNIFF_BYTES) {
        val n = src.read(headBuf, headRead, MAGIC_SNIFF_BYTES - headRead)
        if (n < 0) break
        headRead += n
      }
      if (!hasValidMagicHeader(headBuf, headRead)) {
        throw IllegalArgumentException(INVALID_VEIL_FILE_MESSAGE)
      }
      val out = ByteArrayOutputStream(file.length().toInt().coerceAtLeast(headRead))
      out.write(headBuf, 0, headRead)
      val buf = ByteArray(16 * 1024)
      var total = headRead
      while (true) {
        val n = src.read(buf)
        if (n < 0) break
        total += n
        if (total > MAX_VEIL_FILE_BYTES) throw IllegalArgumentException(INVALID_VEIL_FILE_MESSAGE)
        out.write(buf, 0, n)
      }
      out.toByteArray()
    }
  }

  /**
   * Stable content fingerprint used to deduplicate double-tapped or re-imported notes.
   */
  fun computeNoteFingerprint(note: NoteEntity): String {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val canonical = buildString {
      append(note.title.trim()).append('\u0000')
      append(note.content.trim()).append('\u0000')
      append(note.cleanUrl.trim()).append('\u0000')
      append(note.reasonNote.trim()).append('\u0000')
      append(note.intentTag.trim()).append('\u0000')
      append(note.labels.trim()).append('\u0000')
      append(note.isHidden || extras.isBiometricLocked).append('\u0000')
      extras.checklist.forEach { append(it.text.trim()).append(':').append(it.checked).append('|') }
      append('\u0000')
      extras.codeBlocks.forEach { append(it.text.trim()).append('|') }
      append('\u0000')
      append(extras.doodle?.strokes?.size ?: 0).append(':').append(extras.overlayStrokes.size)
      append(':').append(extras.images.size)
      if (extras.pages.size >= 2) {
        append(":pg:").append(extras.pages.size)
        extras.pages.forEach { pg ->
          append(':').append(pg.plainText().trim().hashCode())
            .append(',').append(pg.allDrawStrokesCount())
            .append(',').append(pg.images.size)
        }
      }
      extras.signature?.let { sig ->
        append('\u0000').append("sig:").append(sig.signedAtMs).append(':').append(sig.strokes.size)
      }
      if (extras.isViewOnce && extras.sharePacketId.isNotBlank()) {
        append('\u0000').append("vo:").append(extras.sharePacketId)
      }
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun encodeEncryptedNotePackage(
    note: NoteEntity,
    password: String,
    hint: String = "",
    viewOnce: Boolean = false,
    preventScreenshot: Boolean = false
  ): ByteArray {
    val plainPackage = encodeNotePackage(
      note = note,
      viewOnce = viewOnce,
      preventScreenshot = preventScreenshot
    )
    val meta = JSONObject().apply {
      val cleanHint = hint.trim().take(80)
      if (cleanHint.isNotEmpty()) put("hint", cleanHint)
      if (viewOnce) put("vo", true)
    }
    return CryptoVaultManager.encryptPayloadWithPassword(
      payload = plainPackage,
      password = password,
      magic = ENCRYPTED_VEIL_MAGIC,
      headerMeta = meta
    )
  }

  fun encodeNotePackage(
    note: NoteEntity,
    viewOnce: Boolean = false,
    preventScreenshot: Boolean = false
  ): ByteArray {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val savedLink = note.toSavedLinkData(extras)
    val isLocked = note.isHidden || extras.isBiometricLocked
    val effectiveViewOnce = viewOnce

    val noteObj = JSONObject().apply {
      if (note.title.isNotEmpty()) put("t", note.title)
      if (note.content.isNotEmpty()) put("c", note.content)
      if (note.color.isNotEmpty() && note.color != "plain") put("col", note.color)
      if (note.labels.isNotEmpty()) put("l", note.labels)
      if (extras.backgroundPattern.isNotBlank() && extras.backgroundPattern != "none") {
        put("bg", extras.backgroundPattern)
      }
      if (isLocked) put("locked", true)
      val remainingExpMs = (extras.expiresAt - System.currentTimeMillis()).coerceIn(0L, 604_800_000L)
      if (remainingExpMs > 0L) put("expMs", remainingExpMs)
      if (preventScreenshot || effectiveViewOnce || extras.preventScreenshot || remainingExpMs > 0L) {
        put("nps", true)
      }
      if (effectiveViewOnce) {
        put("view_once", true)
        put("share_packet_id", VeilViewOnceManager.generateFreshPacketId())
      }

      if (extras.checklist.isNotEmpty()) {
        put("cl", JSONArray().apply {
          extras.checklist.forEach { item ->
            put(JSONObject().put("t", item.text).put("k", item.checked))
          }
        })
      }
      if (extras.codeBlocks.isNotEmpty()) {
        put("cb", JSONArray().apply {
          extras.codeBlocks.forEach { cb -> if (cb.text.isNotBlank()) put(cb.text) }
        })
      }
      if (extras.scratchCards.isNotEmpty()) {
        put("sc", JSONArray().apply {
          extras.scratchCards.forEach { sc ->
            if (!sc.hasContent()) return@forEach
            val scObj = JSONObject().apply {
              put("ct", sc.contentType.ifBlank { "text" })
              if (sc.secretText.isNotBlank()) put("t", sc.secretText)
              // Timed scratch cards ALWAYS export un-scratched with timerSeconds intact (even in Creator Mode)
              put("r", if (sc.timerSeconds > 0) false else sc.isRevealed)
              if (sc.timerSeconds > 0) put("ts", sc.timerSeconds.coerceIn(0, 604_800))
              if (sc.preventScreenshot || sc.timerSeconds > 0) put("ps", true)
              if (sc.contentType == "image" && sc.imagePath.isNotBlank()) {
                val compressed = compressImageFileToJpeg(sc.imagePath)
                if (compressed != null) {
                  put("b64", Base64.encodeToString(compressed, Base64.NO_WRAP))
                }
              }
              if (sc.contentType == "draw" && sc.strokes.isNotEmpty()) {
                put("s", encodeStrokes(sc.strokes))
              }
            }
            put(scObj)
          }
        })
      }
      if (extras.richSpans.isNotEmpty()) {
        put("sp", JSONArray().apply {
          extras.richSpans.forEach { sp ->
            if (sp.end > sp.start) {
              put(JSONObject().put("s", sp.start).put("e", sp.end).put("t", sp.style))
            }
          }
        })
      }
      if (extras.lineHeadings.isNotEmpty()) {
        put("hd", JSONObject().apply {
          extras.lineHeadings.forEach { (line, lvl) ->
            if (lvl == 1 || lvl == 2) put(line.toString(), lvl)
          }
        })
      }
      if (savedLink != null && savedLink.cleanUrl.isNotBlank()) {
        put("lk", JSONObject().apply {
          put("u", savedLink.cleanUrl)
          put("p", savedLink.platformId)
          if (savedLink.domain.isNotEmpty()) put("d", savedLink.domain)
          if (savedLink.reason.isNotEmpty()) put("r", savedLink.reason)
          if (savedLink.intentTag.isNotEmpty()) put("i", savedLink.intentTag)
        })
      }
      extras.doodle?.let { dd ->
        put("dd", JSONObject().apply {
          put("h", dd.heightDp.toDouble())
          put("w", dd.widthFraction.toDouble())
          put("fp", dd.isFullPage)
          put("s", encodeStrokes(dd.strokes))
        })
      }
      if (extras.overlayStrokes.isNotEmpty()) {
        put("ov", encodeStrokes(extras.overlayStrokes))
      }

      if (extras.images.isNotEmpty()) {
        val imgArr = JSONArray()
        extras.images.take(MAX_IMAGE_COUNT).forEach { path ->
          val compressed = compressImageFileToJpeg(path) ?: return@forEach
          val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
          imgArr.put(JSONObject().apply {
            put("b64", b64)
            if (extras.imageFitModes.contains(path)) put("fit", true)
            val bias = extras.imageCropBiases[path]
            if (bias != null && bias != 0f) put("bias", bias.coerceIn(-1f, 1f).toDouble())
            extras.imagePans[path]?.takeIf { !it.isDefault }?.let { pan ->
              put("px", pan.panOffsetX.coerceIn(-2f, 2f).toDouble())
              put("py", pan.panOffsetY.coerceIn(-2f, 2f).toDouble())
              put("ps", pan.panScale.coerceIn(1f, 4f).toDouble())
              if (pan.biasX != 0f) put("bx", pan.biasX.coerceIn(-1f, 1f).toDouble())
            }
          })
        }
        if (imgArr.length() > 0) put("imgs", imgArr)
      }

      if (extras.voiceNotes.isNotEmpty()) {
        val vnArr = JSONArray()
        extras.voiceNotes.take(MAX_VOICE_NOTE_COUNT).forEach { vn ->
          val rawAudio = CryptoVaultManager.readMediaBytes(null, vn.filePath)
          if (rawAudio != null && rawAudio.size in 256..MAX_SINGLE_VOICE_BYTES) {
            vnArr.put(JSONObject().apply {
              put("id", vn.id)
              put("d", vn.durationMs.coerceAtLeast(1_000L))
              put("ts", vn.createdAt)
              put("b64", Base64.encodeToString(rawAudio, Base64.NO_WRAP))
            })
          }
        }
        if (vnArr.length() > 0) put("vn", vnArr)
      }

      extras.attachedMusic?.let { music ->
        val mObj = JSONObject().apply {
          put("m", music.mode)
          put("t", music.calmTrackId)
          if (music.songName.isNotBlank()) put("n", music.songName.take(60))
          put("d", music.songDurationMs.coerceAtLeast(0L))
          put("s", music.trimStartMs.coerceAtLeast(0L))
          put("e", music.trimEndMs.coerceAtLeast(1_000L))
          put("q", music.quality.ifBlank { "standard" })
        }
        if (music.mode == "my_song" && music.songPath.isNotBlank()) {
          val maxBytes = if (music.quality == "high") MAX_MUSIC_HIGH_BYTES else MAX_MUSIC_STANDARD_BYTES
          val ext = File(music.songPath).name.removeSuffix(".venc")
            .substringAfterLast('.', "mp3").lowercase()
            .takeIf { it in ALLOWED_AUDIO_EXTENSIONS } ?: "mp3"
          val audioBytes = CryptoVaultManager.readMediaBytes(null, music.songPath)
          if (audioBytes != null && audioBytes.size in 256..maxBytes) {
            mObj.put("ext", ext)
            mObj.put("b64", Base64.encodeToString(audioBytes, Base64.NO_WRAP))
          }
        }
        put("mus", mObj)
      }
      extras.signature?.takeIf { it.strokes.isNotEmpty() }?.let { sig ->
        put("sig", JSONObject().apply {
          put("s", encodeStrokes(sig.strokes))
          put("ts", sig.signedAtMs)
          put("ti", sig.signedTitle)
          put("co", sig.signedContent)
        })
      }
      if (extras.pages.size >= 2) {
        val pgArr = JSONArray()
        extras.pages.forEach { pg -> pgArr.put(encodePackagePage(pg)) }
        put("pg", pgArr)
        val safeLp = extras.lastPageIndex.coerceIn(0, extras.pages.lastIndex)
        if (safeLp > 0) put("lp", safeLp)
      }
    }

    val root = JSONObject().apply {
      put("format", "veil_pkg")
      put("v", 1)
      put("note", noteObj)
    }
    val jsonBytes = root.toString().toByteArray(Charsets.UTF_8)
    val gzipped = ByteArrayOutputStream(jsonBytes.size / 2 + 64).apply {
      GZIPOutputStream(this).use { gz -> gz.write(jsonBytes) }
    }.toByteArray()

    return ByteArrayOutputStream(MAGIC_HEADER.size + 1 + gzipped.size).apply {
      write(MAGIC_HEADER)
      write('\n'.code)
      write(gzipped)
    }.toByteArray()
  }

  fun decodeAndValidatePackage(context: Context, rawBytes: ByteArray): NoteEntity {
    require(rawBytes.size in (MAGIC_HEADER.size + 4)..MAX_VEIL_FILE_BYTES) { UNSAFE_ERROR }
    rejectDangerousSignatures(rawBytes)

    for (i in MAGIC_HEADER.indices) {
      if (rawBytes[i] != MAGIC_HEADER[i]) throw IllegalArgumentException(UNSAFE_ERROR)
    }

    var payloadStart = MAGIC_HEADER.size
    if (payloadStart < rawBytes.size && rawBytes[payloadStart] == '\r'.code.toByte()) payloadStart++
    if (payloadStart < rawBytes.size && rawBytes[payloadStart] == '\n'.code.toByte()) payloadStart++
    require(payloadStart < rawBytes.size) { UNSAFE_ERROR }

    val jsonBytes = runCatching {
      ByteArrayInputStream(rawBytes, payloadStart, rawBytes.size - payloadStart).use { bis ->
        GZIPInputStream(bis).use { gz ->
          val out = ByteArrayOutputStream()
          val buf = ByteArray(8192)
          var total = 0
          while (true) {
            val n = gz.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_DECOMPRESSED_BYTES) throw IllegalArgumentException(UNSAFE_ERROR)
            out.write(buf, 0, n)
          }
          out.toByteArray()
        }
      }
    }.getOrElse { throw IllegalArgumentException(UNSAFE_ERROR) }

    val root = runCatching { JSONObject(String(jsonBytes, Charsets.UTF_8)) }
      .getOrElse { throw IllegalArgumentException(UNSAFE_ERROR) }
    if (root.optString("format", "") != "veil_pkg" || root.optInt("v", 0) != 1) {
      throw IllegalArgumentException(UNSAFE_ERROR)
    }
    val obj = root.optJSONObject("note") ?: throw IllegalArgumentException(UNSAFE_ERROR)
    return parseNoteObject(context, obj)
  }

  private fun parseNoteObject(context: Context, obj: JSONObject): NoteEntity {
    val rawIsViewOnce = obj.optBoolean("view_once", false)
    val sharePacketId = obj.optString("share_packet_id", "").trim().take(128)
    val bypassViewOnce = ProUnlockManager.isBypassIncomingViewOnce(context)
    val isViewOnce = rawIsViewOnce && !bypassViewOnce
    if (isViewOnce) {
      if (sharePacketId.isBlank() || VeilViewOnceManager.isPacketConsumed(context, sharePacketId)) {
        throw ViewOnceExpiredException()
      }
    }
    val title = obj.optString("t", "").take(2_000)
    val content = obj.optString("c", "").take(250_000)
    val color = obj.optString("col", "plain").ifBlank { "plain" }.take(24)
    val labels = obj.optString("l", "").take(1_000)
    val bgPattern = obj.optString("bg", "none").ifBlank { "none" }.take(24)
    val isLocked = obj.optBoolean("locked", false)
    val remainingExpMs = obj.optLong("expMs", 0L).coerceIn(0L, 604_800_000L)
    val notePreventSs = obj.optBoolean("nps", false) || remainingExpMs > 0L || isViewOnce

    val checklist = mutableListOf<ChecklistItemData>()
    obj.optJSONArray("cl")?.let { arr ->
      for (i in 0 until minOf(arr.length(), 1000)) {
        val item = arr.optJSONObject(i) ?: continue
        checklist.add(ChecklistItemData(id = (i + 1).toLong(), text = item.optString("t", ""), checked = item.optBoolean("k", false)))
      }
    }

    val codeBlocks = mutableListOf<CodeBlockData>()
    obj.optJSONArray("cb")?.let { arr ->
      for (i in 0 until minOf(arr.length(), 100)) {
        val t = arr.optString(i, "")
        if (t.isNotBlank()) codeBlocks.add(CodeBlockData(id = (i + 1).toLong(), text = t))
      }
    }

    val scratchCards = mutableListOf<ScratchCardData>()
    obj.optJSONArray("sc")?.let { arr ->
      val scratchImgDir = File(context.filesDir, "note_images").apply { if (!exists()) mkdirs() }
      val tsNow = System.currentTimeMillis()
      for (i in 0 until minOf(arr.length(), 40)) {
        val o = arr.optJSONObject(i) ?: continue
        val ct = o.optString("ct", "text").ifBlank { "text" }
        val t = o.optString("t", "").take(2_000)
        val timerSec = o.optInt("ts", 0).coerceIn(0, 604_800)
        val scPreventSs = o.optBoolean("ps", false) || timerSec > 0
        val strokes = decodeStrokes(o.optJSONArray("s"))
        var restoredImgPath = ""
        if (ct == "image") {
          val b64 = o.optString("b64", "")
          if (b64.isNotBlank()) {
            val imgBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
            if (imgBytes != null && imgBytes.isNotEmpty() && imgBytes.size <= MAX_SINGLE_IMAGE_DECODED_BYTES) {
              if (!isSafeImageBytes(imgBytes)) throw IllegalArgumentException(UNSAFE_ERROR)
              val ext = detectSafeImageExtension(imgBytes)
              val outFile = File(scratchImgDir, "veil_sc_${tsNow}_${i}_${UUID.randomUUID().toString().take(5)}.$ext")
              FileOutputStream(outFile).use { it.write(imgBytes) }
              restoredImgPath = outFile.absolutePath
            }
          }
        }
        val card = ScratchCardData(
          id = (i + 1).toLong(),
          secretText = t,
          isRevealed = if (timerSec > 0) false else o.optBoolean("r", false),
          contentType = ct,
          imagePath = restoredImgPath,
          strokes = strokes,
          timerSeconds = timerSec,
          preventScreenshot = scPreventSs
        )
        if (card.hasContent()) {
          scratchCards.add(card)
        }
      }
    }

    val richSpans = mutableListOf<RichSpanData>()
    obj.optJSONArray("sp")?.let { arr ->
      for (i in 0 until minOf(arr.length(), 2000)) {
        val sp = arr.optJSONObject(i) ?: continue
        val s = sp.optInt("s", 0)
        val e = sp.optInt("e", 0)
        val st = sp.optString("t", "")
        if (e > s && st.isNotEmpty()) richSpans.add(RichSpanData(s, e, st))
      }
    }

    val lineHeadings = mutableMapOf<Int, Int>()
    obj.optJSONObject("hd")?.let { hObj ->
      val keys = hObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val lineIdx = k.toIntOrNull()
        val lvl = hObj.optInt(k, 0)
        if (lineIdx != null && (lvl == 1 || lvl == 2)) lineHeadings[lineIdx] = lvl
      }
    }

    val lkObj = obj.optJSONObject("lk")
    val savedLink = if (lkObj != null && lkObj.optString("u", "").isNotBlank()) {
      val cleanUrl = lkObj.optString("u", "").trim()
      SavedLinkData(
        cleanUrl = cleanUrl,
        domain = lkObj.optString("d", "").ifBlank { SmartLinkUtils.extractCleanDomain(cleanUrl) },
        platformId = lkObj.optString("p", "").ifBlank { SmartLinkUtils.detectPlatform(cleanUrl).id },
        reason = lkObj.optString("r", ""),
        intentTag = lkObj.optString("i", "")
      )
    } else null

    val ddObj = obj.optJSONObject("dd")
    val doodle = if (ddObj != null) {
      DoodleBlockData(
        strokes = decodeStrokes(ddObj.optJSONArray("s")),
        heightDp = ddObj.optDouble("h", 160.0).toFloat().coerceIn(100f, 480f),
        widthFraction = ddObj.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
        isFullPage = ddObj.optBoolean("fp", false)
      )
    } else null

    val overlayStrokes = decodeStrokes(obj.optJSONArray("ov"))

    val restoredImages = mutableListOf<String>()
    val restoredFitModes = mutableSetOf<String>()
    val restoredCropBiases = mutableMapOf<String, Float>()
    val restoredImagePans = mutableMapOf<String, com.example.data.ImagePanData>()
    obj.optJSONArray("imgs")?.let { arr ->
      val destDir = File(context.filesDir, "note_images").apply { if (!exists()) mkdirs() }
      val ts = System.currentTimeMillis()
      for (i in 0 until minOf(arr.length(), MAX_IMAGE_COUNT)) {
        val imgObj = arr.optJSONObject(i) ?: continue
        val b64 = imgObj.optString("b64", "")
        if (b64.isBlank()) continue
        val imgBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
        if (imgBytes.isEmpty() || imgBytes.size > MAX_SINGLE_IMAGE_DECODED_BYTES) continue
        if (!isSafeImageBytes(imgBytes)) throw IllegalArgumentException(UNSAFE_ERROR)
        val ext = detectSafeImageExtension(imgBytes)
        val outFile = File(destDir, "veil_${ts}_${i}_${UUID.randomUUID().toString().take(5)}.$ext")
        FileOutputStream(outFile).use { it.write(imgBytes) }
        val path = outFile.absolutePath
        restoredImages.add(path)
        if (imgObj.optBoolean("fit", false)) restoredFitModes.add(path)
        if (imgObj.has("bias")) {
          restoredCropBiases[path] = imgObj.optDouble("bias", 0.0).toFloat().coerceIn(-1f, 1f)
        }
        if (imgObj.has("px") || imgObj.has("py") || imgObj.has("ps") || imgObj.has("bx")) {
          restoredImagePans[path] = com.example.data.ImagePanData(
            panOffsetX = imgObj.optDouble("px", 0.0).toFloat().coerceIn(-2f, 2f),
            panOffsetY = imgObj.optDouble("py", 0.0).toFloat().coerceIn(-2f, 2f),
            panScale = imgObj.optDouble("ps", 1.0).toFloat().coerceIn(1f, 4f),
            biasX = imgObj.optDouble("bx", 0.0).toFloat().coerceIn(-1f, 1f)
          )
        }
      }
    }

    val restoredVoices = mutableListOf<VoiceNoteData>()
    obj.optJSONArray("vn")?.let { arr ->
      val voiceDir = File(context.filesDir, "note_voice").apply { if (!exists()) mkdirs() }
      val ts = System.currentTimeMillis()
      for (i in 0 until minOf(arr.length(), MAX_VOICE_NOTE_COUNT)) {
        val vObj = arr.optJSONObject(i) ?: continue
        val b64 = vObj.optString("b64", "")
        if (b64.isBlank()) continue
        val vBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
        if (vBytes.size < 256 || vBytes.size > MAX_SINGLE_VOICE_BYTES) continue
        rejectDangerousSignatures(vBytes)
        val outFile = File(voiceDir, "veil_v_${ts}_${i}_${UUID.randomUUID().toString().take(5)}.m4a")
        FileOutputStream(outFile).use { it.write(vBytes) }
        restoredVoices.add(
          VoiceNoteData(
            id = vObj.optLong("id", ts + i),
            filePath = outFile.absolutePath,
            durationMs = vObj.optLong("d", 1_000L).coerceAtLeast(1_000L),
            createdAt = vObj.optLong("ts", ts)
          )
        )
      }
    }

    val restoredMusic: NoteMusicData? = obj.optJSONObject("mus")?.let { mObj ->
      val mode = mObj.optString("m", "calm").ifBlank { "calm" }
      val calmTrackId = mObj.optString("t", "piano").ifBlank { "piano" }
      val songName = mObj.optString("n", "").trim().take(60)
      val dur = mObj.optLong("d", 0L).coerceAtLeast(0L)
      val trimS = mObj.optLong("s", 0L).coerceAtLeast(0L)
      val trimE = mObj.optLong("e", 30_000L).coerceAtLeast(1_000L)
      val quality = mObj.optString("q", "standard").ifBlank { "standard" }
      if (mode == "my_song") {
        val b64 = mObj.optString("b64", "")
        val ext = mObj.optString("ext", "mp3").lowercase().takeIf { it in ALLOWED_AUDIO_EXTENSIONS } ?: "mp3"
        val mBytes = if (b64.isNotBlank()) runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() else null
        if (mBytes != null && mBytes.size in 256..MAX_MUSIC_HIGH_BYTES) {
          rejectDangerousSignatures(mBytes)
          val musicDir = File(context.filesDir, "note_music").apply { if (!exists()) mkdirs() }
          val outFile = File(musicDir, "veil_m_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.$ext")
          FileOutputStream(outFile).use { it.write(mBytes) }
          NoteMusicData(
            mode = "my_song",
            calmTrackId = calmTrackId,
            songName = songName.ifBlank { "Shared Song" },
            songPath = outFile.absolutePath,
            songDurationMs = dur,
            trimStartMs = trimS,
            trimEndMs = trimE,
            quality = quality
          )
        } else {
          NoteMusicData(mode = "calm", calmTrackId = calmTrackId, songName = calmTrackId, quality = quality)
        }
      } else {
        NoteMusicData(mode = "calm", calmTrackId = calmTrackId, songName = songName, quality = quality)
      }
    }

    val sigObj = obj.optJSONObject("sig")
    val restoredSignature = if (sigObj != null) {
      val sigStrokes = decodeStrokes(sigObj.optJSONArray("s"))
      if (sigStrokes.isNotEmpty()) {
        com.example.data.NoteSignatureData(
          strokes = sigStrokes,
          signedAtMs = sigObj.optLong("ts", 0L).coerceAtLeast(0L),
          signedTitle = sigObj.optString("ti", "").take(2_000),
          signedContent = sigObj.optString("co", "").take(250_000)
        )
      } else null
    } else null

    val restoredPages = mutableListOf<NotePageData>()
    obj.optJSONArray("pg")?.let { pgArr ->
      for (pi in 0 until minOf(pgArr.length(), 100)) {
        val pObj = pgArr.optJSONObject(pi) ?: continue
        restoredPages.add(decodePackagePage(context, pObj, pi))
      }
    }
    val restoredLastPage = if (restoredPages.size >= 2) {
      obj.optInt("lp", 0).coerceIn(0, restoredPages.lastIndex)
    } else 0

    val now = System.currentTimeMillis()
    val extras = NoteExtrasData(
      isChecklistMode = checklist.isNotEmpty(),
      checklist = checklist,
      doodle = doodle,
      images = restoredImages,
      backgroundPattern = bgPattern,
      richSpans = richSpans,
      lineHeadings = lineHeadings,
      expiresAt = if (remainingExpMs > 0L) now + remainingExpMs else 0L,
      codeBlocks = codeBlocks,
      isBiometricLocked = isLocked,
      savedLink = savedLink,
      overlayStrokes = overlayStrokes,
      imageFitModes = restoredFitModes,
      imageCropBiases = restoredCropBiases,
      imagePans = restoredImagePans,
      voiceNotes = restoredVoices,
      attachedMusic = restoredMusic,
      scratchCards = scratchCards,
      isViewOnce = isViewOnce,
      sharePacketId = if (isViewOnce) sharePacketId else "",
      preventScreenshot = notePreventSs,
      signature = restoredSignature,
      pages = if (restoredPages.size >= 2) restoredPages else emptyList(),
      lastPageIndex = restoredLastPage
    )

    return NoteEntity(
      id = 0L,
      title = title,
      content = content,
      color = color,
      isPinned = false,
      isArchived = false,
      isTrashed = false,
      isHidden = isLocked,
      labels = labels,
      checklistJson = NoteExtrasCodec.encode(extras),
      createdAt = now,
      updatedAt = now,
      isLinkCard = savedLink != null,
      sourcePlatform = savedLink?.platformId.orEmpty(),
      cleanUrl = savedLink?.cleanUrl.orEmpty(),
      intentTag = savedLink?.intentTag.orEmpty(),
      reasonNote = savedLink?.reason.orEmpty()
    )
  }

  private fun compressImageFileToJpeg(path: String): ByteArray? = runCatching {
    val readablePath = CryptoVaultManager.resolveReadablePath(path)
    val file = File(readablePath)
    if (!file.exists() || !file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(readablePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while ((bounds.outWidth / sample) > MAX_IMAGE_DIMENSION_PX ||
      (bounds.outHeight / sample) > MAX_IMAGE_DIMENSION_PX
    ) {
      sample *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bitmap = BitmapFactory.decodeFile(readablePath, decodeOpts) ?: return null
    try {
      val orientation = runCatching {
        ExifInterface(readablePath).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL
        )
      }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
      val rotationDeg = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
      }
      if (rotationDeg != 0f) {
        val m = Matrix().apply { postRotate(rotationDeg) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        if (rotated != bitmap) bitmap.recycle()
        bitmap = rotated
      }

      val maxDim = maxOf(bitmap.width, bitmap.height)
      if (maxDim > MAX_IMAGE_DIMENSION_PX) {
        val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / maxDim.toFloat()
        val scaled = Bitmap.createScaledBitmap(
          bitmap,
          (bitmap.width * scale).toInt().coerceAtLeast(1),
          (bitmap.height * scale).toInt().coerceAtLeast(1),
          true
        )
        if (scaled != bitmap) bitmap.recycle()
        bitmap = scaled
      }

      ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        out.toByteArray()
      }
    } finally {
      if (!bitmap.isRecycled) bitmap.recycle()
    }
  }.getOrNull()

  private fun rejectDangerousSignatures(bytes: ByteArray) {
    if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
      throw IllegalArgumentException(UNSAFE_ERROR) // PK (APK/ZIP/JAR)
    }
    if (bytes.size >= 2 && bytes[0] == 0x4D.toByte() && bytes[1] == 0x5A.toByte()) {
      throw IllegalArgumentException(UNSAFE_ERROR) // MZ (EXE/DLL)
    }
    if (bytes.size >= 4 &&
      bytes[0] == 0x7F.toByte() && bytes[1] == 'E'.code.toByte() &&
      bytes[2] == 'L'.code.toByte() && bytes[3] == 'F'.code.toByte()
    ) {
      throw IllegalArgumentException(UNSAFE_ERROR) // ELF binary
    }
    if (bytes.size >= 2 && bytes[0] == '#'.code.toByte() && bytes[1] == '!'.code.toByte()) {
      throw IllegalArgumentException(UNSAFE_ERROR) // shell script
    }
    val head = String(bytes, 0, minOf(bytes.size, 32), Charsets.US_ASCII).trimStart().lowercase()
    if (head.startsWith("<html") || head.startsWith("<!doctype") || head.startsWith("<script") || head.startsWith("%pdf")) {
      throw IllegalArgumentException(UNSAFE_ERROR)
    }
  }

  private fun isSafeImageBytes(bytes: ByteArray): Boolean {
    val isJpeg = bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
    val isPng = bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
    val isWebp = bytes.size >= 12 &&
      bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
      bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() && bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
    if (!isJpeg && !isPng && !isWebp) return false
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    return opts.outWidth > 0 && opts.outHeight > 0
  }

  private fun detectSafeImageExtension(bytes: ByteArray): String = when {
    bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() -> "png"
    bytes.size >= 12 && bytes[8] == 'W'.code.toByte() -> "webp"
    else -> "jpg"
  }

  private fun encodeStrokes(strokes: List<DoodleStrokeData>): JSONArray = JSONArray().apply {
    strokes.forEach { s ->
      put(JSONObject().apply {
        put("ci", s.colorIndex)
        put("wd", s.widthDp.toDouble())
        put("a", s.alpha.toDouble())
        if (s.brushType != 0) put("bt", s.brushType)
        if (s.isAbsoluteDp) put("dp", true)
        if (s.customColorArgb != 0) put("ca", s.customColorArgb)
        if (s.strokeStyle != 0) put("ss", s.strokeStyle)
        if (s.stampType.isNotEmpty()) put("st", s.stampType)
        if (s.isFilled) put("fl", true)
        val pArr = JSONArray()
        val prec = if (s.isAbsoluteDp) 100.0 else 10000.0
        s.points.forEach { (x, y) ->
          pArr.put(Math.round(x * prec) / prec)
          pArr.put(Math.round(y * prec) / prec)
        }
        put("p", pArr)
      })
    }
  }

  private fun decodeStrokes(arr: JSONArray?): List<DoodleStrokeData> {
    if (arr == null) return emptyList()
    val list = mutableListOf<DoodleStrokeData>()
    for (i in 0 until minOf(arr.length(), 4000)) {
      val sObj = arr.optJSONObject(i) ?: continue
      val pArr = sObj.optJSONArray("p") ?: continue
      val pts = mutableListOf<Pair<Float, Float>>()
      var idx = 0
      while (idx + 1 < minOf(pArr.length(), 10_000)) {
        pts.add(pArr.optDouble(idx, 0.0).toFloat() to pArr.optDouble(idx + 1, 0.0).toFloat())
        idx += 2
      }
      list.add(
        DoodleStrokeData(
          points = pts,
          colorIndex = sObj.optInt("ci", 0),
          widthDp = sObj.optDouble("wd", 3.0).toFloat(),
          alpha = sObj.optDouble("a", 1.0).toFloat(),
          brushType = sObj.optInt("bt", 0),
          isAbsoluteDp = sObj.optBoolean("dp", false),
          customColorArgb = sObj.optInt("ca", 0),
          strokeStyle = sObj.optInt("ss", 0),
          stampType = sObj.optString("st", ""),
          isFilled = sObj.optBoolean("fl", false)
        )
      )
    }
    return list
  }

  private fun encodePackagePage(pg: NotePageData): JSONObject = JSONObject().apply {
    put("id", pg.id)
    val plain = pg.plainText()
    if (plain.isNotEmpty()) put("t", plain)
    if (pg.richSpans.isNotEmpty()) {
      put("sp", JSONArray().apply {
        pg.richSpans.forEach { sp ->
          if (sp.end > sp.start) put(JSONObject().put("s", sp.start).put("e", sp.end).put("t", sp.style))
        }
      })
    }
    if (pg.lineHeadings.isNotEmpty()) {
      put("hd", JSONObject().apply {
        pg.lineHeadings.forEach { (line, lvl) -> if (lvl == 1 || lvl == 2) put(line.toString(), lvl) }
      })
    }
    pg.doodle?.let { dd ->
      put("dd", JSONObject().apply {
        put("h", dd.heightDp.toDouble())
        put("w", dd.widthFraction.toDouble())
        put("fp", dd.isFullPage)
        if (dd.aspectRatio > 0f) put("ar", dd.aspectRatio.toDouble())
        if (dd.isFrameless) put("fl", true)
        put("s", encodeStrokes(dd.strokes))
      })
    }
    if (pg.overlayStrokes.isNotEmpty()) put("ov", encodeStrokes(pg.overlayStrokes))

    val imgIndexByPath = HashMap<String, Int>()
    val allPageImgs = (pg.images + pg.bodyBlocks.filterIsInstance<NoteBodyBlock.ImageBlock>().map { it.imagePath })
      .distinct().take(MAX_IMAGE_COUNT)
    if (allPageImgs.isNotEmpty()) {
      val imgArr = JSONArray()
      allPageImgs.forEach { path ->
        val compressed = compressImageFileToJpeg(path) ?: return@forEach
        val idx = imgArr.length()
        imgIndexByPath[path] = idx
        imgArr.put(JSONObject().apply {
          put("b64", Base64.encodeToString(compressed, Base64.NO_WRAP))
          if (pg.imageFitModes.contains(path)) put("fit", true)
          pg.imageCropBiases[path]?.takeIf { it != 0f }?.let { put("bias", it.coerceIn(-1f, 1f).toDouble()) }
          pg.imagePans[path]?.takeIf { !it.isDefault }?.let { pan ->
            put("px", pan.panOffsetX.coerceIn(-2f, 2f).toDouble())
            put("py", pan.panOffsetY.coerceIn(-2f, 2f).toDouble())
            put("ps", pan.panScale.coerceIn(1f, 4f).toDouble())
            if (pan.biasX != 0f) put("bx", pan.biasX.coerceIn(-1f, 1f).toDouble())
          }
        })
      }
      if (imgArr.length() > 0) put("imgs", imgArr)
    }

    val vnIndexByPath = HashMap<String, Int>()
    val allPageVoices = (pg.voiceNotes + pg.bodyBlocks.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote })
      .distinctBy { it.filePath }.take(MAX_VOICE_NOTE_COUNT)
    if (allPageVoices.isNotEmpty()) {
      val vnArr = JSONArray()
      allPageVoices.forEach { vn ->
        val rawAudio = CryptoVaultManager.readMediaBytes(null, vn.filePath) ?: return@forEach
        if (rawAudio.size in 256..MAX_SINGLE_VOICE_BYTES) {
          vnIndexByPath[vn.filePath] = vnArr.length()
          vnArr.put(JSONObject().apply {
            put("id", vn.id)
            put("d", vn.durationMs.coerceAtLeast(1_000L))
            put("ts", vn.createdAt)
            put("b64", Base64.encodeToString(rawAudio, Base64.NO_WRAP))
          })
        }
      }
      if (vnArr.length() > 0) put("vn", vnArr)
    }

    if (pg.codeBlocks.isNotEmpty()) {
      put("cb", JSONArray().apply {
        pg.codeBlocks.forEach { cb -> if (cb.text.isNotBlank()) put(JSONObject().put("id", cb.id).put("t", cb.text)) }
      })
    }

    val scIndexById = HashMap<Long, Int>()
    val allPageSc = (pg.scratchCards + pg.bodyBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard })
      .distinctBy { it.id }
    if (allPageSc.isNotEmpty()) {
      val scArr = JSONArray()
      allPageSc.forEach { sc ->
        if (!sc.hasContent()) return@forEach
        scIndexById[sc.id] = scArr.length()
        scArr.put(JSONObject().apply {
          put("id", sc.id)
          put("ct", sc.contentType.ifBlank { "text" })
          if (sc.secretText.isNotBlank()) put("t", sc.secretText)
          put("r", if (sc.timerSeconds > 0) false else sc.isRevealed)
          if (sc.timerSeconds > 0) put("ts", sc.timerSeconds.coerceIn(0, 604_800))
          if (sc.preventScreenshot || sc.timerSeconds > 0) put("ps", true)
          if (sc.contentType == "image" && sc.imagePath.isNotBlank()) {
            compressImageFileToJpeg(sc.imagePath)?.let { put("b64", Base64.encodeToString(it, Base64.NO_WRAP)) }
          }
          if (sc.contentType == "draw" && sc.strokes.isNotEmpty()) put("s", encodeStrokes(sc.strokes))
        })
      }
      if (scArr.length() > 0) put("sc", scArr)
    }

    if (pg.bodyBlocks.isNotEmpty()) {
      val blkArr = JSONArray()
      pg.bodyBlocks.forEach { block ->
        when (block) {
          is NoteBodyBlock.TextBlock -> blkArr.put(JSONObject().apply {
            put("tp", "text"); put("id", block.id); put("t", block.text)
            if (block.richSpans.isNotEmpty()) {
              put("sp", JSONArray().apply {
                block.richSpans.forEach { sp ->
                  if (sp.end > sp.start) put(JSONObject().put("s", sp.start).put("e", sp.end).put("t", sp.style))
                }
              })
            }
            if (block.lineHeadings.isNotEmpty()) {
              put("hd", JSONObject().apply {
                block.lineHeadings.forEach { (l, lv) -> if (lv == 1 || lv == 2) put(l.toString(), lv) }
              })
            }
          })
          is NoteBodyBlock.ImageBlock -> {
            val idx = imgIndexByPath[block.imagePath]
            if (idx != null) {
              blkArr.put(JSONObject().apply {
                put("tp", "image"); put("id", block.id); put("idx", idx); put("h", block.heightDp.coerceIn(120f, 520f).toDouble())
              })
            }
          }
          is NoteBodyBlock.DrawBlock -> blkArr.put(JSONObject().apply {
            put("tp", "draw"); put("id", block.id)
            put("h", block.heightDp.coerceIn(120f, 520f).toDouble())
            put("w", block.widthFraction.coerceIn(0.45f, 1f).toDouble())
            if (block.aspectRatio > 0f) put("ar", block.aspectRatio.toDouble())
            if (block.isFrameless) put("fl", true)
            put("s", encodeStrokes(block.strokes))
          })
          is NoteBodyBlock.VoiceBlock -> {
            val idx = vnIndexByPath[block.voiceNote.filePath]
            if (idx != null) {
              blkArr.put(JSONObject().apply { put("tp", "voice"); put("id", block.id); put("idx", idx) })
            }
          }
          is NoteBodyBlock.CodeBlock -> if (block.codeBlock.text.isNotBlank()) {
            blkArr.put(JSONObject().apply {
              put("tp", "code"); put("id", block.id); put("cid", block.codeBlock.id); put("t", block.codeBlock.text)
            })
          }
          is NoteBodyBlock.ScratchBlock -> {
            val idx = scIndexById[block.scratchCard.id]
            if (idx != null) {
              blkArr.put(JSONObject().apply { put("tp", "scratch"); put("id", block.id); put("idx", idx) })
            }
          }
        }
      }
      if (blkArr.length() > 0) put("blk", blkArr)
    }
  }

  private fun decodePackagePage(context: Context, o: JSONObject, pageIdx: Int): NotePageData {
    val text = o.optString("t", "").take(250_000)
    val richSpans = mutableListOf<RichSpanData>()
    o.optJSONArray("sp")?.let { arr ->
      for (i in 0 until minOf(arr.length(), 2000)) {
        val sp = arr.optJSONObject(i) ?: continue
        val s = sp.optInt("s", 0); val e = sp.optInt("e", 0); val st = sp.optString("t", "")
        if (e > s && st.isNotEmpty()) richSpans.add(RichSpanData(s, e, st))
      }
    }
    val lineHeadings = mutableMapOf<Int, Int>()
    o.optJSONObject("hd")?.let { hObj ->
      val keys = hObj.keys()
      while (keys.hasNext()) {
        val k = keys.next(); val l = k.toIntOrNull(); val lv = hObj.optInt(k, 0)
        if (l != null && (lv == 1 || lv == 2)) lineHeadings[l] = lv
      }
    }
    val ddObj = o.optJSONObject("dd")
    val doodle = if (ddObj != null) {
      DoodleBlockData(
        strokes = decodeStrokes(ddObj.optJSONArray("s")),
        heightDp = ddObj.optDouble("h", 160.0).toFloat().coerceIn(100f, 520f),
        widthFraction = ddObj.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
        isFullPage = ddObj.optBoolean("fp", false),
        aspectRatio = ddObj.optDouble("ar", 0.0).toFloat().coerceIn(0f, 4f),
        isFrameless = ddObj.optBoolean("fl", false)
      )
    } else null
    val overlayStrokes = decodeStrokes(o.optJSONArray("ov"))

    val imgs = mutableListOf<String>()
    val fitModes = mutableSetOf<String>()
    val cropBiases = mutableMapOf<String, Float>()
    val pans = mutableMapOf<String, ImagePanData>()
    o.optJSONArray("imgs")?.let { arr ->
      val destDir = File(context.filesDir, "note_images").apply { if (!exists()) mkdirs() }
      val ts = System.currentTimeMillis()
      for (i in 0 until minOf(arr.length(), MAX_IMAGE_COUNT)) {
        val imgObj = arr.optJSONObject(i) ?: continue
        val b64 = imgObj.optString("b64", "")
        if (b64.isBlank()) continue
        val imgBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
        if (imgBytes.isEmpty() || imgBytes.size > MAX_SINGLE_IMAGE_DECODED_BYTES) continue
        if (!isSafeImageBytes(imgBytes)) throw IllegalArgumentException(UNSAFE_ERROR)
        val ext = detectSafeImageExtension(imgBytes)
        val outFile = File(destDir, "veil_pg${pageIdx}_${ts}_${i}_${UUID.randomUUID().toString().take(5)}.$ext")
        FileOutputStream(outFile).use { it.write(imgBytes) }
        val path = outFile.absolutePath
        imgs.add(path)
        if (imgObj.optBoolean("fit", false)) fitModes.add(path)
        if (imgObj.has("bias")) cropBiases[path] = imgObj.optDouble("bias", 0.0).toFloat().coerceIn(-1f, 1f)
        if (imgObj.has("px") || imgObj.has("py") || imgObj.has("ps") || imgObj.has("bx")) {
          pans[path] = ImagePanData(
            panOffsetX = imgObj.optDouble("px", 0.0).toFloat().coerceIn(-2f, 2f),
            panOffsetY = imgObj.optDouble("py", 0.0).toFloat().coerceIn(-2f, 2f),
            panScale = imgObj.optDouble("ps", 1.0).toFloat().coerceIn(1f, 4f),
            biasX = imgObj.optDouble("bx", 0.0).toFloat().coerceIn(-1f, 1f)
          )
        }
      }
    }

    val voices = mutableListOf<VoiceNoteData>()
    o.optJSONArray("vn")?.let { arr ->
      val voiceDir = File(context.filesDir, "note_voice").apply { if (!exists()) mkdirs() }
      val ts = System.currentTimeMillis()
      for (i in 0 until minOf(arr.length(), MAX_VOICE_NOTE_COUNT)) {
        val vObj = arr.optJSONObject(i) ?: continue
        val b64 = vObj.optString("b64", "")
        if (b64.isBlank()) continue
        val vBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
        if (vBytes.size < 256 || vBytes.size > MAX_SINGLE_VOICE_BYTES) continue
        rejectDangerousSignatures(vBytes)
        val outFile = File(voiceDir, "veil_pgv${pageIdx}_${ts}_${i}_${UUID.randomUUID().toString().take(5)}.m4a")
        FileOutputStream(outFile).use { it.write(vBytes) }
        voices.add(
          VoiceNoteData(
            id = vObj.optLong("id", ts + i),
            filePath = outFile.absolutePath,
            durationMs = vObj.optLong("d", 1_000L).coerceAtLeast(1_000L),
            createdAt = vObj.optLong("ts", ts)
          )
        )
      }
    }

    val cbs = mutableListOf<CodeBlockData>()
    o.optJSONArray("cb")?.let { arr ->
      for (i in 0 until minOf(arr.length(), 100)) {
        val co = arr.optJSONObject(i) ?: continue
        val ct = co.optString("t", "")
        if (ct.isNotBlank()) cbs.add(CodeBlockData(id = co.optLong("id", i + 1L), text = ct))
      }
    }

    val scs = mutableListOf<ScratchCardData>()
    o.optJSONArray("sc")?.let { arr ->
      val scImgDir = File(context.filesDir, "note_images").apply { if (!exists()) mkdirs() }
      val tsNow = System.currentTimeMillis()
      for (i in 0 until minOf(arr.length(), 40)) {
        val so = arr.optJSONObject(i) ?: continue
        val ct = so.optString("ct", "text").ifBlank { "text" }
        val t = so.optString("t", "").take(2_000)
        val timerSec = so.optInt("ts", 0).coerceIn(0, 604_800)
        val scPs = so.optBoolean("ps", false) || timerSec > 0
        val strokes = decodeStrokes(so.optJSONArray("s"))
        var restoredImg = ""
        if (ct == "image") {
          val b64 = so.optString("b64", "")
          if (b64.isNotBlank()) {
            val imgBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
            if (imgBytes != null && imgBytes.isNotEmpty() && imgBytes.size <= MAX_SINGLE_IMAGE_DECODED_BYTES) {
              if (!isSafeImageBytes(imgBytes)) throw IllegalArgumentException(UNSAFE_ERROR)
              val ext = detectSafeImageExtension(imgBytes)
              val outFile = File(scImgDir, "veil_pgsc${pageIdx}_${tsNow}_${i}_${UUID.randomUUID().toString().take(5)}.$ext")
              FileOutputStream(outFile).use { it.write(imgBytes) }
              restoredImg = outFile.absolutePath
            }
          }
        }
        val card = ScratchCardData(
          id = so.optLong("id", (i + 1).toLong()),
          secretText = t,
          isRevealed = if (timerSec > 0) false else so.optBoolean("r", false),
          contentType = ct,
          imagePath = restoredImg,
          strokes = strokes,
          timerSeconds = timerSec,
          preventScreenshot = scPs
        )
        if (card.hasContent()) scs.add(card)
      }
    }

    val bodyBlocks = mutableListOf<NoteBodyBlock>()
    o.optJSONArray("blk")?.let { arr ->
      for (i in 0 until minOf(arr.length(), 1000)) {
        val b = arr.optJSONObject(i) ?: continue
        val bid = b.optLong("id", (pageIdx * 1000L) + i + 1L)
        when (b.optString("tp", "")) {
          "text" -> {
            val bSpans = mutableListOf<RichSpanData>()
            b.optJSONArray("sp")?.let { sArr ->
              for (si in 0 until minOf(sArr.length(), 2000)) {
                val so = sArr.optJSONObject(si) ?: continue
                val s = so.optInt("s", 0); val e = so.optInt("e", 0); val st = so.optString("t", "")
                if (e > s && st.isNotEmpty()) bSpans.add(RichSpanData(s, e, st))
              }
            }
            val bHeadings = mutableMapOf<Int, Int>()
            b.optJSONObject("hd")?.let { hObj ->
              val keys = hObj.keys()
              while (keys.hasNext()) {
                val k = keys.next(); val l = k.toIntOrNull(); val lv = hObj.optInt(k, 0)
                if (l != null && (lv == 1 || lv == 2)) bHeadings[l] = lv
              }
            }
            bodyBlocks.add(NoteBodyBlock.TextBlock(id = bid, text = b.optString("t", ""), richSpans = bSpans, lineHeadings = bHeadings))
          }
          "image" -> {
            val idx = b.optInt("idx", -1)
            val path = imgs.getOrNull(idx)
            if (!path.isNullOrBlank()) {
              bodyBlocks.add(NoteBodyBlock.ImageBlock(id = bid, imagePath = path, heightDp = b.optDouble("h", 190.0).toFloat().coerceIn(120f, 520f)))
            }
          }
          "draw" -> bodyBlocks.add(
            NoteBodyBlock.DrawBlock(
              id = bid,
              strokes = decodeStrokes(b.optJSONArray("s")),
              heightDp = b.optDouble("h", 180.0).toFloat().coerceIn(120f, 520f),
              widthFraction = b.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
              aspectRatio = b.optDouble("ar", 0.0).toFloat().coerceIn(0f, 4f),
              isFrameless = b.optBoolean("fl", false)
            )
          )
          "voice" -> {
            val vn = voices.getOrNull(b.optInt("idx", -1))
            if (vn != null) bodyBlocks.add(NoteBodyBlock.VoiceBlock(id = bid, voiceNote = vn))
          }
          "code" -> {
            val ct = b.optString("t", "")
            if (ct.isNotBlank()) bodyBlocks.add(NoteBodyBlock.CodeBlock(id = bid, codeBlock = CodeBlockData(id = b.optLong("cid", bid), text = ct)))
          }
          "scratch" -> {
            val sc = scs.getOrNull(b.optInt("idx", -1))
            if (sc != null) bodyBlocks.add(NoteBodyBlock.ScratchBlock(id = bid, scratchCard = sc))
          }
        }
      }
    }

    return NotePageData(
      id = o.optLong("id", (pageIdx + 1).toLong()),
      text = text,
      richSpans = richSpans,
      lineHeadings = lineHeadings,
      bodyBlocks = bodyBlocks,
      overlayStrokes = overlayStrokes,
      doodle = doodle,
      images = imgs,
      imageFitModes = fitModes,
      imageCropBiases = cropBiases,
      imagePans = pans,
      codeBlocks = cbs,
      scratchCards = scs,
      voiceNotes = voices
    )
  }
}
