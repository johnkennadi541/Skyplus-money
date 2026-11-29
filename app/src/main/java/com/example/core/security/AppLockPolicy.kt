package com.example.core.security

/**
 * Decides when the app should ask for a biometric unlock.
 *
 * Kept as a pure function on purpose: the interesting cases are "no biometric hardware", "user has
 * not enrolled a finger" and "the app came back after a while", and none of them need a device to
 * reason about. The Activity only supplies the inputs.
 */
object AppLockPolicy {

  /**
   * Coming back sooner than this keeps the session open, so switching to another app to copy an
   * amount does not force a new fingerprint.
   */
  const val RELOCK_AFTER_BACKGROUND_MILLIS = 30_000L

  /**
   * @param biometricAvailable true only when the device has working biometric hardware and at
   *   least one enrolled credential. A device without one is never locked out of its own app.
   * @param unlockedThisSession true once the user has unlocked since the process started.
   * @param backgroundedForMillis how long the app spent in the background before this start.
   */
  fun requiresUnlock(
    biometricAvailable: Boolean,
    unlockedThisSession: Boolean,
    backgroundedForMillis: Long,
  ): Boolean =
    biometricAvailable &&
      (!unlockedThisSession || backgroundedForMillis >= RELOCK_AFTER_BACKGROUND_MILLIS)
}
