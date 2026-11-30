package com.example

import com.example.domain.usecase.NetWorthCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Net worth arithmetic.
 *
 * Small and boring on purpose: this is the number a person uses to decide whether the year went
 * well, so it has to be exactly right before anything draws it.
 */
class NetWorthCalculatorTest {

  @Test
  fun `assets minus liabilities is the net worth`() {
    val summary = NetWorthCalculator.summarise(listOf(10_000_000L, 2_500_000L), listOf(4_000_000L))
    assertEquals(12_500_000L, summary.assetsMinor)
    assertEquals(4_000_000L, summary.liabilitiesMinor)
    assertEquals(8_500_000L, summary.netWorthMinor)
  }

  @Test
  fun `owing more than you own is a negative net worth, not a zero`() {
    val summary = NetWorthCalculator.summarise(listOf(1_000_000L), listOf(3_000_000L))
    assertEquals(-2_000_000L, summary.netWorthMinor)
  }

  @Test
  fun `no accounts and no debts is zero, not an error`() {
    val summary = NetWorthCalculator.summarise(emptyList(), emptyList())
    assertEquals(0L, summary.assetsMinor)
    assertEquals(0L, summary.liabilitiesMinor)
    assertEquals(0L, summary.netWorthMinor)
  }

  @Test(expected = ArithmeticException::class)
  fun `an overflowing total is refused rather than wrapped`() {
    NetWorthCalculator.summarise(listOf(Long.MAX_VALUE, 1L), emptyList())
  }
}
