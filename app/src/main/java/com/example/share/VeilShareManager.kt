package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.ChecklistItemData
import com.example.data.CodeBlockData
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.SavedLinkData
import com.example.data.SocialLinksConfig
import com.example.data.isEffectiveLinkCard
import com.example.data.toSavedLinkData
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.InvertedLuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.Inflater

sealed class QrEncodeResult {
  data class Ready(
    val payload: String,
    val rawCharCount: Int,
    val isPlainCameraText: Boolean = false,
    val isTeaserMode: Boolean = false
  ) : QrEncodeResult()

  data class TooLarge(val rawCharCount: Int) : QrEncodeResult()
}

object VeilShareManager {
  const val QR_PREFIX = "VEIL1:"
  private const val SHORT_QR_SIGNATURE = "\n\n— Shared via Veil Notes\nOffline-first • Encrypted Stealth Vault"
  private const val MAX_QR_ENCODED_CHARS = 2950
  private const val MAX_INFLATED_BYTES = 256 * 1024
  private const val SHORT_PLAIN_QR_LIMIT = 200
  private const val TEASER_BODY_LIMIT = 150
  private const val MAX_GALLERY_DECODE_DIM = 1024
  private const val GALLERY_QUIET_ZONE_PX = 24

  fun isShortPlainNote(note: NoteEntity): Boolean {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    return !extras.isBiometricLocked &&
      !note.isHidden &&
      !extras.isChecklistMode &&
      extras.checklist.isEmpty() &&
      extras.doodle == null &&
      extras.overlayStrokes.isEmpty() &&
      extras.images.isEmpty() &&
      extras.codeBlocks.isEmpty() &&
      !note.isEffectiveLinkCard(extras) &&
      (note.title.length + note.content.length) <= SHORT_PLAIN_QR_LIMIT
  }

  fun encodeTeaserForQr(note: NoteEntity, downloadUrl: String): QrEncodeResult {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val safeUrl = downloadUrl.ifBlank { "${SocialLinksConfig.DEFAULT_GITHUB_REPO}/releases/latest" }
    val isLocked = note.isHidden || extras.isBiometricLocked
    val rawCount = note.title.length + note.content.length

    val payload = if (isLocked) {
      buildString {
        append("🔒 ")
        append(note.title.ifBlank { "Private Veil Note" }.take(60))
        append("\n\nShared privately with Veil Notes — offline notes, Stealth Vault & encrypted backups.")
        append("\nGet Veil: ")
        append(safeUrl)
      }
    } else {
      val snippetSource = buildString {
        if (note.content.isNotBlank()) append(note.content.trim())
        if (extras.checklist.isNotEmpty()) {
          if (isNotEmpty()) append("\n")
          append(extras.checklist.take(4).joinToString(" • ") {
            "${if (it.checked) "☑" else "☐"} ${it.text.trim()}"
          })
        }
        val linkUrl = note.cleanUrl.ifBlank { extras.savedLink?.cleanUrl.orEmpty() }
        if (linkUrl.isNotBlank()) {
          if (isNotEmpty()) append("\n")
          append(linkUrl)
        }
      }.trim()

      val teaser = if (snippetSource.length > TEASER_BODY_LIMIT) {
        snippetSource.take(TEASER_BODY_LIMIT).trimEnd() + "..."
      } else {
        snippetSource
      }

      buildString {
        if (note.title.isNotBlank()) {
          append(note.title.trim().take(80))
          if (teaser.isNotEmpty()) append("\n\n")
        }
        if (teaser.isNotEmpty()) append(teaser)
        append("\n\nVeil Notes — offline notes, checklists, sketches & encrypted backups.")
        append("\nGet Veil: ")
        append(safeUrl)
      }
    }

    return QrEncodeResult.Ready(
      payload = payload,
      rawCharCount = rawCount,
      isPlainCameraText = false,
      isTeaserMode = true
    )
  }

