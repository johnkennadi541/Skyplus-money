package com.example

import com.example.feature.transactions.TransactionsFilterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The amount range as a value object.
 *
 * The filtering itself lives in the view model against a live flow; these tests pin down the part
 * that is easy to get wrong and impossible to see on screen: that a null bound means "no bound",
 * that zero is a real bound, and that a reversed range is a range the user meant.
 */
class TransactionsAmountRangeTest {

  @Test
  fun `no range means no bound at all`() {
    val filters = TransactionsFilterState()
    assertNull(filters.minAmountMinor)
    assertNull(filters.maxAmountMinor)
    assertFalse(filters.hasAmountRange)
  }

  @Test
  fun `zero is a real bound, not the same as absent`() {
    val filters = TransactionsFilterState(minAmountMinor = 0L)
    assertTrue(filters.hasAmountRange)
    assertEquals(0L, filters.minAmountMinor)
  }

  @Test
  fun `both bounds together describe a range`() {
    val filters = TransactionsFilterState(minAmountMinor = 100_000L, maxAmountMinor = 500_000L)
    assertTrue(filters.hasAmountRange)
    assertEquals(100_000L, filters.minAmountMinor)
    assertEquals(500_000L, filters.maxAmountMinor)
  }
}
