package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.db.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * Categories, scoped by user.
 *
 * `countForUser` exists for one reason: the repository seeds the defaults only when a user has no
 * rows at all, so opening the app twice never duplicates them.
 */
@Dao
interface CategoryDao {

  @Query("SELECT * FROM categories WHERE userId = :userId ORDER BY type ASC, sortOrder ASC, name ASC")
  fun observeAll(userId: String): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM categories WHERE userId = :userId AND type = :type ORDER BY sortOrder ASC, name ASC")
  fun observeByType(userId: String, type: String): Flow<List<CategoryEntity>>

  @Query("SELECT COUNT(*) FROM categories WHERE userId = :userId")
  suspend fun countForUser(userId: String): Int

  @Query("SELECT * FROM categories WHERE userId = :userId AND id = :id LIMIT 1")
  suspend fun getById(userId: String, id: String): CategoryEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAll(entities: List<CategoryEntity>): List<Long>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(entity: CategoryEntity)

  @Update suspend fun update(entity: CategoryEntity)

  /** Bulk delete used by a restore. Scoped by user, like every other write here. */
  @Query("DELETE FROM categories WHERE userId = :userId")
  suspend fun deleteAllForUser(userId: String)

  @Query("DELETE FROM categories WHERE userId = :userId AND id = :id")
  suspend fun delete(userId: String, id: String)
}
