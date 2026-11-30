package com.example.feature.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AuthSessionState
import com.example.domain.model.Category
import com.example.domain.model.TransactionType
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(
  val isLoading: Boolean = true,
  val incomeCategories: List<Category> = emptyList(),
  val expenseCategories: List<Category> = emptyList(),
  val message: String? = null,
  val isErrorMessage: Boolean = false,
)

/**
 * Categories the user can add, rename and remove.
 *
 * The defaults are seeded the first time this screen opens for a user, which is the moment the
 * feature becomes relevant. Seeding is idempotent, so opening the screen twice changes nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoriesViewModel
@Inject
constructor(
  private val authRepository: AuthRepository,
  private val categoryRepository: CategoryRepository,
) : ViewModel() {

  private val feedback = MutableStateFlow<Pair<String, Boolean>?>(null)
  private val currentUid = MutableStateFlow<String?>(null)

  private val userId =
    authRepository.observeAuthSession()
      .mapNotNull { session -> (session as? AuthSessionState.Authenticated)?.user?.uid }
      .onEach { uid ->
        currentUid.value = uid
        // Seed once per user; harmless if it has already happened.
        categoryRepository.ensureDefaults(uid)
      }

  val uiState: StateFlow<CategoriesUiState> =
    userId
      .flatMapLatest { uid ->
        combine(categoryRepository.observeCategories(uid), feedback) { categories, message ->
          CategoriesUiState(
            isLoading = false,
            incomeCategories = categories.filter { it.type == TransactionType.INCOME },
            expenseCategories = categories.filter { it.type == TransactionType.EXPENSE },
            message = message?.first,
            isErrorMessage = message?.second ?: false,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

  fun addCategory(name: String, type: TransactionType) {
    val uid = currentUid.value ?: return
    viewModelScope.launch {
      categoryRepository
        .addCategory(uid, name, type)
        .onSuccess { feedback.value = "\"${it.name}\" added" to false }
        .onFailure { feedback.value = (it.message ?: "Could not add that category") to true }
    }
  }

  fun renameCategory(category: Category, newName: String) {
    val uid = currentUid.value ?: return
    viewModelScope.launch {
      categoryRepository
        .renameCategory(uid, category.id, newName)
        .onSuccess { feedback.value = "Renamed" to false }
        .onFailure { feedback.value = (it.message ?: "Could not rename that category") to true }
    }
  }

  fun deleteCategory(category: Category) {
    val uid = currentUid.value ?: return
    viewModelScope.launch {
      categoryRepository
        .deleteCategory(uid, category.id)
        .onSuccess { feedback.value = "\"${category.name}\" removed" to false }
        .onFailure { feedback.value = (it.message ?: "Could not remove that category") to true }
    }
  }

  fun dismissMessage() {
    feedback.value = null
  }
}
