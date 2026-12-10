package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.roundToInt

object NoteImageHelper {

  private const val STANDARD_MAX_EDGE = 1440
  private const val STANDARD_JPEG_QUALITY = 82
  private const val HD_MAX_EDGE = 2160
  private const val HD_JPEG_QUALITY = 88

  private fun imagesDir(context: Context): File {
    return File(context.filesDir, "note_images").apply {
      if (!exists()) mkdirs()
    }
  }

  fun getFileProviderUri(context: Context, file: File): Uri {
    return FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file
    )
  }

  fun createCameraImageFile(context: Context): Pair<File, Uri> {
    val file = File(imagesDir(context), "cam_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
    val uri = getFileProviderUri(context, file)
    return file to uri
  }

  suspend fun copyUriToInternalStorage(
    context: Context,
    sourceUri: Uri,
    isHd: Boolean = false
  ): String? = withContext(Dispatchers.IO) {
    val dir = imagesDir(context)
    val stamp = System.currentTimeMillis()
    val suffix = UUID.randomUUID().toString().take(6)
    val tempFile = File(dir, "tmp_${stamp}_$suffix.bin")
    val destFile = File(dir, "img_${stamp}_$suffix.jpg")
    runCatching {
      context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(tempFile).use { output ->
          input.copyTo(output)
        }
      } ?: return@withContext null

      if (!tempFile.exists() || tempFile.length() <= 0L) {
        tempFile.delete()
        return@withContext null
      }

      val maxEdge = if (isHd) HD_MAX_EDGE else STANDARD_MAX_EDGE
      val quality = if (isHd) HD_JPEG_QUALITY else STANDARD_JPEG_QUALITY
      val compressedOk = compressFileInBackground(tempFile, destFile, maxEdge, quality)
      if (compressedOk && destFile.exists() && destFile.length() > 0L) {
        tempFile.delete()
        destFile.absolutePath
      } else {
        if (tempFile.renameTo(destFile) && destFile.exists()) {
          destFile.absolutePath
        } else {
          tempFile.delete()
          null
        }
      }
    }.getOrElse {
      tempFile.delete()
      null
    }
  }

  suspend fun compressCameraImageFile(
    rawCameraFile: File,
    isHd: Boolean = false
  ): String? = withContext(Dispatchers.IO) {
    if (!rawCameraFile.exists() || rawCameraFile.length() <= 0L) return@withContext null
    val parent = rawCameraFile.parentFile ?: return@withContext rawCameraFile.absolutePath
    val destFile = File(parent, "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
    val maxEdge = if (isHd) HD_MAX_EDGE else STANDARD_MAX_EDGE
    val quality = if (isHd) HD_JPEG_QUALITY else STANDARD_JPEG_QUALITY
    return@withContext runCatching {
      val compressedOk = compressFileInBackground(rawCameraFile, destFile, maxEdge, quality)
      if (compressedOk && destFile.exists() && destFile.length() > 0L) {
        rawCameraFile.delete()
        destFile.absolutePath
      } else {
        destFile.delete()
        rawCameraFile.absolutePath
      }
    }.getOrElse {
      destFile.delete()
      rawCameraFile.absolutePath
    }
  }

  private fun compressFileInBackground(
    sourceFile: File,
    destFile: File,
    maxEdgePx: Int,
    jpegQuality: Int
  ): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
    val srcW = bounds.outWidth
    val srcH = bounds.outHeight
    if (srcW <= 0 || srcH <= 0) return false

    var sampleSize = 1
    while (maxOf(srcW / sampleSize, srcH / sampleSize) > maxEdgePx * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return false

    try {
      val exifOrientation = runCatching {
        ExifInterface(sourceFile.absolutePath)
          .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
      }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

      val matrix = exifMatrixForOrientation(exifOrientation)
      if (!matrix.isIdentity) {
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) {
          bitmap.recycle()
          bitmap = transformed
        }
      }

      val curMax = maxOf(bitmap.width, bitmap.height)
      if (curMax > maxEdgePx) {
        val scale = maxEdgePx.toFloat() / curMax.toFloat()
        val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) {
          bitmap.recycle()
          bitmap = scaled
        }
      }

      FileOutputStream(destFile).use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)) {
          return false
        }
        out.flush()
      }
      return destFile.exists() && destFile.length() > 0L
    } finally {
      if (!bitmap.isRecycled) {
        bitmap.recycle()
      }
    }
  }

  private fun exifMatrixForOrientation(orientation: Int): Matrix {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.postRotate(90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.postRotate(270f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
    }
    return matrix
  }

  fun deleteImageFile(path: String) {
    runCatching {
      val f = File(path)
      if (f.exists()) f.delete()
    }
  }

  data class DetectedOcrLine(
    val id: Int,
    val text: String,
    val normalizedBox: RectF
  )

  data class OcrImageResult(
    val fullText: String,
    val imageWidth: Int,
    val imageHeight: Int,
    val lines: List<DetectedOcrLine>
  )

  suspend fun extractOcrLinesFromImage(context: Context, imagePath: String): Result<OcrImageResult> =
    withContext(Dispatchers.Default) {
      runCatching {
        val file = File(imagePath)
        require(file.exists()) { "Image file not found" }
        val inputImage = InputImage.fromFilePath(context, Uri.fromFile(file))
        val rotated = inputImage.rotationDegrees == 90 || inputImage.rotationDegrees == 270
        val uprightW = (if (rotated) inputImage.height else inputImage.width).coerceAtLeast(1)
        val uprightH = (if (rotated) inputImage.width else inputImage.height).coerceAtLeast(1)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
          suspendCancellableCoroutine<OcrImageResult> { cont ->
            recognizer.process(inputImage)
              .addOnSuccessListener { visionText ->
                if (cont.isActive) {
                  var nextId = 0
                  val detectedLines = mutableListOf<DetectedOcrLine>()
                  visionText.textBlocks.forEach { block ->
                    block.lines.forEach { line ->
                      val clean = line.text.trim()
                      val box = line.boundingBox
                      if (clean.isNotEmpty() && box != null) {
                        val norm = RectF(
                          (box.left.toFloat() / uprightW.toFloat()).coerceIn(0f, 1f),
                          (box.top.toFloat() / uprightH.toFloat()).coerceIn(0f, 1f),
                          (box.right.toFloat() / uprightW.toFloat()).coerceIn(0f, 1f),
                          (box.bottom.toFloat() / uprightH.toFloat()).coerceIn(0f, 1f)
                        )
                        if (norm.width() > 0f && norm.height() > 0f) {
                          detectedLines.add(
                            DetectedOcrLine(
                              id = nextId++,
                              text = clean,
                              normalizedBox = norm
                            )
                          )
                        }
                      }
                    }
                  }
                  cont.resume(
                    OcrImageResult(
                      fullText = visionText.text.trim(),
                      imageWidth = uprightW,
                      imageHeight = uprightH,
                      lines = detectedLines
                    )
                  )
                }
              }
              .addOnFailureListener { e ->
                if (cont.isActive) {
                  cont.resumeWith(Result.failure(e))
                }
              }
          }
        } finally {
          recognizer.close()
        }
      }
    }

  suspend fun extractTextFromImage(context: Context, imagePath: String): Result<String> =
    extractOcrLinesFromImage(context, imagePath).map { it.fullText }

  fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun copyImageToClipboard(context: Context, imagePath: String): Boolean {
    return runCatching {
      val file = File(imagePath)
      if (!file.exists()) return false
      val uri = getFileProviderUri(context, file)
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
      val clip = ClipData.newUri(context.contentResolver, "Note Image", uri)
      cm.setPrimaryClip(clip)
      true
    }.getOrDefault(false)
  }

  fun shareImage(context: Context, imagePath: String) {
    runCatching {
      val file = File(imagePath)
      if (!file.exists()) return
      val uri = getFileProviderUri(context, file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share image"))
    }
  }

  fun formatNotePlainText(
    title: String,
    content: String,
    checklist: List<ChecklistItemData>
  ): String = buildString {
    if (title.isNotBlank()) {
      appendLine(title.trim())
    }
    if (content.isNotBlank()) {
      if (isNotEmpty()) appendLine()
      appendLine(content.trim())
    }
    val nonEmptyChecks = checklist.filter { it.text.isNotBlank() }
    if (nonEmptyChecks.isNotEmpty()) {
      if (isNotEmpty()) appendLine()
      nonEmptyChecks.forEach { item ->
        appendLine("${if (item.checked) "☑" else "☐"} ${item.text.trim()}")
      }
    }
  }.trim()

  fun formatNotesPlainText(notes: List<NoteEntity>): String {
    return notes.mapNotNull { note ->
      val extras = NoteExtrasCodec.decode(note.checklistJson)
      val formatted = formatNotePlainText(note.title, note.content, extras.checklist)
      formatted.ifBlank { null }
    }.joinToString("\n\n---\n\n")
  }

  fun shareNote(
    context: Context,
    title: String,
    bodyText: String,
    imagePaths: List<String> = emptyList()
  ) {
    runCatching {
      val validUris = ArrayList<Uri>()
      imagePaths.forEach { p ->
        val f = File(p)
        if (f.exists()) validUris.add(getFileProviderUri(context, f))
      }

      val intent = when {
        validUris.isEmpty() -> Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
          putExtra(Intent.EXTRA_TEXT, bodyText)
        }
        validUris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
          type = "*/*"
          if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
          if (bodyText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, bodyText)
          putExtra(Intent.EXTRA_STREAM, validUris.first())
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        else -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
          type = "*/*"
          if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
          if (bodyText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, bodyText)
          putParcelableArrayListExtra(Intent.EXTRA_STREAM, validUris)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      }
      context.startActivity(Intent.createChooser(intent, "Send note"))
    }
  }
}
