package com.example.ui.components

import android.util.LruCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.ChecklistItemData
import com.example.data.DoodleStrokeData
import com.example.data.NoteBodyBlock
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.SavedLinkData
import java.io.File

data class HomeCardPreviewData(
  val isBiometricLocked: Boolean,
  val isReceivedProtected: Boolean = false,
  val savedLink: SavedLinkData?,
  val validImages: List<String>,
  val doodleStrokes: List<DoodleStrokeData>,
  val doodleAspectRatio: Float,
  val isTallDoodle: Boolean,
  val hasDoodle: Boolean,
  val plainBodyPreview: String,
  val orderedChecklist: List<ChecklistItemData>,
  val labelList: List<String>,
  val reminderLabel: String,
  val reminderPast: Boolean,
  val selfDestructBadge: String
)

/**
 * High-speed memory cache backing Home cards so scrolling stays locked at 120fps:
 * - Decodes NoteExtras JSON once per note revision.
 * - Pre-builds trimmed Home card preview models.
 * - Pre-renders Doodle thumbnails into GPU-friendly ImageBitmaps instead of
 *   re-tessellating vector strokes on every scroll frame.
 */
object NotePreviewCache {
  private val extrasCache = LruCache<String, NoteExtrasData>(256)
  private val previewCache = LruCache<String, HomeCardPreviewData>(256)

  // Cap doodle thumbnail bitmap cache to ~6 MB (measured in KB)
  private val doodleBitmapCache = object : LruCache<String, ImageBitmap>(6 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int {
      val bytes = value.width.toLong() * value.height.toLong() * 4L
      return ((bytes + 1023L) / 1024L).toInt().coerceAtLeast(1)
    }
  }

  fun getOrDecodeExtras(noteId: Long, updatedAt: Long, rawJson: String): NoteExtrasData {
    val key = "${noteId}_${updatedAt}_${rawJson.hashCode()}"
    extrasCache.get(key)?.let { return it }
    val decoded = NoteExtrasCodec.decode(rawJson)
    extrasCache.put(key, decoded)
    return decoded
  }

  fun getOrBuildPreview(
    note: NoteEntity,
    moveTickedToBottom: Boolean,
    showSelfDestructBadge: Boolean,
    smartLinkSaverEnabled: Boolean
  ): HomeCardPreviewData {
    val key = buildString(112) {
      append(note.id).append('_')
      append(note.updatedAt).append('_')
      append(note.checklistJson.hashCode()).append('_')
      append(note.labels.hashCode()).append('_')
      append(note.reminderTime).append('_')
      append(note.intentTag.hashCode()).append('_')
      append(if (moveTickedToBottom) 1 else 0)
      append(if (showSelfDestructBadge) 1 else 0)
      append(if (smartLinkSaverEnabled) 1 else 0)
    }
    if (!showSelfDestructBadge) {
      previewCache.get(key)?.let { return it }
    } else {
      val cached = previewCache.get(key)
      if (cached != null && cached.selfDestructBadge.isEmpty()) return cached
    }

    val extras = getOrDecodeExtras(note.id, note.updatedAt, note.checklistJson)
    val isReceivedProtected = com.example.data.isReceivedProtectedNote(note, extras)
    val selfDestructBadge = if (showSelfDestructBadge && extras.expiresAt > System.currentTimeMillis()) {
      formatCountdownBadge(extras.expiresAt)
    } else {
      ""
    }
    val built = if (extras.isBiometricLocked || isReceivedProtected) {
      HomeCardPreviewData(
        isBiometricLocked = extras.isBiometricLocked,
        isReceivedProtected = isReceivedProtected,
        savedLink = null,
        validImages = emptyList(),
        doodleStrokes = emptyList(),
        doodleAspectRatio = 0f,
        isTallDoodle = false,
        hasDoodle = false,
        plainBodyPreview = "",
        orderedChecklist = emptyList(),
        labelList = emptyList(),
        reminderLabel = "",
        reminderPast = false,
        selfDestructBadge = if (isReceivedProtected) selfDestructBadge else ""
      )
    } else {
      val resolvedLink = resolveSavedLinkForCard(note, extras.savedLink, smartLinkSaverEnabled)
      val isMultiPage = extras.pages.size >= 2
      val candidateImages = if (isMultiPage) {
        extras.allImages()
      } else {
        val blockImages = extras.bodyBlocks.filterIsInstance<NoteBodyBlock.ImageBlock>().map { it.imagePath }
        if (blockImages.isNotEmpty()) blockImages else extras.images
      }
      val validImages = candidateImages
        .asSequence()
        .filter { path -> path.isNotBlank() && File(path).let { f -> f.exists() && f.isFile && f.length() > 0L } }
        .distinct()
        .take(2)
        .toList()
      val allBlocks = if (isMultiPage) {
        extras.pages.flatMap { it.bodyBlocks } + extras.bodyBlocks
      } else {
        extras.bodyBlocks
      }
      val firstDrawBlock = allBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
        .firstOrNull { it.strokes.isNotEmpty() }
      val firstPageDoodle = if (isMultiPage) {
        extras.pages.firstOrNull { it.doodle?.strokes?.isNotEmpty() == true }?.doodle
      } else {
        null
      } ?: extras.doodle
      val firstPageOverlay = if (isMultiPage) {
        extras.pages.firstOrNull { it.overlayStrokes.isNotEmpty() }?.overlayStrokes.orEmpty()
      } else {
        emptyList()
      }.ifEmpty { extras.overlayStrokes }
      val doodleStrokes = when {
        firstDrawBlock != null -> firstDrawBlock.strokes
        firstPageDoodle?.strokes?.isNotEmpty() == true -> firstPageDoodle.strokes
        firstPageOverlay.isNotEmpty() -> firstPageOverlay
        else -> emptyList()
      }
      val resolvedAspect = when {
        firstDrawBlock != null && firstDrawBlock.aspectRatio > 0.05f -> firstDrawBlock.aspectRatio
        firstPageDoodle != null && firstPageDoodle.aspectRatio > 0.05f -> firstPageDoodle.aspectRatio
        firstPageDoodle?.isFullPage == true -> 0.56f
        firstDrawBlock != null -> (340f / firstDrawBlock.heightDp.coerceIn(120f, 520f))
        else -> 0f
      }
      val isTallDoodle = (firstPageDoodle?.isFullPage == true && firstDrawBlock == null) ||
        (resolvedAspect in 0.25f..0.95f)
      val hasDoodle = doodleStrokes.isNotEmpty() || extractDoodleCount(note.content) > 0
      val rawBodyPreview = if (isMultiPage) {
        extras.pages.asSequence()
          .map { buildFastPlainPreview(it.plainText()) }
          .firstOrNull { it.isNotEmpty() }
          ?: buildFastPlainPreview(note.content)
      } else {
        buildFastPlainPreview(note.content)
      }
      val plainBodyPreview = if (rawBodyPreview.isNotEmpty()) {
        rawBodyPreview
      } else {
        val codes = if (isMultiPage) extras.allCodeBlocks() else extras.codeBlocks
        codes.firstOrNull { it.text.isNotBlank() }?.let { buildRawCodeBlockPreview(it.text) }.orEmpty()
      }
      val orderedChecklist = if (moveTickedToBottom) {
        (extras.checklist.filter { !it.checked } + extras.checklist.filter { it.checked }).take(5)
      } else {
        extras.checklist.take(5)
      }
      val labelList = note.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(3)
      val reminderLabel = formatReminderChip(note.reminderTime)
      val reminderPast = isReminderPast(note.reminderTime)
      HomeCardPreviewData(
        isBiometricLocked = false,
        isReceivedProtected = false,
        savedLink = resolvedLink,
        validImages = validImages,
        doodleStrokes = doodleStrokes,
        doodleAspectRatio = resolvedAspect,
        isTallDoodle = isTallDoodle,
        hasDoodle = hasDoodle,
        plainBodyPreview = plainBodyPreview,
        orderedChecklist = orderedChecklist,
        labelList = labelList,
        reminderLabel = reminderLabel,
        reminderPast = reminderPast,
        selfDestructBadge = selfDestructBadge
      )
    }

    if (built.selfDestructBadge.isEmpty()) {
      previewCache.put(key, built)
    }
    return built
  }

