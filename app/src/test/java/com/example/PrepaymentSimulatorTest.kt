package com.example

import com.example.domain.usecase.PrepaymentSimulator
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The simulator is arithmetic, so these assertions are exact numbers rather than ranges.
 *
 * Reference loan: ₹10,00,000 outstanding at 8.5% a year with an EMI of ₹12,398.00. The EMI is a
 * rupee short of the exact figure, which is why the schedule runs 121 months rather than 120.
 */
class PrepaymentSimulatorTest {

  private val principal = 100_000_000L // ₹10,00,000.00
  private val emi = 1_239_800L // ₹12,398.00
  private val rate = BigDecimal("8.5")

  private fun simulate(lumpSumMinor: Long) =
    PrepaymentSimulator.simulate(
      principalMinor = principal,
      annualInterestRatePercent = rate,
      emiMinor = emi,
      lumpSumMinor = lumpSumMinor,
      currencyCode = "inr",
    )

  @Test
  fun `no prepayment saves nothing`() {
    val result = simulate(0L)
    assertEquals(0L, result.interestSavedMinor)
    assertEquals(0, result.monthsSaved)
    assertEquals(121, result.baselineMonths)
    assertEquals(48_786_772L, result.baselineInterestMinor)
    assertTrue(result.isRepayable)
  }

  @Test
  fun `ten thousand rupees off saves interest and two months`() {
    val result = simulate(1_000_000L) // ₹10,000.00
    assertEquals(1_325_103L, result.interestSavedMinor)
    assertEquals(2, result.monthsSaved)
    assertEquals(119, result.monthsWithPrepayment)
    assertEquals(47_461_669L, result.interestWithPrepaymentMinor)
  }

  @Test
  fun `one lakh off saves eighteen months`() {
    val result = simulate(10_000_000L) // ₹1,00,000.00
    assertEquals(11_975_596L, result.interestSavedMinor)
    assertEquals(18, result.monthsSaved)
    assertEquals(103, result.monthsWithPrepayment)
  }

  @Test
  fun `clearing the whole principal saves all the interest`() {
    val result = simulate(principal)
    assertEquals(0, result.monthsWithPrepayment)
    assertEquals(0L, result.interestWithPrepaymentMinor)
    assertEquals(result.baselineInterestMinor, result.interestSavedMinor)
    assertTrue(result.isRepayable)
  }

  @Test
  fun `a prepayment larger than the principal is capped at the principal`() {
    val result = simulate(principal * 3)
    assertEquals(0L, result.interestWithPrepaymentMinor)
    assertEquals(0, result.monthsWithPrepayment)
  }

  @Test
  fun `a zero rate loan has no interest to save`() {
    val result =
      PrepaymentSimulator.simulate(
        principalMinor = principal,
        annualInterestRatePercent = BigDecimal.ZERO,
        emiMinor = emi,
        lumpSumMinor = 10_000_000L,
        currencyCode = "INR",
      )
    assertEquals(0L, result.baselineInterestMinor)
    assertEquals(0L, result.interestSavedMinor)
    assertTrue(result.isRepayable)
  }

  @Test
  fun `an emi that does not cover the monthly interest is reported as not repayable`() {
    val result =
      PrepaymentSimulator.simulate(
        principalMinor = principal,
        annualInterestRatePercent = rate,
        emiMinor = 100_000L, // ₹1,000, far below the ~₹7,083 monthly interest
        lumpSumMinor = 0L,
        currencyCode = "INR",
      )
    assertFalse(result.isRepayable)
  }

  @Test
  fun `a bigger prepayment never saves less than a smaller one`() {
    val small = simulate(1_000_000L)
    val large = simulate(10_000_000L)
    assertTrue(large.interestSavedMinor >= small.interestSavedMinor)
    assertTrue(large.monthsSaved >= small.monthsSaved)
  }

  @Test
  fun `the currency code is normalised`() {
    assertEquals("INR", simulate(0L).currencyCode)
  }
}
