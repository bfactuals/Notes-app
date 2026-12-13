package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import com.example.share.VeilViewOnceManager
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay

@Composable
fun PromoCodeUnlockDialog(
  onVerifyCode: (String) -> Boolean,
  onSyncRemote: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  var code by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.muted,
    title = {
      Text(
        text = "Unlock Pro",
        style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Enter your promo code or open an invite link to unlock Pro features.",
          style = VeilTextStyles.meta.copy(fontSize = 13.sp),
          color = colors.muted
        )
        OutlinedTextField(
          value = code,
          onValueChange = { code = it.take(48); errorMsg = null },
          singleLine = true,
          placeholder = { Text("Enter promo code") },
          modifier = Modifier.fillMaxWidth().testTag("promo_code_input")
        )
        if (errorMsg != null) {
          Text(
            text = errorMsg!!,
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.error
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (onVerifyCode(code)) {
            onDismiss()
          } else {
            onSyncRemote()
            errorMsg = "Invalid or inactive promo code."
          }
        },
        modifier = Modifier.testTag("promo_code_submit")
      ) {
        Text("Unlock", color = colors.accent, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = colors.muted)
      }
    }
  )
}

@Composable
fun CreatorPinDialog(
  onUnlocked: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val unlockState by ProUnlockManager.state.collectAsState()
  var pin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var remainingMs by remember { mutableLongStateOf(ProUnlockManager.remainingLockoutMs()) }

  LaunchedEffect(unlockState.lockoutUntilMs) {
    while (true) {
      val rem = ProUnlockManager.remainingLockoutMs()
      remainingMs = rem
      if (rem <= 0L) break
      delay(500L)
    }
  }

  val isLocked = remainingMs > 0L
  val isFirstSetup = !unlockState.hasCreatorPinConfigured

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.muted,
    title = {
      Text(
        text = if (isFirstSetup) "Set Creator PIN" else "Creator Options",
        style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = if (isFirstSetup) {
            "Choose a password to protect Creator Options offline."
          } else {
            "Enter your Creator password to continue."
          },
          style = VeilTextStyles.meta.copy(fontSize = 13.sp),
          color = colors.muted
        )
        OutlinedTextField(
          value = pin,
          onValueChange = { next ->
            if (next.length <= 24) {
              pin = next
              errorText = null
            }
          },
          enabled = !isLocked,
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          placeholder = { Text(if (isFirstSetup) "New password" else "Enter password") },
          modifier = Modifier.fillMaxWidth().testTag("creator_pin_input")
        )
        if (isLocked) {
          Text(
            text = "Too many attempts. Try again in ${formatLockoutCountdown(remainingMs)}",
            style = VeilTextStyles.meta.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("creator_pin_lockout_text")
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
      TextButton(
        enabled = !isLocked && pin.isNotBlank(),
        onClick = {
          when (val res = ProUnlockManager.verifyOrSetupCreatorPin(context, pin)) {
            PinVerifyResult.Success, PinVerifyResult.SetupComplete -> {
              pin = ""
              onUnlocked()
            }
            is PinVerifyResult.Locked -> {
              remainingMs = res.remainingMs
              pin = ""
            }
            is PinVerifyResult.Invalid -> {
              pin = ""
              if (res.lockoutUntilMs > System.currentTimeMillis()) {
                remainingMs = (res.lockoutUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
                errorText = null
              } else {
                val left = (5 - res.failedAttempts).coerceAtLeast(1)
                errorText = if (isFirstSetup) "Enter at least 4 characters." else "Incorrect password ($left tries left before cooldown)."
              }
            }
          }
        },
        modifier = Modifier.testTag("creator_pin_confirm")
      ) {
        Text(if (isFirstSetup) "Save" else "Unlock", color = colors.accent, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = colors.muted)
      }
    }
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorOptionsSheet(
  onPreviewCelebration: () -> Unit,
  onSyncGistNow: () -> Unit,
  onRestoreFadedScratches: () -> Unit = {},
  onMessage: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val state by ProUnlockManager.state.collectAsState()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .testTag("creator_options_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Creator Options",
            style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
          Text(
            text = "Private testing & offline creator controls",
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = colors.muted
          )
        }
        TextButton(onClick = onDismiss) {
          Text("Done", color = colors.accent, fontWeight = FontWeight.SemiBold)
        }
      }

      CreatorToggleRow(
        title = "Creator Pro Mode",
        subtitle = "Keep Voice, Music & Pro tools enabled offline",
        checked = state.isCreatorProMode,
        onCheckedChange = { enabled ->
          ProUnlockManager.setCreatorProMode(context, enabled)
          onMessage(if (enabled) "Creator Pro Mode enabled." else "Creator Pro Mode turned off.")
        },
        tag = "creator_pro_mode_switch"
      )

      CreatorToggleRow(
        title = "Bypass Incoming View Once (Testing Mode)",
        subtitle = "Open received View Once notes as normal notes with screenshots allowed",
        checked = state.isBypassIncomingViewOnce,
        onCheckedChange = { enabled ->
          ProUnlockManager.setBypassIncomingViewOnce(context, enabled)
          onMessage(if (enabled) "Incoming View Once bypass active." else "Normal View Once protection restored.")
        },
        tag = "creator_bypass_view_once_switch"
      )

      CreatorActionRow(
        title = "Reset View Once History",
        subtitle = "Allow expired View Once test files to reopen",
        actionLabel = "Reset",
        onClick = {
          VeilViewOnceManager.clearAllConsumedHistory(context)
          onMessage("View Once history cleared.")
        },
        tag = "creator_reset_view_once_btn"
      )

      val fadedScratchCount = remember(state) {
        com.example.data.CreatorScratchRestoreStore.getFadedCount(context)
      }
      CreatorActionRow(
        title = "Restore Faded Scratches",
        subtitle = if (fadedScratchCount > 0) {
          "$fadedScratchCount vanished scratch card(s) available to restore under foil"
        } else {
          "Restore vanished self-destruct scratch cards for testing"
        },
        actionLabel = "Restore",
        onClick = onRestoreFadedScratches,
        tag = "creator_restore_scratches_btn"
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accentSoft)
            .border(1.dp, colors.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button) {
              onDismiss()
              onPreviewCelebration()
            }
            .padding(vertical = 12.dp, horizontal = 10.dp)
            .testTag("creator_preview_celebration_btn"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Preview Celebration",
            style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.accent
          )
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button) {
              onSyncGistNow()
              onMessage("Syncing remote config…")
            }
            .padding(vertical = 12.dp, horizontal = 10.dp)
            .testTag("creator_sync_gist_btn"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Sync GitHub Gist",
            style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
private fun CreatorToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(colors.bg)
      .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold), color = colors.text)
      Text(text = subtitle, style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(tag))
  }
}

@Composable
private fun CreatorActionRow(
  title: String,
  subtitle: String,
  actionLabel: String,
  onClick: () -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(colors.bg)
      .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold), color = colors.text)
      Text(text = subtitle, style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
    }
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(colors.accentSoft)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp)
        .testTag(tag)
    ) {
      Text(text = actionLabel, style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
    }
  }
}

private fun formatLockoutCountdown(ms: Long): String {
  val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(1L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return if (mins > 0L) "%d:%02d".format(mins, secs) else "${secs}s"
}
