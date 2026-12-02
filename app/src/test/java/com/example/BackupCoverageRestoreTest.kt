package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupCrypto
import com.example.core.backup.BackupExporter
import com.example.core.backup.BackupPayload
import com.example.core.backup.BackupRestorer
import com.example.core.backup.BackupSerializer
import com.example.core.backup.IncompleteLegacyBackupException
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.entity.BudgetEntity
import com.example.data.local.db.entity.CategoryEntity
import com.example.data.local.db.entity.FinancialAccountEntity
import com.example.data.local.db.entity.FinancialTransactionEntity
import com.example.data.local.db.entity.NetWorthSnapshotEntity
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
 * Export and restore across every covered table.
 *
 * The four tests that matter are the failures: a refused legacy file, a duplicate row, another
 * user's data, and a wrong passphrase. A restore that works is invisible; one that half-works costs
 * somebody their history.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupCoverageRestoreTest {

  private lateinit var database: AppDatabase
  private lateinit var exporter: BackupExporter
  private lateinit var restorer: BackupRestorer

  private val passphrase = "ABCD-EFGH-JKLM-NPQR".toCharArray()
  private val uid = "uid_owner"
  private val otherUid = "uid_someone_else"

  @Before
  fun setUp() {
    val context: Context = ApplicationProvider.getApplicationContext()
    database =
      Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    exporter = BackupExporter(database)
    restorer = BackupRestorer(database)
  }

  @After
  fun tearDown() {
    database.close()
  }

  // ---------------------------------------------------------------- fixtures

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

  private fun transaction(id: String = "txn_1", owner: String = uid) =
    FinancialTransactionEntity(
      id = id,
      userId = owner,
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
      confidenceScore = 0f,
      createdAt = 1L,
      updatedAt = 2L,
      normalizedMerchant = "swiggy",
    )

  private fun category(id: String = "cat_1", owner: String = uid) =
    CategoryEntity(
      id = id,
      userId = owner,
      name = "School fees",
      nameKey = "school fees",
      type = "EXPENSE",
      isDefault = false,
      sortOrder = 100,
      createdAt = 1L,
      updatedAt = 2L,
    )

  private fun budget(id: String = "bud_1", owner: String = uid) =
    BudgetEntity(
      id = id,
      userId = owner,
      name = "Groceries",
      category = "Food & Dining",
      amountMinor = 800_000L,
      currencyCode = "INR",
      periodType = "MONTHLY",
      startDate = 1_700_000_000_000L,
      endDate = 1_702_000_000_000L,
      warningThresholdPercent = 80,
      createdAt = 1L,
      updatedAt = 2L,
    )

  private fun snapshot(id: String = "nw_1", owner: String = uid, monthKey: String = "2026-11") =
    NetWorthSnapshotEntity(
      id = id,
      userId = owner,
      monthKey = monthKey,
      currencyCode = "INR",
      assetsMinor = 5_000_000L,
      liabilitiesMinor = 1_000_000L,
      createdAt = 1L,
    )

  private fun envelope(payload: BackupPayload, pass: CharArray = passphrase): ByteArray =
    BackupCrypto.encrypt(pass, BackupSerializer.encode(payload))

  private suspend fun seedOneOfEverything() {
    database.financialAccountDao().insertAccount(account("acc_1"))
    database.categoryDao().insert(category())
    database.financialTransactionDao().insertTransaction(transaction())
    database.budgetDao().insertBudget(budget())
    database.netWorthSnapshotDao().insert(snapshot())
  }

  // ---------------------------------------------------------------- export

  @Test
  fun `the export is format 2 and carries every table the user filled in`() = runTest {
    seedOneOfEverything()

    val payload = exporter.export(uid, nowMillis = 42L)

    assertEquals(BackupPayload.CURRENT_VERSION, payload.version)
    assertEquals(2, payload.version)
    assertEquals(42L, payload.exportedAtMillis)
    assertEquals(1, payload.accounts.size)
    assertEquals(1, payload.transactions.size)
    assertEquals(1, payload.categories.size)
    assertEquals(1, payload.budgets.size)
    assertEquals(1, payload.netWorthSnapshots.size)
  }

  @Test
  fun `every exported row belongs to the requested user`() = runTest {
    seedOneOfEverything()
    // The same tables, filled by somebody else.
    database.financialAccountDao().insertAccount(account("acc_other", owner = otherUid))
    database.categoryDao().insert(category("cat_other", owner = otherUid))
    database.budgetDao().insertBudget(budget("bud_other", owner = otherUid))
    database.netWorthSnapshotDao().insert(snapshot("nw_other", owner = otherUid, monthKey = "2026-10"))

    val payload = exporter.export(uid)

    assertTrue(payload.accounts.all { it.userId == uid })
    assertTrue(payload.categories.all { it.userId == uid })
    assertTrue(payload.budgets.all { it.userId == uid })
    assertTrue(payload.netWorthSnapshots.all { it.userId == uid })
    assertEquals("the other user's account must not be in this file", 1, payload.accounts.size)
    assertEquals(1, payload.budgets.size)
  }

  @Test
  fun `the export never carries more detection history than the policy allows`() = runTest {
    val payload = exporter.export(uid)
    assertTrue(payload.detectionEvents.size <= BackupExporter.MAX_DETECTION_EVENTS)
    assertEquals(5_000, BackupExporter.MAX_DETECTION_EVENTS)
  }

  // ---------------------------------------------------------------- restore

  @Test
  fun `a full round trip restores every seeded table and rewrites the owner`() = runTest {
    seedOneOfEverything()
    val payload = exporter.export(uid)
    val file = envelope(payload)

    // Change the database after the export: the restore must replace, not merge.
    database.financialAccountDao().insertAccount(account("acc_added_later"))
    database.budgetDao().insertBudget(budget("bud_added_later"))

    val result = restorer.restore(uid, file, passphrase)
    assertTrue("restore should succeed: ${result.exceptionOrNull()}", result.isSuccess)

    val summary = result.getOrThrow()
    assertEquals(1, summary.accounts)
    assertEquals(1, summary.budgets)
    assertEquals(1, summary.transactions)

    val accounts = database.financialAccountDao().getAllAccounts(uid).first()
    assertEquals("the row added after the export must be gone", 1, accounts.size)
    assertEquals("acc_1", accounts.single().id)
    assertEquals(uid, accounts.single().userId)

    val budgets = database.budgetDao().getAllBudgets(uid).first()
    assertEquals(1, budgets.size)
    assertEquals(uid, budgets.single().userId)

    val snapshots = database.netWorthSnapshotDao().observeAll(uid).first()
    assertEquals(1, snapshots.size)
    assertEquals(uid, snapshots.single().userId)
  }

  @Test
  fun `rows written by another account are rewritten to the signed-in user`() = runTest {
    val payload =
      BackupPayload(
        exportedAtMillis = 1L,
        accounts = listOf(account("acc_foreign", owner = otherUid)),
        categories = listOf(category("cat_foreign", owner = otherUid)),
        budgets = listOf(budget("bud_foreign", owner = otherUid)),
      )

    val result = restorer.restore(uid, envelope(payload), passphrase)
    assertTrue("restore should succeed: ${result.exceptionOrNull()}", result.isSuccess)

    assertEquals(uid, database.financialAccountDao().getAllAccounts(uid).first().single().userId)
    assertEquals(uid, database.categoryDao().observeAll(uid).first().single().userId)
    assertEquals(uid, database.budgetDao().getAllBudgets(uid).first().single().userId)
    assertTrue(
      "nothing may be left under the previous owner",
      database.financialAccountDao().getAllAccounts(otherUid).first().isEmpty(),
    )
  }

  @Test
  fun `a version 1 backup is refused and the database is untouched`() = runTest {
    database.financialAccountDao().insertAccount(account("keep_me"))
    database.budgetDao().insertBudget(budget("keep_budget"))

    // A format-1 file: version 1, and only the four tables that existed then.
    val legacyJson =
      """{"version":1,"exportedAtMillis":1,"accounts":[],"transactions":[],"categories":[],"recurringRules":[]}"""
    val legacyFile = BackupCrypto.encrypt(passphrase, legacyJson.toByteArray())

    val result = restorer.restore(uid, legacyFile, passphrase)

    assertTrue("a format-1 file must be refused", result.isFailure)
    assertTrue(
      "the refusal must say why, not fail as a generic error: ${result.exceptionOrNull()}",
      result.exceptionOrNull() is IncompleteLegacyBackupException,
    )
    assertEquals(
      "the existing account must survive a refused restore",
      1,
      database.financialAccountDao().getAllAccounts(uid).first().size,
    )
    assertEquals(
      "the existing budget must survive a refused restore",
      1,
      database.budgetDao().getAllBudgets(uid).first().size,
    )
  }

  @Test
  fun `a duplicate primary key rolls the whole restore back`() = runTest {
    database.financialAccountDao().insertAccount(account("keep_me"))
    database.budgetDao().insertBudget(budget("keep_budget"))

    // Two budgets with the same id: the second insert aborts, and the transaction must unwind.
    val payload =
      BackupPayload(
        exportedAtMillis = 1L,
        accounts = listOf(account("acc_from_backup")),
        budgets = listOf(budget("bud_same"), budget("bud_same")),
      )

    val result = restorer.restore(uid, envelope(payload), passphrase)

    assertTrue("a failing insert must fail the restore", result.isFailure)
    val accounts = database.financialAccountDao().getAllAccounts(uid).first()
    assertEquals("the account insert must have been rolled back too", 1, accounts.size)
    assertEquals("keep_me", accounts.single().id)
    assertEquals(
      "the pre-existing budget must be intact",
      "keep_budget",
      database.budgetDao().getAllBudgets(uid).first().single().id,
    )
  }

  @Test
  fun `a wrong passphrase leaves the database untouched`() = runTest {
    database.financialAccountDao().insertAccount(account("keep_me"))
    val payload = BackupPayload(exportedAtMillis = 1L, accounts = listOf(account("from_backup")))

    val result = restorer.restore(uid, envelope(payload), "ZZZZ-ZZZZ-ZZZZ-ZZZZ".toCharArray())

    assertTrue(result.isFailure)
    assertEquals("keep_me", database.financialAccountDao().getAllAccounts(uid).first().single().id)
  }

  @Test
  fun `a corrupt file leaves the database untouched`() = runTest {
    database.financialAccountDao().insertAccount(account("keep_me"))

    val result = restorer.restore(uid, "definitely not a backup".toByteArray(), passphrase)

    assertTrue(result.isFailure)
    assertEquals("keep_me", database.financialAccountDao().getAllAccounts(uid).first().single().id)
  }

  @Test
  fun `an empty user id is refused before anything is opened`() = runTest {
    val payload = BackupPayload(exportedAtMillis = 1L)
    val result = restorer.restore("", envelope(payload), passphrase)
    assertTrue(result.isFailure)
  }

  @Test
  fun `a payload with no rows still restores as an empty ledger`() = runTest {
    database.financialAccountDao().insertAccount(account("will_be_replaced"))

    val result = restorer.restore(uid, envelope(BackupPayload(exportedAtMillis = 1L)), passphrase)

    assertTrue("an empty but complete file is a valid restore: ${result.exceptionOrNull()}", result.isSuccess)
    assertEquals(0, result.getOrThrow().totalRows)
    assertTrue(database.financialAccountDao().getAllAccounts(uid).first().isEmpty())
  }
}
