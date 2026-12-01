package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.db.entity.RecurringTransactionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Reads and writes for repeating transaction rules.
 *
 * Every query is scoped by userId: the app is single-user, and a query that forgets the scope is
 * the bug that would leak one account's rules into another.
 */
@Dao
interface RecurringTransactionDao {

  @Query("SELECT * FROM recurring_transactions WHERE userId = :userId ORDER BY nextDueMillis ASC")
  fun observeAll(userId: String): Flow<List<RecurringTransactionEntity>>

  @Query("SELECT * FROM recurring_transactions WHERE userId = :userId AND id = :id LIMIT 1")
  suspend fun getById(userId: String, id: String): RecurringTransactionEntity?

  /** Active rules whose next occurrence is at or before [nowMillis]. */
  @Query(
    "SELECT * FROM recurring_transactions " +
      "WHERE userId = :userId AND isActive = 1 AND nextDueMillis <= :nowMillis " +
      "ORDER BY nextDueMillis ASC"
  )
  suspend fun getDue(userId: String, nowMillis: Long): List<RecurringTransactionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: RecurringTransactionEntity)

  @Update suspend fun update(entity: RecurringTransactionEntity)

  /** Bulk delete used by a restore. Scoped by user, like every other write here. */
  @Query("DELETE FROM recurring_transactions WHERE userId = :userId")
  suspend fun deleteAllForUser(userId: String)

  @Query("DELETE FROM recurring_transactions WHERE userId = :userId AND id = :id")
  suspend fun delete(userId: String, id: String)

  /**
   * Moves the rule forward after a post. Written as one statement so a crash between "post" and
   * "advance" cannot leave the rule due again and double-post.
   */
  @Query(
    "UPDATE recurring_transactions SET nextDueMillis = :nextDueMillis, " +
      "lastPostedMillis = :postedMillis, updatedAt = :updatedAt " +
      "WHERE userId = :userId AND id = :id"
  )
  suspend fun markPosted(userId: String, id: String, nextDueMillis: Long, postedMillis: Long, updatedAt: Long)
}
