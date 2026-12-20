package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class ChecklistItemData(
  val id: Long,
  val text: String,
  val checked: Boolean
)

/**
 * Character-range inline style for true WYSIWYG rich text (zero visible Markdown symbols).
 * style: "b" = bold, "i" = italic, "u" = underline, "s" = strikethrough, "hl" = highlight
 */
data class RichSpanData(
  val start: Int,
  val end: Int,
  val style: String
)

/**
 * Copyable Prompt / Code Block stored inside a note.
 */
data class CodeBlockData(
  val id: Long,
  val text: String
)

/**
 * Secret Scratch-to-Reveal foil card stored inside a note.
 * Supports Text, Image, and Drawing content with optional silent self-destruct timerSeconds (0..604,800s / 7 days).
 */
data class ScratchCardData(
  val id: Long,
  val secretText: String = "",
  val isRevealed: Boolean = false,
  val contentType: String = "text", // "text", "image", "draw"
  val imagePath: String = "",
  val strokes: List<DoodleStrokeData> = emptyList(),
  val timerSeconds: Int = 0, // 0 = Off, up to 604,800s (7 days)
  val preventScreenshot: Boolean = false
) {
  fun hasContent(): Boolean = when (contentType) {
    "image" -> imagePath.isNotBlank()
    "draw" -> strokes.isNotEmpty()
    else -> secretText.isNotBlank()
  }
}

/**
 * Recorded voice note attachment saved in app-internal filesDir/note_voice/.
 */
data class VoiceNoteData(
  val id: Long,
  val filePath: String,
  val durationMs: Long,
  val createdAt: Long = System.currentTimeMillis()
)

/**
 * Attached note music (Calm Sound or user-selected My Song with 30s loop trim and quality).
 */
data class NoteMusicData(
  val mode: String = "calm", // "calm" or "my_song"
  val calmTrackId: String = "piano", // "piano", "rain", "lofi"
  val songName: String = "",
  val songPath: String = "",
  val songDurationMs: Long = 0L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 30_000L,
  val quality: String = "standard" // "standard" or "high"
)

/**
 * Lightweight local version history snapshot (keep up to 5 latest versions per note).
 */
data class NoteVersionSnapshot(
  val timestamp: Long,
  val title: String,
  val content: String,
  val richSpans: List<RichSpanData> = emptyList(),
  val lineHeadings: Map<Int, Int> = emptyMap()
)

/**
 * Normalized stroke (x, y in 0f..1f relative to canvas dimensions) so drawings
 * scale smoothly between full-page canvas, resizable inline boxes, and card thumbnails.
 * brushType: 0 = pen, 1 = fountain pen, 2 = highlighter, 3 = eraser
 */
data class DoodleStrokeData(
  val points: List<Pair<Float, Float>>,
  val colorIndex: Int, // 0..9 palette, -1 = eraser
  val widthDp: Float,
  val alpha: Float,
  val brushType: Int = 0,
  val isAbsoluteDp: Boolean = false,
  val customColorArgb: Int = 0,
  val strokeStyle: Int = 0, // 0 = Solid, 1 = Dashed, 2 = Glow
  val stampType: String = "", // empty = freehand/shape stroke; non-empty = vector stamp ID
  val isFilled: Boolean = false // true = closed interior fill vector shape
)

data class DoodleBlockData(
  val strokes: List<DoodleStrokeData> = emptyList(),
  val heightDp: Float = 160f,
  val widthFraction: Float = 1f,
  val isFullPage: Boolean = false,
  val aspectRatio: Float = 0f,
  val isFrameless: Boolean = false
)

data class ImagePanData(
  val panOffsetX: Float = 0f,
  val panOffsetY: Float = 0f,
  val panScale: Float = 1f,
  val biasX: Float = 0f
) {
  val isDefault: Boolean
    get() = panOffsetX == 0f && panOffsetY == 0f && panScale <= 1.001f && biasX == 0f
}

data class NotePageData(
  val id: Long,
  val text: String = "",
  val richSpans: List<RichSpanData> = emptyList(),
  val lineHeadings: Map<Int, Int> = emptyMap(),
  val bodyBlocks: List<NoteBodyBlock> = emptyList(),
  val overlayStrokes: List<DoodleStrokeData> = emptyList(),
  val doodle: DoodleBlockData? = null,
  val images: List<String> = emptyList(),
  val imageFitModes: Set<String> = emptySet(),
  val imageCropBiases: Map<String, Float> = emptyMap(),
  val imagePans: Map<String, ImagePanData> = emptyMap(),
  val codeBlocks: List<CodeBlockData> = emptyList(),
  val scratchCards: List<ScratchCardData> = emptyList(),
  val voiceNotes: List<VoiceNoteData> = emptyList()
) {
  fun plainText(): String {
    val blockText = NoteBodyBlockOps.combinedPlainText(bodyBlocks)
    return if (blockText.isNotEmpty()) blockText else text
  }

  fun allDrawStrokesCount(): Int {
    val blockCount = bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>().sumOf { it.strokes.size }
    val doodleCount = doodle?.strokes?.size ?: 0
    return blockCount + overlayStrokes.size + doodleCount
  }
}

