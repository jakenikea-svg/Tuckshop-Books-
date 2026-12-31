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

/** Editable fields for a new product; prices remain text until the money layer parses them. */
data class StockProductDraft(
    val name: String = "",
    val category: String = "General",
    val unit: String = "Piece",
    val currency: CurrencyCode = CurrencyCode.USD,
    val costPrice: String = "",
    val sellingPrice: String = "",
    val openingQuantity: String = "0",
    val lowStockLevel: String = "5"
)

data class StockState(
    val currency: CurrencyCode = CurrencyCode.USD,
    val rows: List<StockRow> = emptyList(),
    val search: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isAddingProduct: Boolean = false,
    val isSaving: Boolean = false,
    val draft: StockProductDraft = StockProductDraft(),
    val notice: String? = null
) {
    /** Filtered by what the shopkeeper typed; the full list is kept so clearing it restores. */
    val visibleRows: List<StockRow>
        get() = if (search.isBlank()) rows else rows.filter { it.name.contains(search.trim(), true) }

    val lowCount: Int get() = rows.count { it.isLow }

    /** "1 product", not "1 products" — the subtitle is read at a glance. */
    val countText: String
        get() = if (rows.size == 1) "1 product" else "${rows.size} products"

    val lowText: String
        get() = when (lowCount) {
            0 -> "none running low"
            1 -> "1 running low"
            else -> "$lowCount running low"
        }

    val emptyMessage: String
        get() = if (rows.isEmpty()) "No products yet" else "Nothing matches \"${search.trim()}\""

    /** Reflect a committed create locally; a later screen refresh must not make it look unsaved. */
    fun withAddedProduct(id: String, name: String, onHand: Int): StockState {
        val row = StockRow(id = id, name = name, onHand = onHand)
        return copy(
            rows = (rows.filterNot { it.id == id } + row).sortedBy { it.name },
            isAddingProduct = false,
            isSaving = false,
            error = null,
            notice = "$name added to the shelf."
        )
    }

    companion object {
        /** At or below this, the row is called out rather than left for the count sheet. */
        const val LOW_STOCK_THRESHOLD = 5
    }
}

data class StockActions(
    val onSearchChange: (String) -> Unit = {},
    val onAddProduct: () -> Unit = {},
    val onOpenProduct: (String) -> Unit = {},
    val onDraftChange: (StockProductDraft) -> Unit = {},
    val onSaveProduct: (StockProductDraft) -> Unit = {},
    val onCancelAdd: () -> Unit = {}
)
