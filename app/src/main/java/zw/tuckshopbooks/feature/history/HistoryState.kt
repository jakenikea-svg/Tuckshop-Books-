package zw.tuckshopbooks.feature.history

import zw.tuckshopbooks.money.Money

/** One sale, as it appears in the list of everything that has been sold. */
data class HistoryRow(
    val id: String,
    val saleNumber: String,
    val whenText: String,
    val total: Money,
    val isReversed: Boolean = false
)

data class HistoryState(
    val rows: List<HistoryRow> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val isEmpty: Boolean get() = rows.isEmpty()
}

data class HistoryActions(
    val onOpenSale: (String) -> Unit = {}
)
