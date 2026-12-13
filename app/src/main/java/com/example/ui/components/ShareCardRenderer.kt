package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.data.NoteImageHelper
import com.example.data.RichSpanData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ShareCardTheme(
  val id: String,
  val label: String,
  val bg: Color,
  val ink: Color,
  val muted: Color,
  val accent: Color
) {
  ORIGINAL("original", "Original", Color(0xFFFFFFFF), Color(0xFF1A1A1E), Color(0xFF6B6B73), Color(0xFF6366F1)),
  PAPER("paper", "Paper", Color(0xFFFAF8F5), Color(0xFF1E1D1B), Color(0xFF6E6A63), Color(0xFF4A4741)),
  SEPIA("sepia", "Sepia", Color(0xFFF4ECD8), Color(0xFF3D2E1E), Color(0xFF7B6650), Color(0xFF8C5E34)),
  CREAM("cream", "Cream", Color(0xFFFFFBF0), Color(0xFF262118), Color(0xFF766D5D), Color(0xFF9A7B3E)),
  BLUSH("blush", "Blush", Color(0xFFFDF0F2), Color(0xFF3A1F26), Color(0xFF855A65), Color(0xFFC25B76)),
  SAGE("sage", "Sage", Color(0xFFEEF4EE), Color(0xFF1F3022), Color(0xFF5A725E), Color(0xFF4A7C59)),
  NIGHT("night", "Night", Color(0xFF161823), Color(0xFFEEF0F8), Color(0xFF8E95B2), Color(0xFF818CF8)),
  AMOLED("amoled", "AMOLED", Color(0xFF000000), Color(0xFFF5F5F7), Color(0xFF8E8E93), Color(0xFFA5B4FC))
}

enum class ShareCardAlign(val label: String) {
  LEFT("Left"),
  CENTER("Center")
}

data class ShareCardRenderSpec(
  val title: String,
  val excerptText: String,
  val richSpans: List<RichSpanData> = emptyList(),
  val theme: ShareCardTheme,
  val frameStyle: ShareCardFrameStyle = ShareCardFrameStyle.CLASSIC_INSET,
  val align: ShareCardAlign,
  val showQuoteMarks: Boolean,
  val showVeilBranding: Boolean,
  val igHandle: String,
  val originalBgArgb: Int,
  val originalInkArgb: Int,
  val originalMutedArgb: Int,
  val originalAccentArgb: Int,
  val backgroundPattern: String
)

object ShareCardRenderer {

  const val DEFAULT_HANDLE = "@veilnotes"

  fun formatHandleInput(raw: String): String {
    val cleaned = raw.trim().replace(" ", "").removePrefix("@")
    return if (cleaned.isEmpty()) "" else "@$cleaned"
  }

  fun resolveDefaultInstagramHandle(savedHandle: String, @Suppress("UNUSED_PARAMETER") remoteInstagramUrl: String): String {
    return if (savedHandle.isNotBlank()) formatHandleInput(savedHandle) else DEFAULT_HANDLE
  }

  suspend fun renderAndShareCard(
    context: Context,
    spec: ShareCardRenderSpec
  ): Boolean {
    val file = withContext(Dispatchers.IO) {
      renderBitmapFile(context, spec)
    } ?: return false

    return runCatching {
      val uri = NoteImageHelper.getFileProviderUri(context, file)
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share Card"))
      true
    }.getOrDefault(false)
  }

  /**
   * Renders a crisp fixed 4:5 (1080 x 1350) Epos-style quote card PNG
   * with inset vector frame, rich formatting spans, and dynamic auto-fit typography.
   */
  private fun renderBitmapFile(context: Context, spec: ShareCardRenderSpec): File? = runCatching {
    val bgArgb = if (spec.theme == ShareCardTheme.ORIGINAL) spec.originalBgArgb else spec.theme.bg.toArgb()
    val inkArgb = if (spec.theme == ShareCardTheme.ORIGINAL) spec.originalInkArgb else spec.theme.ink.toArgb()
    val mutedArgb = if (spec.theme == ShareCardTheme.ORIGINAL) spec.originalMutedArgb else spec.theme.muted.toArgb()
    val accentArgb = if (spec.theme == ShareCardTheme.ORIGINAL) spec.originalAccentArgb else spec.theme.accent.toArgb()
    val isLight = ColorUtils.calculateLuminance(bgArgb) > 0.42
    val highlightBgArgb = if (isLight) 0x80FDE047.toInt() else 0x70FACC15.toInt()

    val widthPx = 1080
    val heightPx = 1350 // Fixed 4:5 Instagram portrait ratio
    val innerPadX = 112f
    val innerPadTop = 118f
    val innerPadBottom = 104f
    val contentW = (widthPx - innerPadX * 2f).toInt()
    val textAlign = if (spec.align == ShareCardAlign.CENTER) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL

    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cardRect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())

