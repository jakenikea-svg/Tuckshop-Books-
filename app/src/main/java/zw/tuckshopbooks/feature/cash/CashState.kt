package zw.tuckshopbooks.feature.cash

import zw.tuckshopbooks.money.Money

/**
 * The cash tin, not the bank: what should be in it after today's sales, and what the owner
 * counted with their own hands.
 *
 * `counted == null` means nobody has counted yet — never a stand-in zero, because a tin that
 * was never counted is not a tin that balances.
 */
data class CashState(
    val expected: Money? = null,
    val counted: Money? = null,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val hasCount: Boolean get() = counted != null

    /** Null unless both sides exist in the same currency and were actually counted. */
    val difference: Money?
        get() {
            val expectedTin = expected ?: return null
            val countedTin = counted ?: return null
            if (expectedTin.currency != countedTin.currency) return null
            return countedTin - expectedTin
        }

    val balances: Boolean
        get() = difference?.minor == 0L
}

data class CashActions(
    val onStartCounting: () -> Unit = {},
    val onCountedChange: (Long) -> Unit = {}
)
