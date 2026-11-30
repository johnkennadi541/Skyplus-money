package com.example.widget

import android.content.Context
import androidx.core.content.edit

/**
 * The one number the home screen widget is allowed to show.
 *
 * A widget cannot open the database: it is drawn by the launcher, in a different process, without
 * the app running. So the app writes the figure here whenever it changes, and the widget reads this
 * small file. That keeps the battery promise — nothing wakes up to compute anything.
 *
 * It is deliberately a single currency and a single figure. A widget that tries to be a dashboard
 * shows nothing clearly, and picking one of several currencies silently would be worse than showing
 * one and saying which.
 */
object WidgetSnapshotStore {

  private const val PREFS = "skyplus_widget"
  private const val KEY_BALANCE = "balance_text"
  private const val KEY_NET_WORTH = "net_worth_text"
  private const val KEY_UPDATED_AT = "updated_at"

  data class Snapshot(
    val balanceText: String,
    val netWorthText: String,
    val updatedAtMillis: Long,
  ) {
    val hasData: Boolean
      get() = balanceText.isNotBlank()
  }

  fun write(
    context: Context,
    balanceText: String,
    netWorthText: String,
    updatedAtMillis: Long = System.currentTimeMillis(),
  ) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
      putString(KEY_BALANCE, balanceText)
      putString(KEY_NET_WORTH, netWorthText)
      putLong(KEY_UPDATED_AT, updatedAtMillis)
    }
  }

  fun read(context: Context): Snapshot {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    return Snapshot(
      balanceText = prefs.getString(KEY_BALANCE, "").orEmpty(),
      netWorthText = prefs.getString(KEY_NET_WORTH, "").orEmpty(),
      updatedAtMillis = prefs.getLong(KEY_UPDATED_AT, 0L),
    )
  }

  fun clear(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { clear() }
  }
}
