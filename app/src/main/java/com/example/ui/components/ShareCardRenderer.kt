package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.ColorUtils
import com.example.data.DoodleStrokeData
import com.example.data.NoteImageHelper
import com.example.data.RichSpanData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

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

data class ShareCardDrawingData(
  val strokes: List<DoodleStrokeData>,
  val aspectRatio: Float = 0f
)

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
  val handlePosition: ShareCardHandlePosition = ShareCardHandlePosition.BOTTOM_RIGHT,
  val handleSize: ShareCardHandleSize = ShareCardHandleSize.REGULAR,
  val customImagePath: String? = null,
  val imageAvgLuminance: Float = 0.5f,
  val textContrast: ShareCardTextContrast = ShareCardTextContrast.AUTO,
  val originalBgArgb: Int,
  val originalInkArgb: Int,
  val originalMutedArgb: Int,
  val originalAccentArgb: Int,
  val backgroundPattern: String,
  val drawings: List<ShareCardDrawingData> = emptyList(),
  val drawingPaletteArgb: List<Int> = emptyList()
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

  fun initialFontSizeSp(charCount: Int, hasDrawings: Boolean): Float = when {
    charCount <= 45 -> if (hasDrawings) 18.5f else 22.5f
    charCount <= 90 -> if (hasDrawings) 16.5f else 19.5f
    charCount <= 180 -> if (hasDrawings) 14.5f else 16.8f
    charCount <= 320 -> if (hasDrawings) 12.6f else 14.4f
    charCount <= 480 -> if (hasDrawings) 11.2f else 12.4f
    else -> 10.4f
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

  private fun renderBitmapFile(context: Context, spec: ShareCardRenderSpec): File? = runCatching {
    val customBgBmp = spec.customImagePath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { path ->
      BitmapFactory.decodeFile(path)
    }
    val hasCustomImage = customBgBmp != null
    val contrastPalette = if (hasCustomImage) {
      ShareCardImageHelper.resolveImageContrastPalette(spec.imageAvgLuminance, spec.textContrast)
    } else null

    val bgArgb = if (spec.theme == ShareCardTheme.ORIGINAL) spec.originalBgArgb else spec.theme.bg.toArgb()
    val inkArgb = when {
      contrastPalette != null -> contrastPalette.ink.toArgb()
      spec.theme == ShareCardTheme.ORIGINAL -> spec.originalInkArgb
      else -> spec.theme.ink.toArgb()
    }
    val mutedArgb = when {
      contrastPalette != null -> contrastPalette.muted.toArgb()
      spec.theme == ShareCardTheme.ORIGINAL -> spec.originalMutedArgb
      else -> spec.theme.muted.toArgb()
    }
    val accentArgb = when {
      contrastPalette != null -> contrastPalette.accent.toArgb()
      spec.theme == ShareCardTheme.ORIGINAL -> spec.originalAccentArgb
      else -> spec.theme.accent.toArgb()
    }
    val isDarkCardSurface = contrastPalette?.useLightText ?: (Color(bgArgb).luminance() < 0.45f)
    val highlightBgArgb = if (!isDarkCardSurface) 0x80FDE047.toInt() else 0x70FACC15.toInt()

    val widthPx = 1080
    val heightPx = 1350
    val isTilted = spec.frameStyle == ShareCardFrameStyle.TILTED_LAYERED
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val fullRect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
    val drawRect = if (isTilted) RectF(76f, 76f, widthPx - 76f, heightPx - 76f) else fullRect

    if (isTilted) {
      canvas.drawColor(tiltedLayeredBackdropArgb(bgArgb))
      val cornerR = 44f
      val shadowColor = if (!isDarkCardSurface) 0x33000000 else 0x73000000
      canvas.save()
      canvas.rotate(-3.4f, widthPx / 2f, heightPx / 2f)
      val backPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tiltedLayeredBackSheetArgb(bgArgb, accentArgb)
        setShadowLayer(24f, 0f, 12f, shadowColor)
      }
      canvas.drawRoundRect(drawRect, cornerR, cornerR, backPaint)
      canvas.restore()

      canvas.save()
      canvas.rotate(0.9f, widthPx / 2f, heightPx / 2f)
      val fgShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgArgb
        setShadowLayer(34f, 0f, 16f, shadowColor)
      }
      canvas.drawRoundRect(drawRect, cornerR, cornerR, fgShadowPaint)
      canvas.clipPath(Path().apply { addRoundRect(drawRect, cornerR, cornerR, Path.Direction.CW) })
    }

    if (customBgBmp != null && contrastPalette != null) {
      ShareCardImageHelper.drawCenterCroppedBitmap(canvas, customBgBmp, drawRect)
      customBgBmp.recycle()
      val baseArgb = contrastPalette.scrimBase.toArgb()
      val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          0f, drawRect.top, 0f, drawRect.bottom,
          intArrayOf(
            ColorUtils.setAlphaComponent(baseArgb, (contrastPalette.scrimTopAlpha * 255).toInt()),
            ColorUtils.setAlphaComponent(baseArgb, (contrastPalette.scrimMidAlpha * 255).toInt()),
            ColorUtils.setAlphaComponent(baseArgb, (contrastPalette.scrimBottomAlpha * 255).toInt())
          ),
          floatArrayOf(0f, 0.55f, 1f),
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRect(drawRect, scrimPaint)
    } else {
      canvas.drawRect(drawRect, Paint().apply { color = bgArgb })
      if (spec.theme == ShareCardTheme.ORIGINAL &&
        spec.backgroundPattern.isNotBlank() &&
        spec.backgroundPattern != "none"
      ) {
        drawOriginalPatternOnCanvas(canvas, drawRect, spec.backgroundPattern, inkArgb)
      }
    }

    drawShareCardFrameOnCanvas(canvas, drawRect, spec.frameStyle, inkArgb, accentArgb, bgArgb)

    val cardW = drawRect.width()
    val cardH = drawRect.height()
    val scale = cardW / 360f
    val insets = shareCardInsetRatios(spec.frameStyle)
    val innerPadLeft = cardW * insets.left
    val innerPadRight = cardW * insets.right
    val innerPadTop = cardH * insets.top
    val innerPadBottom = cardH * insets.bottom
    val contentW = (cardW - innerPadLeft - innerPadRight).toInt().coerceAtLeast(100)
    val contentLeft = drawRect.left + innerPadLeft
    val contentRight = drawRect.right - innerPadRight

    val handle = spec.igHandle.trim()
    val hasTopHandle = handle.isNotEmpty() && spec.handlePosition == ShareCardHandlePosition.TOP_RIGHT
    val hasBottomHandle = handle.isNotEmpty() && spec.handlePosition != ShareCardHandlePosition.TOP_RIGHT
    val hasBottomFooter = spec.showVeilBranding || hasBottomHandle
    val topHandleReserve = if (hasTopHandle) 22f * scale else 0f
    val bottomStackCenter = spec.showVeilBranding && hasBottomHandle && spec.handlePosition == ShareCardHandlePosition.BOTTOM_CENTER
    val footerDividerH = if (spec.frameStyle == ShareCardFrameStyle.CLASSIC_INSET && hasBottomFooter) 12f * scale else 0f
    val footerReserve = when {
      !hasBottomFooter -> 0f
      bottomStackCenter -> (44f * scale) + footerDividerH
      else -> (28f * scale) + footerDividerH
    }

    val validDrawings = spec.drawings.filter { it.strokes.isNotEmpty() }
    val hasDrawings = validDrawings.isNotEmpty()
    val hasBodyOrFallback = spec.excerptText.isNotBlank() || !hasDrawings
    val effectiveShowQuotes = spec.showQuoteMarks && hasBodyOrFallback
    val quoteReserve = if (effectiveShowQuotes) 32f * scale else 0f

    val rawTitle = spec.title.trim()
    val titleText = if (spec.frameStyle == ShareCardFrameStyle.TYPOGRAPHY_POSTER) rawTitle.uppercase() else rawTitle
    val bodySpannable = if (hasBodyOrFallback) {
      buildShareCardSpannable(
        text = spec.excerptText,
        spans = spec.richSpans,
        showClosingQuote = effectiveShowQuotes,
        highlightBgArgb = highlightBgArgb,
        mutedArgb = mutedArgb,
        isDarkTheme = isDarkCardSurface
      )
    } else {
      android.text.SpannableStringBuilder("")
    }

    val hasText = titleText.isNotEmpty() || bodySpannable.isNotEmpty()
    val drawingGap = if (hasDrawings && hasText) 12f * scale else 0f
    val drawingZoneH = when {
      !hasDrawings -> 0f
      !hasText -> (cardH - innerPadTop - innerPadBottom - topHandleReserve - footerReserve - quoteReserve).coerceAtLeast(130f * scale)
      validDrawings.size > 1 -> 108f * scale
      else -> 102f * scale
    }
    val availableContentH = (cardH - innerPadTop - innerPadBottom - topHandleReserve - footerReserve - quoteReserve - drawingGap - drawingZoneH)
      .coerceAtLeast(60f * scale)

    val textAlign = if (spec.align == ShareCardAlign.CENTER) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
    fun buildLayout(seq: CharSequence, paint: TextPaint, spacingMult: Float): StaticLayout =
      StaticLayout.Builder.obtain(seq, 0, seq.length, paint, contentW)
        .setAlignment(textAlign)
        .setLineSpacing(0f, spacingMult)
        .setIncludePad(false)
        .build()

    var bodySp = initialFontSizeSp(bodySpannable.length, hasDrawings)
    val titleBoost = when (spec.frameStyle) {
      ShareCardFrameStyle.TYPOGRAPHY_POSTER -> 4.2f
      ShareCardFrameStyle.MAGAZINE_PULL_QUOTE -> 3.0f
      else -> 2.5f
    }
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = inkArgb
      typeface = when (spec.frameStyle) {
        ShareCardFrameStyle.TYPOGRAPHY_POSTER -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        ShareCardFrameStyle.MAGAZINE_PULL_QUOTE -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        else -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
      }
      if (spec.frameStyle == ShareCardFrameStyle.TYPOGRAPHY_POSTER) letterSpacing = 0.05f
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = inkArgb
      typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }

    var titleLayout: StaticLayout? = null
    var bodyLayout: StaticLayout? = null
    val titleGapPx = 9f * scale
    while (bodySp >= 9.0f) {
      titlePaint.textSize = (bodySp + titleBoost).coerceIn(14f, 25f) * scale
      bodyPaint.textSize = bodySp * scale
      titleLayout = titleText.takeIf { it.isNotEmpty() }?.let { buildLayout(it, titlePaint, 1.24f) }
      bodyLayout = bodySpannable.takeIf { it.isNotEmpty() }?.let { buildLayout(it, bodyPaint, 1.40f) }
      val totalBlockH = (titleLayout?.height?.plus(titleGapPx) ?: 0f) + (bodyLayout?.height?.toFloat() ?: 0f)
      if (totalBlockH <= availableContentH) break
      bodySp -= 0.8f
    }

    if (hasTopHandle) {
      val hp = buildHandlePaint(spec.handleSize, scale, mutedArgb)
      val hw = hp.measureText(handle)
      canvas.drawText(handle, contentRight - hw, drawRect.top + innerPadTop + hp.textSize, hp)
    }

    val totalTextBlockH = quoteReserve + (titleLayout?.height?.plus(titleGapPx) ?: 0f) + (bodyLayout?.height?.toFloat() ?: 0f)
    val totalAllBlockH = totalTextBlockH + drawingGap + drawingZoneH
    val contentZoneTop = drawRect.top + innerPadTop + topHandleReserve
    val contentZoneH = cardH - innerPadTop - innerPadBottom - topHandleReserve - footerReserve
    var y = contentZoneTop + ((contentZoneH - totalAllBlockH).coerceAtLeast(0f) * 0.48f)

    if (effectiveShowQuotes) {
      val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(accentArgb, 148)
        textSize = 38f * scale
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
      }
      val qX = if (spec.align == ShareCardAlign.CENTER) drawRect.centerX() - quotePaint.measureText("“") * 0.5f else contentLeft - 2f * scale
      canvas.drawText("“", qX, y + 26f * scale, quotePaint)
      y += quoteReserve
    }

    if (titleLayout != null) {
      canvas.save()
      canvas.translate(contentLeft, y)
      titleLayout.draw(canvas)
      canvas.restore()
      y += titleLayout.height + titleGapPx
    }

    if (bodyLayout != null) {
      val maxBodyH = (drawRect.bottom - innerPadBottom - footerReserve - drawingGap - drawingZoneH - y).coerceAtLeast(36f * scale)
      canvas.save()
      canvas.translate(contentLeft, y)
      canvas.clipRect(0f, 0f, contentW.toFloat(), maxBodyH)
      bodyLayout.draw(canvas)
      canvas.restore()
      y += minOf(bodyLayout.height.toFloat(), maxBodyH)
    }

    if (hasDrawings) {
      y += drawingGap
      val maxDrawH = (drawRect.bottom - innerPadBottom - footerReserve - y).coerceAtLeast(48f * scale)
      val drawH = minOf(drawingZoneH, maxDrawH).toInt().coerceAtLeast(100)
      val drawPalette = spec.drawingPaletteArgb.map { Color(it) }.ifEmpty {
        listOf(
          Color(accentArgb), Color(0xFFEC4899), Color(0xFFFACC15), Color(0xFF10B981),
          Color(inkArgb), Color(0xFF38BDF8), Color(0xFFFB7185), Color(0xFFA855F7),
          Color(0xFFF97316), if (isDarkCardSurface) Color(0xFFF8FAFC) else Color(0xFF1E293B)
        )
      }
      val slotGapPx = (8f * scale).toInt()
      val count = validDrawings.size.coerceAtMost(2)
      val slotW = ((contentW - slotGapPx * (count - 1)) / count).coerceAtLeast(100)
      for (i in 0 until count) {
        val d = validDrawings[i]
        val offscreen = ImageBitmap(slotW, drawH, ImageBitmapConfig.Argb8888)
        CanvasDrawScope().draw(
          density = Density(scale.coerceAtLeast(1f)),
          layoutDirection = LayoutDirection.Ltr,
          canvas = androidx.compose.ui.graphics.Canvas(offscreen),
          size = Size(slotW.toFloat(), drawH.toFloat())
        ) {
          drawFittedThumbnailStrokes(d.strokes, drawPalette, d.aspectRatio, widthScale = 0.50f, isDarkCanvas = isDarkCardSurface)
        }
        val androidDrawingBmp = offscreen.asAndroidBitmap()
        canvas.drawBitmap(androidDrawingBmp, contentLeft + i * (slotW + slotGapPx), y, null)
        androidDrawingBmp.recycle()
      }
    }

    if (hasBottomFooter) {
      if (spec.frameStyle == ShareCardFrameStyle.CLASSIC_INSET) {
        val divY = drawRect.bottom - innerPadBottom - (if (bottomStackCenter) 39f else 24f) * scale
        canvas.drawLine(
          contentLeft, divY, contentRight, divY,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(inkArgb, 32)
            strokeWidth = (0.8f * scale).coerceAtLeast(1.5f)
          }
        )
      }
      val baselineY = drawRect.bottom - innerPadBottom - 3f * scale
      drawBottomFooterContent(
        canvas = canvas,
        contentLeft = contentLeft,
        contentRight = contentRight,
        baselineY = baselineY,
        scale = scale,
        showVeilBranding = spec.showVeilBranding,
        handle = if (hasBottomHandle) handle else "",
        handlePosition = spec.handlePosition,
        handleSize = spec.handleSize,
        inkArgb = inkArgb,
        mutedArgb = mutedArgb,
        accentArgb = accentArgb
      )
    }

    if (isTilted) canvas.restore()

    val outDir = File(context.cacheDir, "share_cards").apply { mkdirs() }
    val outFile = File(outDir, "veil_card_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 96, it) }
    bitmap.recycle()
    outFile
  }.getOrNull()

  private fun buildHandlePaint(handleSize: ShareCardHandleSize, scale: Float, mutedArgb: Int): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = mutedArgb
      textSize = (if (handleSize == ShareCardHandleSize.COMPACT) 9.8f else 11.5f) * scale
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

  private fun drawBottomFooterContent(
    canvas: Canvas,
    contentLeft: Float,
    contentRight: Float,
    baselineY: Float,
    scale: Float,
    showVeilBranding: Boolean,
    handle: String,
    handlePosition: ShareCardHandlePosition,
    handleSize: ShareCardHandleSize,
    inkArgb: Int,
    mutedArgb: Int,
    accentArgb: Int
  ) {
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = inkArgb
      textSize = 11.5f * scale
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
    val handlePaint = buildHandlePaint(handleSize, scale, mutedArgb)

    fun drawBrandAt(startX: Float, y: Float) {
      canvas.drawCircle(startX + 3f * scale, y - 3.5f * scale, 2.8f * scale, dotPaint)
      canvas.drawText("Veil Notes", startX + 9.5f * scale, y, brandPaint)
    }

    val brandTotalW = 9.5f * scale + brandPaint.measureText("Veil Notes")
    val hw = if (handle.isNotEmpty()) handlePaint.measureText(handle) else 0f
    val centerX = (contentLeft + contentRight) * 0.5f

    if (showVeilBranding && handle.isNotEmpty() && handlePosition == ShareCardHandlePosition.BOTTOM_CENTER) {
      val brandY = baselineY - 15f * scale
      drawBrandAt(centerX - brandTotalW * 0.5f, brandY)
      canvas.drawText(handle, centerX - hw * 0.5f, baselineY, handlePaint)
      return
    }

    if (showVeilBranding) {
      val bx = if (handlePosition == ShareCardHandlePosition.BOTTOM_LEFT && handle.isNotEmpty()) {
        contentRight - brandTotalW
      } else {
        contentLeft
      }
      drawBrandAt(bx, baselineY)
    }

    if (handle.isNotEmpty()) {
      val hx = when (handlePosition) {
        ShareCardHandlePosition.BOTTOM_LEFT -> contentLeft
        ShareCardHandlePosition.BOTTOM_CENTER -> centerX - hw * 0.5f
        else -> contentRight - hw
      }
      canvas.drawText(handle, hx, baselineY, handlePaint)
    }
  }
}
