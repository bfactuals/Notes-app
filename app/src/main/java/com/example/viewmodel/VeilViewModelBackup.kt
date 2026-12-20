package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupHeaderPreview
import com.example.backup.BackupManager
import com.example.backup.DriveBackupWorker
import com.example.backup.EmptyDatabaseBackupException
import com.example.backup.VeilCryptoBackupManager
import com.example.backup.collectSafeSettingsJson
import com.example.data.NoteEntity
import com.example.share.VeilPackageCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed class ManualBackupOutcome {
  data class Success(val backedUpCount: Int, val shareUri: Uri? = null) : ManualBackupOutcome()
  data class ShareOnly(val backedUpCount: Int, val shareUri: Uri) : ManualBackupOutcome()
  data object EmptyDatabaseBlocked : ManualBackupOutcome()
  data class Error(val message: String) : ManualBackupOutcome()
}

sealed class RestoreBackupOutcome {
  data class Success(val restoredCount: Int, val updatedCount: Int, val skippedDuplicates: Int) : RestoreBackupOutcome()
  data class LockedOut(val remainingMs: Long, val failedAttempts: Int) : RestoreBackupOutcome()
  data class WrongKey(val failedAttempts: Int, val lockoutUntilMs: Long, val cooldownMs: Long) : RestoreBackupOutcome()
  data class Error(val message: String) : RestoreBackupOutcome()
}

fun VeilViewModel.scheduleDebouncedDriveBackupIfEnabled() {
  viewModelScope.launch(Dispatchers.IO) {
    backupPreferences.markNotesModified(System.currentTimeMillis())
    val cfg = backupPreferences.getConfigSnapshot()
    if (cfg.isAutoBackupReady) {
      DriveBackupWorker.scheduleDebouncedBackup(getApplication())
    }
  }
}

suspend fun VeilViewModel.linkDriveBackupFile(uri: Uri, isFolderTree: Boolean = false): Result<String> =
  withContext(Dispatchers.IO) {
    runCatching {
      val app = getApplication<Application>()
      val displayName = if (isFolderTree) {
        "Device Folder"
      } else {
        VeilCryptoBackupManager.queryDisplayName(app, uri)
      }
      backupPreferences.saveLinkedDriveFile(uri.toString(), displayName, isFolderTree = isFolderTree)
      displayName
    }
  }

suspend fun VeilViewModel.unlinkDriveBackupFile() = withContext(Dispatchers.IO) {
  backupPreferences.clearLinkedDriveFile()
  DriveBackupWorker.cancelScheduledBackup(getApplication())
}

suspend fun VeilViewModel.setupBackupMasterPassword(password: String, hint: String = ""): Result<String> =
  withContext(Dispatchers.Default) {
    runCatching {
      val setup = VeilCryptoBackupManager.setupBackupCredentials(password)
      backupPreferences.saveCryptoMaterial(
        keystoreWrappedDekB64 = setup.keystoreWrappedDekB64,
        envelopeHeaderB64 = setup.envelopeHeaderB64,
        passwordHint = hint.trim().take(80)
      )
      setup.recoveryKeyFormatted
    }
  }

suspend fun VeilViewModel.setDriveAutoBackupEnabled(enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
  runCatching {
    val app = getApplication<Application>()
    if (enabled) {
      val cfg = backupPreferences.getConfigSnapshot()
      require(cfg.isDriveLinked) { "Choose a Backup Destination first." }
      require(cfg.hasPasswordConfigured) { "Set a Backup Password first." }
      backupPreferences.setAutoBackupEnabled(true)
      DriveBackupWorker.ensurePeriodicBackupScheduled(app)
      if (repository.getAllNotesSnapshot().isNotEmpty()) {
        DriveBackupWorker.scheduleDebouncedBackup(app)
      }
    } else {
      backupPreferences.setAutoBackupEnabled(false)
      DriveBackupWorker.cancelScheduledBackup(app)
    }
  }
}

suspend fun VeilViewModel.triggerManualDriveBackupNow(): ManualBackupOutcome = withContext(Dispatchers.IO) {
  val app = getApplication<Application>()
  val cfg = backupPreferences.getConfigSnapshot()
  val material = backupPreferences.getStoredCryptoMaterial()
    ?: return@withContext ManualBackupOutcome.Error("Set a Backup Password first.")

  val allNotes = repository.getAllNotesSnapshot()
  if (allNotes.isEmpty()) {
    return@withContext ManualBackupOutcome.EmptyDatabaseBlocked
  }

  try {
    val savedLabels = preferences.savedLabels.first().toList()
    val settingsJson = collectSafeSettingsJson(preferences)
    val backupBytes = BackupManager.buildEncryptedBackupBytes(
      context = app,
      notes = allNotes,
      savedLabels = savedLabels,
      settingsJson = settingsJson,
      keystoreWrappedDekB64 = material.keystoreWrappedDekB64,
      envelopeHeaderB64 = material.envelopeHeaderB64,
      passwordHint = material.passwordHint
    )
    val shareUri = runCatching { BackupManager.createShareableBackupUri(app, backupBytes) }.getOrNull()

    if (!cfg.isDriveLinked) {
      if (shareUri == null) {
        return@withContext ManualBackupOutcome.Error("Could not create backup file.")
      }
      backupPreferences.setLastBackupTimestampMs(System.currentTimeMillis(), allNotes.size)
      return@withContext ManualBackupOutcome.ShareOnly(allNotes.size, shareUri)
    }

    val targetUri = runCatching { Uri.parse(cfg.linkedUri) }.getOrNull()
      ?: return@withContext ManualBackupOutcome.Error("Invalid backup destination. Tap Backup Destination to pick again.")
    if (!VeilCryptoBackupManager.hasPersistedWritePermission(app, cfg.linkedUri)) {
      return@withContext ManualBackupOutcome.Error("Destination permission expired. Tap Backup Destination to reconnect.")
    }

    BackupManager.writeBackupBytesToDestination(
      context = app,
      linkedUri = targetUri,
      isFolderTree = cfg.isFolderDestination,
      backupBytes = backupBytes
    )
    backupPreferences.setLastBackupTimestampMs(System.currentTimeMillis(), allNotes.size)
    ManualBackupOutcome.Success(allNotes.size, shareUri)
  } catch (_: EmptyDatabaseBackupException) {
    ManualBackupOutcome.EmptyDatabaseBlocked
  } catch (e: Exception) {
    ManualBackupOutcome.Error(e.message ?: "Backup failed. Please check your destination and try again.")
  }
}

