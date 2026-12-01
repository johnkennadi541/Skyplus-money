package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A transaction that repeats on a schedule: rent, salary, a subscription.
 *
 * It stores the rule, not the money. When the rule falls due a normal [FinancialTransactionEntity]
 * is created and `lastPostedMillis` moves forward, so the ledger stays the single source of truth
 * and every posted entry can be edited or deleted like any other.
 *
 * `dayOfMonth` is kept in 1..28 so a monthly rule never lands on a date that some months do not
 * have. `dayOfWeek` uses the Calendar constants, 1 = Sunday.
 */
@Entity(
  tableName = "recurring_transactions",
  indices = [
    Index(value = ["userId"]),
    Index(value = ["userId", "nextDueMillis"]),
    Index(value = ["userId", "isActive"]),
  ],
)
@kotlinx.serialization.Serializable
data class RecurringTransactionEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val accountId: String,
  /** TransactionType name: EXPENSE, INCOME, TRANSFER. */
  val type: String,
  val category: String,
  val merchantOrPayee: String?,
  val amountMinor: Long,
  val currencyCode: String,
  val notes: String?,
  /** RecurrenceFrequency name: WEEKLY or MONTHLY. */
  val frequency: String,
  val dayOfMonth: Int,
  val dayOfWeek: Int,
  val nextDueMillis: Long,
  val lastPostedMillis: Long?,
  val isActive: Boolean,
  val createdAt: Long,
  val updatedAt: Long,
)
