package com.example

import com.example.core.notifications.ReminderPlanner
import com.example.core.notifications.ReminderPolicy
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The planner decides how often the phone wakes up, so these are exact assertions rather than
 * ranges. A wrong answer here means either a missed reminder or a battery complaint.
 */
class ReminderPlannerTest {

  private val utc = TimeZone.getTimeZone("UTC")

  private fun at(year: Int, month0: Int, day: Int, hour: Int = 0): Long {
    val c = Calendar.getInstance(utc)
    c.clear()
    c.set(year, month0, day, hour, 0, 0)
    return c.timeInMillis
  }

  @Test
  fun `nothing due means look again in a week`() {
    val delay = ReminderPlanner.nextRunDelayMillis(emptyList(), at(2026, 10, 1), utc)
    assertEquals(ReminderPlanner.IDLE_DELAY_MILLIS, delay)
  }

  @Test
  fun `a bill ten days away is planned for the morning it enters the window`() {
    val now = at(2026, 10, 1, 8)
    val due = at(2026, 10, 11) // 11 Nov
    val delay = ReminderPlanner.nextRunDelayMillis(listOf(due), now, utc)

    val expected = at(2026, 10, 8, ReminderPlanner.REMINDER_HOUR) - now // 8 Nov, 09:00
    assertEquals(expected, delay)
  }

  @Test
  fun `a bill already inside its window is checked again in an hour`() {
    val now = at(2026, 10, 9, 20)
    val due = at(2026, 10, 11) // inside the 3 day window
    assertEquals(ReminderPlanner.MIN_DELAY_MILLIS, ReminderPlanner.nextRunDelayMillis(listOf(due), now, utc))
  }

  @Test
  fun `the earliest bill wins when several are known`() {
    val now = at(2026, 10, 1, 8)
    val near = at(2026, 10, 6)
    val far = at(2026, 11, 20)
    val delay = ReminderPlanner.nextRunDelayMillis(listOf(far, near), now, utc)
    val expected = at(2026, 10, 3, ReminderPlanner.REMINDER_HOUR) - now
    assertEquals(expected, delay)
  }

  @Test
  fun `the delay is never shorter than the minimum`() {
    val now = at(2026, 10, 1, 8)
    val due = at(2026, 10, 3, 0) // window opens 31 Oct, in the past
    assertTrue(ReminderPlanner.nextRunDelayMillis(listOf(due), now, utc) >= ReminderPlanner.MIN_DELAY_MILLIS)
  }

  @Test
  fun `the window start is the due date at the reminder hour, minus the lead days`() {
    val due = at(2026, 10, 25, 23) // late on the 25th
    val windowStart = ReminderPlanner.windowStartMillis(due, ReminderPolicy.LEAD_DAYS, utc)
    assertEquals(at(2026, 10, 22, ReminderPlanner.REMINDER_HOUR), windowStart)
  }

  @Test
  fun `a window that crosses a month end is still correct`() {
    val due = at(2026, 11, 2) // 2 Dec
    val windowStart = ReminderPlanner.windowStartMillis(due, ReminderPolicy.LEAD_DAYS, utc)
    assertEquals(at(2026, 10, 29, ReminderPlanner.REMINDER_HOUR), windowStart) // 29 Nov
  }
}