  fun encodeNoteForQr(note: NoteEntity, preferFullVeilFormat: Boolean = true, downloadUrl: String = ""): QrEncodeResult {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val rawCount = note.title.length + note.content.length

    if (isShortPlainNote(note)) {
      val body = buildString {
        if (note.title.isNotBlank()) {
          append(note.title.trim())
          if (note.content.isNotBlank()) append("\n\n")
        }
        if (note.content.isNotBlank()) append(note.content.trim())
      }.ifBlank { "(Empty note)" }
      return QrEncodeResult.Ready(
        payload = body + SHORT_QR_SIGNATURE,
        rawCharCount = rawCount,
        isPlainCameraText = true,
        isTeaserMode = false
      )
    }

    if (!preferFullVeilFormat) {
      return encodeTeaserForQr(note, downloadUrl)
    }

    val compactJson = buildCompactNoteJson(note, extras)
    val compressed = gzipBytes(compactJson.toByteArray(Charsets.UTF_8))
    val encoded = QR_PREFIX + Base64.encodeToString(compressed, Base64.NO_WRAP)
    return if (encoded.length <= MAX_QR_ENCODED_CHARS) {
      QrEncodeResult.Ready(payload = encoded, rawCharCount = rawCount)
    } else {
      QrEncodeResult.TooLarge(rawCharCount = rawCount)
    }
  }