data class NoteExtrasData(
  val isChecklistMode: Boolean = false,
  val checklist: List<ChecklistItemData> = emptyList(),
  val doodle: DoodleBlockData? = null,
  val images: List<String> = emptyList(),
  val backgroundPattern: String = "none",
  val richSpans: List<RichSpanData> = emptyList(),
  val lineHeadings: Map<Int, Int> = emptyMap(), // lineIndex -> 1 (H1) or 2 (H2)
  val expiresAt: Long = 0L, // Self-destruct timestamp (epoch ms), 0L = disabled
  val deletedAt: Long = 0L, // Moved-to-Trash timestamp (epoch ms) for 30-day auto-empty
  val codeBlocks: List<CodeBlockData> = emptyList(),
  val versionHistory: List<NoteVersionSnapshot> = emptyList(),
  val isPinnedNotification: Boolean = false,
  val isBiometricLocked: Boolean = false,
  val savedLink: SavedLinkData? = null,
  val overlayStrokes: List<DoodleStrokeData> = emptyList(),
  val imageFitModes: Set<String> = emptySet(),
  val imageCropBiases: Map<String, Float> = emptyMap(),
  val imagePans: Map<String, ImagePanData> = emptyMap(),
  val bodyBlocks: List<NoteBodyBlock> = emptyList(),
  val voiceNotes: List<VoiceNoteData> = emptyList(),
  val attachedMusic: NoteMusicData? = null,
  val scratchCards: List<ScratchCardData> = emptyList(),
  val isViewOnce: Boolean = false,
  val sharePacketId: String = "",
  val preventScreenshot: Boolean = false,
  val isReceivedNote: Boolean = false,
  val receivedAtMs: Long = 0L,
  val signature: NoteSignatureData? = null,
  val pages: List<NotePageData> = emptyList(),
  val lastPageIndex: Int = 0
) {
  fun allPlainText(fallbackContent: String = ""): String {
    if (pages.size < 2) return fallbackContent
    val combined = pages.map { it.plainText() }.filter { it.isNotBlank() }.joinToString("\n\n")
    return combined.ifBlank { fallbackContent }
  }

  fun allImages(): List<String> {
    val result = linkedSetOf<String>()
    result.addAll(images.filter { it.isNotBlank() })
    bodyBlocks.filterIsInstance<NoteBodyBlock.ImageBlock>().forEach {
      if (it.imagePath.isNotBlank()) result.add(it.imagePath)
    }
    pages.forEach { pg ->
      result.addAll(pg.images.filter { it.isNotBlank() })
      pg.bodyBlocks.filterIsInstance<NoteBodyBlock.ImageBlock>().forEach {
        if (it.imagePath.isNotBlank()) result.add(it.imagePath)
      }
    }
    return result.toList()
  }

  fun allVoiceNotes(): List<VoiceNoteData> {
    val byPath = linkedMapOf<String, VoiceNoteData>()
    fun addAll(items: List<VoiceNoteData>) {
      items.forEach { vn -> if (vn.filePath.isNotBlank()) byPath.putIfAbsent(vn.filePath, vn) }
    }
    addAll(voiceNotes)
    addAll(bodyBlocks.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote })
    pages.forEach { pg ->
      addAll(pg.voiceNotes)
      addAll(pg.bodyBlocks.filterIsInstance<NoteBodyBlock.VoiceBlock>().map { it.voiceNote })
    }
    return byPath.values.toList()
  }

  fun allScratchCards(): List<ScratchCardData> {
    val byId = linkedMapOf<Long, ScratchCardData>()
    fun addAll(items: List<ScratchCardData>) {
      items.forEach { sc -> byId.putIfAbsent(sc.id, sc) }
    }
    addAll(scratchCards)
    addAll(bodyBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard })
    pages.forEach { pg ->
      addAll(pg.scratchCards)
      addAll(pg.bodyBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard })
    }
    return byId.values.toList()
  }

  fun allCodeBlocks(): List<CodeBlockData> {
    val out = mutableListOf<CodeBlockData>()
    val seen = hashSetOf<String>()
    fun addIfNew(cb: CodeBlockData) {
      if (cb.text.isNotBlank() && seen.add("${cb.id}:${cb.text}")) out.add(cb)
    }
    codeBlocks.forEach(::addIfNew)
    bodyBlocks.filterIsInstance<NoteBodyBlock.CodeBlock>().forEach { addIfNew(it.codeBlock) }
    pages.forEach { pg ->
      pg.codeBlocks.forEach(::addIfNew)
      pg.bodyBlocks.filterIsInstance<NoteBodyBlock.CodeBlock>().forEach { addIfNew(it.codeBlock) }
    }
    return out
  }
}

data class NoteSignatureData(
  val strokes: List<DoodleStrokeData>,
  val signedAtMs: Long,
  val signedTitle: String,
  val signedContent: String
) {
  fun isModifiedAgainst(currentTitle: String, currentContent: String): Boolean {
    return signedTitle != currentTitle || signedContent != currentContent
  }
}

fun hasNoteScreenshotProtection(extras: NoteExtrasData): Boolean {
  return extras.preventScreenshot ||
    extras.expiresAt > 0L ||
    extras.isViewOnce ||
    extras.scratchCards.any { it.timerSeconds > 0 || it.preventScreenshot }
}

fun isReceivedProtectedNote(note: NoteEntity?, extras: NoteExtrasData): Boolean {
  if (!extras.isReceivedNote) return false
  return (note?.isHidden == true) ||
    extras.isBiometricLocked ||
    extras.expiresAt > 0L ||
    extras.preventScreenshot ||
    extras.isViewOnce ||
    extras.scratchCards.any { it.timerSeconds > 0 || it.preventScreenshot }
}

