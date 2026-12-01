package com.example.feature.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.backup.BackupPassphraseStore
import com.example.worker.BackupWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BackupUiState(
  val passphrase: String = "",
  val confirmedSaved: Boolean = false,
  val lastBackupText: String? = null,
  val lastBackupSizeText: String? = null,
  val message: String? = null,
)

/**
 * State for the backup screen.
 *
 * The passphrase is shown here and nowhere else. It is the only copy that can leave the phone, so
 * this screen exists mainly to make sure the user has seen it and written it down — the rest is a
 * timestamp and a button.
 */
@HiltViewModel
class BackupViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val passphraseStore: BackupPassphraseStore,
) : ViewModel() {

  private val _uiState = MutableStateFlow(BackupUiState())
  val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

  init {
    refresh()
  }

  fun refresh() {
    val prefs = context.getSharedPreferences(BackupWorker.PREFS, Context.MODE_PRIVATE)
    val lastAt = prefs.getLong(BackupWorker.KEY_LAST_BACKUP_AT, 0L)
    val lastSize = prefs.getLong(BackupWorker.KEY_LAST_BACKUP_SIZE, 0L)
    val formatter = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())

    _uiState.value =
      _uiState.value.copy(
        passphrase = String(passphraseStore.getOrCreate()),
        confirmedSaved = passphraseStore.isConfirmedSaved,
        lastBackupText = if (lastAt == 0L) null else formatter.format(Date(lastAt)),
        lastBackupSizeText = if (lastSize == 0L) null else "${lastSize / 1024} KB",
      )
  }

  fun confirmSaved() {
    passphraseStore.markConfirmedSaved()
    _uiState.value = _uiState.value.copy(confirmedSaved = true)
  }

  /**
   * Queues the same worker the daily schedule uses, so "Back up now" cannot behave differently from
   * the automatic run. The result is not awaited: WorkManager owns the job, and the timestamp on
   * this screen is what tells the truth about when it last succeeded.
   */
  fun backUpNow() {
    runCatching {
        WorkManager.getInstance(context)
          .enqueue(OneTimeWorkRequestBuilder<BackupWorker>().build())
      }
      .onSuccess {
        _uiState.value =
          _uiState.value.copy(
            message = "Backup queued. The time below updates when it finishes.",
          )
      }
      .onFailure {
        _uiState.value =
          _uiState.value.copy(
            message = "Could not queue a backup. The daily schedule will still run.",
          )
      }
  }

  fun dismissMessage() {
    _uiState.value = _uiState.value.copy(message = null)
  }
}
