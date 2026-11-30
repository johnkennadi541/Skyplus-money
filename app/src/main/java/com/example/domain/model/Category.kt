package com.example.domain.model

/** A spending or income category owned by one user. */
data class Category(
  val id: String,
  val userId: String,
  val name: String,
  val type: TransactionType,
  val isDefault: Boolean = false,
  val sortOrder: Int = 0,
) {
  /** Lower-cased, trimmed name: the key the database uses to stop duplicates. */
  val nameKey: String
    get() = name.trim().lowercase()
}
