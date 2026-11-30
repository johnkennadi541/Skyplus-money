package com.example.domain.model

/**
 * One month of net worth.
 *
 * `monthKey` is `yyyy-MM` in the device's timezone. The value is stored, not derived: an account
 * deleted in March must not silently rewrite January.
 */
data class NetWorthSnapshot(
  val monthKey: String,
  val currencyCode: String,
  val assetsMinor: Long,
  val liabilitiesMinor: Long,
) {
  val netWorthMinor: Long
    get() = assetsMinor - liabilitiesMinor
}
