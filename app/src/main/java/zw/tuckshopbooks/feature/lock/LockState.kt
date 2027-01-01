package zw.tuckshopbooks.feature.lock

/**
 * The PIN gate. It holds no PIN of its own — the real one is verified against a PBKDF2 hash
 * elsewhere — so this state only knows what the owner has typed, how many times they have
 * been wrong, and what to say about it.
 */
data class LockState(
    val shopName: String = "",
    val pin: String = "",
    val failedAttempts: Int = 0,
    val error: String? = null,
    val isUnlocking: Boolean = false
) {
    val canUnlock: Boolean get() = pin.length == PIN_LENGTH && !isUnlocking
    val isLockedOut: Boolean get() = failedAttempts >= MAX_ATTEMPTS

    companion object {
        const val PIN_LENGTH = 4
        const val MAX_ATTEMPTS = 5
    }
}

data class LockActions(
    val onPinChange: (String) -> Unit = {},
    val onUnlock: () -> Unit = {}
)
