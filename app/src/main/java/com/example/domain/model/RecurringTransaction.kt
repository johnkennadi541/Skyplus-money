package com.example.domain.model

/**
 * A transaction that repeats on a schedule: rent, salary, a subscription.
 *
 * This is the rule, not the money. When the rule falls due the worker posts a normal
 * [FinancialTransaction] dated the day it was due, so the ledger stays the single source of truth
 * and every posted entry can be edited or deleted like any other.
 */
data class RecurringTransaction(
  val id: String,
  val userId: String,
  val accountId: String,
  val type: TransactionType,
  val category: String,
  val merchantOrPayee: String? = null,
  val amountMinor: Long,
  val currencyCode: String,
  val notes: String? = null,
  val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
  /** 1..28 for monthly rules, so a rule can never be scheduled for a day February lacks. */
  val dayOfMonth: Int = 1,
  /** Calendar constant for weekly rules, 1 = Sunday. */
  val dayOfWeek: Int = 1,
  val nextDueMillis: Long,
  val lastPostedMillis: Long? = null,
  val isActive: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
) {
  val money: Money
    get() = Money.fromMinorUnits(amountMinor, currencyCode)
}
