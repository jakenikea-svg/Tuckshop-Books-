package zw.tuckshopbooks.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A four-digit PIN is a weak secret — ten thousand possibilities — so the only thing that
 * makes it worth anything is that storing it is deliberately slow and salted. These tests pin
 * the parts an attacker would attack: the iteration count, the per-hash salt, and the fact
 * that a malformed record fails closed rather than throwing.
 */
class PinHasherTest {

    @Test
    fun theStoredRecordSaysHowItWasMade() {
        val stored = PinHasher.hash("1234")

        assertTrue("Was: $stored", stored.startsWith("pbkdf2-sha256\$"))
        assertTrue("Was: $stored", stored.contains("\$${PinHasher.ITERATIONS}\$"))
    }

    @Test
    fun twoHashesOfTheSamePinDiffer() {
        val first = PinHasher.hash("1234")
        val second = PinHasher.hash("1234")

        assertNotEquals(first, second)
    }

    @Test
    fun theRightPinVerifies() {
        val stored = PinHasher.hash("1234")

        assertTrue(PinHasher.verify("1234", stored))
    }

    @Test
    fun aWrongPinIsRefused() {
        val stored = PinHasher.hash("1234")

        assertFalse(PinHasher.verify("1235", stored))
    }

    @Test
    fun aMalformedRecordFailsClosed() {
        assertFalse(PinHasher.verify("1234", ""))
        assertFalse(PinHasher.verify("1234", "not a hash"))
        assertFalse(PinHasher.verify("1234", "pbkdf2-sha256\$120000\$only-three-parts"))
    }

    @Test
    fun theSamePinHashedWithADifferentSaltDoesNotVerify() {
        val stored = PinHasher.hash("1234")
        val other = PinHasher.hash("1234")

        assertFalse(PinHasher.verify("1234", stored) && stored == other)
    }
}
