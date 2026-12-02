package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query

/**
 * Deletes used by a restore, kept in one place.
 *
 * A restore replaces the signed-in user's ledger, so it has to clear every covered table before
 * writing the file back. Most existing DAOs only offer single-row deletes, and adding a bulk delete
 * to thirteen of them would have spread one backup concern across the whole data layer. One small
 * DAO keeps that concern here, next to the tables it clears.
 *
 * Every statement is scoped by `userId`. There is no "delete everything" call in this interface on
 * purpose: a restore must never be able to touch another account's rows, even by mistake.
 */
@Dao
interface BackupMaintenanceDao {

  @Query("DELETE FROM budgets WHERE userId = :userId")
  suspend fun deleteAllBudgetsForUser(userId: String)

  @Query("DELETE FROM budget_periods WHERE userId = :userId")
  suspend fun deleteAllBudgetPeriodsForUser(userId: String)

  @Query("DELETE FROM credit_cards WHERE userId = :userId")
  suspend fun deleteAllCreditCardsForUser(userId: String)

  @Query("DELETE FROM savings_goals WHERE userId = :userId")
  suspend fun deleteAllSavingsGoalsForUser(userId: String)

  @Query("DELETE FROM savings_contributions WHERE userId = :userId")
  suspend fun deleteAllSavingsContributionsForUser(userId: String)

  @Query("DELETE FROM loans WHERE userId = :userId")
  suspend fun deleteAllLoansForUser(userId: String)

  @Query("DELETE FROM loan_payments WHERE userId = :userId")
  suspend fun deleteAllLoanPaymentsForUser(userId: String)

  @Query("DELETE FROM investment_holdings WHERE userId = :userId")
  suspend fun deleteAllInvestmentHoldingsForUser(userId: String)

  @Query("DELETE FROM investment_transactions WHERE userId = :userId")
  suspend fun deleteAllInvestmentTransactionsForUser(userId: String)

  @Query("DELETE FROM net_worth_snapshots WHERE userId = :userId")
  suspend fun deleteAllNetWorthSnapshotsForUser(userId: String)

  @Query("DELETE FROM shopping_lists WHERE userId = :userId")
  suspend fun deleteAllShoppingListsForUser(userId: String)

  @Query("DELETE FROM shopping_items WHERE userId = :userId")
  suspend fun deleteAllShoppingItemsForUser(userId: String)

  @Query("DELETE FROM shopping_store_prices WHERE userId = :userId")
  suspend fun deleteAllShoppingStorePricesForUser(userId: String)

  @Query("DELETE FROM transaction_detection_events WHERE userId = :userId")
  suspend fun deleteAllDetectionEventsForUser(userId: String)

  @Query("DELETE FROM account_mapping_rules WHERE userId = :userId")
  suspend fun deleteAllMappingRulesForUser(userId: String)
}
