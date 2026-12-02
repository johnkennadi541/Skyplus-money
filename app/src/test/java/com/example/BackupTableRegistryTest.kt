package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupCoverage
import com.example.core.backup.BackupTableRegistry
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.entity.InvestmentPriceHistoryEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The registry against the schema Room actually created.
 *
 * The point of this test is not that the list is long. It is that the list cannot drift: a phase that
 * adds a twenty-first entity will create a twenty-first table, and this test fails until somebody
 * writes down whether that table belongs in a backup. That is the only mechanism that stops the
 * coverage quietly returning to four tables.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupTableRegistryTest {

  private lateinit var database: AppDatabase

  /** Tables Room itself creates; not user data, so not the registry's business. */
  private val roomInternalTables =
    setOf("android_metadata", "room_master_table", "sqlite_sequence")

  @Before
  fun setUp() {
    val context: Context = ApplicationProvider.getApplicationContext()
    database =
      Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
  }

  @After
  fun tearDown() {
    database.close()
  }

  private fun tablesInSchema(): Set<String> {
    val names = mutableSetOf<String>()
    database.openHelper.readableDatabase
      .query("SELECT name FROM sqlite_master WHERE type = 'table'")
      .use { cursor ->
        while (cursor.moveToNext()) {
          names.add(cursor.getString(0))
        }
      }
    return names - roomInternalTables
  }

  @Test
  fun `every table in the schema is a decision the registry has recorded`() {
    val unknown = BackupTableRegistry.unknownTables(tablesInSchema())
    assertTrue(
      "these tables exist in the database but the backup registry says nothing about them: $unknown",
      unknown.isEmpty(),
    )
  }

  @Test
  fun `every registry table actually exists in the schema`() {
    val schema = tablesInSchema()
    val phantom = BackupTableRegistry.tables.map { it.tableName }.filterNot { it in schema }
    assertTrue("the registry names tables that do not exist: $phantom", phantom.isEmpty())
  }

  @Test
  fun `the database declares twenty entities and the registry accounts for twenty tables`() {
    assertEquals("AppDatabase declares 20 entities", 20, tablesInSchema().size)
    assertEquals("the registry must hold one line per table", 20, BackupTableRegistry.tables.size)
  }

  @Test
  fun `nineteen tables are covered and exactly one is excluded`() {
    assertEquals(19, BackupTableRegistry.covered.size)
    assertEquals(1, BackupTableRegistry.excluded.size)
    assertEquals(
      setOf("investment_price_history"),
      BackupTableRegistry.excludedTableNames,
    )
  }

  @Test
  fun `the excluded table is market data, not a user record`() {
    val excluded = BackupTableRegistry.excluded.single()
    assertEquals(InvestmentPriceHistoryEntity::class.java, excluded.entityClass)
    assertTrue(
      "an exclusion must carry a written reason, otherwise it is an oversight with good manners",
      excluded.reason.isNotBlank(),
    )
  }

  @Test
  fun `the two optional tables are the ones with a size or value trade-off`() {
    val optional =
      BackupTableRegistry.tables
        .filter { it.coverage == BackupCoverage.OPTIONAL }
        .map { it.tableName }
        .toSet()
    assertEquals(setOf("transaction_detection_events", "account_mapping_rules"), optional)
    assertTrue(
      "every OPTIONAL entry must explain itself",
      BackupTableRegistry.tables
        .filter { it.coverage == BackupCoverage.OPTIONAL }
        .all { it.reason.isNotBlank() },
    )
  }

  @Test
  fun `the four tables a version 1 file carried are still required`() {
    val required = BackupTableRegistry.tables
      .filter { it.coverage == BackupCoverage.REQUIRED }
      .map { it.tableName }
      .toSet()
    listOf("financial_accounts", "financial_transactions", "categories", "recurring_transactions")
      .forEach { table ->
        assertTrue("$table was in format 1 and must never be dropped", table in required)
      }
  }
}
