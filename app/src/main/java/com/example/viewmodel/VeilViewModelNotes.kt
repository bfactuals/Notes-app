package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.backup.CryptoVaultManager
import com.example.data.LinkPlatform
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteReminderScheduler
import com.example.data.NoteVersionSnapshot
import com.example.data.SavedLinkData
import com.example.data.SmartLinkUtils
import com.example.data.StickyNoteNotificationHelper
import com.example.data.VeilBackupCrypto
import com.example.data.toSavedLinkData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun VeilViewModel.saveNote(
  id: Long = 0L,
  title: String,
  content: String,
  color: String,
  isPinned: Boolean,
  isHidden: Boolean,
  labels: String,
  checklistJson: String,
  reminderTime: Long,
  onSaved: ((Long) -> Unit)? = null
) {
  viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
    val savedId = saveNoteSuspending(
      id = id,
      title = title,
      content = content,
      color = color,
      isPinned = isPinned,
      isHidden = isHidden,
      labels = labels,
      checklistJson = checklistJson,
      reminderTime = reminderTime
    )
    if (savedId > 0L) {
      onSaved?.invoke(savedId)
    }
  }
}

suspend fun VeilViewModel.saveNoteSuspending(
  id: Long = 0L,
  title: String,
  content: String,
  color: String,
  isPinned: Boolean,
  isHidden: Boolean,
  labels: String,
  checklistJson: String,
  reminderTime: Long
): Long = withContext(kotlinx.coroutines.NonCancellable) {
  val now = System.currentTimeMillis()
  val parsedLabels = labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }
  parsedLabels.forEach { preferences.addSavedLabel(it) }

  val rawSanitizedChecklistJson = if (checklistJson.isBlank()) {
    ""
  } else {
    val decoded = NoteExtrasCodec.decode(checklistJson)
    val validChecklist = decoded.checklist.filter { it.text.isNotBlank() || it.checked }
    NoteExtrasCodec.encode(
      decoded.copy(
        isChecklistMode = validChecklist.isNotEmpty(),
        checklist = validChecklist
      )
    )
  }
  val sanitizedChecklistJson = withContext(Dispatchers.IO) {
    CryptoVaultManager.syncNoteMediaEncryption(getApplication(), rawSanitizedChecklistJson, isHidden)
  }

  if (id == 0L) {
    val nextSortOrder = repository.getMinSortOrder() - 1
    val note = NoteEntity(
      title = title,
      content = content,
      color = color,
      isPinned = isPinned,
      isHidden = isHidden,
      labels = parsedLabels.joinToString(", "),
      checklistJson = sanitizedChecklistJson,
      reminderTime = reminderTime,
      sortOrder = nextSortOrder,
      createdAt = now,
      updatedAt = now
    )
    val newId = repository.insertNote(note)
    preferences.incrementTotalNotesCreated()
    syncNativeReminder(newId, title, content, sanitizedChecklistJson, reminderTime)
    syncStickyNotification(newId, title, content, sanitizedChecklistJson, isHidden = isHidden, isArchived = false, isTrashed = false)
    val existingOrder = preferences.customNoteOrder.first()
    if (existingOrder.isNotEmpty()) {
      preferences.setCustomNoteOrder(listOf(newId) + existingOrder)
    }
    scheduleDebouncedDriveBackupIfEnabled()
    return@withContext newId
  }

  val existing = repository.getNoteById(id) ?: return@withContext id
  val proCfg = proFeatures.value
  val incomingExtras = NoteExtrasCodec.decode(sanitizedChecklistJson)
  val oldExtras = NoteExtrasCodec.decode(existing.checklistJson)

  val preservedSavedLink = incomingExtras.savedLink ?: oldExtras.savedLink ?: existing.toSavedLinkData(oldExtras)
  val finalExtras = if (proCfg.versionHistoryEnabled) {
    val prevHadText = existing.title.isNotBlank() || existing.content.isNotBlank()
    val meaningfulChange = prevHadText &&
      (existing.title.trim() != title.trim() || existing.content.trim() != content.trim())
    if (meaningfulChange) {
      val snapshot = NoteVersionSnapshot(
        timestamp = existing.updatedAt.takeIf { it > 0L } ?: now,
        title = existing.title,
        content = existing.content,
        richSpans = oldExtras.richSpans,
        lineHeadings = oldExtras.lineHeadings
      )
      val mergedHistory = (listOf(snapshot) + oldExtras.versionHistory)
        .distinctBy { "${it.title}\u0000${it.content}" }
        .take(5)
      incomingExtras.copy(versionHistory = mergedHistory, savedLink = preservedSavedLink)
    } else {
      incomingExtras.copy(versionHistory = oldExtras.versionHistory, savedLink = preservedSavedLink)
    }
  } else {
    incomingExtras.copy(versionHistory = oldExtras.versionHistory, savedLink = preservedSavedLink)
  }

  val resolvedIsLinkCard = existing.isLinkCard || preservedSavedLink != null
  val resolvedCleanUrl = existing.cleanUrl.ifBlank { preservedSavedLink?.cleanUrl.orEmpty() }
  val resolvedPlatform = existing.sourcePlatform.ifBlank { preservedSavedLink?.platformId.orEmpty() }
  val resolvedIntent = existing.intentTag.ifBlank { preservedSavedLink?.intentTag.orEmpty() }
  val resolvedReason = existing.reasonNote.ifBlank { preservedSavedLink?.reason.orEmpty() }

  val existingLabelsNormalized = existing.labels
    .split(",")
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .joinToString(", ")
  val incomingLabelsNormalized = parsedLabels.joinToString(", ")

  val normalizedOldExtras = oldExtras.copy(
    versionHistory = emptyList(),
    savedLink = preservedSavedLink
  )
  val normalizedIncomingExtras = incomingExtras.copy(
    versionHistory = emptyList(),
    savedLink = preservedSavedLink
  )

  val commonUnchanged = existing.title == title &&
    existing.content == content &&
    existing.color == color &&
    existing.isPinned == isPinned &&
    existing.isHidden == isHidden &&
    existingLabelsNormalized == incomingLabelsNormalized &&
    existing.reminderTime == reminderTime &&
    existing.isLinkCard == resolvedIsLinkCard &&
    existing.cleanUrl == resolvedCleanUrl &&
    existing.sourcePlatform == resolvedPlatform &&
    existing.intentTag == resolvedIntent &&
    existing.reasonNote == resolvedReason

  if (commonUnchanged && normalizedOldExtras == normalizedIncomingExtras) {
    return@withContext existing.id
  }

  val encodedExtras = NoteExtrasCodec.encode(finalExtras)
  if (commonUnchanged &&
    normalizedOldExtras.copy(lastPageIndex = 0) == normalizedIncomingExtras.copy(lastPageIndex = 0)
  ) {
    repository.updateNote(existing.copy(checklistJson = encodedExtras))
    return@withContext existing.id
  }

  val updated = existing.copy(
    title = title,
    content = content,
    color = color,
    isPinned = isPinned,
    isHidden = isHidden,
    labels = incomingLabelsNormalized,
    checklistJson = encodedExtras,
    reminderTime = reminderTime,
    updatedAt = now,
    isLinkCard = resolvedIsLinkCard,
    sourcePlatform = resolvedPlatform,
    cleanUrl = resolvedCleanUrl,
    intentTag = resolvedIntent,
    reasonNote = resolvedReason
  )
  repository.updateNote(updated)
  syncNativeReminder(updated.id, updated.title, updated.content, encodedExtras, updated.reminderTime)
  syncStickyNotification(
    updated.id,
    updated.title,
    updated.content,
    encodedExtras,
    isHidden = updated.isHidden,
    isArchived = updated.isArchived,
    isTrashed = updated.isTrashed
  )
  scheduleDebouncedDriveBackupIfEnabled()
  updated.id
}

