package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.backup.BackupHeaderPreview
import com.example.data.NoteImageHelper
import com.example.ui.components.VeilIcons
import com.example.ui.components.applyAntiOverlayProtection
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BackupDestinationDialog(
  onPickDriveOrFile: () -> Unit,
  onPickLocalFolder: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = "Backup Destination",
        style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold)
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Pick where your backup is saved. Auto-Backup keeps a single file up to date automatically.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
        DestinationOptionCard(
          title = "Google Drive / Single File",
          subtitle = "Save Veil_AutoBackup.veilbackup to Drive or storage",
          icon = { VeilIcons.BackupOutline(tint = colors.accent, size = 20.dp) },
          onClick = onPickDriveOrFile,
          tag = "backup_dest_drive_file"
        )
        DestinationOptionCard(
          title = "Local Device Folder",
          subtitle = "Pick a folder on this phone to auto-update",
          icon = { VeilIcons.ImportOutline(tint = colors.accent, size = 20.dp) },
          onClick = onPickLocalFolder,
          tag = "backup_dest_local_folder"
        )
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = colors.muted)
      }
    }
  )
}

@Composable
private fun DestinationOptionCard(
  title: String,
  subtitle: String,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(14.dp)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(colors.bg)
      .border(1.dp, colors.hiddenBorder.copy(alpha = 0.6f), shape)
      .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 12.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(colors.accentSoft),
      contentAlignment = Alignment.Center
    ) { icon() }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = VeilTextStyles.cardBody.copy(fontWeight = FontWeight.SemiBold), color = colors.text)
      Text(text = subtitle, style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
    }
    VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp)
  }
}

