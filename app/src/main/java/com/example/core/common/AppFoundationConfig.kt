package com.example.core.common

/**
 * Central build and phase identity constants for SkyPlus Money.
 * Never store secrets, API keys, or OAuth client secrets here.
 */
object AppFoundationConfig {
  const val APP_NAME: String = "SkyPlus Money"
  const val EXPECTED_PACKAGE_ID: String = "com.skyplus.money"
  const val TAGLINE: String = "Take Control. Build Wealth."
  const val CURRENT_PHASE: Int = 0
  const val CURRENT_PHASE_LABEL: String = "Phase 0 — Foundation"
  const val GUEST_MODE_SUPPORTED: Boolean = false
  const val ADS_ENABLED: Boolean = false
}
