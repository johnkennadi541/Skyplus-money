package com.example.core.onboarding

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tells the welcome-email worker that a new account just signed in.
 *
 * Three rules, and they are all about not being a nuisance:
 *
 * 1. **Nothing happens unless a worker URL is configured.** The URL comes from the build, so a build
 *    without one makes no network call at all.
 * 2. **It sends once per account, ever.** A local flag per uid stops the app from asking again on
 *    every launch; the worker keeps its own record too, because the app's flag dies with a reinstall.
 * 3. **It never blocks or breaks sign-in.** Fire and forget: a failure is logged and forgotten, and
 *    the user is already inside the app.
 *
 * The recipient is never sent from here. The worker reads the address from the verified Firebase
 * token, so this request cannot choose who receives an email.
 */
object WelcomeEmailSender {

  private const val TAG = "WelcomeEmail"
  private const val PREFS = "skyplus_welcome"
  private const val KEY_SENT_PREFIX = "sent_"

  /** Only accounts younger than this are "new"; older ones are people coming back. */
  private const val NEW_ACCOUNT_WINDOW_MS = 10 * 60 * 1000L

  fun isConfigured(): Boolean = BuildConfig.WELCOME_WORKER_URL.isNotBlank()

  /**
   * @param uid the Firebase user id, used only as a local key.
   * @param idToken a fresh Firebase ID token; the worker verifies it before sending anything.
   * @param accountCreatedAtMillis from the Firebase user's metadata, so a returning user is skipped.
   */
  suspend fun sendOnce(
    context: Context,
    uid: String,
    idToken: String,
    accountCreatedAtMillis: Long,
  ) {
    if (!isConfigured()) return
    if (uid.isBlank() || idToken.isBlank()) return

    val isNewAccount =
      System.currentTimeMillis() - accountCreatedAtMillis <= NEW_ACCOUNT_WINDOW_MS
    if (!isNewAccount) return

    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (prefs.getBoolean(KEY_SENT_PREFIX + uid, false)) return

    val delivered = post(idToken)
    if (delivered) {
      prefs.edit { putBoolean(KEY_SENT_PREFIX + uid, true) }
    }
  }

  private suspend fun post(idToken: String): Boolean =
    withContext(Dispatchers.IO) {
      var connection: HttpURLConnection? = null
      try {
        connection =
          (URL(BuildConfig.WELCOME_WORKER_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Content-Length", "0")
          }
        val code = connection.responseCode
        // 200 with {sent:false} is a success: the person was already welcomed, or is not new.
        code in 200..299
      } catch (error: Exception) {
        Log.i(TAG, "Welcome email was not requested: ${error.message}")
        false
      } finally {
        connection?.disconnect()
      }
    }
}
