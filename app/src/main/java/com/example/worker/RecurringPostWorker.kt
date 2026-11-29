package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import com.example.core.recurring.RecurringSchedule
import com.example.data.local.db.dao.RecurringTransactionDao
import com.example.data.local.db.entity.RecurringTransactionEntity
import com.example.domain.model.AuthSessionState
import com.example.domain.model.FinancialTransaction
import com.example.domain.model.TransactionType
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.FinancialTransactionRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.TimeZone
import kotlinx.coroutines.flow.first

/**
 * Posts every recurring rule that has fallen due.
 *
 * Missed occurrences are not skipped and not collapsed into one entry: if the app was closed for
 * three months, three rent transactions are posted, each dated when it was actually due. The ledger
 * then tells the truth, and any of them can be edited or deleted like a hand-entered transaction.
 *
 * Each rule advances in a single UPDATE after its occurrences are posted, so a crash cannot leave a
 * rule due twice.
 */
@HiltWorker
class RecurringPostWorker @AssistedInject constructor(
  @Assisted appContext: Context,
  @Assisted params: WorkerParameters,
  private val authRepository: AuthRepository,
  private val recurringDao: RecurringTransactionDao,
  private val transactionRepository: FinancialTransactionRepository,
  private val scheduler: RecurringPostScheduler,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val session = runCatching { authRepository.observeAuthSession().first() }.getOrNull()
    val user = (session as? AuthSessionState.Authenticated)?.user ?: return Result.success()

    val now = System.currentTimeMillis()
    val zone = TimeZone.getDefault()

    val due = runCatching { recurringDao.getDue(user.uid, now) }.getOrElse { emptyList() }

    due.forEach { rule ->
      val dates =
        RecurringSchedule.occurrencesUpTo(
          nextDueMillis = rule.nextDueMillis,
          untilMillis = now,
          frequency = rule.frequency,
          dayOfMonth = rule.dayOfMonth,
          dayOfWeek = rule.dayOfWeek,
          zone = zone,
        )
      if (dates.isEmpty()) return@forEach

      dates.forEach { dateMillis -> postOccurrence(user.uid, rule, dateMillis) }

      val nextDue =
        RecurringSchedule.nextOccurrence(
          fromMillis = dates.last(),
          frequency = rule.frequency,
          dayOfMonth = rule.dayOfMonth,
          dayOfWeek = rule.dayOfWeek,
          zone = zone,
        )
      recurringDao.markPosted(
        userId = user.uid,
        id = rule.id,
        nextDueMillis = nextDue,
        postedMillis = now,
        updatedAt = now,
      )
    }

    scheduleNextRun(user.uid, now)
    return Result.success()
  }

  private suspend fun postOccurrence(
    userId: String,
    rule: RecurringTransactionEntity,
    dateMillis: Long,
  ) {
    val transaction =
      FinancialTransaction(
        userId = userId,
        accountId = rule.accountId,
        type = TransactionType.valueOf(rule.type),
        amountMinor = rule.amountMinor,
        currencyCode = rule.currencyCode,
        category = rule.category,
        merchantOrPayee = rule.merchantOrPayee,
        notes = rule.notes,
        transactionDate = dateMillis,
      )
    runCatching {
      when (transaction.type) {
        TransactionType.INCOME -> transactionRepository.recordIncome(userId, transaction)
        TransactionType.EXPENSE -> transactionRepository.recordExpense(userId, transaction)
        else -> transactionRepository.recordGeneralTransaction(userId, transaction)
      }
    }
  }

  /** Wake again just before the next rule is due, rather than once a day forever. */
  private suspend fun scheduleNextRun(userId: String, now: Long) {
    val nextDue =
      runCatching {
          recurringDao.observeAll(userId).first().filter { it.isActive }.map { it.nextDueMillis }.minOrNull()
        }
        .getOrNull()

    val delay =
      if (nextDue == null) IDLE_DELAY_MILLIS
      else (nextDue - now).coerceAtLeast(MIN_DELAY_MILLIS)

    scheduler.scheduleNext(delay, ExistingWorkPolicy.APPEND_OR_REPLACE)
  }

  companion object {
    const val MIN_DELAY_MILLIS = 60L * 60 * 1000
    const val IDLE_DELAY_MILLIS = 7L * 24 * 60 * 60 * 1000
  }
}
