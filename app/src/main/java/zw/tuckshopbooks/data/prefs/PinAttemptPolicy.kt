package zw.tuckshopbooks.data.prefs

/**
 * Pure lockout arithmetic for the optional 4-digit App PIN.
 *
 * The first [MAX_ATTEMPTS_WITHOUT_LOCKOUT] failures are free so a genuine owner
 * mistyping on a small keypad is never punished. From the next failure onward the
 * lockout doubles from [BASE_LOCKOUT_MILLIS], capped at [MAX_LOCKOUT_MILLIS].
 *
 * This object holds no Android dependencies so the policy can be unit tested on
 * the JVM without Robolectric.
 */
object PinAttemptPolicy {

    /** Failures tolerated before any lockout is applied. */
    const val MAX_ATTEMPTS_WITHOUT_LOCKOUT: Int = 4

    /** First lockout duration (30 seconds). */
    const val BASE_LOCKOUT_MILLIS: Long = 30_000L

    /** Hard ceiling on any single lockout (5 minutes). */
    const val MAX_LOCKOUT_MILLIS: Long = 5 * 60_000L

    /**
     * Lockout duration to apply after [failureCount] consecutive failures.
     * Returns 0 while the owner is still inside the free-attempt window.
     */
    fun lockoutMillisForFailureCount(failureCount: Int): Long {
        if (failureCount <= MAX_ATTEMPTS_WITHOUT_LOCKOUT) return 0L
        val level = (failureCount - MAX_ATTEMPTS_WITHOUT_LOCKOUT - 1).coerceIn(0, 8)
        var millis = BASE_LOCKOUT_MILLIS
        repeat(level) {
            millis = (millis * 2).coerceAtMost(MAX_LOCKOUT_MILLIS)
        }
        return millis.coerceAtMost(MAX_LOCKOUT_MILLIS)
    }

    /** Remaining lockout for a stored `lockedUntil` timestamp; never negative. */
    fun remainingLockoutMillis(lockedUntilMillis: Long, nowMillis: Long): Long =
        (lockedUntilMillis - nowMillis).coerceAtLeast(0L)

    /** Attempts the owner still has before the next lockout is triggered. */
    fun attemptsRemainingBeforeLockout(failureCount: Int): Int =
        (MAX_ATTEMPTS_WITHOUT_LOCKOUT - failureCount).coerceIn(0, MAX_ATTEMPTS_WITHOUT_LOCKOUT)
}
