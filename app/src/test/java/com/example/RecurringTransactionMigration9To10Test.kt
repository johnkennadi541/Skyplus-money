package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.db.DatabaseMigrations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Proves migration 9 → 10 adds the recurring transaction table without touching anything else.
 *
 * The migration is additive by design: a database that has never seen this version simply gains an
 * empty table, and no existing row can be lost because no existing table is altered.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecurringTransactionMigration9To10Test {

  private lateinit var context: Context
  private lateinit var dbName: String
  private lateinit var helper: SupportSQLiteOpenHelper
  private lateinit var db: SupportSQLiteDatabase

  @Before
  fun setUp() {
    context = RuntimeEnvironment.getApplication()
    dbName = "recurring-migration-9-10-${System.nanoTime()}.db"
    context.deleteDatabase(dbName)

    val configuration =
      SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(
          object : SupportSQLiteOpenHelper.Callback(9) {
            override fun onCreate(database: SupportSQLiteDatabase) {
              // A version 9 database with no recurring table yet.
              database.execSQL("CREATE TABLE IF NOT EXISTS keep_me (id TEXT NOT NULL PRIMARY KEY)")
              database.execSQL("INSERT INTO keep_me (id) VALUES ('existing row')")
            }

            override fun onUpgrade(database: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
              // Not used: the helper is always opened at version 9.
            }
          }
        )
        .build()

    helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
    db = helper.writableDatabase
  }

  @After
  fun tearDown() {
    runCatching { db.close() }
    runCatching { helper.close() }
    context.deleteDatabase(dbName)
  }

  @Test
  fun `migration creates the table and keeps existing data`() {
    DatabaseMigrations.MIGRATION_9_10.migrate(db)

    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='recurring_transactions'")
      .use { cursor -> assertTrue("recurring_transactions table missing", cursor.moveToFirst()) }

    // The table from before the migration is still there, with its row.
    db.query("SELECT id FROM keep_me").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals("existing row", cursor.getString(0))
    }
  }

  @Test
  fun `the new table accepts a complete rule`() {
    DatabaseMigrations.MIGRATION_9_10.migrate(db)

    db.execSQL(
      """
      INSERT INTO recurring_transactions
        (id, userId, accountId, type, category, merchantOrPayee, amountMinor, currencyCode,
         notes, frequency, dayOfMonth, dayOfWeek, nextDueMillis, lastPostedMillis, isActive,
         createdAt, updatedAt)
      VALUES
        ('r1', 'u1', 'a1', 'EXPENSE', 'Housing', 'Landlord', 1800000, 'INR',
         NULL, 'MONTHLY', 5, 1, 1767225600000, NULL, 1, 1767225600000, 1767225600000)
      """.trimIndent()
    )

    db.query("SELECT amountMinor, frequency, dayOfMonth, isActive FROM recurring_transactions")
      .use { cursor ->
        assertTrue(cursor.moveToFirst())
        assertEquals(1800000L, cursor.getLong(0))
        assertEquals("MONTHLY", cursor.getString(1))
        assertEquals(5, cursor.getInt(2))
        assertEquals(1, cursor.getInt(3))
      }
  }

  @Test
  fun `the indexes the queries rely on exist`() {
    DatabaseMigrations.MIGRATION_9_10.migrate(db)

    listOf(
        "index_recurring_transactions_userId",
        "index_recurring_transactions_userId_nextDueMillis",
        "index_recurring_transactions_userId_isActive",
      )
      .forEach { name ->
        db.query("SELECT name FROM sqlite_master WHERE type='index' AND name='$name'").use { cursor ->
          assertTrue("index $name missing", cursor.moveToFirst())
        }
      }
  }

  @Test
  fun `running the migration twice is harmless`() {
    DatabaseMigrations.MIGRATION_9_10.migrate(db)
    DatabaseMigrations.MIGRATION_9_10.migrate(db)

    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='recurring_transactions'")
      .use { cursor -> assertTrue(cursor.moveToFirst()) }
  }
}
