package com.example.feature.categories

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.component.OceanCard
import com.example.core.designsystem.motion.skyplusEnter
import androidx.compose.foundation.lazy.itemsIndexed
import com.example.core.designsystem.component.OceanSectionHeader
import com.example.core.designsystem.component.SkyplusInlineMessage
import com.example.core.designsystem.component.SkyplusMessageTone
import com.example.core.designsystem.component.SkyplusPrimaryButton
import com.example.core.designsystem.component.SkyplusSkeletonCard
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.OceanTheme
import com.example.domain.model.Category
import com.example.domain.model.TransactionType

/**
 * Categories the user owns.
 *
 * The defaults arrive from the repository the first time this screen opens, so the list is never
 * empty for an existing user. From here a user can add "School fees", rename "Bills" to something
 * they recognise, or remove a category they will never use.
 */
@Composable
fun CategoriesScreen(
  viewModel: CategoriesViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  var showAdd by remember { mutableStateOf(false) }
  var editing by remember { mutableStateOf<Category?>(null) }
  BackHandler(onBack = onNavigateBack)

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("categories_screen")
        .padding(horizontal = OceanSpacing.md, vertical = OceanSpacing.sm)
        .widthIn(max = 720.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xs),
    ) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.testTag("categories_back_button"),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
      }
      OceanSectionHeader(
        title = "Categories",
        subtitle = "What you see when you record income or an expense.",
        modifier = Modifier.weight(1f),
      )
    }

    state.message?.let { message ->
      SkyplusInlineMessage(
        text = message,
        tone = if (state.isErrorMessage) SkyplusMessageTone.ERROR else SkyplusMessageTone.SUCCESS,
        action = { SkyplusPrimaryButton(text = "Dismiss", onClick = viewModel::dismissMessage) },
      )
      Spacer(modifier = Modifier.height(OceanSpacing.sm))
    }

    if (state.isLoading) {
      SkyplusSkeletonCard()
      SkyplusSkeletonCard()
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("categories_list"),
        verticalArrangement = Arrangement.spacedBy(OceanSpacing.xs),
      ) {
        item {
          SkyplusPrimaryButton(
            text = "Add a category",
            onClick = { showAdd = true },
            modifier = Modifier.testTag("categories_add_button"),
          )
        }
        item {
          Text(
            text = "Expense categories",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = OceanSpacing.sm),
          )
        }
        itemsIndexed(state.expenseCategories, key = { _, c -> c.id }) { index, category ->
          CategoryRow(
            category = category,
            onRename = { editing = category },
            onDelete = { viewModel.deleteCategory(category) },
            modifier = Modifier.skyplusEnter(index),
          )
        }
        item {
          Text(
            text = "Income categories",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = OceanSpacing.sm),
          )
        }
        itemsIndexed(state.incomeCategories, key = { _, c -> c.id }) { index, category ->
          CategoryRow(
            category = category,
            onRename = { editing = category },
            onDelete = { viewModel.deleteCategory(category) },
            modifier = Modifier.skyplusEnter(index),
          )
        }
        item { Spacer(modifier = Modifier.height(OceanSpacing.lg)) }
      }
    }
  }

  if (showAdd) {
    CategoryNameDialog(
      title = "New category",
      initialName = "",
      confirmLabel = "Add",
      onDismiss = { showAdd = false },
      onConfirm = { name, type ->
        viewModel.addCategory(name, type)
        showAdd = false
      },
    )
  }

  editing?.let { category ->
    CategoryNameDialog(
      title = "Rename category",
      initialName = category.name,
      confirmLabel = "Rename",
      fixedType = category.type,
      onDismiss = { editing = null },
      onConfirm = { name, _ ->
        viewModel.renameCategory(category, name)
        editing = null
      },
    )
  }
}

@Composable
private fun CategoryRow(
  category: Category,
  onRename: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OceanCard(modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = category.name,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (category.isDefault) "Default" else "Yours",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onRename,
        modifier = Modifier.testTag("category_rename_${category.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Edit,
          contentDescription = "Rename",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("category_delete_${category.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Delete,
          contentDescription = "Delete",
          tint = OceanTheme.colors.negative,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun CategoryNameDialog(
  title: String,
  initialName: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String, TransactionType) -> Unit,
  fixedType: TransactionType? = null,
) {
  var name by remember { mutableStateOf(initialName) }
  var type by remember { mutableStateOf(fixedType ?: TransactionType.EXPENSE) }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("category_dialog"),
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(OceanSpacing.xs)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("category_name_field"),
        )
        if (fixedType == null) {
          Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xxs)) {
            if (type == TransactionType.EXPENSE) {
              SkyplusPrimaryButton(text = "Expense", onClick = { type = TransactionType.EXPENSE })
            } else {
              OutlinedButton(onClick = { type = TransactionType.EXPENSE }) { Text("Expense") }
            }
            if (type == TransactionType.INCOME) {
              SkyplusPrimaryButton(text = "Income", onClick = { type = TransactionType.INCOME })
            } else {
              OutlinedButton(onClick = { type = TransactionType.INCOME }) { Text("Income") }
            }
          }
        }
      }
    },
    confirmButton = {
      SkyplusPrimaryButton(
        text = confirmLabel,
        onClick = { onConfirm(name.trim(), type) },
        modifier = Modifier.testTag("category_confirm_button"),
        enabled = name.trim().isNotEmpty(),
      )
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
