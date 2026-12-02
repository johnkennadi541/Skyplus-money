package com.example.core.backup

import com.example.data.local.db.entity.AccountMappingRuleEntity
import com.example.data.local.db.entity.BudgetEntity
import com.example.data.local.db.entity.BudgetPeriodEntity
import com.example.data.local.db.entity.CategoryEntity
import com.example.data.local.db.entity.CreditCardEntity
import com.example.data.local.db.entity.FinancialAccountEntity
import com.example.data.local.db.entity.FinancialTransactionEntity
import com.example.data.local.db.entity.InvestmentHoldingEntity
import com.example.data.local.db.entity.InvestmentPriceHistoryEntity
import com.example.data.local.db.entity.InvestmentTransactionEntity
import com.example.data.local.db.entity.LoanEntity
import com.example.data.local.db.entity.LoanPaymentEntity
import com.example.data.local.db.entity.NetWorthSnapshotEntity
import com.example.data.local.db.entity.RecurringTransactionEntity
import com.example.data.local.db.entity.SavingsContributionEntity
import com.example.data.local.db.entity.SavingsGoalEntity
import com.example.data.local.db.entity.ShoppingItemEntity
import com.example.data.local.db.entity.ShoppingListEntity
import com.example.data.local.db.entity.ShoppingStorePriceEntity
import com.example.data.local.db.entity.TransactionDetectionEventEntity

/** What happens to one table when a backup is written. */
enum class BackupCoverage {
  /** Always written. Losing one of these loses part of the user's ledger. */
  REQUIRED,

  /** Written, but under a size policy — see [BackupExporter.MAX_DETECTION_EVENTS]. */
  OPTIONAL,

  /** Deliberately not written. The reason must be recorded on the entry itself. */
  EXCLUDED,
}

/**
 * One line of the backup contract: a table, the entity behind it, and what we do with it.
 *
 * @property tableName the SQLite table name, which is what a restore and a test can check against
 *   the live schema rather than against a second hand-written list.
 * @property reason why this table is OPTIONAL or EXCLUDED. Empty for REQUIRED, because "we back up
 *   the user's data" needs no explanation; a deliberate omission does.
 */
data class BackupTable(
  val entityClass: Class<*>,
  val tableName: String,
  val coverage: BackupCoverage,
  val reason: String = "",
)

/**
 * The single authoritative list of what a backup covers.
 *
 * It exists because the previous coverage was implicit: four tables were named in [BackupPayload]
 * and the other sixteen simply were not, with nothing anywhere saying whether that was a decision or
 * an oversight. Now every entity the database declares has a line here, and a test compares this list
 * against the tables Room actually created, so a new entity added in a later phase cannot quietly
 * fall out of the backup.
 *
 * Entity count: 20 declared in `AppDatabase`. 19 covered, 1 excluded.
 */
object BackupTableRegistry {

  val tables: List<BackupTable> =
    listOf(
      // ---- The original four (format version 1) ----
      BackupTable(FinancialAccountEntity::class.java, "financial_accounts", BackupCoverage.REQUIRED),
      BackupTable(FinancialTransactionEntity::class.java, "financial_transactions", BackupCoverage.REQUIRED),
      BackupTable(CategoryEntity::class.java, "categories", BackupCoverage.REQUIRED),
      BackupTable(RecurringTransactionEntity::class.java, "recurring_transactions", BackupCoverage.REQUIRED),

      // ---- Added in format version 2: the user's own financial records ----
      BackupTable(BudgetEntity::class.java, "budgets", BackupCoverage.REQUIRED),
      BackupTable(BudgetPeriodEntity::class.java, "budget_periods", BackupCoverage.REQUIRED),
      BackupTable(CreditCardEntity::class.java, "credit_cards", BackupCoverage.REQUIRED),
      BackupTable(SavingsGoalEntity::class.java, "savings_goals", BackupCoverage.REQUIRED),
      BackupTable(SavingsContributionEntity::class.java, "savings_contributions", BackupCoverage.REQUIRED),
      BackupTable(LoanEntity::class.java, "loans", BackupCoverage.REQUIRED),
      BackupTable(LoanPaymentEntity::class.java, "loan_payments", BackupCoverage.REQUIRED),
      BackupTable(InvestmentHoldingEntity::class.java, "investment_holdings", BackupCoverage.REQUIRED),
      BackupTable(InvestmentTransactionEntity::class.java, "investment_transactions", BackupCoverage.REQUIRED),
      BackupTable(NetWorthSnapshotEntity::class.java, "net_worth_snapshots", BackupCoverage.REQUIRED),
      BackupTable(ShoppingListEntity::class.java, "shopping_lists", BackupCoverage.REQUIRED),
      BackupTable(ShoppingItemEntity::class.java, "shopping_items", BackupCoverage.REQUIRED),
      BackupTable(ShoppingStorePriceEntity::class.java, "shopping_store_prices", BackupCoverage.REQUIRED),

      // ---- Added in format version 2: user-authored settings and history, size-limited ----
      BackupTable(
        TransactionDetectionEventEntity::class.java,
        "transaction_detection_events",
        BackupCoverage.OPTIONAL,
        reason =
          "Detected-payment history grows without bound and is not re-creatable, so it is backed " +
            "up, but only the newest ${BackupExporter.MAX_DETECTION_EVENTS} rows to keep the file " +
            "size sane.",
      ),
      BackupTable(
        AccountMappingRuleEntity::class.java,
        "account_mapping_rules",
        BackupCoverage.OPTIONAL,
        reason =
          "The user's own rules for mapping detected payments to accounts. Small, so it is written " +
            "in full; OPTIONAL only because losing it degrades detection rather than losing money.",
      ),

      // ---- Deliberately excluded ----
      BackupTable(
        InvestmentPriceHistoryEntity::class.java,
        "investment_price_history",
        BackupCoverage.EXCLUDED,
        reason =
          "Market data downloaded from api.mfapi.in, not created by the user. It is re-fetched by " +
            "the price sync worker after a restore, and backing it up would multiply the file size " +
            "for data the user never entered.",
      ),
    )

  /** The tables a restore is required to cover. */
  val covered: List<BackupTable> = tables.filter { it.coverage != BackupCoverage.EXCLUDED }

  /** The tables deliberately left out, with their reasons. */
  val excluded: List<BackupTable> = tables.filter { it.coverage == BackupCoverage.EXCLUDED }

  /** Table names the payload is expected to write. */
  val coveredTableNames: Set<String> = covered.map { it.tableName }.toSet()

  /** Table names deliberately not written. */
  val excludedTableNames: Set<String> = excluded.map { it.tableName }.toSet()

  fun coverageOf(entityClass: Class<*>): BackupCoverage? =
    tables.firstOrNull { it.entityClass == entityClass }?.coverage

  /** Every table name in [present] that this registry says nothing about. Empty means no gap. */
  fun unknownTables(present: Collection<String>): List<String> =
    present.filter { name -> tables.none { it.tableName == name } }.sorted()
}
