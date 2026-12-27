package zw.tuckshopbooks.data.prefs

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tuckshop_prefs")

data class AppPrefsSnapshot(
    val activeShopId: String? = null,
    val pinEnabled: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val pinAlgo: String? = null,
    val pinFailedAttempts: Int = 0,
    val pinLockedUntilMillis: Long = 0L
)

/** Outcome of one PIN entry attempt. */
sealed interface PinAttemptResult {
    /** Correct PIN recorded; lockout counters were cleared. */
    data object Unlocked : PinAttemptResult

    /** Wrong PIN, still inside the free-attempt window. */
    data class WrongPin(val attemptsRemaining: Int) : PinAttemptResult

    /** Locked out until the given number of milliseconds have elapsed. */
    data class LockedOut(val remainingMillis: Long) : PinAttemptResult

    /** No PIN has been configured, so the app should not be gated. */
    data object PinNotSet : PinAttemptResult
}

/**
 * Persisted preferences, including the optional App PIN.
 *
 * Security properties of the PIN store:
 * - The 4-digit PIN is never stored. A salted key-derivation hash is stored.
 * - New PINs use PBKDF2 (SHA-256 where the device supports it, SHA-1 on API 24-25)
 *   with per-PIN random salt and a stamped iteration count. A single SHA-256 round
 *   (the original format) would fall in milliseconds to a 10,000-candidate offline
 *   search, so legacy hashes are accepted once and transparently upgraded in place.
 * - Consecutive failures escalate a lockout ([PinAttemptPolicy]) which is persisted,
 *   so force-quitting the app does not reset the counter.
 *
 * [store] is injectable so tests can supply an isolated DataStore; production code
 * always uses the process-wide `tuckshop_prefs` store.
 */