    // Solid background fill
    canvas.drawColor(bgArgb)

    // Original pattern/art overlay clipped neatly inside card
    if (spec.theme == ShareCardTheme.ORIGINAL &&
      spec.backgroundPattern.isNotBlank() &&
      spec.backgroundPattern != "none"
    ) {
      drawOriginalPatternOnCanvas(canvas, cardRect, spec.backgroundPattern, inkArgb)
    }

    // Crisp 0 KB inset vector border frame
    drawShareCardFrameOnCanvas(canvas, cardRect, spec.frameStyle, inkArgb, accentArgb)

    val hasFooter = spec.showVeilBranding || spec.igHandle.isNotBlank()
    val footerReserve = if (hasFooter) 118f else 24f
    val quoteReserve = if (spec.showQuoteMarks) 84f else 0f
    val availableContentH = (heightPx - innerPadTop - innerPadBottom - footerReserve - quoteReserve).coerceAtLeast(320f)

    val titleText = spec.title.trim()
    val isDarkCardSurface = Color(bgArgb).luminance() < 0.45f
    val bodySpannable = buildShareCardSpannable(
      text = spec.excerptText,
      spans = spec.richSpans,
      showClosingQuote = spec.showQuoteMarks,
      highlightBgArgb = highlightBgArgb,
      mutedArgb = mutedArgb,
      isDarkTheme = isDarkCardSurface
    )

    fun buildLayout(seq: CharSequence, paint: TextPaint, spacingMult: Float): StaticLayout {
      return StaticLayout.Builder.obtain(seq, 0, seq.length, paint, contentW)
        .setAlignment(textAlign)
        .setLineSpacing(0f, spacingMult)
        .setIncludePad(false)
        .build()
    }