@Composable
fun BackupPasswordSetupDialog(
  isUpdating: Boolean,
  isBusy: Boolean,
  hasVaultPassword: Boolean = false,
  onVerifyVaultPassword: (suspend (String) -> Boolean)? = null,
  initialHint: String = "",
  errorText: String?,
  onDismiss: () -> Unit,
  onConfirmPassword: (password: String, hint: String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val scope = rememberCoroutineScope()
  var useVaultPinMode by remember { mutableStateOf(false) }
  var vaultPinInput by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var passwordHint by remember { mutableStateOf(initialHint) }
  var verifyingVault by remember { mutableStateOf(false) }
  var localError by remember { mutableStateOf<String?>(null) }

  val fieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = colors.accent,
    unfocusedBorderColor = colors.hiddenBorder,
    focusedTextColor = colors.text,
    unfocusedTextColor = colors.text,
    cursorColor = colors.accent
  )
  val working = isBusy || verifyingVault

  AlertDialog(
    onDismissRequest = { if (!working) onDismiss() },
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = if (isUpdating) "Change Backup Password" else "Set Backup Password",
        style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold)
      )
    },
    text = {
      Column(
        modifier = Modifier.applyAntiOverlayProtection(true),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Your backup is locked on your phone before saving. Hidden and locked notes stay protected.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
        if (hasVaultPassword && onVerifyVaultPassword != null) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(if (useVaultPinMode) colors.accentContainer else colors.accentSoft)
              .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
              .clickable(enabled = !working, role = Role.Button) {
                useVaultPinMode = !useVaultPinMode
                localError = null
                vaultPinInput = ""
              }
              .padding(horizontal = 12.dp, vertical = 7.dp)
              .testTag("backup_use_vault_pin_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            VeilIcons.LockOutline(tint = colors.accent, size = 14.dp)
            Text(
              text = if (useVaultPinMode) "Use Custom Password Instead" else "Use My Vault PIN",
              style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
              color = colors.accent
            )
          }
        }
        if (useVaultPinMode) {
          OutlinedTextField(
            value = vaultPinInput,
            onValueChange = { if (it.length <= 24) { vaultPinInput = it; localError = null } },
            enabled = !working,
            label = { Text("Enter your Vault PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("backup_vault_pin_input")
          )
        } else {
          OutlinedTextField(
            value = password,
            onValueChange = { password = it; localError = null },
            enabled = !working,
            label = { Text("Backup password (min 6 chars)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("backup_master_password_input")
          )
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; localError = null },
            enabled = !working,
            label = { Text("Confirm backup password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("backup_master_password_confirm")
          )
        }
        OutlinedTextField(
          value = passwordHint,
          onValueChange = { if (it.length <= 80) passwordHint = it },
          enabled = !working,
          label = { Text("Password hint (optional)") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors = fieldColors,
          modifier = Modifier.fillMaxWidth().testTag("backup_password_hint_input")
        )
        val shownError = localError ?: errorText
        if (!shownError.isNullOrBlank()) {
          Text(text = shownError, style = VeilTextStyles.meta, color = colors.doodlePink)
        }
      }
    },
    confirmButton = {
      val canSubmit = !working && if (useVaultPinMode) {
        vaultPinInput.isNotBlank()
      } else {
        password.isNotBlank() && confirmPassword.isNotBlank()
      }
      TextButton(
        enabled = canSubmit,
        onClick = {
          if (useVaultPinMode && onVerifyVaultPassword != null) {
            val candidate = vaultPinInput.trim()
            if (candidate.length < 4) {
              localError = "Enter your Vault PIN."
              return@TextButton
            }
            verifyingVault = true
            scope.launch {
              val ok = onVerifyVaultPassword(candidate)
              verifyingVault = false
              if (ok) {
                onConfirmPassword(candidate, passwordHint.trim())
              } else {
                localError = "Incorrect Vault PIN."
              }
            }
          } else {
            when {
              password.length < 6 -> localError = "Use at least 6 characters."
              password != confirmPassword -> localError = "Passwords do not match."
              else -> onConfirmPassword(password, passwordHint.trim())
            }
          }
        },
        modifier = Modifier.testTag("backup_setup_confirm_button")
      ) {
        Text(
          text = if (working) "Securing…" else "Continue",
          color = if (canSubmit) colors.accent else colors.muted,
          fontWeight = FontWeight.SemiBold
        )
      }
    },
    dismissButton = {
      TextButton(enabled = !working, onClick = onDismiss) {
        Text("Cancel", color = colors.muted)
      }
    }
  )
}

@Composable
fun RecoveryKeyOneTimeDialog(
  recoveryKeyFormatted: String,
  onConfirmedSaved: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  var copied by remember { mutableStateOf(false) }
  var acknowledged by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = {},
    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        VeilIcons.ShieldCheckOutline(tint = colors.accent, size = 22.dp)
        Text(
          text = "Save Your Recovery Key",
          style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold)
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.applyAntiOverlayProtection(true),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "Save this 24-character Recovery Key somewhere safe. It is shown only once and unlocks your backup if you ever forget your password.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
          Text(
            text = recoveryKeyFormatted,
            style = VeilTextStyles.cardTitle.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp,
              lineHeight = 22.sp
            ),
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("recovery_key_value_text")
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.accentSoft)
            .clickable(role = Role.Button) {
              NoteImageHelper.copyTextToClipboard(
                context = context,
                label = "Veil Recovery Key",
                text = recoveryKeyFormatted,
                isSensitive = true
              )
              copied = true
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("copy_recovery_key_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          if (copied) {
            VeilIcons.CheckOutline(tint = colors.accent, size = 18.dp)
          } else {
            VeilIcons.CopyOutline(tint = colors.accent, size = 18.dp)
          }
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = if (copied) "Recovery Key Copied" else "Copy 24-Character Key",
            style = VeilTextStyles.cardBody.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accent
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Checkbox) { acknowledged = !acknowledged }
            .padding(vertical = 4.dp)
            .testTag("recovery_key_saved_checkbox"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Checkbox(
            checked = acknowledged,
            onCheckedChange = { acknowledged = it },
            colors = CheckboxDefaults.colors(
              checkedColor = colors.accent,
              uncheckedColor = colors.muted
            )
          )
          Text(
            text = "I have saved this Recovery Key somewhere safe",
            style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
            color = colors.text
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = acknowledged,
        onClick = onConfirmedSaved,
        modifier = Modifier.testTag("recovery_key_done_button")
      ) {
        Text(
          text = "Done",
          color = if (acknowledged) colors.accent else colors.muted,
          fontWeight = FontWeight.SemiBold
        )
      }
    }
  )
}

