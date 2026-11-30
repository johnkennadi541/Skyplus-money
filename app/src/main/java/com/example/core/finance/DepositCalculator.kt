package com.example.core.finance

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Fixed deposit and recurring deposit arithmetic.
 *
 * Everything here is decimal arithmetic in minor units (paise), never `Double` for the money,
 * because a deposit calculator that is off by a rupee is a calculator nobody trusts twice.
 *
 * The compounding conventions match what Indian banks actually use:
 * - A fixed deposit compounds quarterly unless told otherwise.
 * - A recurring deposit compounds monthly, and each instalment earns for the months it is actually
 *   held — the last instalment earns for one month, the first for the whole tenure.
 *
 * Results are rounded to the nearest paise, half up, once at the end.
 */
object DepositCalculator {

  enum class Compounding(val periodsPerYear: Int) {
    QUARTERLY(4),
    MONTHLY(12),
    HALF_YEARLY(2),
    ANNUALLY(1),

    /** No compounding: simple interest, as some short deposits are quoted. */
    SIMPLE(0),
  }

  data class Result(
    val investedMinor: Long,
    val maturityMinor: Long,
    val interestMinor: Long,
  )

  /**
   * Maturity value of a lump sum.
   *
   * @param principalMinor the amount deposited, in paise.
   * @param annualRatePercent the quoted annual rate, for example 7.25.
   * @param months the tenure in months. One year is 12.
   */
  fun fixedDeposit(
    principalMinor: Long,
    annualRatePercent: Double,
    months: Int,
    compounding: Compounding = Compounding.QUARTERLY,
  ): Result {
    require(principalMinor >= 0L) { "Principal cannot be negative" }
    require(months >= 0) { "Tenure cannot be negative" }
    if (principalMinor == 0L || months == 0) {
      return Result(principalMinor, principalMinor, 0L)
    }

    val principal = BigDecimal(principalMinor)
    val rate = BigDecimal.valueOf(annualRatePercent).divide(BigDecimal(100), MathContext.DECIMAL128)
    val years = BigDecimal(months).divide(BigDecimal(12), MathContext.DECIMAL128)

    val grown =
      if (compounding == Compounding.SIMPLE) {
        principal.multiply(BigDecimal.ONE.add(rate.multiply(years, MathContext.DECIMAL128)))
      } else {
        val n = BigDecimal(compounding.periodsPerYear)
        val perPeriod = rate.divide(n, MathContext.DECIMAL128)
        val periods = n.multiply(years, MathContext.DECIMAL128)
        val base = BigDecimal.ONE.add(perPeriod, MathContext.DECIMAL128)
        // (1 + r/n) ^ (n*t). When the tenure is not a whole number of compounding periods the
        // exponent is fractional and BigDecimal.pow only takes integers, so that case goes through
        // a double. Safe here: a double carries about 16 significant digits and even a one-crore
        // deposit is 10^9 paise, so the error stays far below a paise.
        if (periods.stripTrailingZeros().scale() <= 0) {
          principal.multiply(base.pow(periods.toInt(), MathContext.DECIMAL128))
        } else {
          BigDecimal(principal.toDouble() * Math.pow(base.toDouble(), periods.toDouble()))
        }
      }

    val maturity = grown.setScale(0, RoundingMode.HALF_UP).toLong()
    return Result(
      investedMinor = principalMinor,
      maturityMinor = maturity,
      interestMinor = maturity - principalMinor,
    )
  }

  /**
   * Maturity value of a monthly recurring deposit.
   *
   * @param monthlyMinor the instalment, in paise.
   * @param annualRatePercent the quoted annual rate.
   * @param months how many instalments will be paid.
   */
  fun recurringDeposit(monthlyMinor: Long, annualRatePercent: Double, months: Int): Result {
    require(monthlyMinor >= 0L) { "Instalment cannot be negative" }
    require(months >= 0) { "Tenure cannot be negative" }
    if (months == 0 || monthlyMinor == 0L) return Result(0L, 0L, 0L)

    val instalment = BigDecimal(monthlyMinor)
    val monthlyRate =
      BigDecimal.valueOf(annualRatePercent)
        .divide(BigDecimal(100), MathContext.DECIMAL128)
        .divide(BigDecimal(12), MathContext.DECIMAL128)

    var total = BigDecimal.ZERO
    for (paid in 1..months) {
      // The instalment paid in month `paid` is held for (months - paid + 1) months.
      val heldMonths = months - paid + 1
      total =
        total.add(
          instalment.multiply(
            BigDecimal.ONE.add(monthlyRate, MathContext.DECIMAL128)
              .pow(heldMonths, MathContext.DECIMAL128)
          )
        )
    }

    val maturity = total.setScale(0, RoundingMode.HALF_UP).toLong()
    val invested = monthlyMinor * months
    return Result(
      investedMinor = invested,
      maturityMinor = maturity,
      interestMinor = maturity - invested,
    )
  }
}
