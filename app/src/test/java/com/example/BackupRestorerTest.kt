package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupCrypto
import com.example.core.backup.BackupPayload
import com.example.core.backup.BackupRestorer
import com.example.core.backup.BackupSerializer
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.entity.CategoryEntity
import com.example.data.local.db.entity.FinancialAccountEntity
import com.example.data.local.db.entity.FinancialTransactionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The restore.
 *
 * The tests are about what happens when things go wrong, because that is the only part of a restore
 * a user will ever notice: a good restore is invisible, and a bad one costs them their history.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupRestorerTest {

  private lateinit var context: Context
  private lateinit var database: AppDatabase
  private lateinit var restorer: BackupRestorer

  private val passphrase = "ABCD-EFGH-JKLM-NPQR".toCharArray()
  private val uid = "uid_restore"

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    restorer =
      BackupRestorer(
        database = database,
        accountDao = database.financialAccountDao(),
        transactionDao = database.financialTransactionDao(),
        categoryDao = database.categoryDao(),
        recurringDao = database.recurringTransactionDao(),
      )
  }

  @After
  fun tearDown() {
    database.close()
  }

  private fun account(id: String, owner: String = uid) =
    FinancialAccountEntity(
      id = id,
      userId = owner,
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

  private fun envelope(payload: BackupPayload, pass: CharArray = passphrase): ByteArray =
    BackupCrypto.encrypt(pass, BackupSerializer.encode(payload))

  @Test
  fun `a restore replaces the user's data and rewrites every owner`() = runTest {
    database.financialAccountDao().insertAccount(account("old_account"))

    val payload =
      BackupPayload(
        exportedAtMillis = 1L,
        accounts = listOf(account("new_account", owner = "someone_else")),
        transactions =
          listOf(
            FinancialTransactionEntity(
              id = "txn_1",
              userId = "someone_else",
              accountId = "new_account",
              type = "EXPENSE",
              status = "COMPLETED",
              amountMinor = 50_000L,
              currencyCode = "INR",
              category = "Food & Dining",
              merchantOrPayee = "Swiggy",
              notes = null,
              transactionDate = 1_699_000_000_000L,
              linkedTransferId = null,
              transferDestinationAccountId = null,
              isAutomaticallyDetected = false,
              sourceApplication = null,
              referenceId = null,
              confidenceScore = 0f,
              createdAt = 1L,
              updatedAt = 2L,
              normalizedMerchant = null,
            )
          ),
        categories =
          listOf(
            CategoryEntity(
              id = "c1",
              userId = "someone_else",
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

    val result = restorer.restore(uid, envelope(payload), passphrase)
    assertTrue("restore should succeed: ${result.exceptionOrNull()}", result.isSuccess)
    assertEquals(1, result.getOrThrow().accounts)

    val accounts = database.financialAccountDao().getAccounts(uid).first()
    assertEquals(1, accounts.size)
    assertEquals("new_account", accounts.first().id)
    assertEquals("the row must belong to the signed-in user", uid, accounts.first().userId)
    // The previous account is gone: a restore replaces, it does not merge.
    assertTrue(accounts.none { it.id == "old_account" })

    val categories = database.categoryDao().observeAll(uid).first()
    assertEquals(uid, categories.first().userId)
  }

  @Test
  fun `a wrong passphrase leaves the database untouched`() = runTest {
    database.financialAccountDao().insertAccount(account("keep_me"))
    val payload = BackupPayload(exportedAtMillis = 1L, accounts = listOf(account("from_backup")))

    val result = restorer.restore(uid, envelope(payload), "ZZZZ-ZZZZ-ZZZZ-ZZZZ".toCharArray())

    assertTrue("a wrong passphrase must fail", result.isFailure)
    val accounts = database.financialAccountDao().getAccounts(uid).first()
    assertEquals("the existing account must survive", 1, accounts.size)
    assertEquals("keep_me", accounts.first().id)
  }

  @Test
  fun `a file that is not a backup leaves the database untouched`() = runTest {
    database.financialAccountDao().insertAccount(account("keep_me"))

    val result = restorer.restore(uid, "definitely not a backup".toByteArray(), passphrase)

    assertTrue(result.isFailure)
    val accounts = database.financialAccountDao().getAccounts(uid).first()
    assertEquals(1, accounts.size)
    assertEquals("keep_me", accounts.first().id)
  }

  @Test
  fun `an empty user id is refused before anything is opened`() = runTest {
    val payload = BackupPayload(exportedAtMillis = 1L)
    val result = restorer.restore("", envelope(payload), passphrase)
    assertTrue(result.isFailure)
  }
}