  fun getOrRenderDoodleThumbnail(
    cacheKey: String,
    strokes: List<DoodleStrokeData>,
    palette: List<Color>,
    sourceAspectRatio: Float,
    widthPx: Int,
    heightPx: Int,
    density: Float
  ): ImageBitmap? {
    if (strokes.isEmpty() || widthPx <= 0 || heightPx <= 0) return null
    val safeW = widthPx.coerceIn(120, 420)
    val safeH = heightPx.coerceIn(80, 360)
    val paletteHash = palette.fold(17) { acc, c -> acc * 31 + c.toArgb() }
    val fullKey = "${cacheKey}_${strokes.size}_${strokes.hashCode()}_${safeW}x${safeH}_${paletteHash}_${(sourceAspectRatio * 100f).toInt()}"
    doodleBitmapCache.get(fullKey)?.let { return it }

    return runCatching {
      val bitmap = ImageBitmap(safeW, safeH, ImageBitmapConfig.Argb8888)
      val composeCanvas = Canvas(bitmap)
      val drawScope = CanvasDrawScope()
      drawScope.draw(
        density = Density(density.coerceAtLeast(1f)),
        layoutDirection = LayoutDirection.Ltr,
        canvas = composeCanvas,
        size = Size(safeW.toFloat(), safeH.toFloat())
      ) {
        drawFittedThumbnailStrokes(
          strokes = strokes,
          palette = palette,
          sourceAspectRatio = sourceAspectRatio,
          widthScale = 0.48f
        )
      }
      doodleBitmapCache.put(fullKey, bitmap)
      bitmap
    }.getOrNull()
  }

  fun clear() {
    extrasCache.evictAll()
    previewCache.evictAll()
    doodleBitmapCache.evictAll()
  }

  private fun buildRawCodeBlockPreview(codeText: String): String {
    val trimmed = codeText.trim()
    if (trimmed.isEmpty()) return ""
    val head = if (trimmed.length > 420) trimmed.substring(0, 420) else trimmed
    return head.lineSequence().take(6).joinToString("\n").trimEnd()
  }

  private fun buildFastPlainPreview(rawContent: String): String {
    if (rawContent.isEmpty()) return ""
    val stripped = stripDoodleMarkers(rawContent)
    if (stripped.isEmpty()) return ""
    val head = if (stripped.length > 420) stripped.substring(0, 420) else stripped
    val lines = head.lineSequence().take(6).map { line ->
      line
        .replace("**", "")
        .replace("__", "")
        .replace("~~", "")
        .replace("==", "")
        .removePrefix("## ")
        .removePrefix("# ")
    }
    return lines.joinToString("\n").trimEnd()
  }
}
