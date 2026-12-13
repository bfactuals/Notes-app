package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Private local Creator Restore buffer for timed Scratch Cards that have vanished.
 * Accessible ONLY from Settings -> Version (5-tap PIN) -> Creator Options -> Restore Faded Scratches.
 */
object CreatorScratchRestoreStore {
  private const val STORE_FILE = "creator_faded_scratches.json"
  private const val BACKUP_IMG_DIR = "creator_scratch_backup"
  private const val MAX_STORED = 40

  private data class FadedScratchRecord(
    val noteId: Long,
    val card: ScratchCardData
  )

  @Synchronized
  fun recordFadedScratch(context: Context, noteId: Long, card: ScratchCardData) {
    if (noteId <= 0L || !card.hasContent()) return
    val appCtx = context.applicationContext
    var backupPath = card.imagePath
    if (card.contentType == "image" && card.imagePath.isNotBlank()) {
      val src = File(card.imagePath)
      if (src.exists() && src.isFile) {
        val dir = File(appCtx.filesDir, BACKUP_IMG_DIR).apply { if (!exists()) mkdirs() }
        val ext = src.extension.ifBlank { "jpg" }
        val dst = File(dir, "sc_${System.currentTimeMillis()}_${card.id}.$ext")
        runCatching {
          src.copyTo(dst, overwrite = true)
          backupPath = dst.absolutePath
        }
      }
    }

    val existing = readRecords(appCtx).toMutableList()
    existing.add(
      FadedScratchRecord(
        noteId = noteId,
        card = card.copy(isRevealed = false, imagePath = backupPath)
      )
    )
    val trimmed = if (existing.size > MAX_STORED) existing.takeLast(MAX_STORED) else existing
    writeRecords(appCtx, trimmed)
  }

  @Synchronized
  fun getFadedCount(context: Context): Int {
    return readRecords(context.applicationContext).size
  }

  suspend fun restoreAllFadedScratches(context: Context, repository: NoteRepository): Int {
    val appCtx = context.applicationContext
    val records = synchronized(this) { readRecords(appCtx) }
    if (records.isEmpty()) return 0

    val grouped = records.groupBy { it.noteId }
    var restoredCount = 0

    for ((noteId, entries) in grouped) {
      val note = repository.getNoteById(noteId) ?: continue
      val extras = NoteExtrasCodec.decode(note.checklistJson)
      val existingBlocks = if (extras.bodyBlocks.isNotEmpty()) {
        extras.bodyBlocks.toMutableList()
      } else {
        var seqId = 1L
        buildList<NoteBodyBlock> {
          if (note.content.isNotEmpty()) {
            add(NoteBodyBlock.TextBlock(id = seqId++, text = note.content, richSpans = extras.richSpans, lineHeadings = extras.lineHeadings))
          }
          extras.images.forEach { img -> add(NoteBodyBlock.ImageBlock(id = seqId++, imagePath = img)) }
          extras.doodle?.let { dd ->
            if (dd.strokes.isNotEmpty()) {
              add(NoteBodyBlock.DrawBlock(id = seqId++, strokes = dd.strokes, heightDp = dd.heightDp, widthFraction = dd.widthFraction, aspectRatio = dd.aspectRatio, isFrameless = dd.isFrameless))
            }
          }
          extras.voiceNotes.forEach { vn -> add(NoteBodyBlock.VoiceBlock(id = seqId++, voiceNote = vn)) }
          extras.codeBlocks.forEach { cb -> add(NoteBodyBlock.CodeBlock(id = seqId++, codeBlock = cb)) }
          extras.scratchCards.forEach { sc -> add(NoteBodyBlock.ScratchBlock(id = seqId++, scratchCard = sc)) }
        }.toMutableList()
      }

      var nextBlockId = (existingBlocks.maxOfOrNull { it.id } ?: 0L) + 1L
      var nextScratchId = (
        existingBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().maxOfOrNull { it.scratchCard.id }
          ?: extras.scratchCards.maxOfOrNull { it.id }
          ?: 0L
        ) + 1L

      for (rec in entries) {
        var finalImagePath = rec.card.imagePath
        if (rec.card.contentType == "image" && rec.card.imagePath.isNotBlank()) {
          val src = File(rec.card.imagePath)
          if (src.exists() && src.isFile) {
            val imgDir = File(appCtx.filesDir, "note_images").apply { if (!exists()) mkdirs() }
            val ext = src.extension.ifBlank { "jpg" }
            val restoredFile = File(imgDir, "restored_sc_${System.currentTimeMillis()}_${nextScratchId}.$ext")
            runCatching {
              src.copyTo(restoredFile, overwrite = true)
              finalImagePath = restoredFile.absolutePath
            }
          }
        }
        val restoredCard = rec.card.copy(
          id = nextScratchId++,
          isRevealed = false,
          imagePath = finalImagePath
        )
        val scratchBlock = NoteBodyBlock.ScratchBlock(
          id = nextBlockId++,
          scratchCard = restoredCard
        )
        val last = existingBlocks.lastOrNull()
        if (last is NoteBodyBlock.TextBlock && last.text.isEmpty() && existingBlocks.size > 1) {
          existingBlocks.add(existingBlocks.lastIndex, scratchBlock)
        } else {
          existingBlocks.add(scratchBlock)
        }
        restoredCount++
      }

      val finalBlocks = NoteBodyBlockOps.ensureTrailingTextBlock(existingBlocks) { nextBlockId++ }
      val allScratches = finalBlocks.filterIsInstance<NoteBodyBlock.ScratchBlock>().map { it.scratchCard }
      val updatedExtras = extras.copy(
        bodyBlocks = finalBlocks,
        scratchCards = allScratches
      )
      repository.updateNote(
        note.copy(
          checklistJson = NoteExtrasCodec.encode(updatedExtras),
          updatedAt = System.currentTimeMillis()
        )
      )
    }

    synchronized(this) {
      runCatching { File(appCtx.filesDir, STORE_FILE).delete() }
      runCatching { File(appCtx.filesDir, BACKUP_IMG_DIR).deleteRecursively() }
    }
    return restoredCount
  }

  private fun readRecords(context: Context): List<FadedScratchRecord> {
    val file = File(context.filesDir, STORE_FILE)
    if (!file.exists()) return emptyList()
    return runCatching {
      val arr = JSONArray(file.readText())
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          val noteId = o.optLong("nid", 0L)
          if (noteId <= 0L) continue
          val card = ScratchCardData(
            id = o.optLong("id", i.toLong() + 1L),
            secretText = o.optString("t", ""),
            isRevealed = false,
            contentType = o.optString("ct", "text").ifBlank { "text" },
            imagePath = o.optString("ip", ""),
            strokes = NoteExtrasCodec.decodeStrokesArray(o.optJSONArray("st")),
            timerSeconds = o.optInt("ts", 0).coerceAtLeast(0)
          )
          if (card.hasContent()) add(FadedScratchRecord(noteId, card))
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun writeRecords(context: Context, records: List<FadedScratchRecord>) {
    val arr = JSONArray()
    records.forEach { rec ->
      val c = rec.card
      arr.put(JSONObject().apply {
        put("nid", rec.noteId)
        put("id", c.id)
        put("t", c.secretText)
        put("ct", c.contentType)
        if (c.imagePath.isNotBlank()) put("ip", c.imagePath)
        if (c.strokes.isNotEmpty()) put("st", NoteExtrasCodec.encodeStrokesArray(c.strokes))
        if (c.timerSeconds > 0) put("ts", c.timerSeconds)
      })
    }
    runCatching { File(context.filesDir, STORE_FILE).writeText(arr.toString()) }
  }
}
