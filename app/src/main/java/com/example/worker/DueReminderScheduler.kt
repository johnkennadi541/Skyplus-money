package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the next bill check.
 *
 * One one-time job at a time, placed at the moment the next bill enters its lead window, instead of
 * a daily job that mostly wakes up to find nothing to do. The job is battery-friendly by
 * construction: no network, no exact alarm, and it is skipped entirely when the battery is low,
 * because a due-date reminder is never urgent enough to justify spending power on.
 */
@Singleton
class DueReminderScheduler @Inject constructor(
  @ApplicationContext private val context: Context,
) {

  /**
   * @param delayMillis how long to wait before the check runs.
   * @param policy KEEP at app start so a pending check is not duplicated; APPEND_OR_REPLACE when the
   *   worker re-arms itself, so the follow-up queues behind the run that is finishing.
   */
  fun scheduleNext(delayMillis: Long, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
    val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
    val request =
      OneTimeWorkRequestBuilder<DueReminderWorker>()
        .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
        .setConstraints(
          Constraints.Builder().setRequiresBatteryNotLow(true).build(),
        )
        .build()
    workManager.enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
  }

  /** Called once at app start. Harmless if a check is already pending. */
  fun ensureScheduled() {
    scheduleNext(FIRST_CHECK_DELAY_MILLIS, ExistingWorkPolicy.KEEP)
  }

  companion object {
    const val UNIQUE_WORK_NAME = "skyplus_due_reminders"

    /** A first look an hour after install, so nothing fires during the first launch. */
    const val FIRST_CHECK_DELAY_MILLIS = 60L * 60 * 1000
  }
}
