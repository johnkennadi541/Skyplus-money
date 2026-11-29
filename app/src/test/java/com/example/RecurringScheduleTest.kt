package com.example

import com.example.core.recurring.RecurringSchedule
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringScheduleTest {

  private val utc = TimeZone.getTimeZone("UTC")

  private fun at(year: Int, month0: Int, day: Int, hour: Int = 12): Long {
    val c = Calendar.getInstance(utc)
    c.clear()
    c.set(year, month0, day, hour, 0, 0)
    return c.timeInMillis
  }

  @Test
  fun `a monthly rule moves to the same day next month`() {
    val from = at(2026, 10, 5) // 5 Nov
    val next = RecurringSchedule.nextOccurrence(from, "MONTHLY", 5, 1, utc)
    assertEquals(at(2026, 11, 5, 9), next) // 5 Dec, 09:00
  }

  @Test
  fun `a monthly rule earlier in the month fires this month`() {
    val from = at(2026, 10, 2) // 2 Nov
    val next = RecurringSchedule.nextOccurrence(from, "MONTHLY", 20, 1, utc)
    assertEquals(at(2026, 10, 20, 9), next) // 20 Nov
  }

  @Test
  fun `a monthly day is clamped so February is never skipped`() {
    val from = at(2026, 0, 30) // 30 Jan
    val next = RecurringSchedule.nextOccurrence(from, "MONTHLY", 31, 1, utc)
    val c = Calendar.getInstance(utc).apply { timeInMillis = next }
    assertEquals(28, c.get(Calendar.DAY_OF_MONTH))
    assertEquals(Calendar.FEBRUARY, c.get(Calendar.MONTH))
  }

  @Test
  fun `a weekly rule lands on the requested weekday`() {
    val from = at(2026, 10, 3) // Tuesday 3 Nov
    val next = RecurringSchedule.nextOccurrence(from, "WEEKLY", 1, Calendar.MONDAY, utc)
    val c = Calendar.getInstance(utc).apply { timeInMillis = next }
    assertEquals(Calendar.MONDAY, c.get(Calendar.DAY_OF_WEEK))
    assertTrue(next > from)
  }

  @Test
  fun `a weekly rule never returns the same day`() {
    val from = at(2026, 10, 2) // Monday
    val next = RecurringSchedule.nextOccurrence(from, "WEEKLY", 1, Calendar.MONDAY, utc)
    assertTrue("weekly must move forward", next > from)
    val c = Calendar.getInstance(utc).apply { timeInMillis = next }
    assertEquals(Calendar.MONDAY, c.get(Calendar.DAY_OF_WEEK))
  }

  @Test
  fun `three missed months produce three occurrences, oldest first`() {
    // The stored due date is what gets posted first, so the test starts it at the 09:00 the
    // schedule uses for every later occurrence.
    val nextDue = at(2026, 7, 5, 9) // 5 Aug, 09:00
    val until = at(2026, 10, 10) // 10 Nov
    val occurrences = RecurringSchedule.occurrencesUpTo(nextDue, until, "MONTHLY", 5, 1, utc)
    assertEquals(4, occurrences.size) // Aug, Sep, Oct, Nov
    assertEquals(at(2026, 7, 5, 9), occurrences.first())
    assertEquals(at(2026, 10, 5, 9), occurrences.last())
  }

  @Test
  fun `nothing is due yet means no occurrences`() {
    val nextDue = at(2026, 11, 5) // 5 Dec
    val until = at(2026, 10, 10) // 10 Nov
    assertTrue(RecurringSchedule.occurrencesUpTo(nextDue, until, "MONTHLY", 5, 1, utc).isEmpty())
  }

  @Test
  fun `catch up stops at the cap`() {
    val nextDue = at(2020, 0, 5)
    val until = at(2026, 10, 10)
    val occurrences = RecurringSchedule.occurrencesUpTo(nextDue, until, "MONTHLY", 5, 1, utc)
    assertEquals(RecurringSchedule.MAX_CATCH_UP, occurrences.size)
  }
}
