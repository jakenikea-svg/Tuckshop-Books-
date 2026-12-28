package zw.tuckshopbooks.data.security

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
object PinHasher {

    const val ITERATIONS = 120_000

    fun hash(pin: String, iterations: Int = ITERATIONS): String = ""

    fun verify(pin: String, stored: String): Boolean = false
}
