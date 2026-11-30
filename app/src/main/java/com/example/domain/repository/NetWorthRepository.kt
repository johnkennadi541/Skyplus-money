package com.example.domain.repository

import com.example.domain.model.NetWorthSnapshot
import kotlinx.coroutines.flow.Flow

/** Monthly net worth snapshots. */
interface NetWorthRepository {

  fun observeSnapshots(userId: String): Flow<List<NetWorthSnapshot>>

  /**
   * Writes this month's snapshot if it has not been written yet.
   *
   * Idempotent by design: opening the app five times in one month must leave one row, and the row
   * must keep the first number written, because a snapshot that changes is not a snapshot.
   */
  suspend fun recordIfAbsent(
    authenticatedUserId: String,
    monthKey: String,
    currencyCode: String,
    assetsMinor: Long,
    liabilitiesMinor: Long,
  ): Result<Boolean>
}
