package com.example.domain.usecase

/**
 * The arithmetic behind a net worth snapshot, kept separate from the repositories so it can be
 * tested without a database.
 *
 * Assets are what the user owns: account balances and the current value of holdings. Liabilities
 * are what they owe: loan principal outstanding and credit card outstanding.
 *
 * Sums are plain `Long` addition in minor units. At Indian personal-finance sizes that cannot
 * overflow — a crore is 10^9 paise and `Long` holds 9.2 × 10^18 — but the guard is here anyway
 * because a silent wrap in a money total is the kind of bug nobody finds for a year.
 */
object NetWorthCalculator {

  data class Summary(val assetsMinor: Long, val liabilitiesMinor: Long) {
    val netWorthMinor: Long
      get() = assetsMinor - liabilitiesMinor
  }

  fun summarise(assetAmounts: List<Long>, liabilityAmounts: List<Long>): Summary {
    val assets = assetAmounts.fold(0L) { acc, value -> safeAdd(acc, value) }
    val liabilities = liabilityAmounts.fold(0L) { acc, value -> safeAdd(acc, value) }
    return Summary(assetsMinor = assets, liabilitiesMinor = liabilities)
  }

  private fun safeAdd(a: Long, b: Long): Long =
    try {
      Math.addExact(a, b)
    } catch (_: ArithmeticException) {
      throw ArithmeticException("Net worth total overflowed: refusing to report a wrong number")
    }
}
