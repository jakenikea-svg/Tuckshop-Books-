package zw.tuckshopbooks.feature.stock

import zw.tuckshopbooks.money.CurrencyCode

/** One product on the shelf, as the Stock screen says it. */
data class StockRow(
    val id: String,
    val name: String,
    val onHand: Int
) {
    val isLow: Boolean get() = onHand <= StockState.LOW_STOCK_THRESHOLD
    val onHandText: String get() = "$onHand on hand"
}

data class StockState(
    val currency: CurrencyCode = CurrencyCode.USD,
    val rows: List<StockRow> = emptyList(),
    val search: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
) {
    /** Filtered by what the shopkeeper typed; the full list is kept so clearing it restores. */
    val visibleRows: List<StockRow>
        get() = if (search.isBlank()) rows else rows.filter { it.name.contains(search.trim(), true) }

    val lowCount: Int get() = rows.count { it.isLow }

    val emptyMessage: String
        get() = if (rows.isEmpty()) "No products yet" else "Nothing matches \"${search.trim()}\""

    companion object {
        /** At or below this, the row is called out rather than left for the count sheet. */
        const val LOW_STOCK_THRESHOLD = 5
    }
}

data class StockActions(
    val onSearchChange: (String) -> Unit = {},
    val onAddProduct: () -> Unit = {},
    val onOpenProduct: (String) -> Unit = {}
)
