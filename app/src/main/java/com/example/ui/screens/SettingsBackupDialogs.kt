package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay

@Composable
fun BackupPasswordSetupDialog(
  isUpdating: Boolean,
  isBusy: Boolean,
  errorText: String?,
  onDismiss: () -> Unit,
  onConfirmPassword: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var localError by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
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
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Your backup is locked on your phone before saving to Google Drive. Hidden and locked notes stay protected.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
        OutlinedTextField(
          value = password,
          onValueChange = {
            password = it
            localError = null
          },
          label = { Text("Backup password (min 6 chars)") },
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
            .testTag("backup_master_password_input")
        )
        OutlinedTextField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it
            localError = null
          },
          label = { Text("Confirm backup password") },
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
            .testTag("backup_master_password_confirm")
        )
        val shownError = localError ?: errorText
        if (!shownError.isNullOrBlank()) {
          Text(
            text = shownError,
            style = VeilTextStyles.meta,
            color = colors.doodlePink
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = !isBusy && password.isNotBlank() && confirmPassword.isNotBlank(),
        onClick = {
          when {
            password.length < 6 -> localError = "Use at least 6 characters."
            password != confirmPassword -> localError = "Passwords do not match."
            else -> onConfirmPassword(password)
          }
        },
        modifier = Modifier.testTag("backup_setup_confirm_button")
      ) {
        Text(
          text = if (isBusy) "Securing…" else "Continue",
          color = colors.accent,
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
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              cm?.setPrimaryClip(ClipData.newPlainText("Veil Recovery Key", recoveryKeyFormatted))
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
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Enter your backup password or 24-character Recovery Key. Hidden and locked notes stay locked after restore.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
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
            isBusy -> "Decrypting…"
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
        text = "You have 0 notes on this device, so backup was paused to protect your existing Google Drive backup. Tap Restore first or add a note.",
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
