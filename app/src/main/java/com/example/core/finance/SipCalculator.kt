package com.example.core.finance

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * SIP arithmetic: what a monthly investment becomes at an assumed return.
 *
 * The return rate is an assumption the user types, not a forecast. Nothing in this file knows what
 * the market will do, and the screen built on it says so in plain words — a projection at a fixed
 * rate is a scenario, not a promise.
 *
 * Conventions, stated because every SIP calculator disagrees on them:
 * - Each instalment is invested at the **start** of its month, so it earns for that whole month.
 * - Returns compound monthly at annualRate / 12.
 * - Results are rounded to the nearest paise, half up, once at the end.
 */
object SipCalculator {

  data class Projection(
    val monthlyMinor: Long,
    val months: Int,
    val investedMinor: Long,
    val futureValueMinor: Long,
  ) {
    val gainMinor: Long
      get() = futureValueMinor - investedMinor
  }

  /**
   * What a monthly investment grows to.
   *
   * @param monthlyMinor the instalment, in paise.
   * @param annualRatePercent the assumed annual return, for example 12.0.
   * @param months how many instalments will be paid.
   */
  fun project(monthlyMinor: Long, annualRatePercent: Double, months: Int): Projection {
    require(monthlyMinor >= 0L) { "Instalment cannot be negative" }
    require(months >= 0) { "Tenure cannot be negative" }
    if (monthlyMinor == 0L || months == 0) {
      return Projection(monthlyMinor, months, 0L, 0L)
    }

    val invested = monthlyMinor * months
    val monthlyRate =
      BigDecimal.valueOf(annualRatePercent)
        .divide(BigDecimal(100), MathContext.DECIMAL128)
        .divide(BigDecimal(12), MathContext.DECIMAL128)

    val futureValue =
      if (monthlyRate.signum() == 0) {
        // A zero assumed return is a legitimate input: it shows what the discipline alone is worth.
        BigDecimal(invested)
      } else {
        val onePlus = BigDecimal.ONE.add(monthlyRate, MathContext.DECIMAL128)
        val growth =
          onePlus.pow(months, MathContext.DECIMAL128)
            .subtract(BigDecimal.ONE, MathContext.DECIMAL128)
            .divide(monthlyRate, MathContext.DECIMAL128)
            .multiply(onePlus, MathContext.DECIMAL128)
        BigDecimal(monthlyMinor).multiply(growth, MathContext.DECIMAL128)
      }

    return Projection(
      monthlyMinor = monthlyMinor,
      months = months,
      investedMinor = invested,
      futureValueMinor = futureValue.setScale(0, RoundingMode.HALF_UP).toLong(),
    )
  }

  /**
   * The instalment needed to reach a target, which is the question people actually ask.
   *
   * @param targetMinor the amount wanted at the end, in paise.
   * @param annualRatePercent the assumed annual return.
   * @param months how many instalments are available.
   * @return the monthly instalment, rounded up so the target is reached rather than nearly reached.
   */
  fun monthlyForTarget(targetMinor: Long, annualRatePercent: Double, months: Int): Long {
    require(targetMinor >= 0L) { "Target cannot be negative" }
    require(months > 0) { "Tenure must be at least one month" }
    if (targetMinor == 0L) return 0L

    val monthlyRate =
      BigDecimal.valueOf(annualRatePercent)
        .divide(BigDecimal(100), MathContext.DECIMAL128)
        .divide(BigDecimal(12), MathContext.DECIMAL128)

    if (monthlyRate.signum() == 0) {
      // No return: the target divided evenly, rounded up to the paise.
      return BigDecimal(targetMinor)
        .divide(BigDecimal(months), 0, RoundingMode.CEILING)
        .toLong()
    }

    val onePlus = BigDecimal.ONE.add(monthlyRate, MathContext.DECIMAL128)
    val factor =
      onePlus.pow(months, MathContext.DECIMAL128)
        .subtract(BigDecimal.ONE, MathContext.DECIMAL128)
        .divide(monthlyRate, MathContext.DECIMAL128)
        .multiply(onePlus, MathContext.DECIMAL128)

    // CEILING, not HALF_UP: rounding an instalment down leaves the user short of their own target.
    return BigDecimal(targetMinor)
      .divide(factor, 0, RoundingMode.CEILING)
      .toLong()
  }
}
