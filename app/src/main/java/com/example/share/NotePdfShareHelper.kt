package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.backup.CryptoVaultManager
import com.example.data.ChecklistItemData
import com.example.data.DoodleBlockData
import com.example.data.DoodleStrokeData
import com.example.data.NoteBodyBlock
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteImageHelper
import com.example.data.RichSpanData
import com.example.ui.components.HighlightColorOption
import com.example.ui.components.RichStyle
import com.example.ui.components.drawFittedThumbnailStrokes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Generates multi-page A4 PDF documents directly via Android's built-in PdfDocument API
 * with rich formatting, headings, checklists, images, drawings, and automatic page overflow.
 */
object NotePdfShareHelper {

  private const val A4_WIDTH_PT = 595
  private const val A4_HEIGHT_PT = 842
  private const val MARGIN_H = 48f
  private const val MARGIN_TOP = 52f
  private const val MARGIN_BOTTOM = 54f
  private const val CONTENT_W = A4_WIDTH_PT - (MARGIN_H * 2f)
  private const val USABLE_BOTTOM = A4_HEIGHT_PT - MARGIN_BOTTOM

  private const val INK_DARK = 0xFF141418.toInt()
  private const val INK_BODY = 0xFF1F2329.toInt()
  private const val INK_MUTED = 0xFF6B7280.toInt()
  private const val INK_FOOTER = 0xFF9CA3AF.toInt()
  private const val RULE_LINE = 0xFFE5E7EB.toInt()
  private const val CODE_BG = 0xFFF3F4F6.toInt()
  private const val DEFAULT_HIGHLIGHT_BG = 0xFFFFF0A3.toInt()

