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
 * DEFAULT rather than HIGH on purpose: a due date is useful information, not an alarm, and it must
 * not make a sound at midnight.
 */
object ReminderChannels {

  const val BILL_REMINDERS = "bill_reminders"

  fun ensureCreated(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channel =
      NotificationChannel(
          BILL_REMINDERS,
          "Bill and EMI reminders",
          NotificationManager.IMPORTANCE_DEFAULT,
        )
        .apply { description = "Reminders before a credit card due date or an EMI date" }
    NotificationManagerCompat.from(context).createNotificationChannel(channel)
  }
}
