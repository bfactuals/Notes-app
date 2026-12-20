package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PinVerifyResult
import com.example.data.ProUnlockManager
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SecretDoorMode {
  UNLOCK,
  SETUP_VAULT,
  CHANGE_VAULT
}

/**
 * Unified 5-tap Secret Door dialog opened from Settings -> Version:
 * - Enter Vault PIN -> unlocks Stealth Vault immediately.
 * - Enter Master PIN -> verified offline via salted SHA-256 + persistent escalating lockout.
 * - Set / Change Vault PIN directly inside the dialog (verifies old Vault PIN before changing).
 */
@Composable
fun SecretDoorDialog(
  hasVaultPassword: Boolean,
  onVerifyVaultPassword: suspend (String) -> Boolean,
  onSaveVaultPassword: (String) -> Unit,
  onVaultUnlocked: () -> Unit,
  onCreatorUnlocked: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val unlockState by ProUnlockManager.state.collectAsState()

  var mode by remember {
    mutableStateOf(if (hasVaultPassword) SecretDoorMode.UNLOCK else SecretDoorMode.SETUP_VAULT)
  }
  var entryPin by remember { mutableStateOf("") }
  var currentVaultPin by remember { mutableStateOf("") }
  var newVaultPin by remember { mutableStateOf("") }
  var confirmVaultPin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isBusy by remember { mutableStateOf(false) }
  var remainingMs by remember { mutableLongStateOf(ProUnlockManager.remainingLockoutMs()) }

  LaunchedEffect(hasVaultPassword) {
    if (hasVaultPassword && mode == SecretDoorMode.SETUP_VAULT) {
      mode = SecretDoorMode.UNLOCK
      errorText = null
    }
  }

  LaunchedEffect(unlockState.lockoutUntilMs) {
    while (true) {
      val rem = ProUnlockManager.remainingLockoutMs()
      remainingMs = rem
      if (rem <= 0L) break
      delay(500L)
    }
  }

  val isLocked = mode == SecretDoorMode.UNLOCK && remainingMs > 0L

  val dialogTitle = when (mode) {
    SecretDoorMode.UNLOCK -> "Enter your Vault PIN"
    SecretDoorMode.SETUP_VAULT -> "Create your Vault PIN"
    SecretDoorMode.CHANGE_VAULT -> "Change Vault PIN"
  }

  val dialogSubtitle = when (mode) {
    SecretDoorMode.UNLOCK -> "Enter your PIN to unlock private notes."
    SecretDoorMode.SETUP_VAULT -> "Create a PIN (min 4 characters) to hide and unlock private notes."
    SecretDoorMode.CHANGE_VAULT -> "Verify your current Vault PIN, then choose a new one."
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.muted,
    title = {
      Text(
        text = dialogTitle,
        style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
    },
    text = {
      Column(
        modifier = Modifier
          .applyAntiOverlayProtection(true)
          .testTag("secret_door_dialog"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = dialogSubtitle,
          style = VeilTextStyles.meta.copy(fontSize = 13.sp),
          color = colors.muted
        )

        when (mode) {
          SecretDoorMode.UNLOCK -> {
            OutlinedTextField(
              value = entryPin,
              onValueChange = { next ->
                if (next.length <= 24) {
                  entryPin = next
                  errorText = null
                }
              },
              enabled = !isLocked && !isBusy,
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("Enter PIN") },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("secret_door_pin_input")
            )

            if (hasVaultPassword) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
              ) {
                val pillShape = RoundedCornerShape(10.dp)
                Box(
                  modifier = Modifier
                    .clip(pillShape)
                    .background(colors.bg)
                    .border(1.dp, colors.muted.copy(alpha = 0.22f), pillShape)
                    .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                      errorText = null
                      entryPin = ""
                      currentVaultPin = ""
                      newVaultPin = ""
                      confirmVaultPin = ""
                      mode = SecretDoorMode.CHANGE_VAULT
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
                    .testTag("secret_door_manage_vault_pin_button")
                ) {
                  Text(
                    text = "Change Vault PIN",
                    style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.Medium),
                    color = colors.accent
                  )
                }
              }
            }
          }

          SecretDoorMode.SETUP_VAULT -> {
            OutlinedTextField(
              value = newVaultPin,
              onValueChange = { next ->
                if (next.length <= 24) {
                  newVaultPin = next
                  errorText = null
                }
              },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("New PIN") },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("secret_door_new_vault_pin")
            )
            OutlinedTextField(
              value = confirmVaultPin,
              onValueChange = { next ->
                if (next.length <= 24) {
                  confirmVaultPin = next
                  errorText = null
                }
              },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("Confirm PIN") },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("secret_door_confirm_vault_pin")
            )
          }

          SecretDoorMode.CHANGE_VAULT -> {
            OutlinedTextField(
              value = currentVaultPin,
              onValueChange = { next ->
                if (next.length <= 24) {
                  currentVaultPin = next
                  errorText = null
                }
              },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("Current Vault PIN") },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("secret_door_old_vault_pin")
            )
            OutlinedTextField(
              value = newVaultPin,
              onValueChange = { next ->
                if (next.length <= 24) {
                  newVaultPin = next
                  errorText = null
                }
              },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("New Vault PIN (min 4 chars)") },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("secret_door_change_new_pin")
            )
            OutlinedTextField(
              value = confirmVaultPin,
              onValueChange = { next ->
                if (next.length <= 24) {
                  confirmVaultPin = next
                  errorText = null
                }
              },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("Confirm new Vault PIN") },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("secret_door_change_confirm_pin")
            )
          }
        }

        if (isLocked) {
          Text(
            text = "Too many attempts. Try again in ${formatDoorLockout(remainingMs)}",
            style = VeilTextStyles.meta.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("secret_door_lockout_text")
          )
        } else if (errorText != null) {
          Text(
            text = errorText!!,
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.error
          )
        }
      }
    },
    confirmButton = {
      val confirmEnabled = when (mode) {
        SecretDoorMode.UNLOCK -> !isLocked && !isBusy && entryPin.isNotBlank()
        SecretDoorMode.SETUP_VAULT -> !isBusy && newVaultPin.isNotBlank() && confirmVaultPin.isNotBlank()
        SecretDoorMode.CHANGE_VAULT -> !isBusy && currentVaultPin.isNotBlank() && newVaultPin.isNotBlank() && confirmVaultPin.isNotBlank()
      }
      TextButton(
        enabled = confirmEnabled,
        onClick = {
          when (mode) {
            SecretDoorMode.UNLOCK -> {
              val candidate = entryPin.trim()
              if (candidate.isEmpty()) return@TextButton
              isBusy = true
              scope.launch {
                val matchedVault = hasVaultPassword && onVerifyVaultPassword(candidate)
                if (matchedVault) {
                  isBusy = false
                  entryPin = ""
                  onVaultUnlocked()
                  return@launch
                }
                when (val res = ProUnlockManager.verifyOrSetupCreatorPin(context, candidate)) {
                  PinVerifyResult.Success, PinVerifyResult.SetupComplete -> {
                    isBusy = false
                    entryPin = ""
                    onCreatorUnlocked()
                  }
                  is PinVerifyResult.Locked -> {
                    isBusy = false
                    remainingMs = res.remainingMs
                    entryPin = ""
                  }
                  is PinVerifyResult.Invalid -> {
                    isBusy = false
                    entryPin = ""
                    if (res.lockoutUntilMs > System.currentTimeMillis()) {
                      remainingMs = (res.lockoutUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
                      errorText = null
                    } else {
                      val left = (5 - res.failedAttempts).coerceAtLeast(1)
                      errorText = "Incorrect PIN ($left tries left before cooldown)."
                    }
                  }
                }
              }
            }

            SecretDoorMode.SETUP_VAULT -> {
              val cleanNew = newVaultPin.trim()
              if (cleanNew.length < 4) {
                errorText = "Vault PIN must be at least 4 characters."
                return@TextButton
              }
              if (cleanNew != confirmVaultPin.trim()) {
                errorText = "PINs do not match."
                return@TextButton
              }
              onSaveVaultPassword(cleanNew)
            }

            SecretDoorMode.CHANGE_VAULT -> {
              val cleanOld = currentVaultPin.trim()
              val cleanNew = newVaultPin.trim()
              if (cleanNew.length < 4) {
                errorText = "New Vault PIN must be at least 4 characters."
                return@TextButton
              }
              if (cleanNew != confirmVaultPin.trim()) {
                errorText = "New PINs do not match."
                return@TextButton
              }
              isBusy = true
              scope.launch {
                val oldMatches = onVerifyVaultPassword(cleanOld)
                isBusy = false
                if (!oldMatches) {
                  errorText = "Current Vault PIN is incorrect."
                } else {
                  onSaveVaultPassword(cleanNew)
                }
              }
            }
          }
        },
        modifier = Modifier.testTag("secret_door_confirm_button")
      ) {
        Text(
          text = if (mode == SecretDoorMode.UNLOCK) "Unlock" else "Save",
          color = colors.accent,
          fontWeight = FontWeight.SemiBold
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          if (mode == SecretDoorMode.CHANGE_VAULT) {
            mode = SecretDoorMode.UNLOCK
            errorText = null
          } else {
            onDismiss()
          }
        },
        modifier = Modifier.testTag("secret_door_dismiss_button")
      ) {
        Text(if (mode == SecretDoorMode.CHANGE_VAULT) "Back" else "Cancel", color = colors.muted)
      }
    }
  )
}

private fun formatDoorLockout(ms: Long): String {
  val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(1L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return if (mins > 0L) "%d:%02d".format(mins, secs) else "${secs}s"
}
