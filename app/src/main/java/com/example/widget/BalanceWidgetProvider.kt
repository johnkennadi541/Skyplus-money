package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * The home screen widget: the balance, and one tap to record an expense.
 *
 * Drawn with RemoteViews rather than Compose on purpose. A widget runs in the launcher's process
 * without the app, so a Compose runtime there is a second copy of everything for two lines of text.
 *
 * Nothing here schedules itself. The app refreshes it when the balance changes, and the launcher
 * asks for it when the widget is added or the phone reboots. No alarm, no periodic work.
 */
class BalanceWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    appWidgetIds.forEach { widgetId ->
      appWidgetManager.updateAppWidget(widgetId, buildViews(context))
    }
  }

  companion object {
    /** Called by the app after it writes a new figure, so the widget does not show yesterday's. */
    fun refresh(context: Context) {
      val manager = AppWidgetManager.getInstance(context) ?: return
      val ids =
        manager.getAppWidgetIds(ComponentName(context, BalanceWidgetProvider::class.java))
      if (ids.isEmpty()) return
      val views = buildViews(context)
      ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun buildViews(context: Context): RemoteViews {
      val snapshot = WidgetSnapshotStore.read(context)
      val views = RemoteViews(context.packageName, R.layout.widget_balance)

      views.setTextViewText(
        R.id.widget_balance_value,
        if (snapshot.hasData) snapshot.balanceText else "Open SkyPlus Money",
      )
      views.setTextViewText(
        R.id.widget_caption,
        if (snapshot.hasData) "Balance" else "Tap to add your first account",
      )
      views.setTextViewText(
        R.id.widget_net_worth,
        if (snapshot.netWorthText.isBlank()) "" else "Net worth ${snapshot.netWorthText}",
      )

      // One tap opens the app on the add-expense screen. A widget cannot host a form itself, so
      // this is the closest a tap can honestly get.
      val intent =
        Intent(context, MainActivity::class.java).apply {
          action = Intent.ACTION_VIEW
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          putExtra(EXTRA_OPEN_ADD_EXPENSE, true)
        }
      val pending =
        PendingIntent.getActivity(
          context,
          0,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      views.setOnClickPendingIntent(R.id.widget_root, pending)
      views.setOnClickPendingIntent(R.id.widget_add_button, pending)

      return views
    }

    const val EXTRA_OPEN_ADD_EXPENSE = "com.example.widget.EXTRA_OPEN_ADD_EXPENSE"
  }
}
