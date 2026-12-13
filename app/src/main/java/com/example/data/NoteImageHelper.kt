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

data class NormalizedCropRect(
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 1f,
  val bottom: Float = 1f
) {
  val isFull: Boolean
    get() = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f
}

object NoteImageHelper {

  private const val STANDARD_MAX_EDGE = 1280
  private const val STANDARD_JPEG_QUALITY = 76
  private const val STANDARD_TARGET_MAX_BYTES = 250L * 1024L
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
    isHd: Boolean = false,
    cropRect: NormalizedCropRect? = null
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
      val targetBytes = if (isHd) Long.MAX_VALUE else STANDARD_TARGET_MAX_BYTES
      val compressedOk = compressFileInBackground(tempFile, destFile, maxEdge, quality, targetBytes, cropRect)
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

  suspend fun cropExistingImageFile(
    context: Context,
    sourcePath: String,
    cropRect: NormalizedCropRect,
    isHd: Boolean = false
  ): String? = withContext(Dispatchers.IO) {
    val srcFile = File(sourcePath)
    if (!srcFile.exists() || srcFile.length() <= 0L) return@withContext null
    val dir = imagesDir(context)
    val destFile = File(dir, "img_crop_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.jpg")
    val maxEdge = if (isHd) HD_MAX_EDGE else STANDARD_MAX_EDGE
    val quality = if (isHd) HD_JPEG_QUALITY else STANDARD_JPEG_QUALITY
    val targetBytes = if (isHd) Long.MAX_VALUE else STANDARD_TARGET_MAX_BYTES
    runCatching {
      val ok = compressFileInBackground(srcFile, destFile, maxEdge, quality, targetBytes, cropRect)
      if (ok && destFile.exists() && destFile.length() > 0L) {
        destFile.absolutePath
      } else {
        destFile.delete()
        null
      }
    }.getOrElse {
      destFile.delete()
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
    val targetBytes = if (isHd) Long.MAX_VALUE else STANDARD_TARGET_MAX_BYTES
    return@withContext runCatching {
      val compressedOk = compressFileInBackground(rawCameraFile, destFile, maxEdge, quality, targetBytes, null)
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
    jpegQuality: Int,
    targetMaxBytes: Long = Long.MAX_VALUE,
    cropRect: NormalizedCropRect? = null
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

      if (cropRect != null && !cropRect.isFull) {
        val cx = (cropRect.left.coerceIn(0f, 0.95f) * bitmap.width).roundToInt().coerceIn(0, bitmap.width - 1)
        val cy = (cropRect.top.coerceIn(0f, 0.95f) * bitmap.height).roundToInt().coerceIn(0, bitmap.height - 1)
        val cw = ((cropRect.right.coerceIn(cropRect.left + 0.05f, 1f) - cropRect.left.coerceIn(0f, 0.95f)) * bitmap.width)
          .roundToInt().coerceIn(1, bitmap.width - cx)
        val ch = ((cropRect.bottom.coerceIn(cropRect.top + 0.05f, 1f) - cropRect.top.coerceIn(0f, 0.95f)) * bitmap.height)
          .roundToInt().coerceIn(1, bitmap.height - cy)
        val cropped = Bitmap.createBitmap(bitmap, cx, cy, cw, ch)
        if (cropped !== bitmap) {
          bitmap.recycle()
          bitmap = cropped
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

      var q = jpegQuality
      while (true) {
        FileOutputStream(destFile).use { out ->
          if (!bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)) {
            return false
          }
          out.flush()
        }
        if (destFile.length() <= targetMaxBytes || q <= 56) break
        q = (q - 8).coerceAtLeast(56)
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
    ImageOcrHelper.extractOcrLinesFromFile(imagePath)

  suspend fun extractTextFromImage(context: Context, imagePath: String): Result<String> =
    ImageOcrHelper.extractTextFromFile(imagePath)

  /**
   * Renders handwriting/drawing strokes onto an offscreen high-contrast Bitmap
   * (width >= 1024px, 48px padding, solid #FFFFFF white background, thick #000000 black strokes >= 8f)
   * and runs offline ML Kit Text Recognition for reliable drawing OCR.
   */
  suspend fun extractTextFromDrawingStrokes(
    context: Context,
    strokes: List<DoodleStrokeData>,
    aspectRatio: Float = 1.5f
  ): Result<OcrImageResult> = withContext(Dispatchers.Default) {
    runCatching {
      val nonEmptyStrokes = strokes.filter { it.points.isNotEmpty() }
      if (nonEmptyStrokes.isEmpty()) {
        return@runCatching OcrImageResult("", 1200, 800, emptyList())
      }
      val safeAspect = aspectRatio.takeIf { it > 0.1f }?.coerceIn(0.42f, 2.4f) ?: 1.5f
      val widthPx = 1200
      val heightPx = (widthPx / safeAspect).roundToInt().coerceIn(760, 2200)
      val padPx = 56f // >= 48px generous margin for ML Kit line detection
      val contentW = (widthPx - padPx * 2f).coerceAtLeast(200f)
      val contentH = (heightPx - padPx * 2f).coerceAtLeast(200f)

      val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
      try {
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          style = android.graphics.Paint.Style.STROKE
          strokeCap = android.graphics.Paint.Cap.ROUND
          strokeJoin = android.graphics.Paint.Join.ROUND
        }

        val hasAbsolute = nonEmptyStrokes.any { it.isAbsoluteDp }
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        if (hasAbsolute) {
          nonEmptyStrokes.forEach { s ->
            s.points.forEach { (x, y) ->
              if (x < minX) minX = x
              if (y < minY) minY = y
              if (x > maxX) maxX = x
              if (y > maxY) maxY = y
            }
          }
        }
        val spanX = (maxX - minX).coerceAtLeast(80f)
        val spanY = (maxY - minY).coerceAtLeast(60f)

        nonEmptyStrokes.forEach { s ->
          val isEraser = s.colorIndex < 0
          paint.color = if (isEraser) android.graphics.Color.WHITE else android.graphics.Color.BLACK
          paint.alpha = 255
          val scaledStroke = s.widthDp * density * (contentW / 1080f)
          paint.strokeWidth = if (isEraser) scaledStroke.coerceAtLeast(14f) else scaledStroke.coerceAtLeast(10f)

          fun ptX(x: Float): Float = if (s.isAbsoluteDp) {
            padPx + ((x - minX) / spanX) * contentW
          } else {
            padPx + x.coerceIn(0f, 1f) * contentW
          }
          fun ptY(y: Float): Float = if (s.isAbsoluteDp) {
            padPx + ((y - minY) / spanY) * contentH
          } else {
            padPx + y.coerceIn(0f, 1f) * contentH
          }

          if (s.points.size == 1) {
            val p = s.points.first()
            paint.style = android.graphics.Paint.Style.FILL
            canvas.drawCircle(ptX(p.first), ptY(p.second), paint.strokeWidth / 2f, paint)
            paint.style = android.graphics.Paint.Style.STROKE
          } else {
            val path = android.graphics.Path()
            val x0 = ptX(s.points[0].first)
            val y0 = ptY(s.points[0].second)
            path.moveTo(x0, y0)
            if (s.points.size == 2) {
              path.lineTo(ptX(s.points[1].first), ptY(s.points[1].second))
            } else {
              var prevX = x0
              var prevY = y0
              for (i in 1 until s.points.size - 1) {
                val cx = ptX(s.points[i].first)
                val cy = ptY(s.points[i].second)
                val midX = (prevX + cx) / 2f
                val midY = (prevY + cy) / 2f
                if (i == 1) path.lineTo(midX, midY) else path.quadTo(prevX, prevY, midX, midY)
                prevX = cx
                prevY = cy
              }
              path.quadTo(prevX, prevY, ptX(s.points.last().first), ptY(s.points.last().second))
            }
            canvas.drawPath(path, paint)
          }
        }

        val inputImage = InputImage.fromBitmap(bitmap, 0)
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
                          (box.left.toFloat() / widthPx.toFloat()).coerceIn(0f, 1f),
                          (box.top.toFloat() / heightPx.toFloat()).coerceIn(0f, 1f),
                          (box.right.toFloat() / widthPx.toFloat()).coerceIn(0f, 1f),
                          (box.bottom.toFloat() / heightPx.toFloat()).coerceIn(0f, 1f)
                        )
                        if (norm.width() > 0f && norm.height() > 0f) {
                          detectedLines.add(DetectedOcrLine(nextId++, clean, norm))
                        }
                      }
                    }
                  }
                  cont.resume(
                    OcrImageResult(
                      fullText = visionText.text.trim(),
                      imageWidth = widthPx,
                      imageHeight = heightPx,
                      lines = detectedLines
                    )
                  )
                }
              }
              .addOnFailureListener { e ->
                if (cont.isActive) cont.resumeWith(Result.failure(e))
              }
          }
        } finally {
          recognizer.close()
        }
      } finally {
        if (!bitmap.isRecycled) bitmap.recycle()
      }
    }
  }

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

  /**
   * Renders a list of normalized/dp DoodleStrokeData strokes into a clean temporary PNG file
   * inside cacheDir so drawings can be inspected in FullScreenImageViewer, OCR'd, or shared.
   */
  suspend fun renderStrokesToTempBitmapFile(
    context: Context,
    strokes: List<DoodleStrokeData>,
    paletteArgb: List<Int>,
    bgColorArgb: Int,
    widthPx: Int = 1080,
    heightPx: Int = 720
  ): String? = withContext(Dispatchers.IO) {
    runCatching {
      val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
      val strokeLayer = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
      val strokeCanvas = android.graphics.Canvas(strokeLayer)
      val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
      val clearXfer = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
      val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
      }
      strokes.forEach { s ->
        val isEraser = s.colorIndex < 0
        if (isEraser) {
          paint.xfermode = clearXfer
          paint.color = android.graphics.Color.TRANSPARENT
          paint.alpha = 255
        } else {
          paint.xfermode = null
          val baseColor = when {
            s.customColorArgb != 0 -> s.customColorArgb
            else -> paletteArgb.getOrElse(s.colorIndex) { paletteArgb.firstOrNull() ?: android.graphics.Color.BLACK }
          }
          paint.color = baseColor
          paint.alpha = (s.alpha.coerceIn(0.05f, 1f) * 255f).toInt()
        }
        paint.strokeWidth = (s.widthDp * density * (widthPx / 1080f)).coerceAtLeast(3f)

        fun ptX(x: Float): Float = if (s.isAbsoluteDp) x * density else x * widthPx
        fun ptY(y: Float): Float = if (s.isAbsoluteDp) y * density else y * heightPx

        if (s.points.size == 1) {
          val p = s.points.first()
          paint.style = android.graphics.Paint.Style.FILL
          strokeCanvas.drawCircle(ptX(p.first), ptY(p.second), paint.strokeWidth / 2f, paint)
          paint.style = android.graphics.Paint.Style.STROKE
        } else if (s.points.size > 1) {
          val path = android.graphics.Path()
          val x0 = ptX(s.points[0].first)
          val y0 = ptY(s.points[0].second)
          path.moveTo(x0, y0)
          if (s.points.size == 2) {
            path.lineTo(ptX(s.points[1].first), ptY(s.points[1].second))
          } else {
            var prevX = x0
            var prevY = y0
            for (i in 1 until s.points.size - 1) {
              val cx = ptX(s.points[i].first)
              val cy = ptY(s.points[i].second)
              val midX = (prevX + cx) / 2f
              val midY = (prevY + cy) / 2f
              if (i == 1) path.lineTo(midX, midY) else path.quadTo(prevX, prevY, midX, midY)
              prevX = cx
              prevY = cy
            }
            val lx = ptX(s.points.last().first)
            val ly = ptY(s.points.last().second)
            path.quadTo(prevX, prevY, lx, ly)
          }
          strokeCanvas.drawPath(path, paint)
        }
      }

      val canvas = android.graphics.Canvas(bitmap)
      canvas.drawColor(bgColorArgb)
      canvas.drawBitmap(strokeLayer, 0f, 0f, null)
      strokeLayer.recycle()

      val outDir = File(context.cacheDir, "draw_preview").apply { mkdirs() }
      val outFile = File(outDir, "draw_${System.currentTimeMillis()}.png")
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
      }
      bitmap.recycle()
      outFile.absolutePath
    }.getOrNull()
  }

  /**
   * Renders the note's title, body/checklist, and active note background/text colors into a
   * clean rounded PNG card and launches the Android Share Sheet.
   */
  suspend fun shareNoteCardImage(
    context: Context,
    title: String,
    bodyText: String,
    checklist: List<ChecklistItemData>,
    bgColorArgb: Int,
    textColorArgb: Int,
    mutedColorArgb: Int,
    accentColorArgb: Int
  ): Boolean {
    val file = withContext(Dispatchers.IO) {
      runCatching {
        val cardWidth = 1080
        val outerPad = 56
        val innerPad = 68
        val contentWidth = cardWidth - (outerPad + innerPad) * 2

        val titlePaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = textColorArgb
          textSize = 54f
          typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
        }
        val bodyPaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = textColorArgb
          textSize = 38f
          typeface = android.graphics.Typeface.SANS_SERIF
        }
        val footerPaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = mutedColorArgb
          textSize = 28f
          typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
        }

        val combinedBody = buildString {
          if (bodyText.isNotBlank()) append(bodyText.trim())
          val checks = checklist.filter { it.text.isNotBlank() }
          if (checks.isNotEmpty()) {
            if (isNotEmpty()) append("\n\n")
            checks.forEachIndexed { idx, item ->
              if (idx > 0) append("\n")
              append(if (item.checked) "☑ " else "☐ ")
              append(item.text.trim())
            }
          }
        }.take(2400)

        fun buildLayout(text: String, paint: android.text.TextPaint): android.text.StaticLayout {
          return android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
            .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(14f, 1.0f)
            .setIncludePad(false)
            .build()
        }

        val titleLayout = if (title.isNotBlank()) buildLayout(title.trim(), titlePaint) else null
        val bodyLayout = if (combinedBody.isNotBlank()) buildLayout(combinedBody, bodyPaint) else null

        var contentHeight = 0
        if (titleLayout != null) contentHeight += titleLayout.height + 32
        if (bodyLayout != null) contentHeight += bodyLayout.height
        val footerHeight = 76
        val cardHeight = (innerPad * 2 + contentHeight + footerHeight).coerceIn(480, 2600)
        val totalHeight = cardHeight + outerPad * 2

        val bitmap = Bitmap.createBitmap(cardWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)

        // Subtle outer frame backdrop derived from card color
        val isLight = androidx.core.graphics.ColorUtils.calculateLuminance(bgColorArgb) > 0.45
        val outerBackdrop = androidx.core.graphics.ColorUtils.blendARGB(
          bgColorArgb,
          if (isLight) android.graphics.Color.BLACK else android.graphics.Color.WHITE,
          0.08f
        )
        canvas.drawColor(outerBackdrop)

        val cardRect = RectF(
          outerPad.toFloat(),
          outerPad.toFloat(),
          (cardWidth - outerPad).toFloat(),
          (totalHeight - outerPad).toFloat()
        )
        val cardPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = bgColorArgb
          style = android.graphics.Paint.Style.FILL
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = androidx.core.graphics.ColorUtils.setAlphaComponent(textColorArgb, 28)
          style = android.graphics.Paint.Style.STROKE
          strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, borderPaint)

        // Top accent bar
        val accentPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = accentColorArgb
          style = android.graphics.Paint.Style.FILL
        }
        canvas.drawRoundRect(
          RectF(
            (outerPad + innerPad).toFloat(),
            (outerPad + innerPad - 22).toFloat(),
            (outerPad + innerPad + 84).toFloat(),
            (outerPad + innerPad - 12).toFloat()
          ),
          6f, 6f, accentPaint
        )

        var yCursor = (outerPad + innerPad + 8).toFloat()
        val xStart = (outerPad + innerPad).toFloat()

        if (titleLayout != null) {
          canvas.save()
          canvas.translate(xStart, yCursor)
          titleLayout.draw(canvas)
          canvas.restore()
          yCursor += titleLayout.height + 32f
        }

        if (bodyLayout != null) {
          canvas.save()
          canvas.translate(xStart, yCursor)
          canvas.clipRect(0f, 0f, contentWidth.toFloat(), (totalHeight - outerPad - innerPad - footerHeight - yCursor).coerceAtLeast(100f))
          bodyLayout.draw(canvas)
          canvas.restore()
        }

        // Crisp Veil Notes watermark footer
        val footerY = (totalHeight - outerPad - innerPad + 14).toFloat()
        canvas.drawText("Veil Notes", xStart, footerY, footerPaint)

        val outDir = File(context.cacheDir, "share_cards").apply { mkdirs() }
        val outFile = File(outDir, "veil_card_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
          bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
        }
        bitmap.recycle()
        outFile
      }.getOrNull()
    } ?: return false

    return runCatching {
      val uri = getFileProviderUri(context, file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share Note Card"))
      true
    }.getOrDefault(false)
  }
}
