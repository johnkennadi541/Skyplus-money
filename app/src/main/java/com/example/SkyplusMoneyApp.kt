package com.example

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.example.core.notifications.ReminderChannels
import com.example.worker.BackupScheduler
import com.example.worker.DueReminderScheduler
import com.example.worker.RecurringPostScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point for SKYPLUS MONEY.
 * Annotated with [HiltAndroidApp] and provides [HiltWorkerFactory] for WorkManager tasks.
 */
@HiltAndroidApp
class SkyplusMoneyApp : Application(), Configuration.Provider {

  @Inject lateinit var workerFactory: HiltWorkerFactory

  @Inject lateinit var dueReminderScheduler: DueReminderScheduler

  @Inject lateinit var recurringPostScheduler: RecurringPostScheduler

  @Inject lateinit var backupScheduler: BackupScheduler

  override fun onCreate() {
    backupScheduler.schedule()
    super.onCreate()
    // The notification channel must exist before anything posts to it.
    ReminderChannels.ensureCreated(this)
    // Bill reminders: wake at the next due date, not on a daily timer.
    dueReminderScheduler.ensureScheduled()
    // Recurring transactions: post anything that fell due while the app was closed.
    recurringPostScheduler.ensureScheduled()
  }

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
