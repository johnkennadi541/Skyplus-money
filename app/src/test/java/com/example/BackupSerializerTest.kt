package com.example

import com.example.core.backup.BackupPayload
import com.example.core.backup.BackupSerializer
import com.example.core.backup.CorruptBackupException
import com.example.core.backup.UnsupportedBackupVersionException
import com.example.data.local.db.entity.CategoryEntity
import com.example.data.local.db.entity.FinancialAccountEntity
import com.example.data.local.db.entity.FinancialTransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The payload, which is the contract between today's app and whatever version restores the file
 * later. Every field that is dropped here is a field a user loses without being told.
 */
class BackupSerializerTest {

  private fun account(id: String = "acc_1") =
    FinancialAccountEntity(
      id = id,
      userId = "u1",
      name = "HDFC Salary",
      accountType = "BANK",
      currencyCode = "INR",
      initialBalanceMinor = 0L,
      currentBalanceMinor = 125_000L,
      institutionName = "HDFC",
      accountNumberLast4 = "4321",
      colorHex = "#0A2540",
      isActive = true,
      createdAt = 1L,
      updatedAt = 2L,
    )

  private fun transaction(id: String = "txn_1") =
    FinancialTransactionEntity(
      id = id,
      userId = "u1",
      accountId = "acc_1",
      type = "EXPENSE",
      status = "COMPLETED",
      amountMinor = 50_000L,
      currencyCode = "INR",
      category = "Food & Dining",
      merchantOrPayee = "Swiggy",
      notes = "dinner",
      transactionDate = 1_699_000_000_000L,
      linkedTransferId = null,
      transferDestinationAccountId = null,
      isAutomaticallyDetected = false,
      sourceApplication = null,
      referenceId = "UPI123",
      confidenceScore = 0.0,
      createdAt = 1L,
      updatedAt = 2L,
      normalizedMerchant = "swiggy",
    )

  @Test
  fun `a payload round trips without losing a field`() {
    val payload =
      BackupPayload(
        exportedAtMillis = 1_700_000_000_000L,
        accounts = listOf(account()),
        transactions = listOf(transaction()),
        categories =
          listOf(
            CategoryEntity(
              id = "c1",
              userId = "u1",
              name = "School fees",
              nameKey = "school fees",
              type = "EXPENSE",
              isDefault = false,
              sortOrder = 100,
              createdAt = 1L,
              updatedAt = 2L,
            )
          ),
      )

    val restored = BackupSerializer.decode(BackupSerializer.encode(payload))

    assertEquals(payload.exportedAtMillis, restored.exportedAtMillis)
    assertEquals(payload.accounts, restored.accounts)
    assertEquals(payload.transactions, restored.transactions)
    assertEquals(payload.categories, restored.categories)
  }

  @Test
  fun `a file from a newer version is refused, not half read`() {
    val newer =
      """{"version":99,"exportedAtMillis":1,"accounts":[],"transactions":[],"categories":[],"recurringRules":[]}"""
    val failure = runCatching { BackupSerializer.decode(newer.toByteArray()) }.exceptionOrNull()
    assertTrue(
      "expected a version refusal, got $failure",
      failure is UnsupportedBackupVersionException,
    )
  }

  @Test
  fun `bytes that are not a payload are refused`() {
    val failure =
      runCatching { BackupSerializer.decode("not json at all".toByteArray()) }.exceptionOrNull()
    assertTrue("expected a corrupt-file error, got $failure", failure is CorruptBackupException)
  }
}
