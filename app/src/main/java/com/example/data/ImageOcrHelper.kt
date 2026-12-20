package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.media.ExifInterface
import com.example.backup.CryptoVaultManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Dedicated offline ML Kit OCR helper that decodes images into an upright,
 * EXIF-corrected ARGB_8888 Bitmap and runs TextRecognition via InputImage.fromBitmap(bitmap, 0).
 * This avoids empty/blank OCR failures caused by raw EXIF orientation or URI/file decoding quirks.
 */
object ImageOcrHelper {

  private const val MAX_OCR_EDGE_PX = 2048

  suspend fun extractOcrLinesFromFile(imagePath: String): Result<NoteImageHelper.OcrImageResult> =
    withContext(Dispatchers.Default) {
      runCatching {
        val file = File(CryptoVaultManager.resolveReadablePath(imagePath))
        require(file.exists() && file.length() > 0L) { "Image file not found" }

        val uprightBitmap = decodeUprightBitmap(file, MAX_OCR_EDGE_PX)
          ?: error("Could not decode image for text recognition")

        try {
          val w = uprightBitmap.width.coerceAtLeast(1)
          val h = uprightBitmap.height.coerceAtLeast(1)
          val inputImage = InputImage.fromBitmap(uprightBitmap, 0)
          val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
          try {
            suspendCancellableCoroutine { cont ->
              recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                  if (cont.isActive) {
                    var nextId = 0
                    val detectedLines = mutableListOf<NoteImageHelper.DetectedOcrLine>()
                    visionText.textBlocks.forEach { block ->
                      block.lines.forEach { line ->
                        val clean = line.text.trim()
                        val box = line.boundingBox
                        if (clean.isNotEmpty() && box != null) {
                          val norm = RectF(
                            (box.left.toFloat() / w.toFloat()).coerceIn(0f, 1f),
                            (box.top.toFloat() / h.toFloat()).coerceIn(0f, 1f),
                            (box.right.toFloat() / w.toFloat()).coerceIn(0f, 1f),
                            (box.bottom.toFloat() / h.toFloat()).coerceIn(0f, 1f)
                          )
                          if (norm.width() > 0f && norm.height() > 0f) {
                            detectedLines.add(
                              NoteImageHelper.DetectedOcrLine(
                                id = nextId++,
                                text = clean,
                                normalizedBox = norm
                              )
                            )
                          }
                        }
                      }
                    }
                    val fullText = visionText.text.trim().ifBlank {
                      detectedLines.joinToString("\n") { it.text }.trim()
                    }
                    cont.resume(
                      NoteImageHelper.OcrImageResult(
                        fullText = fullText,
                        imageWidth = w,
                        imageHeight = h,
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
        } finally {
          if (!uprightBitmap.isRecycled) {
            uprightBitmap.recycle()
          }
        }
      }
    }

  suspend fun extractTextFromFile(imagePath: String): Result<String> =
    extractOcrLinesFromFile(imagePath).map { it.fullText }

  private fun decodeUprightBitmap(file: File, maxEdgePx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val srcW = bounds.outWidth
    val srcH = bounds.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    while (maxOf(srcW / sampleSize, srcH / sampleSize) > maxEdgePx * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

    val exifOrientation = runCatching {
      ExifInterface(file.absolutePath)
        .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val matrix = exifMatrix(exifOrientation)
    if (!matrix.isIdentity) {
      val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
      if (rotated !== bitmap) {
        bitmap.recycle()
        bitmap = rotated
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
    return bitmap
  }

  private fun exifMatrix(orientation: Int): Matrix {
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
}
