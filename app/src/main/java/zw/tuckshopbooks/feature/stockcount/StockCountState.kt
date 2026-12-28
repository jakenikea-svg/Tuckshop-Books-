package zw.tuckshopbooks.feature.stockcount

/** One product being counted: what the books say, and what the owner found. */
data class CountRow(
    val productId: String,
    val name: String,
    val expected: Int,
    val counted: Int? = null
) {
    val variance: Int? get() = counted?.let { it - expected }

    /** What the row says once it has been counted; null while it has not. */
    val varianceText: String?
        get() = when (val difference = variance) {
            null -> null
            0 -> "same as expected"
            1 -> "1 more than expected"
            -1 -> "1 short"
            else -> if (difference > 0) "$difference more than expected" else "${-difference} short"
        }
}

data class StockCountState(
    val rows: List<CountRow> = emptyList(),
    val isSaving: Boolean = false,
    val error: String? = null
) {
    val countedRows: Int get() = rows.count { it.counted != null }

    /** A partial count is not a count: the books only move when every line has a number. */
    val canFinish: Boolean get() = rows.isNotEmpty() && countedRows == rows.size && !isSaving

    val subtitle: String get() = "$countedRows of ${rows.size} counted"
}

data class StockCountActions(
    val onCountedChange: (productId: String, counted: Int) -> Unit = { _, _ -> },
    val onFinish: () -> Unit = {}
)
