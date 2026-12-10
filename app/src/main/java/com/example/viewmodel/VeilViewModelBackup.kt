package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.backup.DriveBackupWorker
import com.example.backup.EmptyDatabaseBackupException
import com.example.backup.VeilCryptoBackupManager
import com.example.data.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class ManualBackupOutcome {
  data class Success(val backedUpCount: Int) : ManualBackupOutcome()
  data object EmptyDatabaseBlocked : ManualBackupOutcome()
  data class Error(val message: String) : ManualBackupOutcome()
}

sealed class RestoreBackupOutcome {
  data class Success(val restoredCount: Int, val skippedDuplicates: Int) : RestoreBackupOutcome()
  data class LockedOut(val remainingMs: Long, val failedAttempts: Int) : RestoreBackupOutcome()
  data class WrongKey(val failedAttempts: Int, val lockoutUntilMs: Long, val cooldownMs: Long) : RestoreBackupOutcome()
  data class Error(val message: String) : RestoreBackupOutcome()
}

fun VeilViewModel.scheduleDebouncedDriveBackupIfEnabled() {
  viewModelScope.launch(Dispatchers.IO) {
    val cfg = backupPreferences.getConfigSnapshot()
    if (cfg.isAutoBackupReady) {
      DriveBackupWorker.scheduleDebouncedBackup(getApplication())
    }
  }
}

suspend fun VeilViewModel.linkDriveBackupFile(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
  runCatching {
    val app = getApplication<Application>()
    val displayName = VeilCryptoBackupManager.queryDisplayName(app, uri)
    backupPreferences.saveLinkedDriveFile(uri.toString(), displayName)
    displayName
  }
}

suspend fun VeilViewModel.unlinkDriveBackupFile() = withContext(Dispatchers.IO) {
  backupPreferences.clearLinkedDriveFile()
  DriveBackupWorker.cancelScheduledBackup(getApplication())
}

suspend fun VeilViewModel.setupBackupMasterPassword(password: String): Result<String> = withContext(Dispatchers.Default) {
  runCatching {
    val setup = VeilCryptoBackupManager.setupBackupCredentials(password)
    backupPreferences.saveCryptoMaterial(
      keystoreWrappedDekB64 = setup.keystoreWrappedDekB64,
      envelopeHeaderB64 = setup.envelopeHeaderB64
    )
    setup.recoveryKeyFormatted
  }
}

suspend fun VeilViewModel.setDriveAutoBackupEnabled(enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
  runCatching {
    val app = getApplication<Application>()
    if (enabled) {
      val cfg = backupPreferences.getConfigSnapshot()
      require(cfg.isDriveLinked) { "Link a Google Drive backup file first." }
      require(cfg.hasPasswordConfigured) { "Set a Backup Master Password first." }
      backupPreferences.setAutoBackupEnabled(true)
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
  if (!cfg.isDriveLinked) {
    return@withContext ManualBackupOutcome.Error("Link a Google Drive backup file first.")
  }
  val material = backupPreferences.getStoredCryptoMaterial()
    ?: return@withContext ManualBackupOutcome.Error("Set a Backup Master Password first.")

  val targetUri = runCatching { Uri.parse(cfg.linkedUri) }.getOrNull()
    ?: return@withContext ManualBackupOutcome.Error("Invalid linked backup file. Please re-link.")

  if (!VeilCryptoBackupManager.hasPersistedWritePermission(app, cfg.linkedUri)) {
    return@withContext ManualBackupOutcome.Error("Drive file permission expired. Tap 'Change file' to re-link.")
  }

  val allNotes = repository.getAllNotesSnapshot()
  if (allNotes.isEmpty()) {
    return@withContext ManualBackupOutcome.EmptyDatabaseBlocked
  }

  try {
    val count = VeilCryptoBackupManager.createAndWriteBackupToUri(
      context = app,
      notes = allNotes,
      targetUri = targetUri,
      keystoreWrappedDekB64 = material.keystoreWrappedDekB64,
      envelopeHeaderB64 = material.envelopeHeaderB64
    )
    backupPreferences.setLastBackupTimestampMs(System.currentTimeMillis())
    ManualBackupOutcome.Success(count)
  } catch (_: EmptyDatabaseBackupException) {
    ManualBackupOutcome.EmptyDatabaseBlocked
  } catch (e: Exception) {
    ManualBackupOutcome.Error(e.message ?: "Backup failed. Please check Drive connection and try again.")
  }
}

suspend fun VeilViewModel.restoreFromEncryptedBackupBytes(
  encryptedBytes: ByteArray,
  passwordOrRecoveryKey: String
): RestoreBackupOutcome = withContext(Dispatchers.IO) {
  val now = System.currentTimeMillis()
  val cfg = backupPreferences.getConfigSnapshot()
  if (cfg.restoreLockoutUntilMs > now) {
    return@withContext RestoreBackupOutcome.LockedOut(
      remainingMs = cfg.restoreLockoutUntilMs - now,
      failedAttempts = cfg.failedRestoreAttempts
    )
  }

  val decryptedNotes = try {
    withContext(Dispatchers.Default) {
      VeilCryptoBackupManager.decryptBackupBytes(encryptedBytes, passwordOrRecoveryKey)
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
    val existingKeys = existing.map { noteSignature(it) }.toHashSet()
    val toInsert = decryptedNotes.filter { !existingKeys.contains(noteSignature(it)) }
    if (toInsert.isNotEmpty()) {
      repository.insertNotes(toInsert)
      toInsert.forEach { n ->
        n.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
          preferences.addSavedLabel(it)
        }
      }
    }
    RestoreBackupOutcome.Success(
      restoredCount = toInsert.size,
      skippedDuplicates = decryptedNotes.size - toInsert.size
    )
  } catch (e: Exception) {
    RestoreBackupOutcome.Error(e.message ?: "Could not save restored notes.")
  }
}

private fun noteSignature(note: NoteEntity): String {
  return "${note.createdAt}\u0000${note.title}\u0000${note.content}\u0000${note.cleanUrl}\u0000${note.isHidden}"
}