@Composable
fun RestoreBackupDialog(
  failedAttempts: Int,
  lockoutUntilMs: Long,
  isBusy: Boolean,
  backupPreview: BackupHeaderPreview? = null,
  errorText: String?,
  onDismiss: () -> Unit,
  onConfirmRestore: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  var secretInput by remember { mutableStateOf("") }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

  val remainingMs = (lockoutUntilMs - nowMs).coerceAtLeast(0L)
  val isLockedOut = remainingMs > 0L

  LaunchedEffect(lockoutUntilMs) {
    nowMs = System.currentTimeMillis()
    while (System.currentTimeMillis() < lockoutUntilMs) {
      delay(1000L)
      nowMs = System.currentTimeMillis()
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = "Restore Backup",
        style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold)
      )
    },
    text = {
      Column(
        modifier = Modifier.applyAntiOverlayProtection(true),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Enter your backup password or 24-character Recovery Key. Hidden and locked notes stay locked after restore.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
        if (backupPreview != null && (backupPreview.noteCount > 0 || backupPreview.passwordHint.isNotBlank())) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(colors.accentSoft)
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            if (backupPreview.noteCount > 0) {
              Text(
                text = "Contains ${backupPreview.noteCount} note${if (backupPreview.noteCount == 1) "" else "s"}",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text
              )
            }
            if (backupPreview.passwordHint.isNotBlank()) {
              Text(
                text = "Hint: ${backupPreview.passwordHint}",
                style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
                color = colors.accent,
                modifier = Modifier.testTag("restore_backup_hint_text")
              )
            }
          }
        }
        if (isLockedOut) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(colors.doodlePink.copy(alpha = 0.14f))
              .border(1.dp, colors.doodlePink.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp)
          ) {
            Text(
              text = "Too many wrong tries ($failedAttempts). Wait ${formatCountdown(remainingMs)} to try again. Your backup file is safe.",
              style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
              color = colors.doodlePink
            )
          }
        }
        OutlinedTextField(
          value = secretInput,
          onValueChange = { secretInput = it },
          enabled = !isBusy && !isLockedOut,
          label = { Text("Backup password or Recovery Key") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.hiddenBorder,
            focusedTextColor = colors.text,
            unfocusedTextColor = colors.text,
            cursorColor = colors.accent
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_password_input")
        )
        if (!errorText.isNullOrBlank() && !isLockedOut) {
          Text(
            text = errorText,
            style = VeilTextStyles.meta,
            color = colors.doodlePink
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = !isBusy && !isLockedOut && secretInput.isNotBlank(),
        onClick = { onConfirmRestore(secretInput) },
        modifier = Modifier.testTag("backup_confirm_button")
      ) {
        Text(
          text = when {
            isBusy -> "Opening…"
            isLockedOut -> "Locked (${formatCountdown(remainingMs)})"
            else -> "Restore"
          },
          color = if (!isBusy && !isLockedOut && secretInput.isNotBlank()) colors.accent else colors.muted,
          fontWeight = FontWeight.SemiBold
        )
      }
    },
    dismissButton = {
      TextButton(enabled = !isBusy, onClick = onDismiss) {
        Text("Cancel", color = colors.muted)
      }
    }
  )
}

@Composable
fun EmptyDbBackupWarningDialog(onDismiss: () -> Unit) {
  val colors = VeilThemeTokens.colors
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = "Nothing to Back Up Yet",
        style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold)
      )
    },
    text = {
      Text(
        text = "You have 0 notes on this device, so backup was paused to protect your existing backup. Tap Restore first or add a note.",
        style = VeilTextStyles.meta,
        color = colors.muted
      )
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Got it", color = colors.accent, fontWeight = FontWeight.SemiBold)
      }
    }
  )
}

private fun formatCountdown(remainingMs: Long): String {
  val totalSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return if (mins > 0L) "%d:%02d".format(mins, secs) else "${secs}s"
}
