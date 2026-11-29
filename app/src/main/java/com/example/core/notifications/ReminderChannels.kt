package com.example.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat

/**
 * The notification channel for bill and EMI reminders.
 *
 * Created at app start so the channel exists before anything tries to post to it. Importance is
 * LOW on purpose: a due date is information, not an alarm. It shows in the shade, it does not make
 * a sound at an unpredictable hour, and the user can raise it in Android settings if they want to.
 */
object ReminderChannels {

  const val BILL_REMINDERS = "bill_reminders"

  fun ensureCreated(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channel =
      NotificationChannel(
          BILL_REMINDERS,
          "Bill and EMI reminders",
          NotificationManager.IMPORTANCE_LOW,
        )
        .apply { description = "Reminders before a credit card due date or an EMI date" }
    NotificationManagerCompat.from(context).createNotificationChannel(channel)
  }
}