class AppPreferences(
    context: Context,
    private val store: DataStore<Preferences> = context.dataStore
) {
    /** Internal so unit tests in this module can seed and inspect raw PIN state. */
    internal object PinKeys {
        val ACTIVE_SHOP_ID = stringPreferencesKey("active_shop_id")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_ALGO = stringPreferencesKey("pin_algo")
        val PIN_FAILURES = intPreferencesKey("pin_failures")
        val PIN_LOCKED_UNTIL = longPreferencesKey("pin_locked_until")
    }

    val prefs: Flow<AppPrefsSnapshot> = store.data.map { p ->
        AppPrefsSnapshot(
            activeShopId = p[PinKeys.ACTIVE_SHOP_ID],
            pinEnabled = p[PinKeys.PIN_ENABLED] ?: false,
            pinHash = p[PinKeys.PIN_HASH],
            pinSalt = p[PinKeys.PIN_SALT],
            pinAlgo = p[PinKeys.PIN_ALGO],
            pinFailedAttempts = p[PinKeys.PIN_FAILURES] ?: 0,
            pinLockedUntilMillis = p[PinKeys.PIN_LOCKED_UNTIL] ?: 0L
        )
    }

    suspend fun setActiveShopId(shopId: String) {
        store.edit { it[PinKeys.ACTIVE_SHOP_ID] = shopId }
    }

    /** Stores a new PIN, replacing any previous one and clearing lockout state. */
    suspend fun setPin(pin: String) {
        require(pin.length == PIN_LENGTH && pin.all(Char::isDigit)) {
            "PIN must be exactly $PIN_LENGTH digits."
        }
        val saltB64 = newSalt()
        val algo = newPinAlgorithm()
        val hash = hashPin(pin, saltB64, algo)
        store.edit {
            it[PinKeys.PIN_ENABLED] = true
            it[PinKeys.PIN_HASH] = hash
            it[PinKeys.PIN_SALT] = saltB64
            it[PinKeys.PIN_ALGO] = algo
            it[PinKeys.PIN_FAILURES] = 0
            it.remove(PinKeys.PIN_LOCKED_UNTIL)
        }
    }

    /**
     * Verifies [pin], updating persisted failure counters atomically.
     * A legacy (single-round SHA-256) hash that verifies is upgraded in place.
     */
    suspend fun attemptPin(pin: String, nowMillis: Long = System.currentTimeMillis()): PinAttemptResult {
        val current = store.data.first()
        val enabled = current[PinKeys.PIN_ENABLED] ?: false
        val storedHash = current[PinKeys.PIN_HASH]
        val storedSalt = current[PinKeys.PIN_SALT]
        if (!enabled || storedHash.isNullOrBlank() || storedSalt.isNullOrBlank()) {
            return PinAttemptResult.PinNotSet
        }

        val remainingLockout = PinAttemptPolicy.remainingLockoutMillis(
            lockedUntilMillis = current[PinKeys.PIN_LOCKED_UNTIL] ?: 0L,
            nowMillis = nowMillis
        )
        if (remainingLockout > 0L) return PinAttemptResult.LockedOut(remainingLockout)

        val algo = current[PinKeys.PIN_ALGO] ?: LEGACY_ALGORITHM
        if (!matchesStoredHash(pin, storedHash, storedSalt, algo)) {
            return registerFailure(nowMillis)
        }

        val upgraded = algo == LEGACY_ALGORITHM
        val upgradeSalt = if (upgraded) newSalt() else storedSalt
        val upgradeAlgo = if (upgraded) newPinAlgorithm() else algo
        val upgradeHash = if (upgraded) hashPin(pin, upgradeSalt, upgradeAlgo) else storedHash
        store.edit {
            it[PinKeys.PIN_FAILURES] = 0
            it.remove(PinKeys.PIN_LOCKED_UNTIL)
            if (upgraded) {
                it[PinKeys.PIN_SALT] = upgradeSalt
                it[PinKeys.PIN_HASH] = upgradeHash
                it[PinKeys.PIN_ALGO] = upgradeAlgo
            }
        }
        return PinAttemptResult.Unlocked
    }

    /**
     * Disables the PIN lock, but only for a caller who can prove knowledge of the
     * current PIN. Returns false (and records a failure) otherwise.
     */
    suspend fun disablePin(pin: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        when (attemptPin(pin, nowMillis)) {
            is PinAttemptResult.Unlocked, is PinAttemptResult.PinNotSet -> Unit
            else -> return false
        }
        store.edit {
            it[PinKeys.PIN_ENABLED] = false
            it.remove(PinKeys.PIN_HASH)
            it.remove(PinKeys.PIN_SALT)
            it.remove(PinKeys.PIN_ALGO)
            it.remove(PinKeys.PIN_FAILURES)
            it.remove(PinKeys.PIN_LOCKED_UNTIL)
        }
        return true
    }

    private suspend fun registerFailure(nowMillis: Long): PinAttemptResult {
        var result: PinAttemptResult = PinAttemptResult.WrongPin(0)
        store.edit { prefs ->
            val failures = (prefs[PinKeys.PIN_FAILURES] ?: 0) + 1
            prefs[PinKeys.PIN_FAILURES] = failures
            val lockoutMillis = PinAttemptPolicy.lockoutMillisForFailureCount(failures)
            if (lockoutMillis > 0L) {
                prefs[PinKeys.PIN_LOCKED_UNTIL] = nowMillis + lockoutMillis
                result = PinAttemptResult.LockedOut(lockoutMillis)
            } else {
                result = PinAttemptResult.WrongPin(
                    PinAttemptPolicy.attemptsRemainingBeforeLockout(failures)
                )
            }
        }
        return result
    }

    // --- Hashing -------------------------------------------------------------

    private fun newSalt(): String {
        val saltBytes = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return Base64.encodeToString(saltBytes, Base64.NO_WRAP)
    }

    private fun newPinAlgorithm(): String {
        val sha256Supported = runCatching {
            SecretKeyFactory.getInstance(PBKDF2_SHA256_TRANSFORMATION)
        }.isSuccess
        val prefix = if (sha256Supported) PBKDF2_SHA256_PREFIX else PBKDF2_SHA1_PREFIX
        return "$prefix:$PBKDF2_ITERATIONS"
    }

    private fun matchesStoredHash(pin: String, expectedHashB64: String, saltB64: String, algo: String): Boolean {
        val computedB64 = runCatching { hashPin(pin, saltB64, algo) }.getOrNull() ?: return false
        val computed = runCatching { Base64.decode(computedB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(expectedHashB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        return MessageDigest.isEqual(computed, expected)
    }

    private fun hashPin(pin: String, saltB64: String, algo: String): String {
        if (algo == LEGACY_ALGORITHM) return legacySha256(pin, saltB64)

        val transformation = if (algo.startsWith(PBKDF2_SHA256_PREFIX)) {
            PBKDF2_SHA256_TRANSFORMATION
        } else {
            PBKDF2_SHA1_TRANSFORMATION
        }
        val iterations = algo.substringAfter(':', PBKDF2_ITERATIONS.toString())
            .toIntOrNull()
            ?.takeIf { it > 0 }
            ?: PBKDF2_ITERATIONS
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, PBKDF2_KEY_BITS)
        try {
            val factory = SecretKeyFactory.getInstance(transformation)
            val derived = factory.generateSecret(spec).encoded
            return Base64.encodeToString(derived, Base64.NO_WRAP)
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacySha256(pin: String, saltB64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$saltB64:$pin".toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private companion object {
        const val PIN_LENGTH = 4
        const val SALT_BYTES = 16
        const val PBKDF2_KEY_BITS = 256

        /** Deliberately modest so a low-end device stays responsive; see class docs. */
        const val PBKDF2_ITERATIONS = 120_000

        const val LEGACY_ALGORITHM = "sha256-v1"
        const val PBKDF2_SHA256_PREFIX = "pbkdf2-sha256-v2"
        const val PBKDF2_SHA1_PREFIX = "pbkdf2-sha1-v2"
        const val PBKDF2_SHA256_TRANSFORMATION = "PBKDF2WithHmacSHA256"
        const val PBKDF2_SHA1_TRANSFORMATION = "PBKDF2WithHmacSHA1"
    }
}
