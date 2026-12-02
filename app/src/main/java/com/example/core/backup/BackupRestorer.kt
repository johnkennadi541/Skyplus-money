package com.example.core.backup

import androidx.room.withTransaction
import com.example.data.local.db.AppDatabase
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * What a restore actually did, so the screen can say something true instead of "done".
 *
 * Counts are per table rather than a single total, because "restored 4,182 rows" hides the question a
 * user is really asking: are my budgets here, are my loans here.
 */
data class RestoreSummary(val counts: Map<String, Int>) {

  val accounts: Int get() = counts[KEY_ACCOUNTS] ?: 0
  val transactions: Int get() = counts[KEY_TRANSACTIONS] ?: 0
  val categories: Int get() = counts[KEY_CATEGORIES] ?: 0
  val recurringRules: Int get() = counts[KEY_RECURRING] ?: 0
  val budgets: Int get() = counts[KEY_BUDGETS] ?: 0
  val loans: Int get() = counts[KEY_LOANS] ?: 0
  val creditCards: Int get() = counts[KEY_CREDIT_CARDS] ?: 0

  val totalRows: Int get() = counts.values.sum()

  companion object {
    const val KEY_ACCOUNTS = "accounts"
    const val KEY_TRANSACTIONS = "transactions"
    const val KEY_CATEGORIES = "categories"
    const val KEY_RECURRING = "recurringRules"
    const val KEY_BUDGETS = "budgets"
    const val KEY_LOANS = "loans"
    const val KEY_CREDIT_CARDS = "creditCards"
  }
}

/**
 * Puts a backup file back into the database.
 *
 * Four rules, and they are the whole design:
 *
 * 1. **Everything is opened before anything is written.** The file is decrypted and decoded in
 *    memory first. A bad passphrase or a corrupt file therefore fails while the database is still
 *    untouched — the worst outcome for a restore is not "it failed", it is "it half-succeeded".
 * 2. **An incomplete file is refused, not partially applied.** A format-1 backup carries four of the
 *    nineteen tables. Restoring it would delete the other fifteen and call the result a restore, so
 *    [IncompleteLegacyBackupException] is thrown before the database is opened for writing.
 * 3. **The write is one transaction.** Every delete, every insert and the row-count check happen
 *    together, so a failure at row 4,000 leaves the previous data exactly as it was.
 * 4. **Every row is rewritten to the signed-in user.** A backup from another account must never
 *    bring its owner's id with it, or the restore would hand one person's ledger to another.
 *
 * The restore replaces the signed-in user's data; it does not merge. Merging two ledgers by id is a
 * question with no safe default, and "replace" is the answer a user expects from "restore".
 *
 * Coverage comes from [BackupTableRegistry]: every table that is not EXCLUDED is cleared and written
 * back. `investment_price_history` is not touched — it is market data that the price sync re-fetches,
 * and deleting it would leave the user with blank charts until the next sync.
 */
@Singleton
class BackupRestorer @Inject constructor(private val database: AppDatabase) {

  suspend fun restore(
    authenticatedUserId: String,
    envelope: ByteArray,
    passphrase: CharArray,
  ): Result<RestoreSummary> = runCatching {
    require(authenticatedUserId.isNotBlank()) { "Authenticated user ID is required" }

    // Opened before the transaction on purpose: see rule 1.
    val plaintext = BackupCrypto.decrypt(passphrase, envelope)
    val payload = BackupSerializer.decode(plaintext)

    // Rule 2. A version-1 file is refused whole; nothing has been written at this point.
    if (payload.version != BackupPayload.CURRENT_VERSION) {
      throw IncompleteLegacyBackupException(
        "This backup was written by an older version of SkyPlus Money (format ${payload.version}) " +
          "and does not contain budgets, loans, cards, goals, investments or shopping lists. " +
          "Restoring it would delete those records, so it was not restored. Re-export a backup " +
          "from the current app and restore that instead.",
      )
    }

    // Rules 3 and 4.
    database.withTransaction {
      clearEveryCoveredTable(authenticatedUserId)
      writeEveryCoveredTable(authenticatedUserId, payload)
      verifyRowCounts(authenticatedUserId, payload)
    }

    RestoreSummary(
      counts =
        mapOf(
          RestoreSummary.KEY_ACCOUNTS to payload.accounts.size,
          RestoreSummary.KEY_TRANSACTIONS to payload.transactions.size,
          RestoreSummary.KEY_CATEGORIES to payload.categories.size,
          RestoreSummary.KEY_RECURRING to payload.recurringRules.size,
          RestoreSummary.KEY_BUDGETS to payload.budgets.size,
          RestoreSummary.KEY_LOANS to payload.loans.size,
          RestoreSummary.KEY_CREDIT_CARDS to payload.creditCards.size,
          "budgetPeriods" to payload.budgetPeriods.size,
          "savingsGoals" to payload.savingsGoals.size,
          "savingsContributions" to payload.savingsContributions.size,
          "loanPayments" to payload.loanPayments.size,
          "investmentHoldings" to payload.investmentHoldings.size,
          "investmentTransactions" to payload.investmentTransactions.size,
          "netWorthSnapshots" to payload.netWorthSnapshots.size,
          "shoppingLists" to payload.shoppingLists.size,
          "shoppingItems" to payload.shoppingItems.size,
          "shoppingStorePrices" to payload.shoppingStorePrices.size,
          "detectionEvents" to payload.detectionEvents.size,
          "mappingRules" to payload.mappingRules.size,
        )
    )
  }

