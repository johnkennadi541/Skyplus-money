package com.example.domain.repository

import com.example.domain.model.RecurringTransaction
import kotlinx.coroutines.flow.Flow

/**
 * Repeating transaction rules.
 *
 * Every read and write is scoped by user id, matching the rest of the repositories.
 */
interface RecurringTransactionRepository {

  fun observeRules(userId: String): Flow<List<RecurringTransaction>>

  suspend fun getRule(userId: String, ruleId: String): RecurringTransaction?

  suspend fun createRule(
    authenticatedUserId: String,
    rule: RecurringTransaction,
  ): Result<RecurringTransaction>

  suspend fun updateRule(
    authenticatedUserId: String,
    rule: RecurringTransaction,
  ): Result<Unit>

  suspend fun setActive(authenticatedUserId: String, ruleId: String, active: Boolean): Result<Unit>

  suspend fun deleteRule(authenticatedUserId: String, ruleId: String): Result<Unit>
}
