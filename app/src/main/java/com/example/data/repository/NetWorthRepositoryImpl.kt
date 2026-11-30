package com.example.data.repository

import com.example.data.local.db.dao.NetWorthSnapshotDao
import com.example.data.local.db.entity.NetWorthSnapshotEntity
import com.example.domain.model.NetWorthSnapshot
import com.example.domain.repository.NetWorthRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class NetWorthRepositoryImpl @Inject constructor(private val dao: NetWorthSnapshotDao) :
  NetWorthRepository {

  override fun observeSnapshots(userId: String): Flow<List<NetWorthSnapshot>> =
    dao.observeAll(userId).map { rows -> rows.map { it.toDomain() } }

  override suspend fun recordIfAbsent(
    authenticatedUserId: String,
    monthKey: String,
    currencyCode: String,
    assetsMinor: Long,
    liabilitiesMinor: Long,
  ): Result<Boolean> =
    runCatching {
      require(authenticatedUserId.isNotBlank()) { "Authenticated user ID is required" }
      require(monthKey.matches(Regex("\\d{4}-\\d{2}"))) { "Month key must be yyyy-MM" }
      val inserted =
        dao.insert(
          NetWorthSnapshotEntity(
            id = UUID.randomUUID().toString(),
            userId = authenticatedUserId,
            monthKey = monthKey,
            currencyCode = currencyCode,
            assetsMinor = assetsMinor,
            liabilitiesMinor = liabilitiesMinor,
            createdAt = System.currentTimeMillis(),
          )
        )
      // IGNORE returns -1 when the unique index refused the row: this month already has one.
      inserted != -1L
    }

  private fun NetWorthSnapshotEntity.toDomain(): NetWorthSnapshot =
    NetWorthSnapshot(
      monthKey = monthKey,
      currencyCode = currencyCode,
      assetsMinor = assetsMinor,
      liabilitiesMinor = liabilitiesMinor,
    )
}
