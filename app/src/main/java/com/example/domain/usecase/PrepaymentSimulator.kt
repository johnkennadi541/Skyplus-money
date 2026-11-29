package com.example.domain.usecase

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Loan prepayment simulator.
 *
 * Answers one question: "if I pay an extra lump sum today, how much interest do I save and how
 * many months come off the loan?" The EMI stays the same and the tenure shortens, which is the
 * normal arrangement with Indian lenders.
 *
 * Everything is computed in minor units with an explicit rounding step per month, so the result is
 * deterministic and can be tested. This file holds no UI and no storage: it is arithmetic only.
 *
 * It does not read or write a loan. Callers pass the numbers in and format the result themselves.
 */
object PrepaymentSimulator {

  /** A loan that never repays inside this horizon is treated as not repayable at this EMI. */
  private const val MAX_MONTHS = 1200

  private val ANNUAL_TO_MONTHLY = BigDecimal("1200")

  data class Result(
    /** Interest paid over the life of the loan if nothing changes. */
    val baselineInterestMinor: Long,
    /** Interest paid if the lump sum is applied today. */
    val interestWithPrepaymentMinor: Long,
    /** baselineInterestMinor - interestWithPrepaymentMinor, never negative. */
    val interestSavedMinor: Long,
    val baselineMonths: Int,
    val monthsWithPrepayment: Int,
    /** baselineMonths - monthsWithPrepayment, never negative. */
    val monthsSaved: Int,
    /** True when both schedules actually reach zero. False means the EMI is too small. */
    val isRepayable: Boolean,
    val currencyCode: String,
  )

  /**
   * @param principalMinor outstanding principal today, in minor units.
   * @param annualInterestRatePercent e.g. "8.5" for 8.5% a year.
   * @param emiMinor the EMI the borrower actually pays each month.
   * @param lumpSumMinor the extra amount paid today. 0 means no prepayment.
   */
  fun simulate(
    principalMinor: Long,
    annualInterestRatePercent: BigDecimal,
    emiMinor: Long,
    lumpSumMinor: Long,
    currencyCode: String,
  ): Result {
    require(principalMinor > 0L) { "Outstanding principal must be positive" }
    require(emiMinor > 0L) { "EMI must be positive" }
    require(lumpSumMinor >= 0L) { "Prepayment cannot be negative" }
    require(annualInterestRatePercent >= BigDecimal.ZERO) { "Interest rate cannot be negative" }

    val monthlyRate = annualInterestRatePercent.divide(ANNUAL_TO_MONTHLY, 24, RoundingMode.HALF_EVEN)

    val baseline = amortise(principalMinor, monthlyRate, emiMinor)
    val applied = lumpSumMinor.coerceAtMost(principalMinor)
    val withPrepayment = amortise(principalMinor - applied, monthlyRate, emiMinor)

    return Result(
      baselineInterestMinor = baseline.interestMinor,
      interestWithPrepaymentMinor = withPrepayment.interestMinor,
      interestSavedMinor = (baseline.interestMinor - withPrepayment.interestMinor).coerceAtLeast(0L),
      baselineMonths = baseline.months,
      monthsWithPrepayment = withPrepayment.months,
      monthsSaved = (baseline.months - withPrepayment.months).coerceAtLeast(0),
      isRepayable = baseline.isRepaid && withPrepayment.isRepaid,
      currencyCode = currencyCode.trim().uppercase(),
    )
  }

  private data class Schedule(val months: Int, val interestMinor: Long, val isRepaid: Boolean)

  /**
   * Month by month: interest accrues on the balance, the rest of the EMI reduces the principal.
   * The last month pays only what is left, so a loan can never be over-paid by this function.
   */
  private fun amortise(principalMinor: Long, monthlyRate: BigDecimal, emiMinor: Long): Schedule {
    if (principalMinor <= 0L) return Schedule(months = 0, interestMinor = 0L, isRepaid = true)

    var balance = principalMinor
    var interestTotal = 0L
    var months = 0

    while (balance > 0L && months < MAX_MONTHS) {
      val interest =
        BigDecimal(balance)
          .multiply(monthlyRate, MathContext.DECIMAL128)
          .setScale(0, RoundingMode.HALF_UP)
          .toLong()
      val principalPart = emiMinor - interest
      // An EMI that does not cover the monthly interest never clears the loan.
      if (principalPart <= 0L) return Schedule(months = MAX_MONTHS, interestMinor = interestTotal, isRepaid = false)

      interestTotal += interest
      balance -= principalPart
      months++
    }

    if (balance > 0L) return Schedule(months = MAX_MONTHS, interestMinor = interestTotal, isRepaid = false)
    return Schedule(months = months, interestMinor = interestTotal, isRepaid = true)
  }
}
