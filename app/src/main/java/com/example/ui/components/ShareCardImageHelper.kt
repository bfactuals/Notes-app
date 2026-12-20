package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedShareCardBgImage(
  val bitmap: Bitmap,
  val cachePath: String,
  val avgLuminance: Float
)

data class ShareCardContrastPalette(
  val ink: Color,
  val muted: Color,
  val accent: Color,
  val scrimBase: Color,
  val scrimTopAlpha: Float,
  val scrimMidAlpha: Float,
  val scrimBottomAlpha: Float,
  val useLightText: Boolean
)

object ShareCardImageHelper {

  suspend fun loadAndAnalyzeGalleryImage(
    context: Context,
    uri: Uri
  ): LoadedShareCardBgImage? = withContext(Dispatchers.IO) {
    runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

      val maxSide = 1440
      var sampleSize = 1
      while ((bounds.outWidth / sampleSize) > maxSide || (bounds.outHeight / sampleSize) > maxSide) {
        sampleSize *= 2
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      var decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
      } ?: return@runCatching null

      val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          ExifInterface(stream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
          )
        } ?: ExifInterface.ORIENTATION_NORMAL
      }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

      val matrix = exifMatrix(orientation)
      if (!matrix.isIdentity) {
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated != decoded) decoded.recycle()
        decoded = rotated
      }

      val outDir = File(context.cacheDir, "share_cards").apply { mkdirs() }
      val outFile = File(outDir, "custom_bg_${System.currentTimeMillis()}.jpg")
      outDir.listFiles()?.filter { it.name.startsWith("custom_bg_") && it != outFile }?.forEach { it.delete() }
      FileOutputStream(outFile).use { fos ->
        decoded.compress(Bitmap.CompressFormat.JPEG, 92, fos)
      }

      val avgLum = computeAverageLuminance(decoded)
      LoadedShareCardBgImage(
        bitmap = decoded,
        cachePath = outFile.absolutePath,
        avgLuminance = avgLum
      )
    }.getOrNull()
  }

  fun computeAverageLuminance(bitmap: Bitmap): Float {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return 0.5f
    val cols = 20
    val rows = 20
    var sum = 0.0
    var count = 0
    for (ry in 0 until rows) {
      val py = ((ry + 0.5f) / rows * h).toInt().coerceIn(0, h - 1)
      for (rx in 0 until cols) {
        val px = ((rx + 0.5f) / cols * w).toInt().coerceIn(0, w - 1)
        sum += ColorUtils.calculateLuminance(bitmap.getPixel(px, py))
        count++
      }
    }
    return if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else 0.5f
  }

  fun resolveImageContrastPalette(
    avgLuminance: Float,
    contrastMode: ShareCardTextContrast
  ): ShareCardContrastPalette {
    val useLightText = when (contrastMode) {
      ShareCardTextContrast.AUTO -> avgLuminance < 0.48f
      ShareCardTextContrast.LIGHT -> true
      ShareCardTextContrast.DARK -> false
    }
    return if (useLightText) {
      val boost = if (avgLuminance > 0.52f) 0.16f else 0f
      ShareCardContrastPalette(
        ink = Color(0xFFFFFFFF),
        muted = Color(0xFFE5E7EB),
        accent = Color(0xFFFFFFFF).copy(alpha = 0.88f),
        scrimBase = Color.Black,
        scrimTopAlpha = (0.24f + boost).coerceAtMost(0.58f),
        scrimMidAlpha = (0.36f + boost).coerceAtMost(0.64f),
        scrimBottomAlpha = (0.42f + boost).coerceAtMost(0.68f),
        useLightText = true
      )
    } else {
      val boost = if (avgLuminance < 0.44f) 0.18f else 0f
      ShareCardContrastPalette(
        ink = Color(0xFF141416),
        muted = Color(0xFF3F3F46),
        accent = Color(0xFF141416).copy(alpha = 0.82f),
        scrimBase = Color.White,
        scrimTopAlpha = (0.26f + boost).coerceAtMost(0.60f),
        scrimMidAlpha = (0.36f + boost).coerceAtMost(0.66f),
        scrimBottomAlpha = (0.42f + boost).coerceAtMost(0.70f),
        useLightText = false
      )
    }
  }

  fun drawCenterCroppedBitmap(canvas: Canvas, bmp: Bitmap, dest: RectF) {
    if (bmp.width <= 0 || bmp.height <= 0) return
    val scale = max(dest.width() / bmp.width.toFloat(), dest.height() / bmp.height.toFloat())
    val scaledW = bmp.width * scale
    val scaledH = bmp.height * scale
    val left = dest.left + (dest.width() - scaledW) * 0.5f
    val top = dest.top + (dest.height() - scaledH) * 0.5f
    val targetRect = RectF(left, top, left + scaledW, top + scaledH)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.save()
    canvas.clipRect(dest)
    canvas.drawBitmap(bmp, null, targetRect, paint)
    canvas.restore()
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