  suspend fun exportAndSharePdf(
    context: Context,
    note: NoteEntity,
    accentColorArgb: Int
  ): Boolean {
    val pdfFile = withContext(Dispatchers.IO) {
      renderNoteToPdfFile(context, note, accentColorArgb)
    } ?: return false

    return runCatching {
      val uri = NoteImageHelper.getFileProviderUri(context, pdfFile)
      val subject = note.title.trim().ifBlank { "Veil Note" }
      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(intent, "Share PDF"))
      true
    }.getOrDefault(false)
  }

  private fun renderNoteToPdfFile(
    context: Context,
    note: NoteEntity,
    accentColorArgb: Int
  ): File? = runCatching {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val palette = buildLightPaperPalette(accentColorArgb)
    val document = PdfDocument()

    try {
      val writer = A4PageWriter(document)
      val trimmedTitle = note.title.trim()

      if (trimmedTitle.isNotEmpty()) {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = INK_DARK
          textSize = 20f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
          .obtain(trimmedTitle, 0, trimmedTitle.length, titlePaint, CONTENT_W.toInt())
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setLineSpacing(0f, 1.25f)
          .setIncludePad(false)
          .build()
        writer.drawLayoutAcrossPages(titleLayout)
        writer.advanceOrBreak(8f)
        writer.drawRule(RULE_LINE)
        writer.advanceOrBreak(14f)
      }

      val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK_BODY
        textSize = 11.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      }

      var drewAnyContent = trimmedTitle.isNotEmpty()

      fun renderPageContent(
        bodyBlocks: List<NoteBodyBlock>,
        fallbackText: String,
        fallbackSpans: List<RichSpanData>,
        fallbackHeadings: Map<Int, Int>,
        fallbackDoodle: DoodleBlockData?,
        fallbackImages: List<String>,
        overlayStrokes: List<DoodleStrokeData>
      ): Boolean {
        var pageHasContent = false
        if (bodyBlocks.isNotEmpty()) {
          for (block in bodyBlocks) {
            when (block) {
              is NoteBodyBlock.TextBlock -> {
                if (block.text.isNotEmpty()) {
                  val spannable = buildPdfTextSpannable(block.text, block.richSpans, block.lineHeadings)
                  writer.drawSpannable(spannable, bodyPaint, 1.42f)
                  writer.advanceOrBreak(10f)
                  pageHasContent = true
                }
              }
              is NoteBodyBlock.DrawBlock -> {
                if (block.strokes.isNotEmpty()) {
                  val aspect = if (block.aspectRatio > 0.05f) {
                    block.aspectRatio
                  } else {
                    320f / block.heightDp.coerceIn(120f, 520f)
                  }
                  writer.drawStrokesBlock(
                    strokes = block.strokes,
                    palette = palette,
                    aspectRatio = aspect,
                    widthFraction = block.widthFraction,
                    framed = !block.isFrameless
                  )
                  writer.advanceOrBreak(12f)
                  pageHasContent = true
                }
              }
              is NoteBodyBlock.ImageBlock -> {
                if (writer.drawImageFile(context, block.imagePath)) {
                  writer.advanceOrBreak(12f)
                  pageHasContent = true
                }
              }
              is NoteBodyBlock.CodeBlock -> {
                if (block.codeBlock.text.isNotBlank()) {
                  writer.drawCodeText(block.codeBlock.text)
                  writer.advanceOrBreak(12f)
                  pageHasContent = true
                }
              }
              is NoteBodyBlock.VoiceBlock,
              is NoteBodyBlock.ScratchBlock -> Unit
            }
          }
        } else {
          if (fallbackText.isNotBlank()) {
            val spannable = buildPdfTextSpannable(fallbackText, fallbackSpans, fallbackHeadings)
            writer.drawSpannable(spannable, bodyPaint, 1.42f)
            writer.advanceOrBreak(12f)
            pageHasContent = true
          }
          if (fallbackDoodle != null && fallbackDoodle.strokes.isNotEmpty()) {
            writer.drawStrokesBlock(
              strokes = fallbackDoodle.strokes,
              palette = palette,
              aspectRatio = fallbackDoodle.aspectRatio.takeIf { it > 0.05f }
                ?: if (fallbackDoodle.isFullPage) 0.72f else 1.6f,
              widthFraction = fallbackDoodle.widthFraction,
              framed = !fallbackDoodle.isFrameless
            )
            writer.advanceOrBreak(12f)
            pageHasContent = true
          }
          for (path in fallbackImages) {
            if (writer.drawImageFile(context, path)) {
              writer.advanceOrBreak(12f)
              pageHasContent = true
            }
          }
        }

        if (overlayStrokes.isNotEmpty()) {
          writer.drawStrokesBlock(
            strokes = overlayStrokes,
            palette = palette,
            aspectRatio = 1.45f,
            widthFraction = 1f,
            framed = true
          )
          writer.advanceOrBreak(12f)
          pageHasContent = true
        }
        return pageHasContent
      }

      if (extras.pages.size >= 2) {
        val pageLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = INK_MUTED
          textSize = 9.5f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        extras.pages.forEachIndexed { pageIndex, pg ->
          if (pageIndex > 0) {
            writer.startNewPage()
          }
          val headerText = "Page ${pageIndex + 1} of ${extras.pages.size}"
          writer.drawSpannable(headerText, pageLabelPaint, 1.2f)
          writer.advanceOrBreak(8f)
          val pageDrew = renderPageContent(
            bodyBlocks = pg.bodyBlocks,
            fallbackText = pg.text,
            fallbackSpans = pg.richSpans,
            fallbackHeadings = pg.lineHeadings,
            fallbackDoodle = pg.doodle,
            fallbackImages = pg.images,
            overlayStrokes = pg.overlayStrokes
          )
          if (pageDrew) drewAnyContent = true
        }
      } else {
        val singleDrew = renderPageContent(
          bodyBlocks = extras.bodyBlocks,
          fallbackText = note.content,
          fallbackSpans = extras.richSpans,
          fallbackHeadings = extras.lineHeadings,
          fallbackDoodle = extras.doodle,
          fallbackImages = extras.images,
          overlayStrokes = extras.overlayStrokes
        )
        if (singleDrew) drewAnyContent = true
      }

      if (extras.checklist.isNotEmpty()) {
        writer.drawChecklist(extras.checklist, bodyPaint)
        writer.advanceOrBreak(10f)
        drewAnyContent = true
      }

      val linkUrl = note.cleanUrl.ifBlank { extras.savedLink?.cleanUrl.orEmpty() }
      if (linkUrl.isNotBlank()) {
        val linkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = accentColorArgb
          textSize = 10.5f
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val linkLayout = StaticLayout.Builder
          .obtain(linkUrl, 0, linkUrl.length, linkPaint, CONTENT_W.toInt())
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setLineSpacing(0f, 1.3f)
          .setIncludePad(false)
          .build()
        writer.drawLayoutAcrossPages(linkLayout)
        writer.advanceOrBreak(10f)
        drewAnyContent = true
      }

      val signature = extras.signature
      if (signature != null && signature.strokes.isNotEmpty()) {
        writer.drawSignatureBlock(signature.strokes, palette)
        drewAnyContent = true
      }

      if (!drewAnyContent) {
        val emptyText = "Empty note"
        val emptyLayout = StaticLayout.Builder
          .obtain(emptyText, 0, emptyText.length, bodyPaint.apply { color = INK_MUTED }, CONTENT_W.toInt())
          .build()
        writer.drawLayoutAcrossPages(emptyLayout)
      }

      writer.finishCurrentPage()

      val outDir = File(context.cacheDir, "shared_pdf").apply { mkdirs() }
      outDir.listFiles()?.filter { it.extension.equals("pdf", ignoreCase = true) }?.forEach { it.delete() }
      val slug = trimmedTitle
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(28)
        .ifBlank { "veil_note" }
      val outFile = File(outDir, "${slug}_${System.currentTimeMillis()}.pdf")
      FileOutputStream(outFile).use { fos -> document.writeTo(fos) }
      outFile
    } finally {
      document.close()
    }
  }.getOrNull()

  private class A4PageWriter(private val document: PdfDocument) {
    private var pageNumber = 0
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas = Canvas()
    var cursorY: Float = MARGIN_TOP
      private set

    init {
      startNewPage()
    }

    fun startNewPage() {
      finishCurrentPage()
      pageNumber += 1
      val info = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
      val nextPage = document.startPage(info)
      page = nextPage
      canvas = nextPage.canvas
      canvas.drawColor(AndroidColor.WHITE)
      cursorY = MARGIN_TOP
    }

    fun finishCurrentPage() {
      val active = page ?: return
      drawFooter(active.canvas, pageNumber)
      document.finishPage(active)
      page = null
    }

    fun advanceOrBreak(deltaY: Float) {
      if (cursorY + deltaY > USABLE_BOTTOM) {
        startNewPage()
      } else {
        cursorY += deltaY
      }
    }

    fun ensureSpace(neededHeight: Float) {
      val maxPageH = USABLE_BOTTOM - MARGIN_TOP
      if (neededHeight <= maxPageH && cursorY + neededHeight > USABLE_BOTTOM) {
        startNewPage()
      }
    }

    fun drawRule(colorArgb: Int) {
      ensureSpace(2f)
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        strokeWidth = 0.8f
      }
      canvas.drawLine(MARGIN_H, cursorY, MARGIN_H + CONTENT_W, cursorY, p)
    }

    fun drawSpannable(seq: CharSequence, paint: TextPaint, spacingMult: Float) {
      if (seq.isEmpty()) return
      val layout = StaticLayout.Builder
        .obtain(seq, 0, seq.length, paint, CONTENT_W.toInt())
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, spacingMult)
        .setIncludePad(false)
        .build()
      drawLayoutAcrossPages(layout)
    }

    fun drawLayoutAcrossPages(layout: StaticLayout) {
      if (layout.lineCount == 0) return
      var sliceStartLine = 0
      while (sliceStartLine < layout.lineCount) {
        val sliceTop = layout.getLineTop(sliceStartLine).toFloat()
        val firstLineBottom = layout.getLineBottom(sliceStartLine).toFloat()
        val firstLineH = (firstLineBottom - sliceTop).coerceAtLeast(12f)

        if (cursorY + firstLineH > USABLE_BOTTOM && cursorY > MARGIN_TOP) {
          startNewPage()
        }

        val availableH = (USABLE_BOTTOM - cursorY).coerceAtLeast(firstLineH)
        var sliceEndLine = sliceStartLine
        while (sliceEndLine + 1 < layout.lineCount) {
          val nextBottom = layout.getLineBottom(sliceEndLine + 1).toFloat()
          if (nextBottom - sliceTop <= availableH) {
            sliceEndLine++
          } else {
            break
          }
        }

        val sliceBottom = layout.getLineBottom(sliceEndLine).toFloat()
        canvas.save()
        canvas.translate(MARGIN_H, cursorY - sliceTop)
        canvas.clipRect(0f, sliceTop, CONTENT_W, sliceBottom)
        layout.draw(canvas)
        canvas.restore()

        cursorY += (sliceBottom - sliceTop)
        sliceStartLine = sliceEndLine + 1
        if (sliceStartLine < layout.lineCount) {
          startNewPage()
        }
      }
    }

    fun drawChecklist(items: List<ChecklistItemData>, basePaint: TextPaint) {
      val nonEmpty = items.filter { it.text.isNotBlank() }
      for (item in nonEmpty) {
        val prefix = if (item.checked) "☑  " else "☐  "
        val lineText = "$prefix${item.text.trim()}"
        val spannable = SpannableStringBuilder(lineText)
        if (item.checked) {
          spannable.setSpan(StrikethroughSpan(), prefix.length, lineText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
          spannable.setSpan(ForegroundColorSpan(INK_MUTED), 0, lineText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        drawSpannable(spannable, basePaint, 1.38f)
        advanceOrBreak(4f)
      }
    }

    fun drawCodeText(code: String) {
      val trimmed = code.trimEnd()
      if (trimmed.isEmpty()) return
      val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK_BODY
        textSize = 9.8f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
      }
      val pad = 10f
      val innerW = (CONTENT_W - pad * 2f).toInt().coerceAtLeast(100)
      val layout = StaticLayout.Builder
        .obtain(trimmed, 0, trimmed.length, codePaint, innerW)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 1.35f)
        .setIncludePad(false)
        .build()

      var sliceStartLine = 0
      while (sliceStartLine < layout.lineCount) {
        val sliceTop = layout.getLineTop(sliceStartLine).toFloat()
        val firstLineH = (layout.getLineBottom(sliceStartLine) - sliceTop).coerceAtLeast(12f)
        if (cursorY + firstLineH + pad * 2f > USABLE_BOTTOM && cursorY > MARGIN_TOP) {
          startNewPage()
        }
        val availableInnerH = (USABLE_BOTTOM - cursorY - pad * 2f).coerceAtLeast(firstLineH)
        var sliceEndLine = sliceStartLine
        while (sliceEndLine + 1 < layout.lineCount) {
          val nextBottom = layout.getLineBottom(sliceEndLine + 1).toFloat()
          if (nextBottom - sliceTop <= availableInnerH) sliceEndLine++ else break
        }
        val sliceBottom = layout.getLineBottom(sliceEndLine).toFloat()
        val boxH = (sliceBottom - sliceTop) + pad * 2f
        val rect = RectF(MARGIN_H, cursorY, MARGIN_H + CONTENT_W, cursorY + boxH)
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CODE_BG })
        canvas.save()
        canvas.translate(MARGIN_H + pad, cursorY + pad - sliceTop)
        canvas.clipRect(0f, sliceTop, innerW.toFloat(), sliceBottom)
        layout.draw(canvas)
        canvas.restore()
        cursorY += boxH
        sliceStartLine = sliceEndLine + 1
        if (sliceStartLine < layout.lineCount) startNewPage()
      }
    }

    fun drawStrokesBlock(
      strokes: List<DoodleStrokeData>,
      palette: List<Color>,
      aspectRatio: Float,
      widthFraction: Float,
      framed: Boolean
    ) {
      val boxW = CONTENT_W * widthFraction.coerceIn(0.45f, 1f)
      val safeAspect = aspectRatio.coerceIn(0.65f, 3.0f)
      val boxH = (boxW / safeAspect).coerceIn(130f, 320f)
      ensureSpace(boxH)

      val left = MARGIN_H + (CONTENT_W - boxW) * 0.5f
      val rect = RectF(left, cursorY, left + boxW, cursorY + boxH)
      if (framed) {
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAFAFC.toInt() })
        canvas.drawRoundRect(
          rect, 10f, 10f,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE_LINE
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
          }
        )
      }

      val renderScale = 3
      val bmpW = (boxW * renderScale).toInt().coerceAtLeast(120)
      val bmpH = (boxH * renderScale).toInt().coerceAtLeast(90)
      val offscreen = ImageBitmap(bmpW, bmpH, ImageBitmapConfig.Argb8888)
      CanvasDrawScope().draw(
        density = Density(renderScale.toFloat()),
        layoutDirection = LayoutDirection.Ltr,
        canvas = androidx.compose.ui.graphics.Canvas(offscreen),
        size = Size(bmpW.toFloat(), bmpH.toFloat())
      ) {
        drawFittedThumbnailStrokes(
          strokes = strokes,
          palette = palette,
          sourceAspectRatio = safeAspect,
          widthScale = 0.52f,
          isDarkCanvas = false
        )
      }
      val androidBmp = offscreen.asAndroidBitmap()
      val innerPad = if (framed) 8f else 2f
      val destRect = RectF(rect.left + innerPad, rect.top + innerPad, rect.right - innerPad, rect.bottom - innerPad)
      canvas.drawBitmap(androidBmp, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
      androidBmp.recycle()

      cursorY += boxH
    }

    fun drawSignatureBlock(strokes: List<DoodleStrokeData>, palette: List<Color>) {
      val blockH = 74f
      ensureSpace(blockH + 18f)
      advanceOrBreak(8f)
      val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK_MUTED
        textSize = 9.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      }
      canvas.drawText("Signed", MARGIN_H, cursorY + 10f, labelPaint)
      cursorY += 16f

      val sigW = 190f
      val sigH = 58f
      val renderScale = 3
      val offscreen = ImageBitmap((sigW * renderScale).toInt(), (sigH * renderScale).toInt(), ImageBitmapConfig.Argb8888)
      CanvasDrawScope().draw(
        density = Density(renderScale.toFloat()),
        layoutDirection = LayoutDirection.Ltr,
        canvas = androidx.compose.ui.graphics.Canvas(offscreen),
        size = Size(sigW * renderScale, sigH * renderScale)
      ) {
        drawFittedThumbnailStrokes(
          strokes = strokes,
          palette = palette,
          sourceAspectRatio = sigW / sigH,
          widthScale = 0.55f,
          isDarkCanvas = false
        )
      }
      val bmp = offscreen.asAndroidBitmap()
      canvas.drawBitmap(
        bmp,
        null,
        RectF(MARGIN_H, cursorY, MARGIN_H + sigW, cursorY + sigH),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      )
      bmp.recycle()
      cursorY += sigH
    }

    fun drawImageFile(context: Context, path: String): Boolean {
      val file = CryptoVaultManager.resolveReadableFile(context, path)
      if (!file.exists()) return false
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

      var sample = 1
      while ((bounds.outWidth / sample) > 1200 || (bounds.outHeight / sample) > 1200) {
        sample *= 2
      }
      val bmp = BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply {
          inSampleSize = sample
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      ) ?: return false

      return try {
        val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        var drawW = CONTENT_W
        var drawH = drawW / aspect
        if (drawH > 300f) {
          drawH = 300f
          drawW = drawH * aspect
        }
        ensureSpace(drawH)
        val left = MARGIN_H + (CONTENT_W - drawW) * 0.5f
        canvas.drawBitmap(
          bmp,
          null,
          RectF(left, cursorY, left + drawW, cursorY + drawH),
          Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        cursorY += drawH
        true
      } finally {
        bmp.recycle()
      }
    }

    private fun drawFooter(targetCanvas: Canvas, num: Int) {
      val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK_FOOTER
        textSize = 9f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      }
      val y = A4_HEIGHT_PT - 24f
      targetCanvas.drawText("Veil Notes", MARGIN_H, y, footerPaint)
      val pageLabel = "Page $num"
      val w = footerPaint.measureText(pageLabel)
      targetCanvas.drawText(pageLabel, A4_WIDTH_PT - MARGIN_H - w, y, footerPaint)
    }
  }

  private fun buildPdfTextSpannable(
    text: String,
    spans: List<RichSpanData>,
    lineHeadings: Map<Int, Int>
  ): SpannableStringBuilder {
    val builder = SpannableStringBuilder(text)
    val len = text.length

    if (lineHeadings.isNotEmpty() && len > 0) {
      var lineIdx = 0
      var lineStart = 0
      for (line in text.split("\n")) {
        val lineEnd = (lineStart + line.length).coerceAtMost(len)
        if (lineEnd > lineStart) {
          when (lineHeadings[lineIdx]) {
            1 -> {
              builder.setSpan(AbsoluteSizeSpan(18, false), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
              builder.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            2 -> {
              builder.setSpan(AbsoluteSizeSpan(15, false), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
              builder.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
          }
        }
        lineStart = lineEnd + 1
        lineIdx++
      }
    }

    for (sp in spans) {
      val s = sp.start.coerceIn(0, len)
      val e = sp.end.coerceIn(0, len)
      if (e <= s) continue
      when {
        sp.style == RichStyle.BOLD ->
          builder.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.style == RichStyle.ITALIC ->
          builder.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.style == RichStyle.UNDERLINE ->
          builder.setSpan(UnderlineSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.style == RichStyle.STRIKE -> {
          builder.setSpan(StrikethroughSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
          builder.setSpan(ForegroundColorSpan(INK_MUTED), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        RichStyle.isHighlightStyle(sp.style) -> {
          val fillArgb = HighlightColorOption.resolveArgb(sp.style, isDark = false, fallbackYellowArgb = DEFAULT_HIGHLIGHT_BG)
          builder.setSpan(BackgroundColorSpan(fillArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
      }
    }
    return builder
  }

  private fun buildLightPaperPalette(accentColorArgb: Int): List<Color> = listOf(
    Color(accentColorArgb),
    Color(0xFFEC4899),
    Color(0xFFFACC15),
    Color(0xFF10B981),
    Color(0xFF1E293B),
    Color(0xFF38BDF8),
    Color(0xFFFB7185),
    Color(0xFFA855F7),
    Color(0xFFF97316),
    Color(0xFF1E293B)
  )
}