object NoteExtrasCodec {
  fun encode(extras: NoteExtrasData): String {
    if (!extras.isChecklistMode &&
      extras.checklist.isEmpty() &&
      extras.doodle == null &&
      extras.images.isEmpty() &&
      (extras.backgroundPattern.isBlank() || extras.backgroundPattern == "none") &&
      extras.richSpans.isEmpty() &&
      extras.lineHeadings.isEmpty() &&
      extras.expiresAt <= 0L &&
      extras.deletedAt <= 0L &&
      extras.codeBlocks.isEmpty() &&
      extras.versionHistory.isEmpty() &&
      !extras.isPinnedNotification &&
      !extras.isBiometricLocked &&
      extras.savedLink == null &&
      extras.overlayStrokes.isEmpty() &&
      extras.imageFitModes.isEmpty() &&
      extras.imageCropBiases.isEmpty() &&
      extras.imagePans.values.all { it.isDefault } &&
      extras.bodyBlocks.isEmpty() &&
      extras.voiceNotes.isEmpty() &&
      extras.attachedMusic == null &&
      extras.scratchCards.isEmpty() &&
      !extras.isViewOnce &&
      extras.sharePacketId.isBlank() &&
      !extras.preventScreenshot &&
      !extras.isReceivedNote &&
      extras.receivedAtMs <= 0L &&
      extras.signature == null &&
      extras.pages.size < 2 &&
      extras.lastPageIndex <= 0
    ) {
      return ""
    }
    val root = JSONObject()
    val hasValidChecklist = extras.checklist.any { it.text.isNotBlank() || it.checked }
    root.put("isChecklist", extras.isChecklistMode && hasValidChecklist)

    if (extras.backgroundPattern.isNotBlank() && extras.backgroundPattern != "none") {
      root.put("bgPattern", extras.backgroundPattern)
    }

    if (extras.expiresAt > 0L) {
      root.put("expiresAt", extras.expiresAt)
    }

    if (extras.deletedAt > 0L) {
      root.put("deletedAt", extras.deletedAt)
    }

    if (extras.isPinnedNotification) {
      root.put("pinNotif", true)
    }

    if (extras.isBiometricLocked) {
      root.put("bioLock", true)
    }

    if (extras.isViewOnce) {
      root.put("viewOnce", true)
    }
    if (extras.sharePacketId.isNotBlank()) {
      root.put("sharePacketId", extras.sharePacketId)
    }
    if (extras.preventScreenshot) {
      root.put("preventSs", true)
    }
    if (extras.isReceivedNote) {
      root.put("received", true)
    }
    if (extras.receivedAtMs > 0L) {
      root.put("receivedAt", extras.receivedAtMs)
    }

    extras.savedLink?.let { sl ->
      root.put("savedLink", JSONObject().apply {
        put("u", sl.cleanUrl)
        put("d", sl.domain)
        put("p", sl.platformId)
        if (sl.reason.isNotBlank()) put("r", sl.reason)
        if (sl.intentTag.isNotBlank()) put("tag", sl.intentTag)
      })
    }

    if (extras.images.isNotEmpty()) {
      val imgArr = JSONArray()
      extras.images.forEach { path -> imgArr.put(path) }
      root.put("images", imgArr)
    }

    if (extras.imageFitModes.isNotEmpty()) {
      val fitArr = JSONArray()
      extras.imageFitModes.forEach { path -> fitArr.put(path) }
      root.put("imgFit", fitArr)
    }

    if (extras.imageCropBiases.isNotEmpty()) {
      val cropObj = JSONObject()
      extras.imageCropBiases.forEach { (path, bias) ->
        if (path.isNotBlank()) {
          cropObj.put(path, bias.coerceIn(-1f, 1f).toDouble())
        }
      }
      if (cropObj.length() > 0) root.put("imgCrop", cropObj)
    }

    if (extras.imagePans.isNotEmpty()) {
      val panObj = JSONObject()
      extras.imagePans.forEach { (path, pan) ->
        if (path.isNotBlank() && !pan.isDefault) {
          panObj.put(path, JSONObject().apply {
            put("x", pan.panOffsetX.coerceIn(-2f, 2f).toDouble())
            put("y", pan.panOffsetY.coerceIn(-2f, 2f).toDouble())
            put("s", pan.panScale.coerceIn(1f, 4f).toDouble())
            if (pan.biasX != 0f) put("bx", pan.biasX.coerceIn(-1f, 1f).toDouble())
          })
        }
      }
      if (panObj.length() > 0) root.put("imgPan", panObj)
    }

    if (extras.richSpans.isNotEmpty()) {
      val spArr = encodeSpansArray(extras.richSpans)
      if (spArr.length() > 0) root.put("spans", spArr)
    }

    if (extras.lineHeadings.isNotEmpty()) {
      val hObj = encodeHeadingsObject(extras.lineHeadings)
      if (hObj.length() > 0) root.put("headings", hObj)
    }

    if (extras.codeBlocks.isNotEmpty()) {
      val cbArr = JSONArray()
      extras.codeBlocks.forEach { cb ->
        cbArr.put(JSONObject().apply {
          put("id", cb.id)
          put("t", cb.text)
        })
      }
      root.put("codeBlocks", cbArr)
    }

    if (extras.versionHistory.isNotEmpty()) {
      val vhArr = JSONArray()
      extras.versionHistory.take(5).forEach { v ->
        vhArr.put(JSONObject().apply {
          put("ts", v.timestamp)
          put("ti", v.title)
          put("co", v.content)
          if (v.richSpans.isNotEmpty()) {
            put("sp", encodeSpansArray(v.richSpans))
          }
          if (v.lineHeadings.isNotEmpty()) {
            put("hd", encodeHeadingsObject(v.lineHeadings))
          }
        })
      }
      root.put("versions", vhArr)
    }

    if (extras.checklist.isNotEmpty()) {
      val cArr = JSONArray()
      extras.checklist.forEach { item ->
        cArr.put(JSONObject().apply {
          put("id", item.id)
          put("t", item.text)
          put("c", item.checked)
        })
      }
      root.put("checklist", cArr)
    }

    extras.doodle?.let { d ->
      val dObj = JSONObject().apply {
        put("h", d.heightDp.coerceIn(120f, 520f).toDouble())
        put("w", d.widthFraction.coerceIn(0.45f, 1f).toDouble())
        put("fp", d.isFullPage)
        if (d.aspectRatio > 0f) put("ar", d.aspectRatio.toDouble())
        if (d.isFrameless) put("fl", true)
        put("s", encodeStrokesArray(d.strokes))
      }
      root.put("doodle", dObj)
    }

    if (extras.overlayStrokes.isNotEmpty()) {
      root.put("overlay", encodeStrokesArray(extras.overlayStrokes))
    }

    if (extras.bodyBlocks.isNotEmpty()) {
      val bArr = JSONArray()
      extras.bodyBlocks.forEach { block ->
        when (block) {
          is NoteBodyBlock.TextBlock -> {
            bArr.put(JSONObject().apply {
              put("type", "text")
              put("id", block.id)
              put("t", block.text)
              if (block.richSpans.isNotEmpty()) put("sp", encodeSpansArray(block.richSpans))
              if (block.lineHeadings.isNotEmpty()) put("hd", encodeHeadingsObject(block.lineHeadings))
            })
          }
          is NoteBodyBlock.ImageBlock -> {
            if (block.imagePath.isNotBlank()) {
              bArr.put(JSONObject().apply {
                put("type", "image")
                put("id", block.id)
                put("p", block.imagePath)
                put("h", block.heightDp.coerceIn(120f, 520f).toDouble())
              })
            }
          }
          is NoteBodyBlock.DrawBlock -> {
            bArr.put(JSONObject().apply {
              put("type", "draw")
              put("id", block.id)
              put("h", block.heightDp.coerceIn(120f, 520f).toDouble())
              put("w", block.widthFraction.coerceIn(0.45f, 1f).toDouble())
              if (block.aspectRatio > 0f) put("ar", block.aspectRatio.toDouble())
              if (block.isFrameless) put("fl", true)
              put("s", encodeStrokesArray(block.strokes))
            })
          }
          is NoteBodyBlock.VoiceBlock -> {
            if (block.voiceNote.filePath.isNotBlank()) {
              bArr.put(JSONObject().apply {
                put("type", "voice")
                put("id", block.id)
                put("vid", block.voiceNote.id)
                put("p", block.voiceNote.filePath)
                put("d", block.voiceNote.durationMs.coerceAtLeast(0L))
                put("ts", block.voiceNote.createdAt)
              })
            }
          }
          is NoteBodyBlock.CodeBlock -> {
            if (block.codeBlock.text.isNotBlank()) {
              bArr.put(JSONObject().apply {
                put("type", "code")
                put("id", block.id)
                put("cid", block.codeBlock.id)
                put("t", block.codeBlock.text)
              })
            }
          }
          is NoteBodyBlock.ScratchBlock -> {
            val sc = block.scratchCard
            bArr.put(JSONObject().apply {
              put("type", "scratch")
              put("id", block.id)
              put("sid", sc.id)
              put("t", sc.secretText)
              put("r", sc.isRevealed)
              if (sc.contentType.isNotBlank() && sc.contentType != "text") put("ct", sc.contentType)
              if (sc.imagePath.isNotBlank()) put("ip", sc.imagePath)
              if (sc.strokes.isNotEmpty()) put("st", encodeStrokesArray(sc.strokes))
              if (sc.timerSeconds > 0) put("ts", sc.timerSeconds.coerceIn(0, 604_800))
              if (sc.preventScreenshot) put("ps", true)
            })
          }
        }
      }
      if (bArr.length() > 0) root.put("blocks", bArr)
    }

    if (extras.scratchCards.isNotEmpty()) {
      val scArr = JSONArray()
      extras.scratchCards.forEach { sc ->
        scArr.put(JSONObject().apply {
          put("id", sc.id)
          put("t", sc.secretText)
          put("r", sc.isRevealed)
          if (sc.contentType.isNotBlank() && sc.contentType != "text") put("ct", sc.contentType)
          if (sc.imagePath.isNotBlank()) put("ip", sc.imagePath)
          if (sc.strokes.isNotEmpty()) put("st", encodeStrokesArray(sc.strokes))
          if (sc.timerSeconds > 0) put("ts", sc.timerSeconds.coerceIn(0, 604_800))
          if (sc.preventScreenshot) put("ps", true)
        })
      }
      root.put("scratchCards", scArr)
    }

    if (extras.voiceNotes.isNotEmpty()) {
      val vArr = JSONArray()
      extras.voiceNotes.forEach { vn ->
        if (vn.filePath.isNotBlank()) {
          vArr.put(JSONObject().apply {
            put("id", vn.id)
            put("p", vn.filePath)
            put("d", vn.durationMs.coerceAtLeast(0L))
            put("ts", vn.createdAt)
          })
        }
      }
      if (vArr.length() > 0) root.put("voiceNotes", vArr)
    }

    extras.attachedMusic?.let { m ->
      root.put("music", JSONObject().apply {
        put("m", m.mode)
        put("t", m.calmTrackId)
        if (m.songName.isNotBlank()) put("n", m.songName)
        if (m.songPath.isNotBlank()) put("p", m.songPath)
        if (m.songDurationMs > 0L) put("d", m.songDurationMs)
        put("s", m.trimStartMs.coerceAtLeast(0L))
        put("e", m.trimEndMs.coerceAtLeast(1_000L))
        put("q", m.quality.ifBlank { "standard" })
      })
    }

    extras.signature?.takeIf { it.strokes.isNotEmpty() }?.let { sig ->
      root.put("sig", JSONObject().apply {
        put("s", encodeStrokesArray(sig.strokes))
        put("ts", sig.signedAtMs)
        put("ti", sig.signedTitle)
        put("co", sig.signedContent)
      })
    }

    if (extras.pages.size >= 2) {
      val pgArr = JSONArray()
      extras.pages.forEach { pg ->
        pgArr.put(encodePageObject(pg))
      }
      root.put("pages", pgArr)
      val safeLastPage = extras.lastPageIndex.coerceIn(0, extras.pages.lastIndex)
      if (safeLastPage > 0) {
        root.put("lastPage", safeLastPage)
      }
    }

    return root.toString()
  }

