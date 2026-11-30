package com.example

import com.example.core.finance.DepositCalculator
import com.example.core.finance.DepositCalculator.Compounding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deposit arithmetic, checked against values computed independently.
 *
 * Every expected number below was produced outside this code with exact decimal arithmetic, so a
 * change in the implementation that shifts a rupee fails here rather than in someone's bank
 * comparison.
 */
class DepositCalculatorTest {

  @Test
  fun `one lakh at 7 percent for a year compounded quarterly`() {
    val result = DepositCalculator.fixedDeposit(10_000_000L, 7.0, 12, Compounding.QUARTERLY)
    // 100000 * (1 + 0.07/4)^4 = 107185.90
    assertEquals(10_718_590L, result.maturityMinor)
    assertEquals(718_590L, result.interestMinor)
    assertEquals(10_000_000L, result.investedMinor)
  }

  @Test
  fun `the same deposit at simple interest earns less`() {
    val result = DepositCalculator.fixedDeposit(10_000_000L, 7.0, 12, Compounding.SIMPLE)
    assertEquals(10_700_000L, result.maturityMinor)
    assertEquals(700_000L, result.interestMinor)
  }

  @Test
  fun `quarterly compounding beats annual over three years`() {
    val quarterly = DepositCalculator.fixedDeposit(25_000_000L, 7.25, 36, Compounding.QUARTERLY)
    val annual = DepositCalculator.fixedDeposit(25_000_000L, 7.25, 36, Compounding.ANNUALLY)
    // 250000 * (1 + 0.0725/4)^12 = 310136.75
    assertEquals(31_013_675L, quarterly.maturityMinor)
    assertTrue(
      "quarterly compounding must earn more than annual",
      quarterly.maturityMinor > annual.maturityMinor,
    )
  }

  @Test
  fun `a tenure that is not a whole number of quarters still compounds`() {
    // Five months is 1.666 quarters, so this exercises the fractional exponent path.
    val fiveMonths = DepositCalculator.fixedDeposit(10_000_000L, 7.0, 5, Compounding.QUARTERLY)
    val fourMonths = DepositCalculator.fixedDeposit(10_000_000L, 7.0, 4, Compounding.QUARTERLY)
    assertTrue("more months must earn more", fiveMonths.maturityMinor > fourMonths.maturityMinor)
    assertTrue("five months at 7% must stay under a year's value", fiveMonths.maturityMinor < 10_718_590L)
  }

  @Test
  fun `zero tenure returns the principal untouched`() {
    val result = DepositCalculator.fixedDeposit(10_000_000L, 7.0, 0)
    assertEquals(10_000_000L, result.maturityMinor)
    assertEquals(0L, result.interestMinor)
  }

  @Test
  fun `zero rate returns the principal untouched`() {
    val result = DepositCalculator.fixedDeposit(10_000_000L, 0.0, 12)
    assertEquals(10_000_000L, result.maturityMinor)
  }

  @Test
  fun `recurring deposit of five thousand for a year`() {
    val result = DepositCalculator.recurringDeposit(500_000L, 7.0, 12)
    // 12 instalments of 5000, each held for its own number of months, monthly compounding.
    assertEquals(6_232_438L, result.maturityMinor)
    assertEquals(6_000_000L, result.investedMinor)
    assertEquals(232_438L, result.interestMinor)
  }

  @Test
  fun `recurring deposit of ten thousand for two years`() {
    val result = DepositCalculator.recurringDeposit(1_000_000L, 6.5, 24)
    assertEquals(25_694_540L, result.maturityMinor)
    assertEquals(24_000_000L, result.investedMinor)
  }

  @Test
  fun `recurring deposit with no tenure or no instalment returns zero`() {
    assertEquals(0L, DepositCalculator.recurringDeposit(500_000L, 7.0, 0).maturityMinor)
    assertEquals(0L, DepositCalculator.recurringDeposit(0L, 7.0, 12).maturityMinor)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `a negative principal is refused rather than guessed at`() {
    DepositCalculator.fixedDeposit(-1L, 7.0, 12)
  }
}
