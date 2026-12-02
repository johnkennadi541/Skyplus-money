package com.example.core.backup

import com.example.data.local.db.AppDatabase
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Reads one user's whole ledger out of the database and into a [BackupPayload].
 *
 * It lives apart from the worker for one reason: it is the part worth testing. The worker is timing,
 * retries and file writing; this is "what goes in the file", and every table it forgets is a table
 * the user loses on the day they need the backup.
 *
 * Two rules:
 *
 * 1. **Every read is scoped to [userId].** Nothing here can return another user's row, because every
 *    query is keyed by the id passed in — the isolation is the query, not a filter afterwards.
 * 2. **The read is consistent enough for a backup.** Each table is read once, in order, with no
 *    writes in between. A payment recorded mid-export can land in one table and not the next; that
 *    is acceptable for a daily snapshot and is why a restore is a replace, not a merge.
 */
@Singleton
class BackupExporter @Inject constructor(private val database: AppDatabase) {

  suspend fun export(
    userId: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): BackupPayload {
    require(userId.isNotBlank()) { "A signed-in user is required to export a backup" }

    return BackupPayload(
      version = BackupPayload.CURRENT_VERSION,
      exportedAtMillis = nowMillis,
      // Original four.
      accounts = database.financialAccountDao().getAllAccounts(userId).first(),
      transactions = database.financialTransactionDao().getAllTransactions(userId).first(),
      categories = database.categoryDao().observeAll(userId).first(),
      recurringRules = database.recurringTransactionDao().observeAll(userId).first(),
      // Added in format version 2.
      budgets = database.budgetDao().getAllBudgets(userId).first(),
      budgetPeriods = database.budgetDao().observeAllPeriods(userId).first(),
      creditCards = database.creditCardDao().observeCards(userId).first(),
      savingsGoals = database.savingsGoalDao().observeGoals(userId).first(),
      savingsContributions = database.savingsGoalDao().observeContributions(userId).first(),
      loans = database.loanDao().getAllLoans(userId).first(),
      loanPayments = database.loanDao().getAllPaymentsForUser(userId).first(),
      investmentHoldings = database.investmentDao().getAllHoldings(userId).first(),
      investmentTransactions = database.investmentDao().getAllTransactionsForUser(userId).first(),
      netWorthSnapshots = database.netWorthSnapshotDao().observeAll(userId).first(),
      shoppingLists = database.shoppingDao().getAllLists(userId).first(),
      shoppingItems = database.shoppingDao().getAllItemsForUser(userId).first(),
      shoppingStorePrices = database.shoppingDao().getAllStorePricesForUser(userId).first(),
      // Size-aware: newest first, capped.
      detectionEvents =
        database
          .transactionDetectionEventDao()
          .getAllEvents(userId)
          .first()
          .take(MAX_DETECTION_EVENTS),
      mappingRules = database.accountMappingRuleDao().getAllRules(userId).first(),
    )
  }

  companion object {
    /**
     * How much detection history a backup carries.
     *
     * Detection events are one row per notification the app recognised, so a heavy user can produce
     * thousands a month. They are history, not the ledger, and a restore that brings back the last
     * 5,000 of them is honest about the trade: the file stays small and the money is all still there.
     */
    const val MAX_DETECTION_EVENTS = 5_000
  }
}
