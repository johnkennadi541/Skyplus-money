package com.example.core.notifications

import java.util.Calendar
import java.util.TimeZone

/**
 * When a bill reminder should fire.
 *
 * minSdk is 24 and core library desugaring is not enabled, so this uses [Calendar] rather than
 * java.time. Everything takes the time zone as a parameter, so the tests run in a fixed zone and
 * the app passes the device zone.
 *
 * This is arithmetic only: it decides nothing about notifications, storage or permissions.
 */
object ReminderPolicy {

  /** Warn this many days before the due date, and again on the day itself. */
  const val LEAD_DAYS = 3

  private const val MILLIS_PER_DAY = 86_400_000L

  /**
   * The payment due date for a card in a given month.
   *
   * @param year the year of the billing cycle
   * @param month0 the month of the billing cycle, 0-based as [Calendar] uses it
   * @param billingCycleDay day the statement closes, 1..28 in the data model
   * @param paymentDueDayOffset days after the cycle day that payment is due
   */
  fun cardDueDateMillis(
    year: Int,
    month0: Int,
    billingCycleDay: Int,
    paymentDueDayOffset: Int,
    zone: TimeZone,
  ): Long {
    val calendar = Calendar.getInstance(zone)
    calendar.clear()
    calendar.set(year, month0, billingCycleDay.coerceIn(1, 28), 0, 0, 0)
    calendar.add(Calendar.DAY_OF_MONTH, paymentDueDayOffset.coerceAtLeast(0))
    return calendar.timeInMillis
  }

  /** Whole days from [nowMillis] to [dueMillis], counted in calendar days, not in 24-hour spans. */
  fun daysUntil(dueMillis: Long, nowMillis: Long, zone: TimeZone): Long =
    (startOfDay(dueMillis, zone) - startOfDay(nowMillis, zone)) / MILLIS_PER_DAY

  /**
   * True when the bill is due today, tomorrow, or within [leadDays] days. A bill that is already
   * overdue (negative days) is not reminded again: the due date has passed and the screen shows it.
   */
  fun shouldRemind(daysUntil: Long, leadDays: Int = LEAD_DAYS): Boolean =
    daysUntil >= 0L && daysUntil <= leadDays

  private fun startOfDay(millis: Long, zone: TimeZone): Long {
    val calendar = Calendar.getInstance(zone)
    calendar.timeInMillis = millis
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
  }
}