  fun decode(raw: String): NoteExtrasData {
    if (raw.isBlank()) return NoteExtrasData()
    return try {
      val root = JSONObject(raw)
      val isChecklist = root.optBoolean("isChecklist", false)
      val bgPattern = root.optString("bgPattern", "none").ifBlank { "none" }
      val expiresAt = root.optLong("expiresAt", 0L)
      val deletedAt = root.optLong("deletedAt", 0L)
      val isPinnedNotification = root.optBoolean("pinNotif", false)
      val isBiometricLocked = root.optBoolean("bioLock", false)
      val isViewOnce = root.optBoolean("viewOnce", false)
      val sharePacketId = root.optString("sharePacketId", "").trim()
      val preventScreenshot = root.optBoolean("preventSs", false)
      val isReceivedNote = root.optBoolean("received", false)
      val receivedAtMs = root.optLong("receivedAt", 0L).coerceAtLeast(0L)
      val slObj = root.optJSONObject("savedLink")
      val savedLink = if (slObj != null) {
        val u = slObj.optString("u", "").trim()
        if (u.isNotEmpty()) {
          SavedLinkData(
            cleanUrl = u,
            domain = slObj.optString("d", "").ifBlank { SmartLinkUtils.extractCleanDomain(u) },
            platformId = slObj.optString("p", "").ifBlank { SmartLinkUtils.detectPlatform(u).id },
            reason = slObj.optString("r", ""),
            intentTag = slObj.optString("tag", "")
          )
        } else null
      } else null

      val images = mutableListOf<String>()
      val imgArr = root.optJSONArray("images")
      if (imgArr != null) {
        for (i in 0 until imgArr.length()) {
          val p = imgArr.optString(i, "").trim()
          if (p.isNotEmpty()) images.add(p)
        }
      }

      val imageFitModes = mutableSetOf<String>()
      val fitArr = root.optJSONArray("imgFit")
      if (fitArr != null) {
        for (i in 0 until fitArr.length()) {
          val p = fitArr.optString(i, "").trim()
          if (p.isNotEmpty()) imageFitModes.add(p)
        }
      }

      val imageCropBiases = mutableMapOf<String, Float>()
      val cropObj = root.optJSONObject("imgCrop")
      if (cropObj != null) {
        val keys = cropObj.keys()
        while (keys.hasNext()) {
          val p = keys.next()
          val bias = cropObj.optDouble(p, 0.0).toFloat().coerceIn(-1f, 1f)
          if (p.isNotBlank()) imageCropBiases[p] = bias
        }
      }

      val imagePans = mutableMapOf<String, ImagePanData>()
      val panObj = root.optJSONObject("imgPan")
      if (panObj != null) {
        val keys = panObj.keys()
        while (keys.hasNext()) {
          val p = keys.next()
          val o = panObj.optJSONObject(p) ?: continue
          if (p.isNotBlank()) {
            imagePans[p] = ImagePanData(
              panOffsetX = o.optDouble("x", 0.0).toFloat().coerceIn(-2f, 2f),
              panOffsetY = o.optDouble("y", 0.0).toFloat().coerceIn(-2f, 2f),
              panScale = o.optDouble("s", 1.0).toFloat().coerceIn(1f, 4f),
              biasX = o.optDouble("bx", 0.0).toFloat().coerceIn(-1f, 1f)
            )
          }
        }
      }

      val richSpans = decodeSpansArray(root.optJSONArray("spans"))
      val lineHeadings = decodeHeadingsObject(root.optJSONObject("headings"))

      val codeBlocks = mutableListOf<CodeBlockData>()
      val cbArr = root.optJSONArray("codeBlocks")
      if (cbArr != null) {
        for (i in 0 until cbArr.length()) {
          val o = cbArr.getJSONObject(i)
          codeBlocks.add(
            CodeBlockData(
              id = o.optLong("id", i.toLong() + 1L),
              text = o.optString("t", "")
            )
          )
        }
      }

      val versionHistory = mutableListOf<NoteVersionSnapshot>()
      val vhArr = root.optJSONArray("versions")
      if (vhArr != null) {
        for (i in 0 until vhArr.length()) {
          val o = vhArr.getJSONObject(i)
          versionHistory.add(
            NoteVersionSnapshot(
              timestamp = o.optLong("ts", 0L),
              title = o.optString("ti", ""),
              content = o.optString("co", ""),
              richSpans = decodeSpansArray(o.optJSONArray("sp")),
              lineHeadings = decodeHeadingsObject(o.optJSONObject("hd"))
            )
          )
        }
      }

      val checklist = mutableListOf<ChecklistItemData>()
      val cArr = root.optJSONArray("checklist")
      if (cArr != null) {
        for (i in 0 until cArr.length()) {
          val o = cArr.getJSONObject(i)
          checklist.add(
            ChecklistItemData(
              id = o.optLong("id", i.toLong() + 1L),
              text = o.optString("t", ""),
              checked = o.optBoolean("c", false)
            )
          )
        }
      }

      val dObj = root.optJSONObject("doodle")
      val doodle = if (dObj != null) {
        DoodleBlockData(
          strokes = decodeStrokesArray(dObj.optJSONArray("s")),
          heightDp = dObj.optDouble("h", 180.0).toFloat().coerceIn(120f, 520f),
          widthFraction = dObj.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
          isFullPage = dObj.optBoolean("fp", false),
          aspectRatio = dObj.optDouble("ar", 0.0).toFloat().coerceIn(0f, 4f),
          isFrameless = dObj.optBoolean("fl", false)
        )
      } else {
        null
      }

      val overlayStrokes = decodeStrokesArray(root.optJSONArray("overlay"))

      val bodyBlocks = mutableListOf<NoteBodyBlock>()
      val bArr = root.optJSONArray("blocks")
      if (bArr != null) {
        for (i in 0 until bArr.length()) {
          val o = bArr.optJSONObject(i) ?: continue
          val id = o.optLong("id", i.toLong() + 1L)
          when (o.optString("type", "")) {
            "text" -> {
              bodyBlocks.add(
                NoteBodyBlock.TextBlock(
                  id = id,
                  text = o.optString("t", ""),
                  richSpans = decodeSpansArray(o.optJSONArray("sp")),
                  lineHeadings = decodeHeadingsObject(o.optJSONObject("hd"))
                )
              )
            }
            "image" -> {
              val path = o.optString("p", "").trim()
              if (path.isNotEmpty()) {
                bodyBlocks.add(
                  NoteBodyBlock.ImageBlock(
                    id = id,
                    imagePath = path,
                    heightDp = o.optDouble("h", 190.0).toFloat().coerceIn(120f, 520f)
                  )
                )
              }
            }
            "draw" -> {
              bodyBlocks.add(
                NoteBodyBlock.DrawBlock(
                  id = id,
                  strokes = decodeStrokesArray(o.optJSONArray("s")),
                  heightDp = o.optDouble("h", 180.0).toFloat().coerceIn(120f, 520f),
                  widthFraction = o.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
                  aspectRatio = o.optDouble("ar", 0.0).toFloat().coerceIn(0f, 4f),
                  isFrameless = o.optBoolean("fl", false)
                )
              )
            }
            "voice" -> {
              val path = o.optString("p", "").trim()
              if (path.isNotEmpty()) {
                bodyBlocks.add(
                  NoteBodyBlock.VoiceBlock(
                    id = id,
                    voiceNote = VoiceNoteData(
                      id = o.optLong("vid", id),
                      filePath = path,
                      durationMs = o.optLong("d", 0L).coerceAtLeast(0L),
                      createdAt = o.optLong("ts", 0L)
                    )
                  )
                )
              }
            }
            "code" -> {
              val text = o.optString("t", "")
              if (text.isNotEmpty()) {
                bodyBlocks.add(
                  NoteBodyBlock.CodeBlock(
                    id = id,
                    codeBlock = CodeBlockData(
                      id = o.optLong("cid", id),
                      text = text
                    )
                  )
                )
              }
            }
            "scratch" -> {
              bodyBlocks.add(
                NoteBodyBlock.ScratchBlock(
                  id = id,
                  scratchCard = ScratchCardData(
                    id = o.optLong("sid", id),
                    secretText = o.optString("t", ""),
                    isRevealed = o.optBoolean("r", false),
                    contentType = o.optString("ct", "text").ifBlank { "text" },
                    imagePath = o.optString("ip", ""),
                    strokes = decodeStrokesArray(o.optJSONArray("st")),
                    timerSeconds = o.optInt("ts", 0).coerceIn(0, 604_800),
                    preventScreenshot = o.optBoolean("ps", false)
                  )
                )
              )
            }
          }
        }
      }

      val scratchCards = mutableListOf<ScratchCardData>()
      val scArr = root.optJSONArray("scratchCards")
      if (scArr != null) {
        for (i in 0 until scArr.length()) {
          val o = scArr.optJSONObject(i) ?: continue
          scratchCards.add(
            ScratchCardData(
              id = o.optLong("id", i.toLong() + 1L),
              secretText = o.optString("t", ""),
              isRevealed = o.optBoolean("r", false),
              contentType = o.optString("ct", "text").ifBlank { "text" },
              imagePath = o.optString("ip", ""),
              strokes = decodeStrokesArray(o.optJSONArray("st")),
              timerSeconds = o.optInt("ts", 0).coerceIn(0, 604_800),
              preventScreenshot = o.optBoolean("ps", false)
            )
          )
        }
      }

      val voiceNotes = mutableListOf<VoiceNoteData>()
      val vArr = root.optJSONArray("voiceNotes")
      if (vArr != null) {
        for (i in 0 until vArr.length()) {
          val o = vArr.optJSONObject(i) ?: continue
          val path = o.optString("p", "").trim()
          if (path.isNotEmpty()) {
            voiceNotes.add(
              VoiceNoteData(
                id = o.optLong("id", i.toLong() + 1L),
                filePath = path,
                durationMs = o.optLong("d", 0L).coerceAtLeast(0L),
                createdAt = o.optLong("ts", 0L)
              )
            )
          }
        }
      }

      val mObj = root.optJSONObject("music")
      val attachedMusic = if (mObj != null) {
        val mMode = mObj.optString("m", "calm").ifBlank { "calm" }
        val mTrack = mObj.optString("t", "piano").ifBlank { "piano" }
        val mPath = mObj.optString("p", "").trim()
        val mName = mObj.optString("n", "").trim()
        if (mMode == "my_song" && mPath.isBlank()) {
          null
        } else {
          NoteMusicData(
            mode = mMode,
            calmTrackId = mTrack,
            songName = mName,
            songPath = mPath,
            songDurationMs = mObj.optLong("d", 0L).coerceAtLeast(0L),
            trimStartMs = mObj.optLong("s", 0L).coerceAtLeast(0L),
            trimEndMs = mObj.optLong("e", 30_000L).coerceAtLeast(1_000L),
            quality = mObj.optString("q", "standard").ifBlank { "standard" }
          )
        }
      } else null

      val sigObj = root.optJSONObject("sig")
      val signature = if (sigObj != null) {
        val sigStrokes = decodeStrokesArray(sigObj.optJSONArray("s"))
        if (sigStrokes.isNotEmpty()) {
          NoteSignatureData(
            strokes = sigStrokes,
            signedAtMs = sigObj.optLong("ts", 0L).coerceAtLeast(0L),
            signedTitle = sigObj.optString("ti", ""),
            signedContent = sigObj.optString("co", "")
          )
        } else null
      } else null

      val pages = mutableListOf<NotePageData>()
      val pgArr = root.optJSONArray("pages")
      if (pgArr != null) {
        for (i in 0 until pgArr.length()) {
          val o = pgArr.optJSONObject(i) ?: continue
          pages.add(decodePageObject(o, i))
        }
      }
      val normalizedPages = if (pages.size >= 2) pages else emptyList()
      val lastPageIndex = if (normalizedPages.size >= 2) {
        root.optInt("lastPage", 0).coerceIn(0, normalizedPages.lastIndex)
      } else 0

      val validChecklist = checklist.filter { it.text.isNotBlank() || it.checked }
      NoteExtrasData(
        isChecklistMode = isChecklist && validChecklist.isNotEmpty(),
        checklist = validChecklist,
        doodle = doodle,
        images = images,
        backgroundPattern = bgPattern,
        richSpans = richSpans,
        lineHeadings = lineHeadings,
        expiresAt = expiresAt,
        deletedAt = deletedAt,
        codeBlocks = codeBlocks,
        versionHistory = versionHistory,
        isPinnedNotification = isPinnedNotification,
        isBiometricLocked = isBiometricLocked,
        savedLink = savedLink,
        overlayStrokes = overlayStrokes,
        imageFitModes = imageFitModes,
        imageCropBiases = imageCropBiases,
        imagePans = imagePans,
        bodyBlocks = bodyBlocks,
        voiceNotes = voiceNotes,
        attachedMusic = attachedMusic,
        scratchCards = scratchCards,
        isViewOnce = isViewOnce,
        sharePacketId = sharePacketId,
        preventScreenshot = preventScreenshot,
        isReceivedNote = isReceivedNote,
        receivedAtMs = receivedAtMs,
        signature = signature,
        pages = normalizedPages,
        lastPageIndex = lastPageIndex
      )
    } catch (_: Exception) {
      NoteExtrasData()
    }
  }

