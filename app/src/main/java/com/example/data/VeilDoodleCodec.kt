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
  val isAbsoluteDp: Boolean = false
)

data class DoodleBlockData(
  val strokes: List<DoodleStrokeData> = emptyList(),
  val heightDp: Float = 160f,
  val widthFraction: Float = 1f,
  val isFullPage: Boolean = false
)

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
  val bodyBlocks: List<NoteBodyBlock> = emptyList()
)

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
      extras.bodyBlocks.isEmpty()
    ) {
      return ""
    }
    val root = JSONObject()
    root.put("isChecklist", extras.isChecklistMode)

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
        put("h", d.heightDp.toDouble())
        put("w", d.widthFraction.toDouble())
        put("fp", d.isFullPage)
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
              })
            }
          }
          is NoteBodyBlock.DrawBlock -> {
            bArr.put(JSONObject().apply {
              put("type", "draw")
              put("id", block.id)
              put("h", block.heightDp.coerceIn(140f, 520f).toDouble())
              put("w", block.widthFraction.coerceIn(0.45f, 1f).toDouble())
              put("s", encodeStrokesArray(block.strokes))
            })
          }
        }
      }
      if (bArr.length() > 0) root.put("blocks", bArr)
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
          heightDp = dObj.optDouble("h", 180.0).toFloat().coerceIn(140f, 520f),
          widthFraction = dObj.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f),
          isFullPage = dObj.optBoolean("fp", false)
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
                bodyBlocks.add(NoteBodyBlock.ImageBlock(id = id, imagePath = path))
              }
            }
            "draw" -> {
              bodyBlocks.add(
                NoteBodyBlock.DrawBlock(
                  id = id,
                  strokes = decodeStrokesArray(o.optJSONArray("s")),
                  heightDp = o.optDouble("h", 180.0).toFloat().coerceIn(140f, 520f),
                  widthFraction = o.optDouble("w", 1.0).toFloat().coerceIn(0.45f, 1f)
                )
              )
            }
          }
        }
      }

      NoteExtrasData(
        isChecklistMode = isChecklist,
        checklist = checklist,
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
        bodyBlocks = bodyBlocks
      )
    } catch (_: Exception) {
      NoteExtrasData()
    }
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

  private fun encodeStrokesArray(strokes: List<DoodleStrokeData>): JSONArray {
    val sArr = JSONArray()
    strokes.forEach { s ->
      val sObj = JSONObject().apply {
        put("ci", s.colorIndex)
        put("wd", s.widthDp.toDouble())
        put("a", s.alpha.toDouble())
        if (s.brushType != 0) put("bt", s.brushType)
        if (s.isAbsoluteDp) put("dp", true)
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

  private fun decodeStrokesArray(sArr: JSONArray?): List<DoodleStrokeData> {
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
            isAbsoluteDp = sObj.optBoolean("dp", false)
          )
        )
      }
    }
    return strokes
  }
}
