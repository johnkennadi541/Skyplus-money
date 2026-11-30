package com.example.core.auth

import android.app.Activity
import android.content.Context
import com.example.BuildConfig
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult

/**
 * Facebook sign-in, isolated from the rest of auth.
 *
 * Two rules, both deliberate:
 *
 * 1. Nothing happens unless an App ID is configured. [isConfigured] is false in a build without
 *    one, so the login screen hides the button and the SDK is never initialised. A finance app
 *    must not initialise a third-party SDK it cannot use.
 * 2. Auto-init and automatic event logging are off in the manifest. The SDK collects by default,
 *    and that cannot be justified in the privacy policy of an app that holds someone's ledger.
 *
 * Separate identities: a Facebook sign-in produces a different Firebase user id, so it opens a new,
 * empty workspace rather than the one behind a Google sign-in. That is the behaviour the product
 * owner chose; it is documented here because it is the kind of thing a future reader will assume is
 * a bug.
 */
object FacebookSignIn {

  /** True only when a real App ID was supplied at build time. */
  val isConfigured: Boolean
    get() = BuildConfig.FACEBOOK_APP_ID.isNotBlank()

  /**
   * Initialises the SDK once. Safe to call repeatedly.
   *
   * @return false when there is no App ID, so the caller can skip showing anything.
   */
  fun ensureInitialised(context: Context): Boolean {
    if (!isConfigured) return false
    if (!FacebookSdk.isInitialized()) {
      FacebookSdk.setApplicationId(BuildConfig.FACEBOOK_APP_ID)
      FacebookSdk.setAutoInitEnabled(false)
      FacebookSdk.setAutoLogAppEventsEnabled(false)
      FacebookSdk.sdkInitialize(context.applicationContext)
    }
    return true
  }

  /**
   * Opens the Facebook login sheet.
   *
   * @param onToken receives the access token on success; the caller exchanges it for a Firebase
   *   credential. Nothing is stored here.
   */
  fun signIn(
    activity: Activity,
    callbackManager: CallbackManager,
    onToken: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (!ensureInitialised(activity)) {
      onError("Facebook sign-in is not configured in this build")
      return
    }

    LoginManager.getInstance()
      .registerCallback(
        callbackManager,
        object : FacebookCallback<LoginResult> {
          override fun onSuccess(result: LoginResult) {
            val token = result.accessToken?.token
            if (token.isNullOrBlank()) onError("Facebook did not return a token")
            else onToken(token)
          }

          override fun onCancel() {
            onError("Facebook sign-in was cancelled")
          }

          override fun onError(error: FacebookException) {
            onError(error.message ?: "Facebook sign-in failed")
          }
        },
      )

    LoginManager.getInstance().logInWithReadPermissions(activity, listOf("email", "public_profile"))
  }

  /** Cancels an in-flight Facebook session. Used when the user signs out. */
  fun signOut() {
    if (isConfigured) runCatching { LoginManager.getInstance().logOut() }
  }
}
