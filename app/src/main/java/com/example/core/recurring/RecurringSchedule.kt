package com.example.core.recurring

import java.util.Calendar
import java.util.TimeZone

/**
 * When a recurring rule fires next.
 *
 * minSdk is 24 and core library desugaring is off, so this uses [Calendar] rather than java.time.
 * The time zone is a parameter so the tests run in a fixed zone and the app passes the device zone.
 *
 * Monthly rules keep their day in 1..28 (enforced by the schema), so a rule can never be scheduled
 * for the 31st and silently skip February.
 */
object RecurringSchedule {

  /** Stops a runaway loop if a rule's next date somehow never moves forward. */
  const val MAX_CATCH_UP = 24

  /**
   * The first occurrence strictly after [fromMillis].
   *
   * @param frequency [com.example.domain.model.RecurrenceFrequency] name.
   * @param dayOfMonth 1..28 for monthly rules.
   * @param dayOfWeek [Calendar] constant for weekly rules, 1 = Sunday.
   */
  fun nextOccurrence(
    fromMillis: Long,
    frequency: String,
    dayOfMonth: Int,
    dayOfWeek: Int,
    zone: TimeZone,
  ): Long =
    when (frequency.uppercase()) {
      "WEEKLY" -> nextWeekly(fromMillis, dayOfWeek, zone)
      else -> nextMonthly(fromMillis, dayOfMonth, zone)
    }

  /**
   * Every occurrence at or before [untilMillis], oldest first, capped at [MAX_CATCH_UP].
   *
   * This is what "the app was closed for three months" looks like: three dates, not one, so the
   * ledger shows the money when it was actually due instead of pretending it all happened today.
   */
  fun occurrencesUpTo(
    nextDueMillis: Long,
    untilMillis: Long,
    frequency: String,
    dayOfMonth: Int,
    dayOfWeek: Int,
    zone: TimeZone,
  ): List<Long> {
    val occurrences = mutableListOf<Long>()
    var cursor = nextDueMillis
    while (cursor <= untilMillis && occurrences.size < MAX_CATCH_UP) {
      occurrences += cursor
      val next = nextOccurrence(cursor, frequency, dayOfMonth, dayOfWeek, zone)
      if (next <= cursor) break
      cursor = next
    }
    return occurrences
  }

  private fun nextMonthly(fromMillis: Long, dayOfMonth: Int, zone: TimeZone): Long {
    val day = dayOfMonth.coerceIn(1, 28)
    val calendar = Calendar.getInstance(zone)
    calendar.timeInMillis = fromMillis
    calendar.set(Calendar.HOUR_OF_DAY, 9)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    calendar.set(Calendar.DAY_OF_MONTH, day)
    if (calendar.timeInMillis <= fromMillis) {
      calendar.add(Calendar.MONTH, 1)
      // Guard against a month-end shift moving the day off the intended date.
      calendar.set(Calendar.DAY_OF_MONTH, day)
    }
    return calendar.timeInMillis
  }

  private fun nextWeekly(fromMillis: Long, dayOfWeek: Int, zone: TimeZone): Long {
    val target = dayOfWeek.coerceIn(1, 7)
    val calendar = Calendar.getInstance(zone)
    calendar.timeInMillis = fromMillis
    calendar.set(Calendar.HOUR_OF_DAY, 9)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    var days = (target - calendar.get(Calendar.DAY_OF_WEEK) + 7) % 7
    if (days == 0) days = 7 // a weekly rule is always strictly in the future
    calendar.add(Calendar.DAY_OF_MONTH, days)
    return calendar.timeInMillis
  }
}