fun inspectBackupHeaderPreview(bytes: ByteArray): BackupHeaderPreview? =
  BackupManager.inspectBackupHeader(bytes)

suspend fun VeilViewModel.restoreFromEncryptedBackupBytes(
  encryptedBytes: ByteArray,
  passwordOrRecoveryKey: String
): RestoreBackupOutcome = withContext(Dispatchers.IO) {
  val app = getApplication<Application>()
  val now = System.currentTimeMillis()
  val cfg = backupPreferences.getConfigSnapshot()
  if (cfg.restoreLockoutUntilMs > now) {
    return@withContext RestoreBackupOutcome.LockedOut(
      remainingMs = cfg.restoreLockoutUntilMs - now,
      failedAttempts = cfg.failedRestoreAttempts
    )
  }

  val bundle = try {
    withContext(Dispatchers.Default) {
      BackupManager.decryptBackupBundle(app, encryptedBytes, passwordOrRecoveryKey)
    }
  } catch (_: Exception) {
    val failure = backupPreferences.recordRestoreFailure(now)
    return@withContext RestoreBackupOutcome.WrongKey(
      failedAttempts = failure.failedAttempts,
      lockoutUntilMs = failure.lockoutUntilMs,
      cooldownMs = failure.cooldownMs
    )
  }

  try {
    backupPreferences.resetRestoreFailures()
    val existing = repository.getAllNotesSnapshot()
    val existingFpMap = existing.associateBy { VeilPackageCodec.computeNoteFingerprint(it) }
    val existingByOrigin = existing.associateBy { "${it.createdAt}\u0000${it.isLinkCard}\u0000${it.title.take(40)}" }

    val toInsert = mutableListOf<NoteEntity>()
    var updatedCount = 0
    var skippedCount = 0

    bundle.notes.forEach { incoming ->
      val fp = VeilPackageCodec.computeNoteFingerprint(incoming)
      val exact = existingFpMap[fp]
      if (exact != null) {
        if (incoming.updatedAt > exact.updatedAt) {
          repository.updateNote(incoming.copy(id = exact.id))
          updatedCount++
        } else {
          skippedCount++
        }
        return@forEach
      }
      val originKey = "${incoming.createdAt}\u0000${incoming.isLinkCard}\u0000${incoming.title.take(40)}"
      val matchOrigin = existingByOrigin[originKey]
      if (matchOrigin != null) {
        if (incoming.updatedAt > matchOrigin.updatedAt) {
          repository.updateNote(incoming.copy(id = matchOrigin.id))
          updatedCount++
        } else {
          skippedCount++
        }
      } else {
        toInsert.add(incoming)
      }
    }

    if (toInsert.isNotEmpty()) {
      repository.insertNotes(toInsert)
    }
    (bundle.savedLabels + bundle.notes.flatMap { it.labels.split(",") })
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .forEach { preferences.addSavedLabel(it) }

    bundle.settings?.let { applyRestoredSafeSettings(it) }

    RestoreBackupOutcome.Success(
      restoredCount = toInsert.size,
      updatedCount = updatedCount,
      skippedDuplicates = skippedCount
    )
  } catch (e: Exception) {
    RestoreBackupOutcome.Error(e.message ?: "Could not save restored notes.")
  }
}

private suspend fun VeilViewModel.applyRestoredSafeSettings(obj: JSONObject) {
  runCatching {
    obj.optString("accentColor", "").takeIf { it.isNotBlank() }?.let { preferences.setAccentColor(it) }
    if (obj.has("isIndigoSolid")) preferences.setIndigoSolid(obj.optBoolean("isIndigoSolid", false))
    if (obj.has("isGridView")) preferences.setGridView(obj.optBoolean("isGridView", true))
    obj.optString("defaultNoteColor", "").takeIf { it.isNotBlank() }?.let { preferences.setDefaultNoteColor(it) }
    obj.optString("fontSize", "").takeIf { it.isNotBlank() }?.let { preferences.setFontSize(it) }
    obj.optString("fontStyle", "").takeIf { it.isNotBlank() }?.let { preferences.setFontStyle(it) }
    if (obj.has("showNotePills")) preferences.setShowNotePills(obj.optBoolean("showNotePills", true))
    if (obj.has("showTopFilterTabs")) preferences.setShowTopFilterTabs(obj.optBoolean("showTopFilterTabs", true))
    if (obj.has("swipeToArchive")) preferences.setSwipeToArchive(obj.optBoolean("swipeToArchive", false))
    if (obj.has("hdImageEnabled")) preferences.setHdImageEnabled(obj.optBoolean("hdImageEnabled", false))
    obj.optJSONArray("quickIntentTags")?.let { arr ->
      val tags = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
      if (tags.isNotEmpty()) preferences.setQuickIntentTags(tags)
    }
    obj.optJSONArray("filterPillOrder")?.let { arr ->
      val order = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
      if (order.isNotEmpty()) preferences.setFilterPillOrder(order)
    }
  }
}
