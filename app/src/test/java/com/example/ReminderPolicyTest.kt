package com.example

import com.example.core.notifications.ReminderPolicy
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPolicyTest {

  private val utc = TimeZone.getTimeZone("UTC")

  private fun millis(year: Int, month0: Int, day: Int): Long {
    val c = Calendar.getInstance(utc)
    c.clear()
    c.set(year, month0, day, 0, 0, 0)
    return c.timeInMillis
  }

  @Test
  fun `a card due date is the cycle day plus the offset`() {
    val due = ReminderPolicy.cardDueDateMillis(2026, 10, 5, 20, utc) // November 2026
    assertEquals(millis(2026, 10, 25), due)
  }

  @Test
  fun `an offset that crosses the month end rolls into the next month`() {
    val due = ReminderPolicy.cardDueDateMillis(2026, 10, 28, 20, utc) // 28 Nov + 20 days
    assertEquals(millis(2026, 11, 18), due)
  }

  @Test
  fun `a cycle day is clamped into the safe range`() {
    val clampedHigh = ReminderPolicy.cardDueDateMillis(2026, 10, 99, 0, utc)
    assertEquals(millis(2026, 10, 28), clampedHigh)
    val clampedLow = ReminderPolicy.cardDueDateMillis(2026, 10, 0, 0, utc)
    assertEquals(millis(2026, 10, 1), clampedLow)
  }

  @Test
  fun `days until counts calendar days, not hours`() {
    val now = millis(2026, 10, 25)
    val lateEvening = now + 23L * 60 * 60 * 1000
    assertEquals(0L, ReminderPolicy.daysUntil(millis(2026, 10, 25), lateEvening, utc))
    assertEquals(3L, ReminderPolicy.daysUntil(millis(2026, 10, 28), lateEvening, utc))
  }

  @Test
  fun `a bill is reminded from the lead day through the due day`() {
    assertTrue(ReminderPolicy.shouldRemind(3))
    assertTrue(ReminderPolicy.shouldRemind(1))
    assertTrue(ReminderPolicy.shouldRemind(0))
  }

  @Test
  fun `a bill outside the lead window is not reminded`() {
    assertFalse(ReminderPolicy.shouldRemind(4))
    assertFalse(ReminderPolicy.shouldRemind(30))
  }

  @Test
  fun `an overdue bill is not reminded again`() {
    assertFalse(ReminderPolicy.shouldRemind(-1))
    assertFalse(ReminderPolicy.shouldRemind(-10))
  }

  @Test
  fun `the lead time can be changed by the caller`() {
    assertTrue(ReminderPolicy.shouldRemind(7, leadDays = 7))
    assertFalse(ReminderPolicy.shouldRemind(7, leadDays = 3))
  }
}
