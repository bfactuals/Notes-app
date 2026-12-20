package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Blocks touches delivered while another app's floating overlay obscures the window
 * (`filterTouchesWhenObscured`), guarding Vault PINs, Backup passwords, and protected notes.
 */
fun Modifier.applyAntiOverlayProtection(enabled: Boolean = true): Modifier = composed {
  val view = LocalView.current
  SideEffect {
    if (enabled && !view.filterTouchesWhenObscured) {
      view.filterTouchesWhenObscured = true
      view.rootView?.filterTouchesWhenObscured = true
    }
  }
  DisposableEffect(view, enabled) {
    val prevView = view.filterTouchesWhenObscured
    val root = view.rootView
    val prevRoot = root?.filterTouchesWhenObscured ?: false
    if (enabled) {
      view.filterTouchesWhenObscured = true
      root?.filterTouchesWhenObscured = true
    } else {
      view.filterTouchesWhenObscured = false
    }
    onDispose {
      view.filterTouchesWhenObscured = prevView
      if (root != null) root.filterTouchesWhenObscured = prevRoot
    }
  }
  this
}

@Composable
fun VeilPasswordPromptDialog(
  hint: String = "",
  errorText: String? = null,
  isBusy: Boolean = false,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  var password by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.muted,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = "Locked .veil Note",
        style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .applyAntiOverlayProtection(true)
          .testTag("veil_password_prompt_dialog"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Enter the password set by the sender to open this note.",
          style = VeilTextStyles.meta.copy(fontSize = 13.sp),
          color = colors.muted
        )
        if (hint.isNotBlank()) {
          Text(
            text = "Hint: $hint",
            style = VeilTextStyles.meta.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = colors.accent,
            modifier = Modifier.testTag("veil_password_prompt_hint")
          )
        }
        OutlinedTextField(
          value = password,
          onValueChange = { if (it.length <= 64) password = it },
          enabled = !isBusy,
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          placeholder = { Text("Enter password") },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("veil_password_prompt_input")
        )
        if (!errorText.isNullOrBlank()) {
          Text(
            text = errorText,
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.error
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = !isBusy && password.isNotBlank(),
        onClick = { onConfirm(password) },
        modifier = Modifier.testTag("veil_password_prompt_unlock")
      ) {
        Text(
          text = if (isBusy) "Opening…" else "Unlock",
          color = if (!isBusy && password.isNotBlank()) colors.accent else colors.muted,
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
