package zw.tuckshopbooks.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * How a four-digit PIN is stored.
 *
 * Four digits is ten thousand possibilities, so a fast hash would be reversible on a laptop in
 * under a second. PBKDF2-SHA256 at 120,000 iterations (the count `docs/money-rules.md`
 * specifies) makes each guess cost about a tenth of a second, and a fresh 16-byte salt per
 * record means one noisy rainbow table cannot cover the shop's PIN.
 *
 * The record is self-describing — `pbkdf2-sha256$<iterations>$<salt>$<hash>` — so the iteration
 * count can be raised later without invalidating every PIN already stored, and a record that
 * does not parse **fails closed** rather than throwing in a login path.
 */
object PinHasher {

    const val ITERATIONS = 120_000

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PREFIX = "pbkdf2-sha256"
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    fun hash(pin: String, iterations: Int = ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derive(pin, salt, iterations)

        return listOf(
            PREFIX,
            iterations.toString(),
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(derived)
        ).joinToString("$")
    }

    fun verify(pin: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 4 || parts[0] != PREFIX) return false

        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations <= 0) return false

        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        if (salt.isEmpty() || expected.isEmpty()) return false

        val actual = derive(pin, salt, iterations)
        // Constant-time: a comparison that returns early leaks how much of the hash matched.
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
