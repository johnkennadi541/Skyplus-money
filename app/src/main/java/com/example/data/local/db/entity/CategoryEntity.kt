package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A spending or income category that belongs to one user.
 *
 * The defaults are seeded from [com.example.domain.model.TransactionCategories] the first time a
 * user opens the app after this migration, so an existing database keeps exactly the categories it
 * showed before, and a user can then add "School fees" or rename "Bills".
 *
 * `type` is the TransactionType name, so a category is either an income category or an expense
 * category and never both. `nameKey` is the lower-cased, trimmed name: the unique index on
 * (userId, type, nameKey) is what stops "Food" and "food" becoming two rows.
 */
@Entity(
  tableName = "categories",
  indices = [
    Index(value = ["userId"]),
    Index(value = ["userId", "type", "nameKey"], unique = true),
  ],
)
@kotlinx.serialization.Serializable
data class CategoryEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val name: String,
  val nameKey: String,
  val type: String,
  val isDefault: Boolean,
  val sortOrder: Int,
  val createdAt: Long,
  val updatedAt: Long,
)
