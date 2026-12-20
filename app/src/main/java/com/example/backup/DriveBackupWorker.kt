package com.example.backup

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.BackupPreferences
import com.example.data.VeilDatabase
import com.example.data.VeilPreferences
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Battery-smart background auto-backup worker:
 * - Runs periodic 24-hour sync when notes changed (`ExistingPeriodicWorkPolicy.KEEP`)
 * - Plus 15-minute debounced sync after edits
 * - Silently overwrites the single linked Google Drive / device folder file
 */
class DriveBackupWorker(
  appContext: Context,
  params: WorkerParameters
) : CoroutineWorker(appContext, params) {

  companion object {
    const val UNIQUE_WORK_NAME = "veil_drive_auto_backup"
    const val PERIODIC_WORK_NAME = "veil_drive_auto_backup_24h"
    private const val DEBOUNCE_MINUTES = 15L
    private const val PERIODIC_HOURS = 24L
    private const val MAX_RETRY_ATTEMPTS = 3

    fun scheduleDebouncedBackup(context: Context) {
      val appCtx = context.applicationContext
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

      val request = OneTimeWorkRequestBuilder<DriveBackupWorker>()
        .setInitialDelay(DEBOUNCE_MINUTES, TimeUnit.MINUTES)
        .setConstraints(constraints)
        .build()

      WorkManager.getInstance(appCtx).enqueueUniqueWork(
        UNIQUE_WORK_NAME,
        ExistingWorkPolicy.REPLACE,
        request
      )
      ensurePeriodicBackupScheduled(appCtx)
    }

    fun ensurePeriodicBackupScheduled(context: Context) {
      val appCtx = context.applicationContext
      val constraints = Constraints.Builder()
        .setRequiresBatteryNotLow(true)
        .build()
      val periodic = PeriodicWorkRequestBuilder<DriveBackupWorker>(PERIODIC_HOURS, TimeUnit.HOURS)
        .setConstraints(constraints)
        .build()
      WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
        PERIODIC_WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        periodic
      )
    }

    fun cancelScheduledBackup(context: Context) {
      val wm = WorkManager.getInstance(context.applicationContext)
      wm.cancelUniqueWork(UNIQUE_WORK_NAME)
      wm.cancelUniqueWork(PERIODIC_WORK_NAME)
    }
  }

  override suspend fun doWork(): Result {
    val prefs = BackupPreferences(applicationContext)
    val config = prefs.getConfigSnapshot()
    if (!config.isAutoBackupReady) return Result.success()

    // Skip periodic runs if nothing changed since last backup
    if (config.lastBackupTimestampMs > 0L && config.lastNotesModifiedMs in 1L..config.lastBackupTimestampMs) {
      return Result.success()
    }

    val cryptoMaterial = prefs.getStoredCryptoMaterial() ?: return Result.success()
    val targetUri = runCatching { Uri.parse(config.linkedUri) }.getOrNull() ?: return Result.success()
    if (!VeilCryptoBackupManager.hasPersistedWritePermission(applicationContext, config.linkedUri)) {
      return Result.success()
    }

    val allNotes = VeilDatabase.getDatabase(applicationContext).noteDao().getAllNotesSnapshot()
    if (allNotes.isEmpty()) return Result.success()

    return try {
      val appPrefs = VeilPreferences(applicationContext)
      val savedLabels = appPrefs.savedLabels.first().toList()
      val settingsJson = collectSafeSettingsJson(appPrefs)
      val backupBytes = BackupManager.buildEncryptedBackupBytes(
        context = applicationContext,
        notes = allNotes,
        savedLabels = savedLabels,
        settingsJson = settingsJson,
        keystoreWrappedDekB64 = cryptoMaterial.keystoreWrappedDekB64,
        envelopeHeaderB64 = cryptoMaterial.envelopeHeaderB64,
        passwordHint = cryptoMaterial.passwordHint
      )
      BackupManager.writeBackupBytesToDestination(
        context = applicationContext,
        linkedUri = targetUri,
        isFolderTree = config.isFolderDestination,
        backupBytes = backupBytes
      )
      prefs.setLastBackupTimestampMs(System.currentTimeMillis(), allNotes.size)
      Result.success()
    } catch (_: EmptyDatabaseBackupException) {
      Result.success()
    } catch (_: IOException) {
      if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
    } catch (_: SecurityException) {
      Result.failure()
    } catch (_: Exception) {
      if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
    }
  }
}

internal suspend fun collectSafeSettingsJson(prefs: VeilPreferences): JSONObject {
  return JSONObject().apply {
    put("themeMode", prefs.themeMode.first())
    put("accentColor", prefs.accentColor.first())
    put("isIndigoSolid", prefs.isIndigoSolid.first())
    put("isGridView", prefs.isGridView.first())
    put("defaultNoteColor", prefs.defaultNoteColor.first())
    put("fontSize", prefs.fontSize.first())
    put("fontStyle", prefs.fontStyle.first())
    put("showNotePills", prefs.showNotePills.first())
    put("showTopFilterTabs", prefs.showTopFilterTabs.first())
    put("swipeToArchive", prefs.swipeToArchive.first())
    put("hdImageEnabled", prefs.hdImageEnabled.first())
    put("filterPillOrder", JSONArray(prefs.filterPillOrder.first()))
    put("quickIntentTags", JSONArray(prefs.quickIntentTags.first()))
  }
}
