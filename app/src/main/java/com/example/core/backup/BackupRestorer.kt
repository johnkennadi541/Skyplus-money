package com.example.core.backup

import androidx.room.withTransaction
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.dao.CategoryDao
import com.example.data.local.db.dao.FinancialAccountDao
import com.example.data.local.db.dao.FinancialTransactionDao
import com.example.data.local.db.dao.RecurringTransactionDao
import javax.inject.Inject
import javax.inject.Singleton

/** What a restore actually did, so the screen can say something true instead of "done". */
data class RestoreSummary(
  val accounts: Int,
  val transactions: Int,
  val categories: Int,
  val recurringRules: Int,
) {
  val totalRows: Int
    get() = accounts + transactions + categories + recurringRules
}

/**
 * Puts a backup file back into the database.
 *
 * Three rules, and they are the whole design:
 *
 * 1. **Everything is opened before anything is written.** The file is decrypted and decoded in
 *    memory first. A bad passphrase or a corrupt file therefore fails while the database is still
 *    untouched — the worst outcome for a restore is not "it failed", it is "it half-succeeded".
 * 2. **The write is one transaction.** Delete and insert happen together, so a failure at row 4,000
 *    leaves the previous data exactly as it was.
 * 3. **Every row is rewritten to the signed-in user.** A backup from another account must never
 *    bring its owner's id with it, or the restore would hand one person's ledger to another.
 *
 * The restore replaces the signed-in user's data; it does not merge. Merging two ledgers by id is a
 * question with no safe default, and "replace" is the answer a user expects from "restore".
 */
@Singleton
class BackupRestorer
@Inject
constructor(
  private val database: AppDatabase,
  private val accountDao: FinancialAccountDao,
  private val transactionDao: FinancialTransactionDao,
  private val categoryDao: CategoryDao,
  private val recurringDao: RecurringTransactionDao,
) {

  suspend fun restore(
    authenticatedUserId: String,
    envelope: ByteArray,
    passphrase: CharArray,
  ): Result<RestoreSummary> = runCatching {
    require(authenticatedUserId.isNotBlank()) { "Authenticated user ID is required" }

    // Opened before the transaction on purpose: see rule 1.
    val plaintext = BackupCrypto.decrypt(passphrase, envelope)
    val payload = BackupSerializer.decode(plaintext)

    database.withTransaction {
      transactionDao.deleteAllForUser(authenticatedUserId)
      accountDao.deleteAllForUser(authenticatedUserId)
      recurringDao.deleteAllForUser(authenticatedUserId)
      categoryDao.deleteAllForUser(authenticatedUserId)

      payload.accounts.forEach { accountDao.insertAccount(it.copy(userId = authenticatedUserId)) }
      payload.transactions.forEach {
        transactionDao.insertTransaction(it.copy(userId = authenticatedUserId))
      }
      payload.categories.forEach { categoryDao.insert(it.copy(userId = authenticatedUserId)) }
      payload.recurringRules.forEach { recurringDao.upsert(it.copy(userId = authenticatedUserId)) }
    }

    RestoreSummary(
      accounts = payload.accounts.size,
      transactions = payload.transactions.size,
      categories = payload.categories.size,
      recurringRules = payload.recurringRules.size,
    )
  }
}
