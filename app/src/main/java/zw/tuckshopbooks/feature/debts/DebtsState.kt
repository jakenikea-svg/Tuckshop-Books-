package zw.tuckshopbooks.feature.debts

import zw.tuckshopbooks.money.Money

/** One customer who owes the shop money. */
data class DebtRow(
    val customerId: String,
    val customerName: String,
    val owing: Money,
    val daysOwing: Int = 0
) {
    /** Null on a debt taken today: "owing for 0 days" is worse than saying nothing. */
    val owesSince: String?
        get() = when {
            daysOwing <= 0 -> null
            daysOwing == 1 -> "owing for 1 day"
            else -> "owing for $daysOwing days"
        }
}

data class DebtsState(
    val rows: List<DebtRow> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val isEmpty: Boolean get() = rows.isEmpty()

    val subtitle: String
        get() = when (rows.size) {
            0 -> "Nobody owes the shop"
            1 -> "1 customer owes the shop"
            else -> "${rows.size} customers owe the shop"
        }
}

data class DebtsActions(
    val onOpenCustomer: (String) -> Unit = {},
    val onLend: () -> Unit = {}
)
