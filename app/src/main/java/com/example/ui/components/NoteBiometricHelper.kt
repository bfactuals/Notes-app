package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object NoteBiometricHelper {
  private const val ALLOWED_AUTHENTICATORS =
    BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL

  fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
      if (ctx is FragmentActivity) return ctx
      ctx = ctx.baseContext
    }
    return null
  }

  fun canAuthenticateBiometric(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    return manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
  }

  fun promptBiometricUnlock(
    activity: FragmentActivity,
    title: String = "Unlock Note",
    subtitle: String = "Confirm your fingerprint or device screen lock",
    onSuccess: () -> Unit,
    onError: (String) -> Unit = {}
  ) {
    if (!canAuthenticateBiometric(activity)) {
      onError("Set up a fingerprint or screen lock in Android Settings to use note lock.")
      return
    }
    val executor = ContextCompat.getMainExecutor(activity)
    val callback = object : BiometricPrompt.AuthenticationCallback() {
      override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
        super.onAuthenticationSucceeded(result)
        onSuccess()
      }

      override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
        super.onAuthenticationError(errorCode, errString)
        val isCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
          errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
          errorCode == BiometricPrompt.ERROR_CANCELED
        if (!isCancel && errString.isNotBlank()) {
          onError(errString.toString())
        }
      }
    }

    val prompt = BiometricPrompt(activity, executor, callback)
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
      .setTitle(title)
      .setSubtitle(subtitle)
      .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
      .build()

    runCatching {
      prompt.authenticate(promptInfo)
    }.onFailure { err ->
      onError(err.localizedMessage ?: "Biometric authentication unavailable")
    }
  }

  fun openNoteWithBiometricGate(
    context: Context,
    isLocked: Boolean,
    title: String,
    onUnlocked: () -> Unit,
    onError: (String) -> Unit
  ) {
    if (!isLocked) {
      onUnlocked()
      return
    }
    val activity = context.findFragmentActivity()
    if (activity == null) {
      onError("Unable to open biometric prompt here.")
      return
    }
    val label = title.ifBlank { "Locked note" }
    promptBiometricUnlock(
      activity = activity,
      title = "Unlock \"$label\"",
      subtitle = "Confirm fingerprint or device lock to view note",
      onSuccess = onUnlocked,
      onError = onError
    )
  }
}
