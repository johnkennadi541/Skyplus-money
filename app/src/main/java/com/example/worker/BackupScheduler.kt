package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the daily backup.
 *
 * WorkManager, not an alarm: it batches with other work, respects Doze, and never wakes the device
 * on its own schedule. There is no on/off switch by design — the job exists or it does not, and the
 * user was asked to configure nothing.
 *
 * KEEP, not REPLACE: the app is opened many times a day and the schedule must not restart each time,
 * or the backup would be pushed back forever and never run.
 */
@Singleton
class BackupScheduler @Inject constructor(@ApplicationContext private val context: Context) {

  fun schedule() {
    val request =
      PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS)
        .setConstraints(
          Constraints.Builder()
            // No network requirement yet: the file is written locally. When Drive becomes the
            // transport, this becomes CONNECTED and the job waits for wifi or data on its own.
            .setRequiresBatteryNotLow(true)
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()
        )
        .build()

    WorkManager.getInstance(context)
      .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
  }

  fun cancel() {
    WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
  }

  companion object {
    const val WORK_NAME = "skyplus_daily_backup"
  }
}
