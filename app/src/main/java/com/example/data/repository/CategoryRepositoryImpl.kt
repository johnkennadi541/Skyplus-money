package com.example.data.repository

import com.example.data.local.db.dao.CategoryDao
import com.example.data.local.db.entity.CategoryEntity
import com.example.domain.model.Category
import com.example.domain.model.TransactionCategories
import com.example.domain.model.TransactionType
import com.example.domain.repository.CategoryRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed categories with the defaults seeded once per user.
 *
 * The seed comes from [TransactionCategories], which is the same list the app showed before this
 * table existed. That is deliberate: a user who upgrades must not find their categories changed or
 * doubled, and the only way to be sure is to seed from the list they were already seeing.
 */
@Singleton
class CategoryRepositoryImpl @Inject constructor(
  private val dao: CategoryDao,
) : CategoryRepository {

  override fun observeCategories(userId: String): Flow<List<Category>> =
    dao.observeAll(userId).map { rows -> rows.map { it.toDomain() } }

  override fun observeByType(userId: String, type: TransactionType): Flow<List<Category>> =
    dao.observeByType(userId, type.name).map { rows -> rows.map { it.toDomain() } }

  override suspend fun ensureDefaults(authenticatedUserId: String): Result<Unit> =
    runCatching {
      if (dao.countForUser(authenticatedUserId) > 0) return@runCatching
      val now = System.currentTimeMillis()
      val seeds =
        buildList {
          TransactionCategories.INCOME_CATEGORIES.forEachIndexed { index, name ->
            add(seed(authenticatedUserId, name, TransactionType.INCOME, index, now))
          }
          TransactionCategories.EXPENSE_CATEGORIES.forEachIndexed { index, name ->
            add(seed(authenticatedUserId, name, TransactionType.EXPENSE, index, now))
          }
        }
      // IGNORE on conflict, so two screens racing to seed cannot fail or duplicate.
      dao.insertAll(seeds)
    }

  override suspend fun addCategory(
    authenticatedUserId: String,
    name: String,
    type: TransactionType,
  ): Result<Category> =
    runCatching {
      val trimmed = name.trim()
      require(trimmed.isNotEmpty()) { "Enter a category name" }
      require(trimmed.length <= 40) { "Category names are limited to 40 characters" }
      val now = System.currentTimeMillis()
      val entity =
        CategoryEntity(
          id = UUID.randomUUID().toString(),
          userId = authenticatedUserId,
          name = trimmed,
          nameKey = trimmed.lowercase(),
          type = type.name,
          isDefault = false,
          sortOrder = dao.countForUser(authenticatedUserId) + 100,
          createdAt = now,
          updatedAt = now,
        )
      dao.insert(entity)
      entity.toDomain()
    }

  override suspend fun renameCategory(
    authenticatedUserId: String,
    categoryId: String,
    name: String,
  ): Result<Unit> =
    runCatching {
      val trimmed = name.trim()
      require(trimmed.isNotEmpty()) { "Enter a category name" }
      val existing = dao.getById(authenticatedUserId, categoryId) ?: return@runCatching
      dao.update(
        existing.copy(
          name = trimmed,
          nameKey = trimmed.lowercase(),
          updatedAt = System.currentTimeMillis(),
        )
      )
    }

  override suspend fun deleteCategory(
    authenticatedUserId: String,
    categoryId: String,
  ): Result<Unit> = runCatching { dao.delete(authenticatedUserId, categoryId) }

  private fun seed(
    userId: String,
    name: String,
    type: TransactionType,
    index: Int,
    now: Long,
  ): CategoryEntity =
    CategoryEntity(
      id = UUID.randomUUID().toString(),
      userId = userId,
      name = name,
      nameKey = name.lowercase(),
      type = type.name,
      isDefault = true,
      sortOrder = index,
      createdAt = now,
      updatedAt = now,
    )

  private fun CategoryEntity.toDomain(): Category =
    Category(
      id = id,
      userId = userId,
      name = name,
      type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
      isDefault = isDefault,
      sortOrder = sortOrder,
    )
}
