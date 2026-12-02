package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One month of net worth: what the user owned minus what they owed.
 *
 * A snapshot is stored rather than computed on demand because the past cannot be recomputed: an
 * account deleted in March would silently rewrite January. Writing the number down when the month
 * closes is the only way the line stays honest.
 *
 * `monthKey` is `yyyy-MM` in the device's own timezone. It is the unique key together with the user,
 * so opening the app twice in one month writes one row, not two.
 */
@Entity(
  tableName = "net_worth_snapshots",
  indices = [
    Index(value = ["userId"]),
    Index(value = ["userId", "monthKey"], unique = true),
  ],
)
@kotlinx.serialization.Serializable
data class NetWorthSnapshotEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val monthKey: String,
  val currencyCode: String,
  val assetsMinor: Long,
  val liabilitiesMinor: Long,
  val createdAt: Long,
) {
  val netWorthMinor: Long
    get() = assetsMinor - liabilitiesMinor
}
