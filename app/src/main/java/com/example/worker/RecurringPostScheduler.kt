package com.example.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the next recurring-post check.
 *
 * One job at a time, placed at the next due date rather than on a daily timer, so a month with no
 * rules due costs nothing. No network and no exact alarm: this reads the local database only.
 */
@Singleton
class RecurringPostScheduler @Inject constructor(
  @ApplicationContext private val context: Context,
) {

  fun scheduleNext(delayMillis: Long, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
    val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
    val request =
      OneTimeWorkRequestBuilder<RecurringPostWorker>()
        .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
        .build()
    workManager.enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
  }

  /** Called once at app start, so a rule that fell due while the app was closed posts promptly. */
  fun ensureScheduled() {
    scheduleNext(FIRST_CHECK_DELAY_MILLIS, ExistingWorkPolicy.KEEP)
  }

  companion object {
    const val UNIQUE_WORK_NAME = "skyplus_recurring_posts"
    const val FIRST_CHECK_DELAY_MILLIS = 60L * 1000
  }
}
