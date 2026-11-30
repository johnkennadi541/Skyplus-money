package com.example.domain.repository

import com.example.domain.model.Category
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

/**
 * Categories for one user.
 *
 * The defaults live in code and are seeded once per user, so an existing database keeps the
 * categories it already showed and a new user starts with the same list.
 */
interface CategoryRepository {

  fun observeCategories(userId: String): Flow<List<Category>>

  fun observeByType(userId: String, type: TransactionType): Flow<List<Category>>

  /** Seeds the defaults if this user has no categories yet. Safe to call on every open. */
  suspend fun ensureDefaults(authenticatedUserId: String): Result<Unit>

  suspend fun addCategory(
    authenticatedUserId: String,
    name: String,
    type: TransactionType,
  ): Result<Category>

  suspend fun renameCategory(
    authenticatedUserId: String,
    categoryId: String,
    name: String,
  ): Result<Unit>

  suspend fun deleteCategory(authenticatedUserId: String, categoryId: String): Result<Unit>
}