  private fun encodePageObject(pg: NotePageData): JSONObject = JSONObject().apply {
    put("id", pg.id)
    if (pg.text.isNotEmpty()) put("t", pg.text)
    if (pg.richSpans.isNotEmpty()) put("sp", encodeSpansArray(pg.richSpans))
    if (pg.lineHeadings.isNotEmpty()) put("hd", encodeHeadingsObject(pg.lineHeadings))
    if (pg.overlayStrokes.isNotEmpty()) put("ov", encodeStrokesArray(pg.overlayStrokes))
    pg.doodle?.let { d ->
      put("dd", JSONObject().apply {
        put("h", d.heightDp.coerceIn(120f, 520f).toDouble())
        put("w", d.widthFraction.coerceIn(0.45f, 1f).toDouble())
        put("fp", d.isFullPage)
        if (d.aspectRatio > 0f) put("ar", d.aspectRatio.toDouble())
        if (d.isFrameless) put("fl", true)
        put("s", encodeStrokesArray(d.strokes))
      })
    }
    if (pg.images.isNotEmpty()) {
      put("imgs", JSONArray().apply { pg.images.forEach { put(it) } })
    }
    if (pg.imageFitModes.isNotEmpty()) {
      put("fit", JSONArray().apply { pg.imageFitModes.forEach { put(it) } })
    }
    if (pg.imageCropBiases.isNotEmpty()) {
      val cropObj = JSONObject()
      pg.imageCropBiases.forEach { (p, bias) ->
        if (p.isNotBlank()) cropObj.put(p, bias.coerceIn(-1f, 1f).toDouble())
      }
      if (cropObj.length() > 0) put("crop", cropObj)
    }
    if (pg.imagePans.isNotEmpty()) {
      val panObj = JSONObject()
      pg.imagePans.forEach { (p, pan) ->
        if (p.isNotBlank() && !pan.isDefault) {
          panObj.put(p, JSONObject().apply {
            put("x", pan.panOffsetX.coerceIn(-2f, 2f).toDouble())
            put("y", pan.panOffsetY.coerceIn(-2f, 2f).toDouble())
            put("s", pan.panScale.coerceIn(1f, 4f).toDouble())
            if (pan.biasX != 0f) put("bx", pan.biasX.coerceIn(-1f, 1f).toDouble())
          })
        }
      }
      if (panObj.length() > 0) put("pan", panObj)
    }
    if (pg.codeBlocks.isNotEmpty()) {
      put("cb", JSONArray().apply {
        pg.codeBlocks.forEach { cb -> put(JSONObject().put("id", cb.id).put("t", cb.text)) }
      })
    }
    if (pg.scratchCards.isNotEmpty()) {
      put("sc", JSONArray().apply {
        pg.scratchCards.forEach { sc ->
          put(JSONObject().apply {
            put("id", sc.id)
            put("t", sc.secretText)
            put("r", sc.isRevealed)
            if (sc.contentType.isNotBlank() && sc.contentType != "text") put("ct", sc.contentType)
            if (sc.imagePath.isNotBlank()) put("ip", sc.imagePath)
            if (sc.strokes.isNotEmpty()) put("st", encodeStrokesArray(sc.strokes))
            if (sc.timerSeconds > 0) put("ts", sc.timerSeconds.coerceIn(0, 604_800))
            if (sc.preventScreenshot) put("ps", true)
          })
        }
      })
    }
    if (pg.voiceNotes.isNotEmpty()) {
      put("vn", JSONArray().apply {
        pg.voiceNotes.forEach { vn ->
          if (vn.filePath.isNotBlank()) {
            put(JSONObject().put("id", vn.id).put("p", vn.filePath).put("d", vn.durationMs.coerceAtLeast(0L)).put("ts", vn.createdAt))
          }
        }
      })
    }
    if (pg.bodyBlocks.isNotEmpty()) {
      val bArr = encodeBodyBlocksArray(pg.bodyBlocks)
      if (bArr.length() > 0) put("blk", bArr)
    }
  }

