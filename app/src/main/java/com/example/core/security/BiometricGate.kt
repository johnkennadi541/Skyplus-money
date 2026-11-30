package com.example.core.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Thin wrapper over [BiometricPrompt].
 *
 * No key material, no PIN, no stored secret: this only asks the system "is this the device owner?"
 * before the already-signed-in session is shown. If the device has no biometric hardware or nothing
 * enrolled, [isAvailable] returns false and the app must not lock at all.
 */
class BiometricGate(private val activity: FragmentActivity) {

  fun isAvailable(): Boolean =
    BiometricManager.from(activity)
      .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
      BiometricManager.BIOMETRIC_SUCCESS

  fun authenticate(onSuccess: () -> Unit, onError: (String) -> Unit = {}) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback =
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          // A deliberate cancel is not an error worth telling the user about.
          if (
            errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
              errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
              errorCode != BiometricPrompt.ERROR_CANCELED
          ) {
            onError(errString.toString())
          }
        }
      }

    val prompt = BiometricPrompt(activity, executor, callback)
    val info =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock SkyPlus Money")
        .setSubtitle("Use your fingerprint or face")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .setNegativeButtonText("Cancel")
        .build()
    prompt.authenticate(info)
  }
}
