package com.example

import com.example.core.finance.SipCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SIP arithmetic, checked against values computed independently.
 *
 * The expected numbers were produced outside this code with exact decimal arithmetic using the same
 * stated convention: each instalment invested at the start of its month, returns compounding
 * monthly. If someone changes the convention, these tests should fail loudly.
 */
class SipCalculatorTest {

  @Test
  fun `five thousand a month for a year at twelve percent`() {
    val result = SipCalculator.project(500_000L, 12.0, 12)
    // 5000 * [((1+0.01)^12 - 1)/0.01] * 1.01 = 64046.64
    assertEquals(6_404_664L, result.futureValueMinor)
    assertEquals(6_000_000L, result.investedMinor)
    assertEquals(404_664L, result.gainMinor)
  }

  @Test
  fun `ten thousand a month for ten years at twelve percent`() {
    val result = SipCalculator.project(1_000_000L, 12.0, 120)
    assertEquals(232_339_076L, result.futureValueMinor)
    assertEquals(120_000_000L, result.investedMinor)
  }

  @Test
  fun `two and a half thousand a month for five years at ten percent`() {
    val result = SipCalculator.project(250_000L, 10.0, 60)
    assertEquals(19_520_595L, result.futureValueMinor)
    assertEquals(15_000_000L, result.investedMinor)
  }

  @Test
  fun `a zero assumed return returns exactly what was paid in`() {
    val result = SipCalculator.project(500_000L, 0.0, 24)
    assertEquals(12_000_000L, result.futureValueMinor)
    assertEquals(0L, result.gainMinor)
  }

  @Test
  fun `no instalments and no tenure both return zero`() {
    assertEquals(0L, SipCalculator.project(0L, 12.0, 12).futureValueMinor)
    assertEquals(0L, SipCalculator.project(500_000L, 12.0, 0).futureValueMinor)
  }

  @Test
  fun `ten lakh in five years at twelve percent needs about twelve thousand a month`() {
    val instalment = SipCalculator.monthlyForTarget(100_000_000L, 12.0, 60)
    // 12123.22 rupees, rounded up to the paise.
    assertEquals(1_212_322L, instalment)
  }

  @Test
  fun `five lakh in three years at ten percent needs about twelve thousand a month`() {
    val instalment = SipCalculator.monthlyForTarget(50_000_000L, 10.0, 36)
    assertEquals(1_186_803L, instalment)
  }

  @Test
  fun `the required instalment actually reaches the target when projected back`() {
    val target = 100_000_000L
    val instalment = SipCalculator.monthlyForTarget(target, 12.0, 60)
    val projected = SipCalculator.project(instalment, 12.0, 60)
    assertTrue(
      "rounding up must reach the target, not fall short of it",
      projected.futureValueMinor >= target,
    )
  }

  @Test
  fun `a zero return target divides evenly and rounds up`() {
    // 100000 rupees over 3 months with no return is 33333.33, and it must round up.
    val instalment = SipCalculator.monthlyForTarget(10_000_000L, 0.0, 3)
    assertEquals(3_333_334L, instalment)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `a target with no tenure is refused`() {
    SipCalculator.monthlyForTarget(10_000_000L, 12.0, 0)
  }
}
