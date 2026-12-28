package zw.tuckshopbooks.feature.ledger

import zw.tuckshopbooks.money.Money

/** One line in a customer's book: what they took, or what they paid. */
data class LedgerEntry(
    val id: String,
    val whenText: String,
    val description: String,
    val amount: Money,
    val isPayment: Boolean = false
)

data class LedgerState(
    val customerName: String = "",
    val entries: List<LedgerEntry> = emptyList(),
    val owes: Money? = null,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val isEmpty: Boolean get() = entries.isEmpty()

    val owesText: String
        get() = when {
            owes == null -> "Nothing owing"
            owes!!.minor == 0L -> "Paid up"
            else -> "Owing"
        }
}

data class LedgerActions(
    val onRecordPayment: () -> Unit = {},
    val onAddCredit: () -> Unit = {}
)
