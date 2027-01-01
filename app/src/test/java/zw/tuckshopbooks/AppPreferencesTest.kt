package zw.tuckshopbooks

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.test.core.app.ApplicationProvider
import zw.tuckshopbooks.data.prefs.AppPreferences
import zw.tuckshopbooks.data.prefs.PinAttemptResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val Context.pinTestStore: DataStore<Preferences> by preferencesDataStore(name = "pin_test_prefs")

/**
 * Behavioural tests for the App PIN store: hashing, lockout escalation, and the
 * legacy-hash upgrade path that protects owners who set a PIN before the PBKDF2
 * format existed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppPreferencesTest {

    private lateinit var context: Context
    private lateinit var prefs: AppPreferences

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        context.pinTestStore.edit { it.clear() }
        prefs = AppPreferences(context, context.pinTestStore)
    }

    @Test
    fun `correct pin unlocks and wrong pin reports remaining attempts`() = runBlocking {
        prefs.setPin("1234")

        assertEquals(PinAttemptResult.Unlocked, prefs.attemptPin("1234"))

        val wrong = prefs.attemptPin("9999")
        assertTrue(wrong is PinAttemptResult.WrongPin)
        assertEquals(3, (wrong as PinAttemptResult.WrongPin).attemptsRemaining)
    }

    @Test
    fun `pin is stored as a salted hash, not as the digits`() = runBlocking {
        prefs.setPin("1234")
        val snapshot = prefs.prefs.first()

        assertTrue(snapshot.pinEnabled)
        assertNotEquals("1234", snapshot.pinHash)
        assertTrue(snapshot.pinHash!!.length >= 32)
        assertTrue(snapshot.pinAlgo!!.startsWith("pbkdf2-"))
        // Two PINs with the same digits must not produce the same hash (per-PIN salt).
        prefs.setPin("1234")
        assertNotEquals(snapshot.pinHash, prefs.prefs.first().pinHash)
    }

    @Test
    fun `fifth consecutive failure locks out and blocks even the correct pin`() = runBlocking {
        prefs.setPin("1234")
        val now = 1_000_000L

        repeat(4) { index ->
            val result = prefs.attemptPin("0000", now)
            assertTrue("attempt ${index + 1} should be a plain wrong-pin", result is PinAttemptResult.WrongPin)
        }

        val lockout = prefs.attemptPin("0000", now)
        assertTrue(lockout is PinAttemptResult.LockedOut)
        assertEquals(30_000L, (lockout as PinAttemptResult.LockedOut).remainingMillis)

        // Even the right PIN is refused while the lockout is running.
        val blocked = prefs.attemptPin("1234", now + 1_000L)
        assertTrue(blocked is PinAttemptResult.LockedOut)

        // After the lockout elapses the owner gets back in.
        assertEquals(PinAttemptResult.Unlocked, prefs.attemptPin("1234", now + 30_001L))
        assertEquals(0, prefs.prefs.first().pinFailedAttempts)
    }

    @Test
    fun `legacy sha256 hash still verifies and is upgraded to pbkdf2`() = runBlocking {
        // Seed exactly what the previous release wrote: salt + single-round SHA-256, no algo key.
        val salt = "c2FsdHktc2FsdC0xNg=="
        val legacyHash = legacySha256("1234", salt)
        context.pinTestStore.edit {
            it[booleanPreferencesKey("pin_enabled")] = true
            it[stringPreferencesKey("pin_hash")] = legacyHash
            it[stringPreferencesKey("pin_salt")] = salt
        }
        assertEquals(PinAttemptResult.Unlocked, prefs.attemptPin("1234"))

        val upgraded = prefs.prefs.first()
        assertTrue("expected PBKDF2 after successful legacy login", upgraded.pinAlgo!!.startsWith("pbkdf2-"))
        assertNotEquals(legacyHash, upgraded.pinHash)
        assertEquals(PinAttemptResult.Unlocked, prefs.attemptPin("1234"))
    }

    @Test
    fun `disabling the pin requires the current pin`() = runBlocking {
        prefs.setPin("1234")

        assertFalse(prefs.disablePin("0000"))
        assertTrue(prefs.prefs.first().pinEnabled)

        assertTrue(prefs.disablePin("1234"))
        val snapshot = prefs.prefs.first()
        assertFalse(snapshot.pinEnabled)
        assertNull(snapshot.pinHash)
        assertEquals(PinAttemptResult.PinNotSet, prefs.attemptPin("1234"))
    }

    @Test
    fun `pin is rejected unless it is exactly four digits`() = runBlocking {
        listOf("12", "12345", "12a4", "").forEach { candidate ->
            val threw = runCatching { prefs.setPin(candidate) }.isFailure
            assertTrue("expected rejection of '$candidate'", threw)
        }
        assertFalse(prefs.prefs.first().pinEnabled)
    }

    private fun legacySha256(pin: String, saltB64: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$saltB64:$pin".toByteArray(Charsets.UTF_8))
        return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }
}
