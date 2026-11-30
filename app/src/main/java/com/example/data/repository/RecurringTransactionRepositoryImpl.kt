package com.example.data.repository

import com.example.data.local.db.dao.RecurringTransactionDao
import com.example.data.local.db.entity.RecurringTransactionEntity
import com.example.domain.model.RecurrenceFrequency
import com.example.domain.model.RecurringTransaction
import com.example.domain.model.TransactionType
import com.example.domain.repository.RecurringTransactionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed implementation of [RecurringTransactionRepository].
 *
 * The entity stores the type and the frequency as their enum names so the schema stays readable in
 * a database dump. Mapping is done here, in one place, so no screen ever handles a raw name.
 */
@Singleton
class RecurringTransactionRepositoryImpl @Inject constructor(
  private val dao: RecurringTransactionDao,
) : RecurringTransactionRepository {

  override fun observeRules(userId: String): Flow<List<RecurringTransaction>> =
    dao.observeAll(userId).map { rules -> rules.map { it.toDomain() } }

  override suspend fun getRule(userId: String, ruleId: String): RecurringTransaction? =
    dao.getById(userId, ruleId)?.toDomain()

  override suspend fun createRule(
    authenticatedUserId: String,
    rule: RecurringTransaction,
  ): Result<RecurringTransaction> =
    runCatching {
        require(rule.userId == authenticatedUserId) { "Rule belongs to another user" }
        require(rule.amountMinor > 0L) { "Amount must be positive" }
        require(rule.dayOfMonth in 1..28) { "Day of month must be between 1 and 28" }
        val now = System.currentTimeMillis()
        val entity = rule.copy(createdAt = now, updatedAt = now).toEntity()
        dao.upsert(entity)
        entity.toDomain()
      }

  override suspend fun updateRule(
    authenticatedUserId: String,
    rule: RecurringTransaction,
  ): Result<Unit> =
    runCatching {
      require(rule.userId == authenticatedUserId) { "Rule belongs to another user" }
      require(rule.amountMinor > 0L) { "Amount must be positive" }
      dao.update(rule.copy(updatedAt = System.currentTimeMillis()).toEntity())
    }

  override suspend fun setActive(
    authenticatedUserId: String,
    ruleId: String,
    active: Boolean,
  ): Result<Unit> =
    runCatching {
      val existing = dao.getById(authenticatedUserId, ruleId) ?: return@runCatching
      dao.update(existing.copy(isActive = active, updatedAt = System.currentTimeMillis()))
    }

  override suspend fun deleteRule(authenticatedUserId: String, ruleId: String): Result<Unit> =
    runCatching { dao.delete(authenticatedUserId, ruleId) }

  private fun RecurringTransactionEntity.toDomain(): RecurringTransaction =
    RecurringTransaction(
      id = id,
      userId = userId,
      accountId = accountId,
      type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
      category = category,
      merchantOrPayee = merchantOrPayee,
      amountMinor = amountMinor,
      currencyCode = currencyCode,
      notes = notes,
      frequency =
        runCatching { RecurrenceFrequency.valueOf(frequency) }
          .getOrDefault(RecurrenceFrequency.MONTHLY),
      dayOfMonth = dayOfMonth,
      dayOfWeek = dayOfWeek,
      nextDueMillis = nextDueMillis,
      lastPostedMillis = lastPostedMillis,
      isActive = isActive,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )

  private fun RecurringTransaction.toEntity(): RecurringTransactionEntity =
    RecurringTransactionEntity(
      id = id,
      userId = userId,
      accountId = accountId,
      type = type.name,
      category = category,
      merchantOrPayee = merchantOrPayee,
      amountMinor = amountMinor,
      currencyCode = currencyCode,
      notes = notes,
      frequency = frequency.name,
      dayOfMonth = dayOfMonth,
      dayOfWeek = dayOfWeek,
      nextDueMillis = nextDueMillis,
      lastPostedMillis = lastPostedMillis,
      isActive = isActive,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )
}
