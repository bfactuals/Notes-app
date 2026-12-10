package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.ManualBackupOutcome
import com.example.viewmodel.RestoreBackupOutcome
import com.example.viewmodel.VeilViewModel
import com.example.viewmodel.linkDriveBackupFile
import com.example.viewmodel.restoreFromEncryptedBackupBytes
import com.example.viewmodel.setDriveAutoBackupEnabled
import com.example.viewmodel.setupBackupMasterPassword
import com.example.viewmodel.triggerManualDriveBackupNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DEFAULT_DRIVE_BACKUP_FILENAME = "Veil_AutoBackup.veilbackup"

private fun resolveBackupStorageLabel(uriString: String): String {
  val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
  val authority = parsed?.authority?.lowercase().orEmpty()
  val full = uriString.lowercase()
  return if (authority.contains("docs.storage") ||
    authority.contains("drive") ||
    full.contains("com.google.android.apps.docs")
  ) {
    "Google Drive"
  } else {
    "Phone Storage"
  }
}

@Composable
fun SettingsBackupSection(
  viewModel: VeilViewModel,
  hasExistingPassword: Boolean,
  snackbarHostState: SnackbarHostState
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val backupConfig by viewModel.driveBackupConfig.collectAsState()

  var isExpanded by remember { mutableStateOf(false) }
  var showPasswordSetupDialog by remember { mutableStateOf(false) }
  var pendingEnableAutoAfterSetup by remember { mutableStateOf(false) }
  var pendingBackupAfterSetup by remember { mutableStateOf(false) }
  var setupErrorText by remember { mutableStateOf<String?>(null) }
  var generatedRecoveryKey by remember { mutableStateOf<String?>(null) }

  var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
  var restoreErrorText by remember { mutableStateOf<String?>(null) }
  var showEmptyDbWarning by remember { mutableStateOf(false) }
  var isBusy by remember { mutableStateOf(false) }
  var isBackingUpNow by remember { mutableStateOf(false) }

  val linkDriveFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
    if (uri != null) {
      scope.launch {
        withContext(Dispatchers.IO) {
          runCatching {
            context.contentResolver.takePersistableUriPermission(
              uri,
              Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
          }
        }
        viewModel.linkDriveBackupFile(uri)
          .onSuccess {
            if (!backupConfig.hasPasswordConfigured) {
              setupErrorText = null
              showPasswordSetupDialog = true
            } else if (pendingEnableAutoAfterSetup) {
              pendingEnableAutoAfterSetup = false
              viewModel.setDriveAutoBackupEnabled(true)
              snackbarHostState.showSnackbar("Drive folder connected · Auto-Backup is on")
            } else {
              snackbarHostState.showSnackbar("Drive folder connected")
            }
          }
          .onFailure {
            snackbarHostState.showSnackbar("Could not connect Drive folder. Please try again.")
          }
      }
    } else {
      pendingEnableAutoAfterSetup = false
      pendingBackupAfterSetup = false
    }
  }

  fun openDriveCreatePicker() {
    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = "application/octet-stream"
      putExtra(Intent.EXTRA_TITLE, DEFAULT_DRIVE_BACKUP_FILENAME)
      addFlags(
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
          Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
          Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
      )
    }
    linkDriveFileLauncher.launch(intent)
  }

  val openRestorePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      pendingRestoreUri = uri
      restoreErrorText = null
    }
  }

  fun runManualBackupNow() {
    if (isBackingUpNow) return
    if (!backupConfig.isDriveLinked) {
      pendingBackupAfterSetup = true
      openDriveCreatePicker()
      return
    }
    if (!backupConfig.hasPasswordConfigured) {
      pendingBackupAfterSetup = true
      setupErrorText = null
      showPasswordSetupDialog = true
      return
    }
    scope.launch {
      isBackingUpNow = true
      val outcome = viewModel.triggerManualDriveBackupNow()
      isBackingUpNow = false
      when (outcome) {
        is ManualBackupOutcome.Success -> {
          val destLabel = resolveBackupStorageLabel(backupConfig.linkedUri)
          snackbarHostState.showSnackbar("Backed up ${outcome.backedUpCount} notes ($destLabel).")
        }
        ManualBackupOutcome.EmptyDatabaseBlocked -> {
          showEmptyDbWarning = true
        }
        is ManualBackupOutcome.Error -> {
          snackbarHostState.showSnackbar(outcome.message)
        }
      }
    }
  }

  if (showPasswordSetupDialog) {
    BackupPasswordSetupDialog(
      isUpdating = backupConfig.hasPasswordConfigured,
      isBusy = isBusy,
      errorText = setupErrorText,
      onDismiss = {
        showPasswordSetupDialog = false
        pendingEnableAutoAfterSetup = false
        pendingBackupAfterSetup = false
        setupErrorText = null
      },
      onConfirmPassword = { password ->
        isBusy = true
        setupErrorText = null
        scope.launch {
          val res = viewModel.setupBackupMasterPassword(password)
          isBusy = false
          res.onSuccess { recoveryKey ->
            showPasswordSetupDialog = false
            generatedRecoveryKey = recoveryKey
          }.onFailure { err ->
            setupErrorText = err.message ?: "Failed to save backup password."
          }
        }
      }
    )
  }

  val activeRecoveryKey = generatedRecoveryKey
  if (activeRecoveryKey != null) {
    RecoveryKeyOneTimeDialog(
      recoveryKeyFormatted = activeRecoveryKey,
      onConfirmedSaved = {
        generatedRecoveryKey = null
        val shouldEnableAuto = pendingEnableAutoAfterSetup
        val shouldRunBackup = pendingBackupAfterSetup
        pendingEnableAutoAfterSetup = false
        pendingBackupAfterSetup = false
        scope.launch {
          if (shouldEnableAuto && backupConfig.isDriveLinked) {
            viewModel.setDriveAutoBackupEnabled(true)
          }
          if (shouldRunBackup && backupConfig.isDriveLinked) {
            runManualBackupNow()
          } else {
            snackbarHostState.showSnackbar("Backup password saved.")
          }
        }
      }
    )
  }

  val restoreUri = pendingRestoreUri
  if (restoreUri != null) {
    RestoreBackupDialog(
      failedAttempts = backupConfig.failedRestoreAttempts,
      lockoutUntilMs = backupConfig.restoreLockoutUntilMs,
      isBusy = isBusy,
      errorText = restoreErrorText,
      onDismiss = {
        pendingRestoreUri = null
        restoreErrorText = null
      },
      onConfirmRestore = { secret ->
        isBusy = true
        restoreErrorText = null
        scope.launch {
          val bytes = withContext(Dispatchers.IO) {
            runCatching {
              context.contentResolver.openInputStream(restoreUri)?.use { it.readBytes() }
            }.getOrNull()
          }
          if (bytes == null || bytes.isEmpty()) {
            isBusy = false
            restoreErrorText = "Could not read selected backup file."
            return@launch
          }
          val outcome = viewModel.restoreFromEncryptedBackupBytes(bytes, secret)
          isBusy = false
          when (outcome) {
            is RestoreBackupOutcome.Success -> {
              pendingRestoreUri = null
              restoreErrorText = null
              val summary = if (outcome.skippedDuplicates > 0) {
                "Restored ${outcome.restoredCount} notes (${outcome.skippedDuplicates} already on device)."
              } else {
                "Restored ${outcome.restoredCount} notes."
              }
              snackbarHostState.showSnackbar(summary)
            }
            is RestoreBackupOutcome.LockedOut -> {
              restoreErrorText = null
            }
            is RestoreBackupOutcome.WrongKey -> {
              restoreErrorText = if (outcome.cooldownMs > 0L) {
                null
              } else {
                val left = (5 - outcome.failedAttempts).coerceAtLeast(1)
                "Wrong password or recovery key ($left attempt${if (left == 1) "" else "s"} left before pause)."
              }
            }
            is RestoreBackupOutcome.Error -> {
              restoreErrorText = outcome.message
            }
          }
        }
      }
    )
  }

  if (showEmptyDbWarning) {
    EmptyDbBackupWarningDialog(onDismiss = { showEmptyDbWarning = false })
  }

  val lastBackupLabel = remember(backupConfig.lastBackupTimestampMs) {
    if (backupConfig.lastBackupTimestampMs > 0L) {
      val fmt = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault())
      "Last backed up: ${fmt.format(Date(backupConfig.lastBackupTimestampMs))}"
    } else {
      "Last backed up: Never"
    }
  }
  val storageLocationLabel = remember(backupConfig.linkedUri) {
    if (backupConfig.isDriveLinked) resolveBackupStorageLabel(backupConfig.linkedUri) else ""
  }
  val headerSubtitle = remember(lastBackupLabel, storageLocationLabel) {
    if (storageLocationLabel.isNotEmpty()) {
      "$lastBackupLabel · Saved in: $storageLocationLabel"
    } else {
      lastBackupLabel
    }
  }
  val emeraldText = if (colors.isDark) Color(0xFF34D399) else Color(0xFF047857)
  val emeraldBg = Color(0xFF10B981).copy(alpha = if (colors.isDark) 0.16f else 0.12f)
  val chevronRotation by animateFloatAsState(
    targetValue = if (isExpanded) 180f else 0f,
    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200),
    label = "drive_backup_chevron"
  )

  SettingsCardGroup {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .animateContentSize()
    ) {
      // Single clean foldable header row (collapsed by default)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(role = Role.Button) { isExpanded = !isExpanded }
          .padding(horizontal = 14.dp, vertical = 14.dp)
          .testTag("settings_drive_backup_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (backupConfig.isDriveLinked) emeraldBg else colors.accentContainer),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.ShieldCheckOutline(
            tint = if (backupConfig.isDriveLinked) emeraldText else colors.onAccentContainer,
            size = 20.dp
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Encrypted Backup",
            style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = headerSubtitle,
            style = VeilTextStyles.meta,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("settings_last_backup_label")
          )
        }
        VeilIcons.ChevronDown(
          tint = colors.muted,
          size = 20.dp,
          modifier = Modifier.rotate(chevronRotation)
        )
      }

      AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn(tween(if (reduceMotion) 0 else 160)) + expandVertically(tween(if (reduceMotion) 0 else 200)),
        exit = fadeOut(tween(if (reduceMotion) 0 else 120)) + shrinkVertically(tween(if (reduceMotion) 0 else 160))
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp),
            color = colors.accentSoft,
            thickness = 1.dp
          )

          SettingsRow(
            title = "Backup Destination",
            subtitle = if (backupConfig.isDriveLinked) {
              "Saved in: $storageLocationLabel · Tap to change"
            } else {
              "Pick Google Drive or a device folder"
            },
            icon = { VeilIcons.BackupOutline(tint = colors.text, size = 21.dp) },
            trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
            onClick = { openDriveCreatePicker() },
            tag = "settings_link_drive_backup"
          )

          HorizontalDivider(
            modifier = Modifier.padding(start = 52.dp, end = 14.dp),
            color = colors.accentSoft,
            thickness = 1.dp
          )

          SettingsRow(
            title = if (backupConfig.hasPasswordConfigured) "Change Backup Password" else "Set Backup Password",
            subtitle = if (backupConfig.hasPasswordConfigured) {
              "Password set · Tap to update"
            } else {
              if (hasExistingPassword) "Protects notes and hidden vault" else "Locks your backup with a password"
            },
            icon = { VeilIcons.LockOutline(tint = colors.text, size = 20.dp) },
            trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
            onClick = {
              setupErrorText = null
              pendingEnableAutoAfterSetup = false
              pendingBackupAfterSetup = false
              showPasswordSetupDialog = true
            },
            tag = "settings_backup_password"
          )

          HorizontalDivider(
            modifier = Modifier.padding(start = 52.dp, end = 14.dp),
            color = colors.accentSoft,
            thickness = 1.dp
          )

          SettingsSwitchRow(
            title = "Auto-Backup",
            subtitle = "Save changes automatically in the background",
            checked = backupConfig.autoBackupEnabled,
            onCheckedChange = { enabled ->
              if (!enabled) {
                scope.launch {
                  viewModel.setDriveAutoBackupEnabled(false)
                  snackbarHostState.showSnackbar("Auto-Backup paused.")
                }
              } else if (!backupConfig.isDriveLinked) {
                pendingEnableAutoAfterSetup = true
                openDriveCreatePicker()
              } else if (!backupConfig.hasPasswordConfigured) {
                pendingEnableAutoAfterSetup = true
                setupErrorText = null
                showPasswordSetupDialog = true
              } else {
                scope.launch {
                  viewModel.setDriveAutoBackupEnabled(true)
                  snackbarHostState.showSnackbar("Auto-Backup turned on.")
                }
              }
            },
            icon = { VeilIcons.RefreshOutline(tint = colors.text, size = 20.dp) },
            tag = "settings_auto_backup_switch"
          )

          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp),
            color = colors.accentSoft,
            thickness = 1.dp
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accent)
                .tactilePress(
                  scaleDown = 0.96f,
                  hapticOnClick = true,
                  role = Role.Button,
                  onClick = { runManualBackupNow() }
                )
                .testTag("settings_backup_now_button"),
              contentAlignment = Alignment.Center
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                VeilIcons.BackupOutline(tint = colors.onAccent, size = 18.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (isBackingUpNow) "Backing up…" else "Backup Now",
                  style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.onAccent,
                  maxLines = 1
                )
              }
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accentContainer)
                .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .tactilePress(
                  scaleDown = 0.96f,
                  hapticOnClick = true,
                  role = Role.Button,
                  onClick = { openRestorePicker.launch(arrayOf("*/*")) }
                )
                .testTag("settings_restore_backup"),
              contentAlignment = Alignment.Center
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                VeilIcons.ImportOutline(tint = colors.onAccentContainer, size = 18.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Restore",
                  style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.onAccentContainer,
                  maxLines = 1
                )
              }
            }
          }
        }
      }
    }
  }
}
