package com.example.ui.screens

import android.app.Activity
import android.content.Context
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import com.example.backup.BackupHeaderPreview
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.ManualBackupOutcome
import com.example.viewmodel.RestoreBackupOutcome
import com.example.viewmodel.VeilViewModel
import com.example.viewmodel.inspectBackupHeaderPreview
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

private const val DEFAULT_BACKUP_FILENAME = "Veil_AutoBackup.veilbackup"

private fun resolveBackupStorageLabel(uriString: String, isFolder: Boolean): String {
  if (isFolder) return "Phone Folder"
  val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
  val authority = parsed?.authority?.lowercase().orEmpty()
  val full = uriString.lowercase()
  return if (authority.contains("docs.storage") || authority.contains("drive") || full.contains("com.google.android.apps.docs")) {
    "Google Drive"
  } else {
    "Phone Storage"
  }
}

private fun launchShareBackupFile(context: Context, shareUri: Uri) {
  runCatching {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "application/octet-stream"
      putExtra(Intent.EXTRA_SUBJECT, DEFAULT_BACKUP_FILENAME)
      putExtra(Intent.EXTRA_STREAM, shareUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Save or share backup"))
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
  var showDestinationDialog by remember { mutableStateOf(false) }
  var showPasswordSetupDialog by remember { mutableStateOf(false) }
  var pendingEnableAutoAfterSetup by remember { mutableStateOf(false) }
  var pendingBackupAfterSetup by remember { mutableStateOf(false) }
  var setupErrorText by remember { mutableStateOf<String?>(null) }
  var generatedRecoveryKey by remember { mutableStateOf<String?>(null) }

  var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
  var pendingRestorePreview by remember { mutableStateOf<BackupHeaderPreview?>(null) }
  var restoreErrorText by remember { mutableStateOf<String?>(null) }
  var showEmptyDbWarning by remember { mutableStateOf(false) }
  var isBusy by remember { mutableStateOf(false) }
  var isBackingUpNow by remember { mutableStateOf(false) }

  fun handleDestinationLinked(uri: Uri, isFolderTree: Boolean) {
    scope.launch {
      withContext(Dispatchers.IO) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
          )
        }
      }
      viewModel.linkDriveBackupFile(uri, isFolderTree = isFolderTree)
        .onSuccess {
          val destName = resolveBackupStorageLabel(uri.toString(), isFolderTree)
          if (!backupConfig.hasPasswordConfigured) {
            setupErrorText = null
            showPasswordSetupDialog = true
          } else if (pendingEnableAutoAfterSetup) {
            pendingEnableAutoAfterSetup = false
            viewModel.setDriveAutoBackupEnabled(true)
            snackbarHostState.showSnackbar("$destName connected · Auto-Backup is on")
          } else {
            snackbarHostState.showSnackbar("$destName connected")
          }
        }
        .onFailure {
          snackbarHostState.showSnackbar("Could not connect destination. Please try again.")
        }
    }
  }

  val linkDriveFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
    if (uri != null) {
      handleDestinationLinked(uri, isFolderTree = false)
    } else {
      pendingEnableAutoAfterSetup = false
      pendingBackupAfterSetup = false
    }
  }

  val linkLocalFolderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree()
  ) { uri ->
    if (uri != null) {
      handleDestinationLinked(uri, isFolderTree = true)
    } else {
      pendingEnableAutoAfterSetup = false
      pendingBackupAfterSetup = false
    }
  }

  fun openDriveCreatePicker() {
    viewModel.setExternalPickerActive(true)
    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = "application/octet-stream"
      putExtra(Intent.EXTRA_TITLE, DEFAULT_BACKUP_FILENAME)
      addFlags(
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
          Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
          Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
      )
    }
    linkDriveFileLauncher.launch(intent)
  }

  fun openLocalFolderPicker() {
    viewModel.setExternalPickerActive(true)
    linkLocalFolderLauncher.launch(null)
  }

  val openRestorePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      pendingRestoreUri = uri
      pendingRestorePreview = null
      restoreErrorText = null
      scope.launch {
        val preview = withContext(Dispatchers.IO) {
          runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
              val head = ByteArray(4096)
              val n = stream.read(head)
              if (n > 0) inspectBackupHeaderPreview(head.copyOf(n)) else null
            }
          }.getOrNull()
        }
        pendingRestorePreview = preview
      }
    }
  }

  fun runManualBackupNow() {
    if (isBackingUpNow) return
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
          val destLabel = resolveBackupStorageLabel(backupConfig.linkedUri, backupConfig.isFolderDestination)
          val action = if (outcome.shareUri != null) {
            snackbarHostState.showSnackbar(
              message = "Backed up ${outcome.backedUpCount} notes ($destLabel).",
              actionLabel = "Share",
              duration = SnackbarDuration.Short
            )
          } else {
            snackbarHostState.showSnackbar("Backed up ${outcome.backedUpCount} notes ($destLabel).")
            SnackbarResult.Dismissed
          }
          if (action == SnackbarResult.ActionPerformed && outcome.shareUri != null) {
            launchShareBackupFile(context, outcome.shareUri)
          }
        }
        is ManualBackupOutcome.ShareOnly -> {
          launchShareBackupFile(context, outcome.shareUri)
          snackbarHostState.showSnackbar("Backup file ready (${outcome.backedUpCount} notes).")
        }
        ManualBackupOutcome.EmptyDatabaseBlocked -> showEmptyDbWarning = true
        is ManualBackupOutcome.Error -> snackbarHostState.showSnackbar(outcome.message)
      }
    }
  }

  if (showDestinationDialog) {
    BackupDestinationDialog(
      onPickDriveOrFile = { showDestinationDialog = false; openDriveCreatePicker() },
      onPickLocalFolder = { showDestinationDialog = false; openLocalFolderPicker() },
      onDismiss = {
        showDestinationDialog = false
        pendingEnableAutoAfterSetup = false
      }
    )
  }

  if (showPasswordSetupDialog) {
    BackupPasswordSetupDialog(
      isUpdating = backupConfig.hasPasswordConfigured,
      isBusy = isBusy,
      hasVaultPassword = hasExistingPassword,
      onVerifyVaultPassword = { candidate -> viewModel.verifyCurrentPassword(candidate) },
      initialHint = backupConfig.passwordHint,
      errorText = setupErrorText,
      onDismiss = {
        showPasswordSetupDialog = false
        pendingEnableAutoAfterSetup = false
        pendingBackupAfterSetup = false
        setupErrorText = null
      },
      onConfirmPassword = { password, hint ->
        isBusy = true
        setupErrorText = null
        scope.launch {
          val res = viewModel.setupBackupMasterPassword(password, hint)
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

  generatedRecoveryKey?.let { activeRecoveryKey ->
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
          if (shouldRunBackup) {
            runManualBackupNow()
          } else {
            snackbarHostState.showSnackbar("Backup password saved.")
          }
        }
      }
    )
  }

  pendingRestoreUri?.let { restoreUri ->
    RestoreBackupDialog(
      failedAttempts = backupConfig.failedRestoreAttempts,
      lockoutUntilMs = backupConfig.restoreLockoutUntilMs,
      isBusy = isBusy,
      backupPreview = pendingRestorePreview,
      errorText = restoreErrorText,
      onDismiss = {
        pendingRestoreUri = null
        pendingRestorePreview = null
        restoreErrorText = null
      },
      onConfirmRestore = { secret ->
        isBusy = true
        restoreErrorText = null
        scope.launch {
          val bytes = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(restoreUri)?.use { it.readBytes() } }.getOrNull()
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
              pendingRestorePreview = null
              restoreErrorText = null
              val summary = buildString {
                append("Restored ${outcome.restoredCount} new")
                if (outcome.updatedCount > 0) append(", updated ${outcome.updatedCount}")
                if (outcome.skippedDuplicates > 0) append(" (${outcome.skippedDuplicates} unchanged)")
                append(".")
              }
              snackbarHostState.showSnackbar(summary)
            }
            is RestoreBackupOutcome.LockedOut -> restoreErrorText = null
            is RestoreBackupOutcome.WrongKey -> {
              restoreErrorText = if (outcome.cooldownMs > 0L) null else {
                val left = (5 - outcome.failedAttempts).coerceAtLeast(1)
                "Wrong password or recovery key ($left attempt${if (left == 1) "" else "s"} left)."
              }
            }
            is RestoreBackupOutcome.Error -> restoreErrorText = outcome.message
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
  val storageLocationLabel = remember(backupConfig.linkedUri, backupConfig.isFolderDestination) {
    if (backupConfig.isDriveLinked) resolveBackupStorageLabel(backupConfig.linkedUri, backupConfig.isFolderDestination) else ""
  }
  val headerSubtitle = remember(lastBackupLabel, backupConfig.lastBackedUpNoteCount, storageLocationLabel) {
    buildString {
      append(lastBackupLabel)
      if (backupConfig.lastBackedUpNoteCount > 0) append(" · ${backupConfig.lastBackedUpNoteCount} notes")
      if (storageLocationLabel.isNotEmpty()) append(" · $storageLocationLabel")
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
    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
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
        VeilIcons.ChevronDown(tint = colors.muted, size = 20.dp, modifier = Modifier.rotate(chevronRotation))
      }

      AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn(tween(if (reduceMotion) 0 else 160)) + expandVertically(tween(if (reduceMotion) 0 else 200)),
        exit = fadeOut(tween(if (reduceMotion) 0 else 120)) + shrinkVertically(tween(if (reduceMotion) 0 else 160))
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = colors.accentSoft, thickness = 1.dp)
          SettingsRow(
            title = "Backup Destination",
            subtitle = if (backupConfig.isDriveLinked) "Saved in: $storageLocationLabel · Tap to change" else "Pick Google Drive or a device folder",
            icon = { VeilIcons.BackupOutline(tint = colors.text, size = 21.dp) },
            trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
            onClick = { showDestinationDialog = true },
            tag = "settings_link_drive_backup"
          )
          HorizontalDivider(modifier = Modifier.padding(start = 52.dp, end = 14.dp), color = colors.accentSoft, thickness = 1.dp)
          SettingsRow(
            title = if (backupConfig.hasPasswordConfigured) "Change Backup Password" else "Set Backup Password",
            subtitle = if (backupConfig.hasPasswordConfigured) "Password set · Tap to update" else "Locks your backup with a password",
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
          HorizontalDivider(modifier = Modifier.padding(start = 52.dp, end = 14.dp), color = colors.accentSoft, thickness = 1.dp)
          SettingsSwitchRow(
            title = "Auto-Backup",
            subtitle = "Save changes every 24h in the background",
            checked = backupConfig.autoBackupEnabled,
            onCheckedChange = { enabled ->
              if (!enabled) {
                scope.launch { viewModel.setDriveAutoBackupEnabled(false); snackbarHostState.showSnackbar("Auto-Backup paused.") }
              } else if (!backupConfig.isDriveLinked) {
                pendingEnableAutoAfterSetup = true
                showDestinationDialog = true
              } else if (!backupConfig.hasPasswordConfigured) {
                pendingEnableAutoAfterSetup = true
                setupErrorText = null
                showPasswordSetupDialog = true
              } else {
                scope.launch { viewModel.setDriveAutoBackupEnabled(true); snackbarHostState.showSnackbar("Auto-Backup turned on.") }
              }
            },
            icon = { VeilIcons.RefreshOutline(tint = colors.text, size = 20.dp) },
            tag = "settings_auto_backup_switch"
          )
          HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = colors.accentSoft, thickness = 1.dp)
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accent)
                .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) { runManualBackupNow() }
                .testTag("settings_backup_now_button"),
              contentAlignment = Alignment.Center
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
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
                .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                  viewModel.setExternalPickerActive(true)
                  openRestorePicker.launch(arrayOf("*/*"))
                }
                .testTag("settings_restore_backup"),
              contentAlignment = Alignment.Center
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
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