  private fun decodePageObject(o: JSONObject, fallbackIndex: Int): NotePageData {
    val images = mutableListOf<String>()
    o.optJSONArray("imgs")?.let { arr ->
      for (i in 0 until arr.length()) arr.optString(i, "").trim().takeIf { it.isNotEmpty() }?.let { images.add(it) }
    }
    val fitModes = mutableSetOf<String>()
    o.optJSONArray("fit")?.let { arr ->
      for (i in 0 until arr.length()) arr.optString(i, "").trim().takeIf { it.isNotEmpty() }?.let { fitModes.add(it) }
    }
    val cropBiases = mutableMapOf<String, Float>()
    o.optJSONObject("crop")?.let { cObj ->
      val keys = cObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        if (k.isNotBlank()) cropBiases[k] = cObj.optDouble(k, 0.0).toFloat().coerceIn(-1f, 1f)
      }
    }
    val pans = mutableMapOf<String, ImagePanData>()
    o.optJSONObject("pan")?.let { pObj ->
      val keys = pObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val po = pObj.optJSONObject(k) ?: continue
        if (k.isNotBlank()) {
          pans[k] = ImagePanData(
            panOffsetX = po.optDouble("x", 0.0).toFloat().coerceIn(-2f, 2f),
            panOffsetY = po.optDouble("y", 0.0).toFloat().coerceIn(-2f, 2f),
            panScale = po.optDouble("s", 1.0).toFloat().coerceIn(1f, 4f),
            biasX = po.optDouble("bx", 0.0).toFloat().coerceIn(-1f, 1f)
          )
        }
      }
    }
    val dObj = o.optJSONObject("dd")
    val doodle = if (dObj != null) {
      DoodleBlockData(
        strokes = decodeStrokesArray(dObj.optJSONArray("s")),
        heightDp = dObj.optDouble("h", 180.0).toFloat().coerceIn(120f, 520f),
        widthFraction = dObj.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
        isFullPage = dObj.optBoolean("fp", false),
        aspectRatio = dObj.optDouble("ar", 0.0).toFloat().coerceIn(0f, 4f),
        isFrameless = dObj.optBoolean("fl", false)
      )
    } else null
    val codeBlocks = mutableListOf<CodeBlockData>()
    o.optJSONArray("cb")?.let { arr ->
      for (i in 0 until arr.length()) {
        val co = arr.optJSONObject(i) ?: continue
        codeBlocks.add(CodeBlockData(id = co.optLong("id", i + 1L), text = co.optString("t", "")))
      }
    }
    val scratchCards = mutableListOf<ScratchCardData>()
    o.optJSONArray("sc")?.let { arr ->
      for (i in 0 until arr.length()) {
        val so = arr.optJSONObject(i) ?: continue
        scratchCards.add(
          ScratchCardData(
            id = so.optLong("id", i + 1L),
            secretText = so.optString("t", ""),
            isRevealed = so.optBoolean("r", false),
            contentType = so.optString("ct", "text").ifBlank { "text" },
            imagePath = so.optString("ip", ""),
            strokes = decodeStrokesArray(so.optJSONArray("st")),
            timerSeconds = so.optInt("ts", 0).coerceIn(0, 604_800),
            preventScreenshot = so.optBoolean("ps", false)
          )
        )
      }
    }
    val voiceNotes = mutableListOf<VoiceNoteData>()
    o.optJSONArray("vn")?.let { arr ->
      for (i in 0 until arr.length()) {
        val vo = arr.optJSONObject(i) ?: continue
        val path = vo.optString("p", "").trim()
        if (path.isNotEmpty()) {
          voiceNotes.add(
            VoiceNoteData(
              id = vo.optLong("id", i + 1L),
              filePath = path,
              durationMs = vo.optLong("d", 0L).coerceAtLeast(0L),
              createdAt = vo.optLong("ts", 0L)
            )
          )
        }
      }
    }
    return NotePageData(
      id = o.optLong("id", (fallbackIndex + 1).toLong()),
      text = o.optString("t", ""),
      richSpans = decodeSpansArray(o.optJSONArray("sp")),
      lineHeadings = decodeHeadingsObject(o.optJSONObject("hd")),
      bodyBlocks = decodeBodyBlocksArray(o.optJSONArray("blk")),
      overlayStrokes = decodeStrokesArray(o.optJSONArray("ov")),
      doodle = doodle,
      images = images,
      imageFitModes = fitModes,
      imageCropBiases = cropBiases,
      imagePans = pans,
      codeBlocks = codeBlocks,
      scratchCards = scratchCards,
      voiceNotes = voiceNotes
    )
  }

  private fun encodeBodyBlocksArray(blocks: List<NoteBodyBlock>): JSONArray {
    val bArr = JSONArray()
    blocks.forEach { block ->
      when (block) {
        is NoteBodyBlock.TextBlock -> {
          bArr.put(JSONObject().apply {
            put("type", "text")
            put("id", block.id)
            put("t", block.text)
            if (block.richSpans.isNotEmpty()) put("sp", encodeSpansArray(block.richSpans))
            if (block.lineHeadings.isNotEmpty()) put("hd", encodeHeadingsObject(block.lineHeadings))
          })
        }
        is NoteBodyBlock.ImageBlock -> {
          if (block.imagePath.isNotBlank()) {
            bArr.put(JSONObject().apply {
              put("type", "image")
              put("id", block.id)
              put("p", block.imagePath)
              put("h", block.heightDp.coerceIn(120f, 520f).toDouble())
            })
          }
        }
        is NoteBodyBlock.DrawBlock -> {
          bArr.put(JSONObject().apply {
            put("type", "draw")
            put("id", block.id)
            put("h", block.heightDp.coerceIn(120f, 520f).toDouble())
            put("w", block.widthFraction.coerceIn(0.45f, 1f).toDouble())
            if (block.aspectRatio > 0f) put("ar", block.aspectRatio.toDouble())
            if (block.isFrameless) put("fl", true)
            put("s", encodeStrokesArray(block.strokes))
          })
        }
        is NoteBodyBlock.VoiceBlock -> {
          if (block.voiceNote.filePath.isNotBlank()) {
            bArr.put(JSONObject().apply {
              put("type", "voice")
              put("id", block.id)
              put("vid", block.voiceNote.id)
              put("p", block.voiceNote.filePath)
              put("d", block.voiceNote.durationMs.coerceAtLeast(0L))
              put("ts", block.voiceNote.createdAt)
            })
          }
        }
        is NoteBodyBlock.CodeBlock -> {
          if (block.codeBlock.text.isNotBlank()) {
            bArr.put(JSONObject().apply {
              put("type", "code")
              put("id", block.id)
              put("cid", block.codeBlock.id)
              put("t", block.codeBlock.text)
            })
          }
        }
        is NoteBodyBlock.ScratchBlock -> {
          val sc = block.scratchCard
          bArr.put(JSONObject().apply {
            put("type", "scratch")
            put("id", block.id)
            put("sid", sc.id)
            put("t", sc.secretText)
            put("r", sc.isRevealed)
            if (sc.contentType.isNotBlank() && sc.contentType != "text") put("ct", sc.contentType)
            if (sc.imagePath.isNotBlank()) put("ip", sc.imagePath)
            if (sc.strokes.isNotEmpty()) put("st", encodeStrokesArray(sc.strokes))
            if (sc.timerSeconds > 0) put("ts", sc.timerSeconds.coerceIn(0, 604_800))
            if (sc.preventScreenshot) put("ps", true)
          })
        }
      }
    }
    return bArr
  }

  private fun decodeBodyBlocksArray(bArr: JSONArray?): List<NoteBodyBlock> {
    val bodyBlocks = mutableListOf<NoteBodyBlock>()
    if (bArr != null) {
      for (i in 0 until bArr.length()) {
        val o = bArr.optJSONObject(i) ?: continue
        val id = o.optLong("id", i.toLong() + 1L)
        when (o.optString("type", "")) {
          "text" -> {
            bodyBlocks.add(
              NoteBodyBlock.TextBlock(
                id = id,
                text = o.optString("t", ""),
                richSpans = decodeSpansArray(o.optJSONArray("sp")),
                lineHeadings = decodeHeadingsObject(o.optJSONObject("hd"))
              )
            )
          }
          "image" -> {
            val path = o.optString("p", "").trim()
            if (path.isNotEmpty()) {
              bodyBlocks.add(
                NoteBodyBlock.ImageBlock(
                  id = id,
                  imagePath = path,
                  heightDp = o.optDouble("h", 190.0).toFloat().coerceIn(120f, 520f)
                )
              )
            }
          }
          "draw" -> {
            bodyBlocks.add(
              NoteBodyBlock.DrawBlock(
                id = id,
                strokes = decodeStrokesArray(o.optJSONArray("s")),
                heightDp = o.optDouble("h", 180.0).toFloat().coerceIn(120f, 520f),
                widthFraction = o.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
                aspectRatio = o.optDouble("ar", 0.0).toFloat().coerceIn(0f, 4f),
                isFrameless = o.optBoolean("fl", false)
              )
            )
          }
          "voice" -> {
            val path = o.optString("p", "").trim()
            if (path.isNotEmpty()) {
              bodyBlocks.add(
                NoteBodyBlock.VoiceBlock(
                  id = id,
                  voiceNote = VoiceNoteData(
                    id = o.optLong("vid", id),
                    filePath = path,
                    durationMs = o.optLong("d", 0L).coerceAtLeast(0L),
                    createdAt = o.optLong("ts", 0L)
                  )
                )
              )
            }
          }
          "code" -> {
            val text = o.optString("t", "")
            if (text.isNotEmpty()) {
              bodyBlocks.add(
                NoteBodyBlock.CodeBlock(
                  id = id,
                  codeBlock = CodeBlockData(
                    id = o.optLong("cid", id),
                    text = text
                  )
                )
              )
            }
          }
          "scratch" -> {
            bodyBlocks.add(
              NoteBodyBlock.ScratchBlock(
                id = id,
                scratchCard = ScratchCardData(
                  id = o.optLong("sid", id),
                  secretText = o.optString("t", ""),
                  isRevealed = o.optBoolean("r", false),
                  contentType = o.optString("ct", "text").ifBlank { "text" },
                  imagePath = o.optString("ip", ""),
                  strokes = decodeStrokesArray(o.optJSONArray("st")),
                  timerSeconds = o.optInt("ts", 0).coerceIn(0, 604_800),
                  preventScreenshot = o.optBoolean("ps", false)
                )
              )
            )
          }
        }
      }
    }
    return bodyBlocks
  }

  private fun encodeSpansArray(spans: List<RichSpanData>): JSONArray {
    val spArr = JSONArray()
    spans.forEach { sp ->
      if (sp.end > sp.start) {
        spArr.put(JSONObject().apply {
          put("s", sp.start)
          put("e", sp.end)
          put("t", sp.style)
        })
      }
    }
    return spArr
  }

  private fun decodeSpansArray(spArr: JSONArray?): List<RichSpanData> {
    val list = mutableListOf<RichSpanData>()
    if (spArr != null) {
      for (i in 0 until spArr.length()) {
        val o = spArr.getJSONObject(i)
        val s = o.optInt("s", 0)
        val e = o.optInt("e", 0)
        val t = o.optString("t", "")
        if (e > s && t.isNotEmpty()) {
          list.add(RichSpanData(s, e, t))
        }
      }
    }
    return list
  }

  private fun encodeHeadingsObject(headings: Map<Int, Int>): JSONObject {
    val hObj = JSONObject()
    headings.forEach { (lineIdx, level) ->
      if (level == 1 || level == 2) {
        hObj.put(lineIdx.toString(), level)
      }
    }
    return hObj
  }

  private fun decodeHeadingsObject(hObj: JSONObject?): Map<Int, Int> {
    val map = mutableMapOf<Int, Int>()
    if (hObj != null) {
      val keys = hObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val lineIdx = k.toIntOrNull()
        val lvl = hObj.optInt(k, 0)
        if (lineIdx != null && (lvl == 1 || lvl == 2)) {
          map[lineIdx] = lvl
        }
      }
    }
    return map
  }

  internal fun encodeStrokesArray(strokes: List<DoodleStrokeData>): JSONArray {
    val sArr = JSONArray()
    strokes.forEach { s ->
      val sObj = JSONObject().apply {
        put("ci", s.colorIndex)
        put("wd", s.widthDp.toDouble())
        put("a", s.alpha.toDouble())
        if (s.brushType != 0) put("bt", s.brushType)
        if (s.isAbsoluteDp) put("dp", true)
        if (s.customColorArgb != 0) put("ca", s.customColorArgb)
        if (s.strokeStyle != 0) put("st", s.strokeStyle)
        if (s.stampType.isNotEmpty()) put("sm", s.stampType)
        if (s.isFilled) put("fl", true)
        val pArr = JSONArray()
        val precision = if (s.isAbsoluteDp) 100.0 else 10000.0
        s.points.forEach { (x, y) ->
          pArr.put(Math.round(x * precision) / precision)
          pArr.put(Math.round(y * precision) / precision)
        }
        put("p", pArr)
      }
      sArr.put(sObj)
    }
    return sArr
  }

  internal fun decodeStrokesArray(sArr: JSONArray?): List<DoodleStrokeData> {
    val strokes = mutableListOf<DoodleStrokeData>()
    if (sArr != null) {
      for (i in 0 until sArr.length()) {
        val sObj = sArr.getJSONObject(i)
        val pArr = sObj.optJSONArray("p")
        val pts = mutableListOf<Pair<Float, Float>>()
        if (pArr != null) {
          var idx = 0
          while (idx + 1 < pArr.length()) {
            pts.add(pArr.getDouble(idx).toFloat() to pArr.getDouble(idx + 1).toFloat())
            idx += 2
          }
        }
        strokes.add(
          DoodleStrokeData(
            points = pts,
            colorIndex = sObj.optInt("ci", 0),
            widthDp = sObj.optDouble("wd", 3.0).toFloat(),
            alpha = sObj.optDouble("a", 1.0).toFloat(),
            brushType = sObj.optInt("bt", 0),
            isAbsoluteDp = sObj.optBoolean("dp", false),
            customColorArgb = sObj.optInt("ca", 0),
            strokeStyle = sObj.optInt("st", 0),
            stampType = sObj.optString("sm", ""),
            isFilled = sObj.optBoolean("fl", false)
          )
        )
      }
    }
    return strokes
  }
}
