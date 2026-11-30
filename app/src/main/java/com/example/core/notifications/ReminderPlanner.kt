package com.example.core.notifications

import java.util.Calendar
import java.util.TimeZone

/**
 * Decides when the reminder job should run next.
 *
 * The alternative — waking every day whether or not anything is due — costs about 30 wake-ups a
 * month to do nothing. This schedules one run for the moment the next bill enters its lead window,
 * so a typical card-and-loan set costs 6 to 10 wake-ups a month instead.
 *
 * Pure arithmetic, no Android types beyond the time zone, so the tests are exact.
 */
object ReminderPlanner {

  /** Reminders are planned for this local hour, not for the middle of the night. */
  const val REMINDER_HOUR = 9

  /** Never schedule sooner than this, so a job cannot re-arm itself in a tight loop. */
  const val MIN_DELAY_MILLIS = 60L * 60 * 1000

  /** When nothing is due at all, look again in a week in case something was added. */
  const val IDLE_DELAY_MILLIS = 7L * 24 * 60 * 60 * 1000

  /**
   * @param dueDatesMillis every due date we know about, in any order, including ones far away.
   * @param nowMillis the current time.
   * @return how long to wait before the next check. Always at least [MIN_DELAY_MILLIS].
   */
  fun nextRunDelayMillis(
    dueDatesMillis: List<Long>,
    nowMillis: Long,
    zone: TimeZone,
    leadDays: Int = ReminderPolicy.LEAD_DAYS,
  ): Long {
    if (dueDatesMillis.isEmpty()) return IDLE_DELAY_MILLIS

    val windowStarts =
      dueDatesMillis.mapNotNull { due -> windowStartMillis(due, leadDays, zone) }.sorted()

    val nextStart = windowStarts.firstOrNull { it > nowMillis }
    // Every known bill is already inside its window: check again in an hour, not in a day.
    if (nextStart == null) return MIN_DELAY_MILLIS

    return (nextStart - nowMillis).coerceAtLeast(MIN_DELAY_MILLIS)
  }

  /** The morning the bill enters its lead window, at [REMINDER_HOUR]. */
  fun windowStartMillis(dueMillis: Long, leadDays: Int, zone: TimeZone): Long {
    val calendar = Calendar.getInstance(zone)
    calendar.timeInMillis = dueMillis
    calendar.set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    calendar.add(Calendar.DAY_OF_MONTH, -leadDays)
    return calendar.timeInMillis
  }
}
