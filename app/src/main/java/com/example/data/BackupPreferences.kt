package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class DriveBackupConfigState(
  val linkedUri: String = "",
  val displayName: String = "",
  val autoBackupEnabled: Boolean = false,
  val lastBackupTimestampMs: Long = 0L,
  val hasPasswordConfigured: Boolean = false,
  val failedRestoreAttempts: Int = 0,
  val restoreLockoutUntilMs: Long = 0L
) {
  val isDriveLinked: Boolean get() = linkedUri.isNotBlank()
  val isAutoBackupReady: Boolean get() = autoBackupEnabled && isDriveLinked && hasPasswordConfigured
}

data class StoredBackupCryptoMaterial(
  val keystoreWrappedDekB64: String,
  val envelopeHeaderB64: String
)

data class RestoreFailureRecord(
  val failedAttempts: Int,
  val lockoutUntilMs: Long,
  val cooldownMs: Long
)

/**
 * Modular DataStore wrapper for Encrypted Google Drive Backup settings & brute-force lockout state.
 * Plaintext backup passwords and recovery keys are NEVER stored here.
 */
class BackupPreferences(private val context: Context) {
  companion object {
    val DRIVE_BACKUP_URI = stringPreferencesKey("drive_backup_uri")
    val DRIVE_BACKUP_DISPLAY_NAME = stringPreferencesKey("drive_backup_display_name")
    val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
    val LAST_BACKUP_TIMESTAMP_MS = longPreferencesKey("last_backup_timestamp_ms")
    val BACKUP_KS_WRAPPED_DEK = stringPreferencesKey("backup_ks_wrapped_dek")
    val BACKUP_ENVELOPE_HEADER_B64 = stringPreferencesKey("backup_envelope_header_b64")
    val BACKUP_FAILED_ATTEMPTS = intPreferencesKey("backup_failed_attempts")
    val BACKUP_LOCKOUT_UNTIL_MS = longPreferencesKey("backup_lockout_until_ms")

    fun computeCooldownMs(failedAttempts: Int): Long = when {
      failedAttempts >= 10 -> 30L * 60L * 1000L // 30 minutes
      failedAttempts >= 8 -> 5L * 60L * 1000L   // 5 minutes
      failedAttempts >= 5 -> 30L * 1000L        // 30 seconds
      else -> 0L
    }
  }

  val configState: Flow<DriveBackupConfigState> = context.dataStore.data.map { prefs ->
    val wrappedDek = prefs[BACKUP_KS_WRAPPED_DEK] ?: ""
    val envelope = prefs[BACKUP_ENVELOPE_HEADER_B64] ?: ""
    DriveBackupConfigState(
      linkedUri = prefs[DRIVE_BACKUP_URI] ?: "",
      displayName = prefs[DRIVE_BACKUP_DISPLAY_NAME] ?: "",
      autoBackupEnabled = prefs[AUTO_BACKUP_ENABLED] ?: false,
      lastBackupTimestampMs = prefs[LAST_BACKUP_TIMESTAMP_MS] ?: 0L,
      hasPasswordConfigured = wrappedDek.isNotBlank() && envelope.isNotBlank(),
      failedRestoreAttempts = prefs[BACKUP_FAILED_ATTEMPTS] ?: 0,
      restoreLockoutUntilMs = prefs[BACKUP_LOCKOUT_UNTIL_MS] ?: 0L
    )
  }

  suspend fun getConfigSnapshot(): DriveBackupConfigState = configState.first()

  suspend fun getStoredCryptoMaterial(): StoredBackupCryptoMaterial? {
    val prefs = context.dataStore.data.first()
    val dek = prefs[BACKUP_KS_WRAPPED_DEK].orEmpty()
    val env = prefs[BACKUP_ENVELOPE_HEADER_B64].orEmpty()
    if (dek.isBlank() || env.isBlank()) return null
    return StoredBackupCryptoMaterial(keystoreWrappedDekB64 = dek, envelopeHeaderB64 = env)
  }

  suspend fun saveLinkedDriveFile(uriString: String, displayName: String) {
    context.dataStore.edit { prefs ->
      prefs[DRIVE_BACKUP_URI] = uriString
      prefs[DRIVE_BACKUP_DISPLAY_NAME] = displayName.ifBlank { "Veil_AutoBackup.veilbackup" }
    }
  }

  suspend fun clearLinkedDriveFile() {
    context.dataStore.edit { prefs ->
      prefs[DRIVE_BACKUP_URI] = ""
      prefs[DRIVE_BACKUP_DISPLAY_NAME] = ""
      prefs[AUTO_BACKUP_ENABLED] = false
    }
  }

  suspend fun saveCryptoMaterial(keystoreWrappedDekB64: String, envelopeHeaderB64: String) {
    context.dataStore.edit { prefs ->
      prefs[BACKUP_KS_WRAPPED_DEK] = keystoreWrappedDekB64
      prefs[BACKUP_ENVELOPE_HEADER_B64] = envelopeHeaderB64
    }
  }

  suspend fun setAutoBackupEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[AUTO_BACKUP_ENABLED] = enabled
    }
  }

  suspend fun setLastBackupTimestampMs(timestampMs: Long) {
    context.dataStore.edit { prefs ->
      prefs[LAST_BACKUP_TIMESTAMP_MS] = timestampMs
    }
  }

  suspend fun recordRestoreFailure(nowMs: Long = System.currentTimeMillis()): RestoreFailureRecord {
    var result = RestoreFailureRecord(0, 0L, 0L)
    context.dataStore.edit { prefs ->
      val nextAttempts = (prefs[BACKUP_FAILED_ATTEMPTS] ?: 0) + 1
      val cooldown = computeCooldownMs(nextAttempts)
      val until = if (cooldown > 0L) nowMs + cooldown else 0L
      prefs[BACKUP_FAILED_ATTEMPTS] = nextAttempts
      prefs[BACKUP_LOCKOUT_UNTIL_MS] = until
      result = RestoreFailureRecord(nextAttempts, until, cooldown)
    }
    return result
  }

  suspend fun resetRestoreFailures() {
    context.dataStore.edit { prefs ->
      prefs[BACKUP_FAILED_ATTEMPTS] = 0
      prefs[BACKUP_LOCKOUT_UNTIL_MS] = 0L
    }
  }
}
