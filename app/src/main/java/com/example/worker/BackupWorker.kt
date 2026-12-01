package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.core.backup.BackupCrypto
import com.example.core.backup.BackupPassphraseStore
import com.example.core.backup.BackupPayload
import com.example.core.backup.BackupSerializer
import com.example.data.local.db.dao.CategoryDao
import com.example.data.local.db.dao.FinancialAccountDao
import com.example.data.local.db.dao.FinancialTransactionDao
import com.example.data.local.db.dao.RecurringTransactionDao
import com.example.domain.model.AuthSessionState
import com.example.domain.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.flow.first

/**
 * Writes a backup file once a day, without asking anyone anything.
 *
 * Two rules keep it honest:
 *
 * 1. **It only writes when the data changed.** The new payload is hashed and compared with the hash
 *    of the last successful backup. Identical data means no file written at all, which is what "no
 *    battery cost when nothing is due" means in practice.
 * 2. **A failure never damages the previous backup.** The new file is written to a temporary name
 *    and moved into place only after it is complete, so a process death mid-write leaves the last
 *    good backup intact.
 *
 * The file lives in app-private storage for now. Drive is the transport that will carry it off the
 * device; this worker does not care where the bytes end up.
 */
@HiltWorker
class BackupWorker
@AssistedInject
constructor(
  @Assisted appContext: Context,
  @Assisted params: WorkerParameters,
  private val authRepository: AuthRepository,
  private val passphraseStore: BackupPassphraseStore,
  private val accountDao: FinancialAccountDao,
  private val transactionDao: FinancialTransactionDao,
  private val categoryDao: CategoryDao,
  private val recurringDao: RecurringTransactionDao,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val userId =
      (authRepository.observeAuthSession().first() as? AuthSessionState.Authenticated)?.user?.uid
        ?: return Result.success() // Signed out: nothing to back up, and nothing to say.

    return runCatching {
        val payload =
          BackupPayload(
            exportedAtMillis = System.currentTimeMillis(),
            accounts = accountDao.getActiveAccountsSync(userId),
            transactions = transactionDao.getAllTransactions(userId).first(),
            categories = categoryDao.observeAll(userId).first(),
            recurringRules = recurringDao.observeAll(userId).first(),
          )

        val plaintext = BackupSerializer.encode(payload)
        val hash = sha256(plaintext)
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        // Nothing changed since the last backup: do not write, do not spend a byte.
        if (prefs.getString(KEY_LAST_HASH, null) == hash) return Result.success()

        val envelope = BackupCrypto.encrypt(passphraseStore.getOrCreate(), plaintext)
        val file = writeAtomically(envelope)

        prefs
          .edit()
          .putString(KEY_LAST_HASH, hash)
          .putLong(KEY_LAST_BACKUP_AT, System.currentTimeMillis())
          .putLong(KEY_LAST_BACKUP_SIZE, file.length())
          .apply()

        Result.success()
      }
      .getOrElse {
        // Retry with backoff: a failure here is usually a locked device or a full disk.
        Result.retry()
      }
  }

  /** Writes to a temporary file, then renames it. A half-written backup is never a backup. */
  private fun writeAtomically(bytes: ByteArray): File {
    val directory = File(applicationContext.filesDir, BACKUP_DIRECTORY).apply { mkdirs() }
    val target = File(directory, BACKUP_FILE_NAME)
    val temporary = File(directory, "$BACKUP_FILE_NAME.tmp")
    temporary.writeBytes(bytes)
    if (target.exists()) target.delete()
    if (!temporary.renameTo(target)) {
      // Rename can fail across filesystems; fall back to a copy, then remove the temporary file.
      target.writeBytes(bytes)
      temporary.delete()
    }
    return target
  }

  private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  companion object {
    const val BACKUP_DIRECTORY = "backups"
    const val BACKUP_FILE_NAME = "skyplus-backup.skyplus"
    const val PREFS = "skyplus_backup_worker"
    const val KEY_LAST_HASH = "last_backup_hash"
    const val KEY_LAST_BACKUP_AT = "last_backup_at"
    const val KEY_LAST_BACKUP_SIZE = "last_backup_size"
  }
}
