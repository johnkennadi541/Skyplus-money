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
 * Proves migration 10 to 11 adds the categories table without touching anything else, and that the
 * unique index really does stop the same category being added twice in one type.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CategoryMigration10To11Test {

  private lateinit var context: Context
  private lateinit var dbName: String
  private lateinit var helper: SupportSQLiteOpenHelper
  private lateinit var db: SupportSQLiteDatabase

  @Before
  fun setUp() {
    context = RuntimeEnvironment.getApplication()
    dbName = "category-migration-10-11-${System.nanoTime()}.db"
    context.deleteDatabase(dbName)

    val configuration =
      SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(
          object : SupportSQLiteOpenHelper.Callback(10) {
            override fun onCreate(database: SupportSQLiteDatabase) {
              database.execSQL("CREATE TABLE IF NOT EXISTS keep_me (id TEXT NOT NULL PRIMARY KEY)")
              database.execSQL("INSERT INTO keep_me (id) VALUES ('existing row')")
            }

            override fun onUpgrade(database: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
              // Not used: the helper is always opened at version 10.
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

  private fun insertCategory(id: String, name: String, type: String) {
    db.execSQL(
      """
      INSERT INTO categories (id, userId, name, nameKey, type, isDefault, sortOrder, createdAt, updatedAt)
      VALUES ('$id', 'u1', '$name', '${name.lowercase()}', '$type', 0, 0, 1, 1)
      """.trimIndent()
    )
  }

  @Test
  fun `migration creates the table and keeps existing data`() {
    DatabaseMigrations.MIGRATION_10_11.migrate(db)

    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='categories'").use { cursor ->
      assertTrue("categories table missing", cursor.moveToFirst())
    }
    db.query("SELECT id FROM keep_me").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals("existing row", cursor.getString(0))
    }
  }

  @Test
  fun `a category can be written after the migration`() {
    DatabaseMigrations.MIGRATION_10_11.migrate(db)
    insertCategory("c1", "School fees", "EXPENSE")

    db.query("SELECT name, type, isDefault FROM categories WHERE id = 'c1'").use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertEquals("School fees", cursor.getString(0))
      assertEquals("EXPENSE", cursor.getString(1))
      assertEquals(0, cursor.getInt(2))
    }
  }

  @Test
  fun `the same category name cannot be added twice within one type`() {
    DatabaseMigrations.MIGRATION_10_11.migrate(db)
    insertCategory("c1", "School fees", "EXPENSE")

    val duplicate =
      runCatching { insertCategory("c2", "school fees", "EXPENSE") }
    assertTrue("expected the unique index to refuse a duplicate", duplicate.isFailure)

    // The same name in the other type is allowed.
    insertCategory("c3", "School fees", "INCOME")
    db.query("SELECT COUNT(*) FROM categories").use { cursor ->
      cursor.moveToFirst()
      assertEquals(2, cursor.getInt(0))
    }
  }

  @Test
  fun `the migration is idempotent`() {
    DatabaseMigrations.MIGRATION_10_11.migrate(db)
    DatabaseMigrations.MIGRATION_10_11.migrate(db)

    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='categories'").use { cursor ->
      assertTrue(cursor.moveToFirst())
    }
  }
}