    // Auto-fit body & title typography cleanly inside the 4:5 frame without overflow
    var bodySizePx = when {
      bodySpannable.length <= 80 -> 54f
      bodySpannable.length <= 180 -> 46f
      bodySpannable.length <= 320 -> 39f
      bodySpannable.length <= 500 -> 33f
      else -> 28f
    }
    var titleSizePx = if (bodySizePx >= 44f) 50f else 42f
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = inkArgb
      typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = inkArgb
      typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }

    var titleLayout: StaticLayout? = null
    var bodyLayout: StaticLayout? = null
    while (bodySizePx >= 21f) {
      titlePaint.textSize = titleSizePx
      bodyPaint.textSize = bodySizePx
      titleLayout = titleText.takeIf { it.isNotEmpty() }?.let { buildLayout(it, titlePaint, 1.18f) }
      bodyLayout = bodySpannable.takeIf { it.isNotEmpty() }?.let { buildLayout(it, bodyPaint, 1.38f) }
      val totalBlockH = (titleLayout?.height?.plus(30) ?: 0) + (bodyLayout?.height ?: 0)
      if (totalBlockH <= availableContentH) break
      bodySizePx -= 2f
      titleSizePx = (titleSizePx - 1.5f).coerceAtLeast(30f)
    }

    val totalTextBlockH = quoteReserve + (titleLayout?.height?.plus(30f) ?: 0f) + (bodyLayout?.height?.toFloat() ?: 0f)
    val contentZoneH = heightPx - innerPadTop - innerPadBottom - footerReserve
    var y = innerPadTop + ((contentZoneH - totalTextBlockH).coerceAtLeast(0f) * 0.46f)

    if (spec.showQuoteMarks) {
      val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 130)
        textSize = 114f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
      }
      val qX = if (spec.align == ShareCardAlign.CENTER) {
        widthPx / 2f - quotePaint.measureText("“") / 2f
      } else {
        innerPadX - 6f
      }
      canvas.drawText("“", qX, y + 72f, quotePaint)
      y += quoteReserve
    }

    if (titleLayout != null) {
      canvas.save()
      canvas.translate(innerPadX, y)
      titleLayout.draw(canvas)
      canvas.restore()
      y += titleLayout.height + 30f
    }

    if (bodyLayout != null) {
      val maxBodyH = (heightPx - innerPadBottom - footerReserve - y).coerceAtLeast(120f)
      canvas.save()
      canvas.translate(innerPadX, y)
      canvas.clipRect(0f, 0f, contentW.toFloat(), maxBodyH)
      bodyLayout.draw(canvas)
      canvas.restore()
    }

    if (hasFooter) {
      val dividerY = heightPx - innerPadBottom - 70f
      canvas.drawLine(
        innerPadX,
        dividerY,
        widthPx - innerPadX,
        dividerY,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = ColorUtils.setAlphaComponent(inkArgb, 30)
          strokeWidth = 2f
        }
      )

      val footerBaselineY = heightPx - innerPadBottom - 10f
      if (spec.showVeilBranding) {
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = inkArgb
          textSize = 28f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawCircle(
          innerPadX + 10f,
          footerBaselineY - 9f,
          6f,
          Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
        )
        canvas.drawText("Veil Notes", innerPadX + 26f, footerBaselineY, brandPaint)
      }

      val handle = spec.igHandle.trim()
      if (handle.isNotEmpty()) {
        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = mutedArgb
          textSize = 28f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val hw = handlePaint.measureText(handle)
        canvas.drawText(handle, widthPx - innerPadX - hw, footerBaselineY, handlePaint)
      }
    }

    val outDir = File(context.cacheDir, "share_cards").apply { mkdirs() }
    val outFile = File(outDir, "veil_card_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { fos ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
    }
    bitmap.recycle()
    outFile
  }.getOrNull()

  private fun drawOriginalPatternOnCanvas(
    canvas: Canvas,
    rect: RectF,
    pattern: String,
    inkArgb: Int
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(inkArgb, 32)
      style = Paint.Style.STROKE
      strokeWidth = 2.8f
      strokeCap = Paint.Cap.ROUND
    }
    when (pattern.lowercase()) {
      "dots" -> {
        paint.style = Paint.Style.FILL
        var y = rect.top + 48f
        while (y < rect.bottom) {
          var x = rect.left + 48f
          while (x < rect.right) {
            canvas.drawCircle(x, y, 3.2f, paint)
            x += 56f
          }
          y += 56f
        }
      }
      "grid" -> {
        var x = rect.left + 60f
        while (x < rect.right) {
          canvas.drawLine(x, rect.top, x, rect.bottom, paint)
          x += 60f
        }
        var y = rect.top + 60f
        while (y < rect.bottom) {
          canvas.drawLine(rect.left, y, rect.right, y, paint)
          y += 60f
        }
      }
      "lines" -> {
        var y = rect.top + 72f
        while (y < rect.bottom) {
          canvas.drawLine(rect.left, y, rect.right, y, paint)
          y += 72f
        }
      }
      "waves" -> {
        var baseY = rect.top + 96f
        while (baseY < rect.bottom + 80f) {
          val p = Path()
          var x = rect.left
          while (x <= rect.right + 24f) {
            val y = baseY + (sin(((x - rect.left) / 160f) * PI).toFloat() * 14f)
            if (x == rect.left) p.moveTo(x, y) else p.lineTo(x, y)
            x += 24f
          }
          canvas.drawPath(p, paint)
          baseY += 98f
        }
      }
      "hearts" -> {
        val cx = rect.right - 170f
        val cy = rect.bottom - 175f
        val s = 128f
        val heart = Path().apply {
          moveTo(cx, cy + s * 0.65f)
          cubicTo(cx - s * 1.05f, cy + s * 0.05f, cx - s * 0.95f, cy - s * 0.85f, cx, cy - s * 0.22f)
          cubicTo(cx + s * 0.95f, cy - s * 0.85f, cx + s * 1.05f, cy + s * 0.05f, cx, cy + s * 0.65f)
          close()
        }
        canvas.drawPath(heart, paint)
      }
      "stars", "sparkles" -> {
        listOf(
          Triple(rect.right - 150f, rect.bottom - 175f, 78f),
          Triple(rect.right - 270f, rect.bottom - 115f, 40f),
          Triple(rect.right - 92f, rect.bottom - 295f, 34f)
        ).forEach { (cx, cy, r) ->
          val star = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx + r * 0.12f, cy - r * 0.12f, cx + r, cy)
            quadTo(cx + r * 0.12f, cy + r * 0.12f, cx, cy + r)
            quadTo(cx - r * 0.12f, cy + r * 0.12f, cx - r, cy)
            quadTo(cx - r * 0.12f, cy - r * 0.12f, cx, cy - r)
            close()
          }
          canvas.drawPath(star, paint)
        }
      }
      else -> {
        val cx = rect.right - 115f
        val cy = rect.bottom - 140f
        val r = 215f
        for (i in 0 until 7) {
          val angle = (i * (2.0 * PI / 7.0)).toFloat()
          canvas.drawCircle(cx + cos(angle) * r * 0.52f, cy + sin(angle) * r * 0.52f, r * 0.34f, paint)
        }
        canvas.drawCircle(cx, cy, r * 0.16f, paint)
      }
    }
  }
}
