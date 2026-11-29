package com.example.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the daily bill check.
 *
 * Scheduled at app start rather than on a settings toggle, because a due-date reminder is only
 * useful if it is already running. It needs no network, so there is no constraint: the data is
 * local. A device without the notification permission still runs the worker, which exits quietly.
 */
@Singleton
class DueReminderScheduler @Inject constructor(
  @ApplicationContext private val context: Context,
) {

  fun ensureScheduled() {
    val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
    val request =
      PeriodicWorkRequestBuilder<DueReminderWorker>(24, TimeUnit.HOURS)
        .setInitialDelay(1, TimeUnit.HOURS)
        .build()
    workManager.enqueueUniquePeriodicWork(
      DueReminderWorker.UNIQUE_WORK_NAME,
      ExistingPeriodicWorkPolicy.KEEP,
      request,
    )
  }
}
