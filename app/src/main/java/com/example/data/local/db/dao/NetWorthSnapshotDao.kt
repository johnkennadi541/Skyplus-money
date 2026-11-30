package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.NetWorthSnapshotEntity
import kotlinx.coroutines.flow.Flow

/** Monthly net worth snapshots, scoped by user. */
@Dao
interface NetWorthSnapshotDao {

  @Query("SELECT * FROM net_worth_snapshots WHERE userId = :userId ORDER BY monthKey ASC")
  fun observeAll(userId: String): Flow<List<NetWorthSnapshotEntity>>

  @Query("SELECT * FROM net_worth_snapshots WHERE userId = :userId ORDER BY monthKey DESC LIMIT 1")
  suspend fun latest(userId: String): NetWorthSnapshotEntity?

  @Query("SELECT * FROM net_worth_snapshots WHERE userId = :userId AND monthKey = :monthKey LIMIT 1")
  suspend fun forMonth(userId: String, monthKey: String): NetWorthSnapshotEntity?

  /** IGNORE, so a second call in the same month cannot overwrite a number already written. */
  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insert(entity: NetWorthSnapshotEntity): Long
}
