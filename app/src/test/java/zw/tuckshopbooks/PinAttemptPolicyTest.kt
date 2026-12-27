package zw.tuckshopbooks

import zw.tuckshopbooks.data.prefs.PinAttemptPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class PinAttemptPolicyTest {

    @Test
    fun `no lockout while inside the free attempt window`() {
        assertEquals(0L, PinAttemptPolicy.lockoutMillisForFailureCount(0))
        assertEquals(0L, PinAttemptPolicy.lockoutMillisForFailureCount(1))
        assertEquals(0L, PinAttemptPolicy.lockoutMillisForFailureCount(4))
    }

    @Test
    fun `lockout doubles from thirty seconds after the free window`() {
        assertEquals(30_000L, PinAttemptPolicy.lockoutMillisForFailureCount(5))
        assertEquals(60_000L, PinAttemptPolicy.lockoutMillisForFailureCount(6))
        assertEquals(120_000L, PinAttemptPolicy.lockoutMillisForFailureCount(7))
        assertEquals(240_000L, PinAttemptPolicy.lockoutMillisForFailureCount(8))
    }

    @Test
    fun `lockout is capped at five minutes no matter how many failures`() {
        assertEquals(300_000L, PinAttemptPolicy.lockoutMillisForFailureCount(9))
        assertEquals(300_000L, PinAttemptPolicy.lockoutMillisForFailureCount(50))
        assertEquals(300_000L, PinAttemptPolicy.lockoutMillisForFailureCount(Int.MAX_VALUE))
    }

    @Test
    fun `remaining lockout never goes negative`() {
        assertEquals(0L, PinAttemptPolicy.remainingLockoutMillis(lockedUntilMillis = 1_000L, nowMillis = 5_000L))
        assertEquals(4_000L, PinAttemptPolicy.remainingLockoutMillis(lockedUntilMillis = 5_000L, nowMillis = 1_000L))
    }

    @Test
    fun `attempts remaining counts down to zero`() {
        assertEquals(4, PinAttemptPolicy.attemptsRemainingBeforeLockout(0))
        assertEquals(3, PinAttemptPolicy.attemptsRemainingBeforeLockout(1))
        assertEquals(0, PinAttemptPolicy.attemptsRemainingBeforeLockout(4))
        assertEquals(0, PinAttemptPolicy.attemptsRemainingBeforeLockout(9))
    }
}
