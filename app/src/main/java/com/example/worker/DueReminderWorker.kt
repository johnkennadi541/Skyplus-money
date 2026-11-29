package com.example.worker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import com.example.core.notifications.ReminderChannels
import com.example.core.notifications.ReminderPlanner
import com.example.core.notifications.ReminderPolicy
import com.example.domain.model.AuthSessionState
import com.example.domain.model.Loan
import com.example.domain.model.LoanStatus
import com.example.domain.model.Money
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CreditCardRepository
import com.example.domain.repository.LoanRepository
import com.example.domain.usecase.FormatMoneyUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.first

/**
 * One bill check, run only when a due date is near.
 *
 * Quiet and cheap by design: it reads two local flows, posts at most one notification per bill, and
 * then arms the next run for the morning the next bill enters its lead window. The same
 * notification id is reused per bill, so a second run on the same day replaces rather than stacks.
 *
 * If there is no session, or the notification permission was refused, it returns success and does
 * not re-arm: the app re-arms the chain at the next launch, which is when a change could have
 * happened anyway.
 */
@HiltWorker
class DueReminderWorker @AssistedInject constructor(
  @Assisted appContext: Context,
  @Assisted params: WorkerParameters,
  private val authRepository: AuthRepository,
  private val creditCardRepository: CreditCardRepository,
  private val loanRepository: LoanRepository,
  private val scheduler: DueReminderScheduler,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val session = runCatching { authRepository.observeAuthSession().first() }.getOrNull()
    val user = (session as? AuthSessionState.Authenticated)?.user ?: return Result.success()
    if (!canPostNotifications()) return Result.success()

    ReminderChannels.ensureCreated(applicationContext)

    val cards =
      runCatching { creditCardRepository.observeCards(user.uid).first() }.getOrElse { emptyList() }
    val loans = runCatching { loanRepository.getLoans(user.uid).first() }.getOrElse { emptyList() }

    val now = System.currentTimeMillis()
    val zone = TimeZone.getDefault()
    val calendar = Calendar.getInstance(zone).apply { timeInMillis = now }
    val year = calendar.get(Calendar.YEAR)
    val month0 = calendar.get(Calendar.MONTH)

    val dueDates = mutableListOf<Long>()

    cards.filter { it.isActive }.forEach { card ->
      val dueMillis =
        ReminderPolicy.cardDueDateMillis(
          year = year,
          month0 = month0,
          billingCycleDay = card.billingCycleDay,
          paymentDueDayOffset = card.paymentDueDayOffset,
          zone = zone,
        )
      dueDates += dueMillis
      val daysUntil = ReminderPolicy.daysUntil(dueMillis, now, zone)
      if (ReminderPolicy.shouldRemind(daysUntil)) {
        post(
          id = stableId("card", card.id),
          title = "${card.issuerName} payment due",
          body = dueText(daysUntil, dueMillis, zone),
        )
      }
    }

    loans
      .filter { it.status == LoanStatus.ACTIVE && it.outstandingPrincipalMinor > 0L }
      .forEach { loan ->
        dueDates += loan.nextDueDate
        val daysUntil = ReminderPolicy.daysUntil(loan.nextDueDate, now, zone)
        if (ReminderPolicy.shouldRemind(daysUntil)) {
          post(
            id = stableId("loan", loan.id),
            title = "${loan.name} EMI due",
            body = "${emiText(loan)} · ${dueText(daysUntil, loan.nextDueDate, zone)}",
          )
        }
      }

    scheduler.scheduleNext(
      delayMillis = ReminderPlanner.nextRunDelayMillis(dueDates, now, zone),
      policy = ExistingWorkPolicy.APPEND_OR_REPLACE,
    )

    return Result.success()
  }

  private fun emiText(loan: Loan): String =
    runCatching {
        FormatMoneyUseCase().format(Money.fromMinorUnits(loan.monthlyEmiMinor, loan.currencyCode))
      }
      .getOrDefault("EMI")

  private fun dueText(daysUntil: Long, dueMillis: Long, zone: TimeZone): String {
    val date =
      SimpleDateFormat("dd MMM", Locale.getDefault()).apply { timeZone = zone }.format(Date(dueMillis))
    return when (daysUntil) {
      0L -> "Due today, $date"
      1L -> "Due tomorrow, $date"
      else -> "Due in $daysUntil days, $date"
    }
  }

  private fun canPostNotifications(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED
  }

  private fun post(id: Int, title: String, body: String) {
    val notification =
      NotificationCompat.Builder(applicationContext, ReminderChannels.BILL_REMINDERS)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setSilent(true)
        .setAutoCancel(true)
        .build()
    runCatching { NotificationManagerCompat.from(applicationContext).notify(id, notification) }
  }

  /** Stable per bill, so the same reminder replaces itself instead of piling up. */
  private fun stableId(kind: String, entityId: String): Int = "$kind:$entityId".hashCode()
}
