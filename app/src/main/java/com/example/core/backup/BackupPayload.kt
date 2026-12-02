package com.example.core.backup

import com.example.data.local.db.entity.AccountMappingRuleEntity
import com.example.data.local.db.entity.BudgetEntity
import com.example.data.local.db.entity.BudgetPeriodEntity
import com.example.data.local.db.entity.CategoryEntity
import com.example.data.local.db.entity.CreditCardEntity
import com.example.data.local.db.entity.FinancialAccountEntity
import com.example.data.local.db.entity.FinancialTransactionEntity
import com.example.data.local.db.entity.InvestmentHoldingEntity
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What a backup file contains.
 *
 * The payload holds the Room entities themselves rather than a parallel set of DTOs. That is
 * deliberate: a hand-written copy of twenty fields is a copy that drifts the first time a column is
 * added, and a backup that silently drops a column is worse than no backup.
 *
 * [version] is the contract. A file written by a newer version is refused rather than half-read,
 * because a partial restore of a financial ledger is not a degraded experience — it is a wrong one.
 *
 * ## Version 2 — full coverage
 *
 * Version 1 carried four tables: accounts, transactions, categories and recurring rules. Every other
 * table — budgets, loans, credit cards, savings goals and their contributions, investments, net
 * worth history, the shopping lists, detection events and mapping rules — was silently absent, so a
 * "successful" restore quietly returned a user to a quarter of their ledger.
 *
 * Version 2 carries all nineteen user-owned tables. The twentieth table,
 * `investment_price_history`, is deliberately excluded: it is market data re-downloaded from
 * api.mfapi.in, not something the user created, and including it would multiply the file size for
 * no recoverable value. [BackupTableRegistry] is the single list that records that decision.
 *
 * ## Why the lists are not nullable
 *
 * A nullable list would let a decoder tell "this file predates the table" apart from "the table was
 * empty". It buys nothing here, because the restorer refuses anything that is not exactly
 * [CURRENT_VERSION] before it touches the database. A version 1 file is therefore never interpreted
 * at all — it is rejected whole, with [IncompleteLegacyBackupException], and the database is left
 * exactly as it was. That is the rule the brief asks for, and it is enforced in one place.
 */
@Serializable
data class BackupPayload(
  val version: Int = CURRENT_VERSION,
  val exportedAtMillis: Long,
  val accounts: List<FinancialAccountEntity> = emptyList(),
  val transactions: List<FinancialTransactionEntity> = emptyList(),
  val categories: List<CategoryEntity> = emptyList(),
  val recurringRules: List<RecurringTransactionEntity> = emptyList(),
  val budgets: List<BudgetEntity> = emptyList(),
  val budgetPeriods: List<BudgetPeriodEntity> = emptyList(),
  val creditCards: List<CreditCardEntity> = emptyList(),
  val savingsGoals: List<SavingsGoalEntity> = emptyList(),
  val savingsContributions: List<SavingsContributionEntity> = emptyList(),
  val loans: List<LoanEntity> = emptyList(),
  val loanPayments: List<LoanPaymentEntity> = emptyList(),
  val investmentHoldings: List<InvestmentHoldingEntity> = emptyList(),
  val investmentTransactions: List<InvestmentTransactionEntity> = emptyList(),
  val netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
  val shoppingLists: List<ShoppingListEntity> = emptyList(),
  val shoppingItems: List<ShoppingItemEntity> = emptyList(),
  val shoppingStorePrices: List<ShoppingStorePriceEntity> = emptyList(),
  val detectionEvents: List<TransactionDetectionEventEntity> = emptyList(),
  val mappingRules: List<AccountMappingRuleEntity> = emptyList(),
) {

  /** How many rows this file claims to hold, across every covered table. */
  val totalRows: Int
    get() =
      accounts.size +
        transactions.size +
        categories.size +
        recurringRules.size +
        budgets.size +
        budgetPeriods.size +
        creditCards.size +
        savingsGoals.size +
        savingsContributions.size +
        loans.size +
        loanPayments.size +
        investmentHoldings.size +
        investmentTransactions.size +
        netWorthSnapshots.size +
        shoppingLists.size +
        shoppingItems.size +
        shoppingStorePrices.size +
        detectionEvents.size +
        mappingRules.size

  companion object {
    /** The format this build writes and is willing to restore. */
    const val CURRENT_VERSION = 2

    /**
     * The last version that did not cover every table. Files carrying this version are refused by
     * [BackupRestorer] rather than restored partially.
     */
    const val INCOMPLETE_LEGACY_VERSION = 1
  }
}

/**
 * Turns a payload into the bytes that go inside an encrypted backup, and back.
 *
 * The JSON is not encrypted here — [BackupCrypto] does that — so these bytes must never be written
 * to disk on their own. Keeping the two apart is what lets the crypto be tested without a database
 * and the serialization be tested without a passphrase.
 */
object BackupSerializer {

  private val json =
    Json {
      encodeDefaults = true
      ignoreUnknownKeys = false
      prettyPrint = false
    }

  fun encode(payload: BackupPayload): ByteArray =
    json.encodeToString(BackupPayload.serializer(), payload).toByteArray(Charsets.UTF_8)

  /**
   * @throws CorruptBackupException when the bytes are not a payload this app wrote.
   * @throws UnsupportedBackupVersionException when the file is newer than this build understands.
   */
  fun decode(bytes: ByteArray): BackupPayload {
    val payload =
      try {
        json.decodeFromString(BackupPayload.serializer(), bytes.toString(Charsets.UTF_8))
      } catch (error: Exception) {
        throw CorruptBackupException("This backup file could not be read: ${error.message}")
      }
    if (payload.version > BackupPayload.CURRENT_VERSION) {
      throw UnsupportedBackupVersionException(
        "This backup was written by a newer version of SkyPlus Money (format ${payload.version})",
      )
    }
    return payload
  }
}

class UnsupportedBackupVersionException(message: String) : Exception(message)

/**
 * A backup file that was written before every table was covered.
 *
 * Restoring one would mean deleting sixteen tables the file has no rows for, which is not a restore
 * — it is a deletion with a progress bar. The file is therefore refused before the database is
 * opened for writing.
 */
class IncompleteLegacyBackupException(message: String) : Exception(message)