  /** Every table the registry covers, and only those. */
  private suspend fun clearEveryCoveredTable(userId: String) {
    val maintenance = database.backupMaintenanceDao()

    // The four that already had a bulk delete on their own DAO.
    database.financialAccountDao().deleteAllForUser(userId)
    database.financialTransactionDao().deleteAllForUser(userId)
    database.categoryDao().deleteAllForUser(userId)
    database.recurringTransactionDao().deleteAllForUser(userId)

    // The fifteen added in format version 2.
    maintenance.deleteAllBudgetsForUser(userId)
    maintenance.deleteAllBudgetPeriodsForUser(userId)
    maintenance.deleteAllCreditCardsForUser(userId)
    maintenance.deleteAllSavingsGoalsForUser(userId)
    maintenance.deleteAllSavingsContributionsForUser(userId)
    maintenance.deleteAllLoansForUser(userId)
    maintenance.deleteAllLoanPaymentsForUser(userId)
    maintenance.deleteAllInvestmentHoldingsForUser(userId)
    maintenance.deleteAllInvestmentTransactionsForUser(userId)
    maintenance.deleteAllNetWorthSnapshotsForUser(userId)
    maintenance.deleteAllShoppingListsForUser(userId)
    maintenance.deleteAllShoppingItemsForUser(userId)
    maintenance.deleteAllShoppingStorePricesForUser(userId)
    maintenance.deleteAllDetectionEventsForUser(userId)
    maintenance.deleteAllMappingRulesForUser(userId)
  }

  /** Parents before children, so a foreign key added in a later phase still holds. */
  private suspend fun writeEveryCoveredTable(userId: String, payload: BackupPayload) {
    payload.accounts.forEach {
      database.financialAccountDao().insertAccount(it.copy(userId = userId))
    }
    payload.categories.forEach { database.categoryDao().insert(it.copy(userId = userId)) }
    payload.transactions.forEach {
      database.financialTransactionDao().insertTransaction(it.copy(userId = userId))
    }
    payload.recurringRules.forEach {
      database.recurringTransactionDao().upsert(it.copy(userId = userId))
    }
    payload.budgets.forEach { database.budgetDao().insertBudget(it.copy(userId = userId)) }
    payload.budgetPeriods.forEach {
      database.budgetDao().insertPeriods(listOf(it.copy(userId = userId)))
    }
    payload.creditCards.forEach { database.creditCardDao().insertCard(it.copy(userId = userId)) }
    payload.savingsGoals.forEach { database.savingsGoalDao().insertGoal(it.copy(userId = userId)) }
    payload.savingsContributions.forEach {
      database.savingsGoalDao().insertContribution(it.copy(userId = userId))
    }
    payload.loans.forEach { database.loanDao().insertLoan(it.copy(userId = userId)) }
    payload.loanPayments.forEach { database.loanDao().insertPayment(it.copy(userId = userId)) }
    payload.investmentHoldings.forEach {
      database.investmentDao().insertHolding(it.copy(userId = userId))
    }
    payload.investmentTransactions.forEach {
      database.investmentDao().insertTransaction(it.copy(userId = userId))
    }
    payload.netWorthSnapshots.forEach {
      database.netWorthSnapshotDao().insert(it.copy(userId = userId))
    }
    payload.shoppingLists.forEach { database.shoppingDao().insertList(it.copy(userId = userId)) }
    payload.shoppingItems.forEach { database.shoppingDao().insertItem(it.copy(userId = userId)) }
    payload.shoppingStorePrices.forEach {
      database.shoppingDao().insertStorePrice(it.copy(userId = userId))
    }
    payload.detectionEvents.forEach {
      database.transactionDetectionEventDao().insertEvent(it.copy(userId = userId))
    }
    payload.mappingRules.forEach {
      database.accountMappingRuleDao().insertRule(it.copy(userId = userId))
    }
  }

