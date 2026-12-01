package com.example.core.backup

import com.example.data.local.db.entity.CategoryEntity
import com.example.data.local.db.entity.FinancialAccountEntity
import com.example.data.local.db.entity.FinancialTransactionEntity
import com.example.data.local.db.entity.RecurringTransactionEntity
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
 * Tables not yet in this payload: budgets, loans, credit cards, savings goals, investments and
 * detection settings. They are listed here so the gap is visible in the code rather than discovered
 * during a restore.
 */
@Serializable
data class BackupPayload(
  val version: Int = CURRENT_VERSION,
  val exportedAtMillis: Long,
  val accounts: List<FinancialAccountEntity> = emptyList(),
  val transactions: List<FinancialTransactionEntity> = emptyList(),
  val categories: List<CategoryEntity> = emptyList(),
  val recurringRules: List<RecurringTransactionEntity> = emptyList(),
) {
  companion object {
    const val CURRENT_VERSION = 1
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