  fun generateQrBitmap(payload: String, sizePx: Int = 640): Bitmap? {
    return runCatching {
      val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
        EncodeHintType.MARGIN to 1
      )
      val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
      val w = matrix.width
      val h = matrix.height
      val pixels = IntArray(w * h)
      for (y in 0 until h) {
        val rowOffset = y * w
        for (x in 0 until w) {
          pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
        }
      }
      Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, w, 0, 0, w, h)
      }
    }.getOrNull()
  }

  fun decodeQrPayload(rawValue: String): Result<NoteEntity> {
    return runCatching {
      val trimmed = rawValue.trim()
      if (trimmed.startsWith(QR_PREFIX)) {
        val b64 = trimmed.removePrefix(QR_PREFIX)
        val compressed = Base64.decode(b64, Base64.DEFAULT)
        val inflated = inflateBytesSafely(compressed)
        parseCompactNoteJson(String(inflated, Charsets.UTF_8))
      } else if (trimmed.isNotEmpty()) {
        val cleanedText = trimmed
          .removeSuffix(SHORT_QR_SIGNATURE)
          .removeSuffix(SHORT_QR_SIGNATURE.trim())
          .trim()
        val lines = cleanedText.lines()
        val now = System.currentTimeMillis()
        if (lines.size >= 3 && lines[1].isBlank() && lines[0].length <= 80) {
          NoteEntity(
            title = lines[0].trim(),
            content = lines.drop(2).joinToString("\n").trim().take(40_000),
            createdAt = now,
            updatedAt = now
          )
        } else {
          NoteEntity(
            title = if (cleanedText.length <= 60 && !cleanedText.contains("\n")) "" else "Scanned QR Note",
            content = cleanedText.take(40_000),
            createdAt = now,
            updatedAt = now
          )
        }
      } else {
        error("QR code is empty")
      }
    }
  }

  fun decodeQrFromImageUri(context: Context, uri: Uri): Result<String> {
    return runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
      } ?: error("Could not read selected image")
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Invalid image file")

      var sample = 1
      while ((bounds.outWidth / sample) > MAX_GALLERY_DECODE_DIM ||
        (bounds.outHeight / sample) > MAX_GALLERY_DECODE_DIM
      ) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      var decodedBmp = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, opts)
      } ?: error("Could not decode image")

      var borderedBmp: Bitmap? = null
      try {
        // Exact cap to max 1024px if power-of-two inSampleSize left image slightly larger
        val maxDim = maxOf(decodedBmp.width, decodedBmp.height)
        if (maxDim > MAX_GALLERY_DECODE_DIM) {
          val scale = MAX_GALLERY_DECODE_DIM.toFloat() / maxDim.toFloat()
          val scaledW = (decodedBmp.width * scale).toInt().coerceAtLeast(1)
          val scaledH = (decodedBmp.height * scale).toInt().coerceAtLeast(1)
          val scaled = Bitmap.createScaledBitmap(decodedBmp, scaledW, scaledH, true)
          if (scaled != decodedBmp) {
            decodedBmp.recycle()
            decodedBmp = scaled
          }
        }

        // Add a 24px white quiet-zone border so tight-cropped & dark-mode screenshots decode cleanly
        val pad = GALLERY_QUIET_ZONE_PX
        val bw = decodedBmp.width + pad * 2
        val bh = decodedBmp.height + pad * 2
        borderedBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { canvasBmp ->
          val canvas = Canvas(canvasBmp)
          canvas.drawColor(Color.WHITE)
          canvas.drawBitmap(decodedBmp, pad.toFloat(), pad.toFloat(), null)
        }

        val pixels = IntArray(bw * bh)
        borderedBmp.getPixels(pixels, 0, bw, 0, 0, bw, bh)
        val standardSource = RGBLuminanceSource(bw, bh, pixels)
        val invertedSource = InvertedLuminanceSource(standardSource)
        val hints = mapOf(
          DecodeHintType.TRY_HARDER to true,
          DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
          DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        val reader = MultiFormatReader()
        val candidates = listOf(
          BinaryBitmap(HybridBinarizer(standardSource)),
          BinaryBitmap(GlobalHistogramBinarizer(standardSource)),
          BinaryBitmap(HybridBinarizer(invertedSource)),
          BinaryBitmap(GlobalHistogramBinarizer(invertedSource))
        )
        var text = ""
        for (candidate in candidates) {
          reader.reset()
          val attempt = runCatching { reader.decode(candidate, hints) }.getOrNull()
          val raw = attempt?.text?.trim().orEmpty()
          if (raw.isNotEmpty()) {
            text = raw
            break
          }
        }
        if (text.isEmpty()) error("No QR code found in selected image")
        text
      } finally {
        if (!decodedBmp.isRecycled) decodedBmp.recycle()
        if (borderedBmp != null && !borderedBmp.isRecycled) borderedBmp.recycle()
      }
    }
  }

  fun scanQrCode(
    context: Context,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
  ) {
    runCatching {
      val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
      val scanner = GmsBarcodeScanning.getClient(context, options)
      scanner.startScan()
        .addOnSuccessListener { barcode ->
          val value = barcode.rawValue.orEmpty()
          if (value.isNotBlank()) onSuccess(value) else onError("No readable data in QR code")
        }
        .addOnCanceledListener {
          // User canceled scanning — suppress error toast cleanly
        }
        .addOnFailureListener { err ->
          val isCancelled = (err as? ApiException)?.statusCode == CommonStatusCodes.CANCELED ||
            (err as? MlKitException)?.errorCode == MlKitException.ABORTED ||
            err.message?.contains("cancel", ignoreCase = true) == true
          if (!isCancelled) {
            onError(err.localizedMessage ?: "QR scanner unavailable on this device")
          }
        }
    }.onFailure { err ->
      onError(err.localizedMessage ?: "Could not launch QR scanner")
    }
  }

  fun exportNoteAsVeilFileAndShare(
    context: Context,
    note: NoteEntity,
    viewOnce: Boolean = false
  ): Result<Unit> {
    return runCatching {
      val shareDir = File(context.cacheDir, "shared_veil")
      if (!shareDir.exists()) shareDir.mkdirs()
      val cutoff = System.currentTimeMillis() - 3_600_000L
      shareDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }

      val safeBase = note.title.trim()
        .replace(Regex("[^A-Za-z0-9_\\- ]"), "")
        .replace(Regex("\\s+"), "_")
        .take(36)
        .ifBlank { "veil_note" }
      val outFile = File(shareDir, "${safeBase}_${System.currentTimeMillis() % 10000}.veil")

      val pkgBytes = VeilPackageCodec.encodeNotePackage(note, viewOnce = viewOnce)
      require(pkgBytes.size <= VeilPackageCodec.MAX_VEIL_FILE_BYTES) {
        "Note attachments exceed 16 MB .veil export limit"
      }
      outFile.writeBytes(pkgBytes)

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/octet-stream"
        putExtra(Intent.EXTRA_SUBJECT, note.title.ifBlank { "Veil Note" })
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Export .veil note"))
    }
  }

  fun importNoteFromVeilUri(context: Context, uri: Uri): Result<NoteEntity> {
    return VeilPackageCodec.stageValidatedVeilUriToCache(context, uri).mapCatching { stagedFile ->
      try {
        VeilPackageCodec.decodeAndValidateFile(context, stagedFile)
      } finally {
        runCatching { stagedFile.delete() }
      }
    }
  }

  private fun buildCompactNoteJson(note: NoteEntity, extras: NoteExtrasData): String {
    val savedLink = note.toSavedLinkData(extras)
    val isLocked = note.isHidden || extras.isBiometricLocked
    val obj = JSONObject().apply {
      put("v", 1)
      if (note.title.isNotEmpty()) put("t", note.title)
      if (note.content.isNotEmpty()) put("c", note.content)
      if (note.color != "plain" && note.color.isNotEmpty()) put("col", note.color)
      if (note.labels.isNotEmpty()) put("l", note.labels)
      if (isLocked) put("lkd", true)
      if (extras.checklist.isNotEmpty()) {
        val arr = JSONArray()
        extras.checklist.forEach { item ->
          arr.put(JSONObject().put("t", item.text).put("k", item.checked))
        }
        put("cl", arr)
      }
      if (extras.codeBlocks.isNotEmpty()) {
        val arr = JSONArray()
        extras.codeBlocks.forEach { cb ->
          if (cb.text.isNotBlank()) arr.put(cb.text)
        }
        if (arr.length() > 0) put("cb", arr)
      }
      if (savedLink != null && savedLink.cleanUrl.isNotBlank()) {
        put(
          "lk",
          JSONObject().apply {
            put("u", savedLink.cleanUrl)
            put("p", savedLink.platformId)
            if (savedLink.domain.isNotEmpty()) put("d", savedLink.domain)
            if (savedLink.reason.isNotEmpty()) put("r", savedLink.reason)
            if (savedLink.intentTag.isNotEmpty()) put("i", savedLink.intentTag)
          }
        )
      }
    }
    return obj.toString()
  }

  private fun parseCompactNoteJson(jsonStr: String): NoteEntity {
    val obj = JSONObject(jsonStr)
    val title = obj.optString("t", obj.optString("title", ""))
    val content = obj.optString("c", obj.optString("content", ""))
    val color = obj.optString("col", obj.optString("color", "plain")).ifBlank { "plain" }
    val labels = obj.optString("l", obj.optString("labels", ""))
    val isLocked = obj.optBoolean("lkd", false)

    val checklist = mutableListOf<ChecklistItemData>()
    obj.optJSONArray("cl")?.let { arr ->
      for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        checklist.add(
          ChecklistItemData(
            id = (i + 1).toLong(),
            text = item.optString("t", ""),
            checked = item.optBoolean("k", false)
          )
        )
      }
    }

    val codeBlocks = mutableListOf<CodeBlockData>()
    obj.optJSONArray("cb")?.let { arr ->
      for (i in 0 until arr.length()) {
        val text = arr.optString(i, "")
        if (text.isNotBlank()) {
          codeBlocks.add(CodeBlockData(id = (i + 1).toLong(), text = text))
        }
      }
    }

    val lkObj = obj.optJSONObject("lk")
    val savedLink = if (lkObj != null && lkObj.optString("u", "").isNotBlank()) {
      SavedLinkData(
        cleanUrl = lkObj.optString("u", ""),
        domain = lkObj.optString("d", ""),
        platformId = lkObj.optString("p", "web"),
        reason = lkObj.optString("r", ""),
        intentTag = lkObj.optString("i", "")
      )
    } else null

    val extras = NoteExtrasData(
      isChecklistMode = checklist.isNotEmpty(),
      checklist = checklist,
      codeBlocks = codeBlocks,
      isBiometricLocked = isLocked,
      savedLink = savedLink
    )
    val now = System.currentTimeMillis()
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

  private fun gzipBytes(input: ByteArray): ByteArray {
    val out = ByteArrayOutputStream(input.size)
    GZIPOutputStream(out).use { gz ->
      gz.write(input)
    }
    return out.toByteArray()
  }

  private fun inflateBytesSafely(input: ByteArray): ByteArray {
    val isGzip = input.size >= 2 && input[0] == 0x1F.toByte() && input[1] == 0x8B.toByte()
    if (isGzip) {
      val out = ByteArrayOutputStream()
      val buf = ByteArray(2048)
      var total = 0
      GZIPInputStream(ByteArrayInputStream(input)).use { gz ->
        while (true) {
          val n = gz.read(buf)
          if (n < 0) break
          total += n
          if (total > MAX_INFLATED_BYTES) error("QR payload exceeds safe size limit")
          out.write(buf, 0, n)
        }
      }
      return out.toByteArray()
    }

    val inflater = Inflater()
    inflater.setInput(input)
    val out = ByteArrayOutputStream()
    val buf = ByteArray(2048)
    var total = 0
    try {
      while (!inflater.finished()) {
        val count = inflater.inflate(buf)
        if (count == 0) {
          if (inflater.needsInput() || inflater.needsDictionary()) break
        }
        total += count
        if (total > MAX_INFLATED_BYTES) error("QR payload exceeds safe size limit")
        out.write(buf, 0, count)
      }
    } finally {
      inflater.end()
    }
    return out.toByteArray()
  }
}