  /**
   * Reads every covered table back and fails the transaction if the row count is not what the file
   * said it would be. A restore that reports success but lost rows is worse than one that refuses.
   */
  private suspend fun verifyRowCounts(userId: String, payload: BackupPayload) {
    val actual =
      mapOf(
        RestoreSummary.KEY_ACCOUNTS to
          database.financialAccountDao().getAllAccounts(userId).first().size,
        RestoreSummary.KEY_TRANSACTIONS to
          database.financialTransactionDao().getAllTransactions(userId).first().size,
        RestoreSummary.KEY_CATEGORIES to database.categoryDao().observeAll(userId).first().size,
        RestoreSummary.KEY_RECURRING to
          database.recurringTransactionDao().observeAll(userId).first().size,
        RestoreSummary.KEY_BUDGETS to database.budgetDao().getAllBudgets(userId).first().size,
        "budgetPeriods" to database.budgetDao().observeAllPeriods(userId).first().size,
        RestoreSummary.KEY_CREDIT_CARDS to
          database.creditCardDao().observeCards(userId).first().size,
        "savingsGoals" to database.savingsGoalDao().observeGoals(userId).first().size,
        "savingsContributions" to
          database.savingsGoalDao().observeContributions(userId).first().size,
        RestoreSummary.KEY_LOANS to database.loanDao().getAllLoans(userId).first().size,
        "loanPayments" to database.loanDao().getAllPaymentsForUser(userId).first().size,
        "investmentHoldings" to database.investmentDao().getAllHoldings(userId).first().size,
        "investmentTransactions" to
          database.investmentDao().getAllTransactionsForUser(userId).first().size,
        "netWorthSnapshots" to database.netWorthSnapshotDao().observeAll(userId).first().size,
        "shoppingLists" to database.shoppingDao().getAllLists(userId).first().size,
        "shoppingItems" to database.shoppingDao().getAllItemsForUser(userId).first().size,
        "shoppingStorePrices" to
          database.shoppingDao().getAllStorePricesForUser(userId).first().size,
        "detectionEvents" to
          database.transactionDetectionEventDao().getAllEvents(userId).first().size,
        "mappingRules" to database.accountMappingRuleDao().getAllRules(userId).first().size,
      )

    val expected =
      mapOf(
        RestoreSummary.KEY_ACCOUNTS to payload.accounts.size,
        RestoreSummary.KEY_TRANSACTIONS to payload.transactions.size,
        RestoreSummary.KEY_CATEGORIES to payload.categories.size,
        RestoreSummary.KEY_RECURRING to payload.recurringRules.size,
        RestoreSummary.KEY_BUDGETS to payload.budgets.size,
        "budgetPeriods" to payload.budgetPeriods.size,
        RestoreSummary.KEY_CREDIT_CARDS to payload.creditCards.size,
        "savingsGoals" to payload.savingsGoals.size,
        "savingsContributions" to payload.savingsContributions.size,
        RestoreSummary.KEY_LOANS to payload.loans.size,
        "loanPayments" to payload.loanPayments.size,
        "investmentHoldings" to payload.investmentHoldings.size,
        "investmentTransactions" to payload.investmentTransactions.size,
        "netWorthSnapshots" to payload.netWorthSnapshots.size,
        "shoppingLists" to payload.shoppingLists.size,
        "shoppingItems" to payload.shoppingItems.size,
        "shoppingStorePrices" to payload.shoppingStorePrices.size,
        "detectionEvents" to payload.detectionEvents.size,
        "mappingRules" to payload.mappingRules.size,
      )

    val mismatches = expected.filter { (table, count) -> actual[table] != count }
    if (mismatches.isNotEmpty()) {
      throw IllegalStateException(
        "The restore did not write what the file contained: " +
          mismatches.entries.joinToString { (table, count) -> "$table expected $count, found ${actual[table]}" },
      )
    }
  }
}