fun VeilViewModel.saveLinkCardDetail(
  noteId: Long,
  reasonNote: String,
  intentTag: String,
  personalNote: String,
  isPinned: Boolean,
  cleanUrl: String? = null,
  sourcePlatform: String? = null
) {
  if (noteId <= 0L) return
  viewModelScope.launch {
    val existing = repository.getNoteById(noteId) ?: return@launch
    val oldExtras = NoteExtrasCodec.decode(existing.checklistJson)
    val baseLink = existing.toSavedLinkData(oldExtras)
    val editedUrlRaw = cleanUrl?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedCleanUrl = if (editedUrlRaw != null) {
      SmartLinkUtils.cleanTrackingUrl(SmartLinkUtils.normalizeScheme(editedUrlRaw))
    } else {
      existing.cleanUrl
        .ifBlank { baseLink?.cleanUrl.orEmpty() }
        .ifBlank { SmartLinkUtils.extractFirstUrl(existing.content).orEmpty() }
    }
    val editedPlatformRaw = sourcePlatform?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedPlatform = editedPlatformRaw
      ?: existing.sourcePlatform
        .ifBlank { baseLink?.platformId.orEmpty() }
        .ifBlank {
          if (resolvedCleanUrl.isNotBlank()) SmartLinkUtils.detectPlatform(resolvedCleanUrl).id
          else LinkPlatform.WEB.id
        }
    val resolvedDomain = SmartLinkUtils.extractCleanDomain(resolvedCleanUrl)
      .ifBlank { baseLink?.domain.orEmpty() }
      .ifBlank { LinkPlatform.fromId(resolvedPlatform).label }

    val reasonTrimmed = reasonNote.trim()
    val tagTrimmed = intentTag.trim()
    val oldIntent = existing.intentTag.ifBlank { baseLink?.intentTag.orEmpty() }.trim()

    val existingLabels = existing.labels
      .split(",")
      .map { it.trim() }
      .filter { it.isNotEmpty() && !(oldIntent.isNotEmpty() && it.equals(oldIntent, ignoreCase = true)) }
      .toMutableList()
    if (tagTrimmed.isNotEmpty()) {
      preferences.addSavedLabel(tagTrimmed)
      if (existingLabels.none { it.equals(tagTrimmed, ignoreCase = true) }) {
        existingLabels.add(0, tagTrimmed)
      }
    }

    val updatedSavedLink = SavedLinkData(
      cleanUrl = resolvedCleanUrl,
      domain = resolvedDomain,
      platformId = resolvedPlatform,
      reason = reasonTrimmed,
      intentTag = tagTrimmed
    )
    val encodedExtras = NoteExtrasCodec.encode(oldExtras.copy(savedLink = updatedSavedLink))
    val now = System.currentTimeMillis()
    val nextTitle = reasonTrimmed.ifBlank { resolvedDomain }
    val updated = existing.copy(
      title = nextTitle,
      content = personalNote,
      isPinned = isPinned,
      labels = existingLabels.joinToString(", "),
      checklistJson = encodedExtras,
      updatedAt = now,
      isLinkCard = true,
      sourcePlatform = resolvedPlatform,
      cleanUrl = resolvedCleanUrl,
      intentTag = tagTrimmed,
      reasonNote = reasonTrimmed
    )
    repository.updateNote(updated)
    syncNativeReminder(updated.id, updated.title, updated.content, encodedExtras, updated.reminderTime)
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.saveQuickLinkNote(
  rawUrl: String,
  reasonNote: String,
  intentTag: String,
  saveToVault: Boolean,
  onSaved: (Boolean) -> Unit = {}
) {
  viewModelScope.launch {
    val built = SmartLinkUtils.buildSavedLink(
      rawTextOrUrl = rawUrl,
      reason = reasonNote,
      intentTag = intentTag
    )
    if (built == null) {
      onSaved(false)
      return@launch
    }
    val (savedLink, _) = built
    val now = System.currentTimeMillis()
    val nextSortOrder = repository.getMinSortOrder() - 1
    val defaultColor = preferences.defaultNoteColor.first()
    val tagClean = intentTag.trim()
    if (tagClean.isNotEmpty()) {
      preferences.addSavedLabel(tagClean)
    }
    val extrasJson = com.example.data.NoteExtrasCodec.encode(
      com.example.data.NoteExtrasData(savedLink = savedLink)
    )
    val noteTitle = savedLink.domain.ifBlank { LinkPlatform.fromId(savedLink.platformId).label }
    val entity = NoteEntity(
      title = noteTitle,
      content = "",
      color = defaultColor,
      isPinned = false,
      isHidden = saveToVault,
      labels = tagClean,
      checklistJson = extrasJson,
      reminderTime = 0L,
      sortOrder = nextSortOrder,
      createdAt = now,
      updatedAt = now,
      isLinkCard = true,
      sourcePlatform = savedLink.platformId,
      cleanUrl = savedLink.cleanUrl,
      intentTag = tagClean,
      reasonNote = savedLink.reason
    )
    val newId = repository.insertNote(entity)
    preferences.incrementTotalNotesCreated()
    val existingOrder = preferences.customNoteOrder.first()
    if (existingOrder.isNotEmpty()) {
      preferences.setCustomNoteOrder(listOf(newId) + existingOrder)
    }
    scheduleDebouncedDriveBackupIfEnabled()
    onSaved(true)
  }
}

internal fun VeilViewModel.syncNativeReminder(
  noteId: Long,
  title: String,
  content: String,
  checklistJson: String,
  reminderTime: Long
) {
  if (noteId <= 0L) return
  val app = getApplication<Application>()
  if (reminderTime > System.currentTimeMillis()) {
    val extras = NoteExtrasCodec.decode(checklistJson)
    val preview = when {
      content.isNotBlank() -> content.trim()
      extras.checklist.isNotEmpty() -> extras.checklist.take(3).joinToString(" · ") { it.text }
      else -> "Tap to open your note"
    }
    NoteReminderScheduler.scheduleReminder(
      context = app,
      noteId = noteId,
      title = title.ifBlank { "Note Reminder" },
      preview = preview,
      triggerAtMillis = reminderTime,
      openUrl = extras.savedLink?.cleanUrl.orEmpty()
    )
  } else {
    NoteReminderScheduler.cancelReminder(app, noteId)
  }
}

internal suspend fun VeilViewModel.syncStickyNotification(
  noteId: Long,
  title: String,
  content: String,
  checklistJson: String,
  isHidden: Boolean,
  isArchived: Boolean,
  isTrashed: Boolean
) {
  if (noteId <= 0L) return
  val app = getApplication<Application>()
  if (isHidden || isArchived || isTrashed) {
    StickyNoteNotificationHelper.cancelStickyNote(app, noteId)
    return
  }
  val extras = NoteExtrasCodec.decode(checklistJson)
  val proCfg = preferences.proFeatures.first()
  if (extras.isPinnedNotification && proCfg.pinNotificationEnabled) {
    StickyNoteNotificationHelper.postOrUpdateStickyNote(app, noteId, title, content, extras)
  } else {
    StickyNoteNotificationHelper.cancelStickyNote(app, noteId)
  }
}

suspend fun VeilViewModel.getNoteById(id: Long): NoteEntity? = repository.getNoteById(id)

fun VeilViewModel.togglePin(note: NoteEntity) {
  viewModelScope.launch {
    repository.updateNote(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis()))
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.setNotesPinned(notes: List<NoteEntity>, pinned: Boolean) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    notes.forEach { note ->
      repository.updateNote(note.copy(isPinned = pinned, updatedAt = now))
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.toggleHide(note: NoteEntity) {
  viewModelScope.launch {
    val nextHidden = !note.isHidden
    val syncedJson = withContext(Dispatchers.IO) {
      CryptoVaultManager.syncNoteMediaEncryption(getApplication(), note.checklistJson, nextHidden)
    }
    repository.updateNote(
      note.copy(
        isHidden = nextHidden,
        checklistJson = syncedJson,
        updatedAt = System.currentTimeMillis()
      )
    )
    syncStickyNotification(note.id, note.title, note.content, syncedJson, nextHidden, note.isArchived, note.isTrashed)
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.archiveNote(note: NoteEntity) {
  viewModelScope.launch {
    StickyNoteNotificationHelper.cancelStickyNote(getApplication(), note.id)
    repository.updateNote(note.copy(isArchived = true, isPinned = false, updatedAt = System.currentTimeMillis()))
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.unarchiveNote(note: NoteEntity, restorePinned: Boolean = false) {
  viewModelScope.launch {
    repository.updateNote(
      note.copy(
        isArchived = false,
        isPinned = restorePinned || note.isPinned,
        updatedAt = System.currentTimeMillis()
      )
    )
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.trashNote(note: NoteEntity) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val stampedJson = NoteExtrasCodec.encode(extras.copy(deletedAt = now))
    StickyNoteNotificationHelper.cancelStickyNote(getApplication(), note.id)
    NoteReminderScheduler.cancelReminder(getApplication(), note.id)
    repository.updateNote(
      note.copy(
        isTrashed = true,
        isPinned = false,
        isArchived = false,
        checklistJson = stampedJson,
        updatedAt = now
      )
    )
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.restoreNote(note: NoteEntity) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    val clearedJson = NoteExtrasCodec.encode(extras.copy(deletedAt = 0L))
    repository.updateNote(
      note.copy(
        isTrashed = false,
        checklistJson = clearedJson,
        updatedAt = now
      )
    )
    syncNativeReminder(note.id, note.title, note.content, clearedJson, note.reminderTime)
    syncStickyNotification(note.id, note.title, note.content, clearedJson, note.isHidden, note.isArchived, false)
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.deletePermanently(note: NoteEntity) {
  viewModelScope.launch {
    StickyNoteNotificationHelper.cancelStickyNote(getApplication(), note.id)
    NoteReminderScheduler.cancelReminder(getApplication(), note.id)
    repository.deleteNoteById(note.id)
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.emptyTrash() {
  viewModelScope.launch {
    trashedNotes.value.forEach { n ->
      StickyNoteNotificationHelper.cancelStickyNote(getApplication(), n.id)
      NoteReminderScheduler.cancelReminder(getApplication(), n.id)
    }
    repository.emptyTrash()
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.duplicateNote(note: NoteEntity) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    val nextSortOrder = repository.getMinSortOrder() - 1
    val copy = note.copy(
      id = 0L,
      title = if (note.title.isNotBlank()) "${note.title} (Copy)" else "",
      sortOrder = nextSortOrder,
      createdAt = now,
      updatedAt = now
    )
    val newId = repository.insertNote(copy)
    preferences.incrementTotalNotesCreated()
    val existingOrder = preferences.customNoteOrder.first()
    if (existingOrder.isNotEmpty()) {
      preferences.setCustomNoteOrder(listOf(newId) + existingOrder)
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.duplicateDraftNote(
  title: String,
  content: String,
  color: String,
  isPinned: Boolean,
  isHidden: Boolean,
  labels: String,
  checklistJson: String,
  reminderTime: Long
) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    val nextSortOrder = repository.getMinSortOrder() - 1
    val copy = NoteEntity(
      id = 0L,
      title = if (title.isNotBlank()) "$title (Copy)" else "",
      content = content,
      color = color,
      isPinned = isPinned,
      isHidden = isHidden,
      labels = labels,
      checklistJson = checklistJson,
      reminderTime = reminderTime,
      sortOrder = nextSortOrder,
      createdAt = now,
      updatedAt = now
    )
    val newId = repository.insertNote(copy)
    preferences.incrementTotalNotesCreated()
    val existingOrder = preferences.customNoteOrder.first()
    if (existingOrder.isNotEmpty()) {
      preferences.setCustomNoteOrder(listOf(newId) + existingOrder)
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.updateNotesStyle(notes: List<NoteEntity>, color: String?, pattern: String?) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    notes.forEach { note ->
      val nextColor = color ?: note.color
      val nextChecklistJson = if (pattern != null) {
        val extras = NoteExtrasCodec.decode(note.checklistJson)
        NoteExtrasCodec.encode(extras.copy(backgroundPattern = pattern))
      } else {
        note.checklistJson
      }
      repository.updateNote(
        note.copy(
          color = nextColor,
          checklistJson = nextChecklistJson,
          updatedAt = now
        )
      )
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.updateNotesReminder(notes: List<NoteEntity>, reminderTime: Long) {
  viewModelScope.launch {
    val now = System.currentTimeMillis()
    notes.forEach { note ->
      repository.updateNote(note.copy(reminderTime = reminderTime, updatedAt = now))
      syncNativeReminder(note.id, note.title, note.content, note.checklistJson, reminderTime)
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.toggleLabelForNotes(notes: List<NoteEntity>, label: String) {
  val cleaned = label.trim()
  if (cleaned.isEmpty()) return
  viewModelScope.launch {
    preferences.addSavedLabel(cleaned)
    val now = System.currentTimeMillis()
    val allHaveLabel = notes.all { n ->
      n.labels.split(",").map { it.trim() }.any { it.equals(cleaned, ignoreCase = true) }
    }
    notes.forEach { note ->
      val current = note.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
      val updated = if (allHaveLabel) {
        current.filterNot { it.equals(cleaned, ignoreCase = true) }
      } else {
        if (current.none { it.equals(cleaned, ignoreCase = true) }) current.add(cleaned)
        current
      }
      repository.updateNote(note.copy(labels = updated.joinToString(", "), updatedAt = now))
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

suspend fun VeilViewModel.exportEncryptedBackup(password: String): Result<ByteArray> = withContext(Dispatchers.IO) {
  runCatching {
    val allNotes = repository.getAllNotesSnapshot()
    VeilBackupCrypto.encryptNotes(allNotes, password)
  }
}

suspend fun VeilViewModel.restoreEncryptedBackup(encryptedBytes: ByteArray, password: String): Result<Int> =
  withContext(Dispatchers.IO) {
    runCatching {
      val restored = VeilBackupCrypto.decryptNotes(encryptedBytes, password)
      repository.insertNotes(restored)
      restored.forEach { n ->
        n.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
          preferences.addSavedLabel(it)
        }
      }
      restored.size
    }
  }
