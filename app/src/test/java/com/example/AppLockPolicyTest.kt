package com.example

import com.example.core.security.AppLockPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPolicyTest {

  @Test
  fun `a device without biometrics is never locked`() {
    assertFalse(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = false,
        unlockedThisSession = false,
        backgroundedForMillis = 0L,
      ),
    )
    assertFalse(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = false,
        unlockedThisSession = false,
        backgroundedForMillis = 60_000L,
      ),
    )
  }

  @Test
  fun `a fresh session on a biometric device asks for an unlock`() {
    assertTrue(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = true,
        unlockedThisSession = false,
        backgroundedForMillis = 0L,
      ),
    )
  }

  @Test
  fun `a quick switch to another app does not re-prompt`() {
    assertFalse(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = true,
        unlockedThisSession = true,
        backgroundedForMillis = 5_000L,
      ),
    )
  }

  @Test
  fun `coming back after the threshold asks again`() {
    assertTrue(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = true,
        unlockedThisSession = true,
        backgroundedForMillis = AppLockPolicy.RELOCK_AFTER_BACKGROUND_MILLIS,
      ),
    )
    assertTrue(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = true,
        unlockedThisSession = true,
        backgroundedForMillis = 10 * 60_000L,
      ),
    )
  }

  @Test
  fun `one millisecond under the threshold stays unlocked`() {
    assertFalse(
      AppLockPolicy.requiresUnlock(
        biometricAvailable = true,
        unlockedThisSession = true,
        backgroundedForMillis = AppLockPolicy.RELOCK_AFTER_BACKGROUND_MILLIS - 1,
      ),
    )
  }
}
