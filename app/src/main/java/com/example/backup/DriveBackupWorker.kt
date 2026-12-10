package com.example.backup

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.BackupPreferences
import com.example.data.VeilDatabase
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Battery-smart background Google Drive SAF backup worker.
 * - Debounced 15 minutes after note changes (`ExistingWorkPolicy.REPLACE`).
 * - Requires active network (`NetworkType.CONNECTED`) and battery not low.
 * - Enforces Empty-DB Overwrite Protection (never overwrites Drive if local DB has 0 notes).
 * - Uses atomic temp write in `cacheDir` before streaming to the persisted Drive SAF URI.
 */
class DriveBackupWorker(
  appContext: Context,
  params: WorkerParameters
) : CoroutineWorker(appContext, params) {

  companion object {
    const val UNIQUE_WORK_NAME = "veil_drive_auto_backup"
    private const val DEBOUNCE_MINUTES = 15L
    private const val MAX_RETRY_ATTEMPTS = 3

    fun scheduleDebouncedBackup(context: Context) {
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

      val request = OneTimeWorkRequestBuilder<DriveBackupWorker>()
        .setInitialDelay(DEBOUNCE_MINUTES, TimeUnit.MINUTES)
        .setConstraints(constraints)
        .build()

      WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
        UNIQUE_WORK_NAME,
        ExistingWorkPolicy.REPLACE,
        request
      )
    }

    fun cancelScheduledBackup(context: Context) {
      WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
  }

  override suspend fun doWork(): Result {
    val prefs = BackupPreferences(applicationContext)
    val config = prefs.getConfigSnapshot()
    if (!config.isAutoBackupReady) {
      return Result.success()
    }

    val cryptoMaterial = prefs.getStoredCryptoMaterial() ?: return Result.success()
    val targetUri = runCatching { Uri.parse(config.linkedUri) }.getOrNull() ?: return Result.success()

    if (!VeilCryptoBackupManager.hasPersistedWritePermission(applicationContext, config.linkedUri)) {
      return Result.success()
    }

    val allNotes = VeilDatabase.getDatabase(applicationContext).noteDao().getAllNotesSnapshot()
    // Empty-DB Overwrite Protection: never overwrite an existing Drive backup from an empty/fresh DB.
    if (allNotes.isEmpty()) {
      return Result.success()
    }

    return try {
      VeilCryptoBackupManager.createAndWriteBackupToUri(
        context = applicationContext,
        notes = allNotes,
        targetUri = targetUri,
        keystoreWrappedDekB64 = cryptoMaterial.keystoreWrappedDekB64,
        envelopeHeaderB64 = cryptoMaterial.envelopeHeaderB64
      )
      prefs.setLastBackupTimestampMs(System.currentTimeMillis())
      Result.success()
    } catch (_: EmptyDatabaseBackupException) {
      Result.success()
    } catch (_: IOException) {
      if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
    } catch (_: SecurityException) {
      // SAF permission was revoked externally; don't spin retries.
      Result.failure()
    } catch (_: Exception) {
      if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
    }
  }
}
