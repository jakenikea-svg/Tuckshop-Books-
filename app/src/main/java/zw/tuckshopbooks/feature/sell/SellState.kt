package zw.tuckshopbooks.feature.sell

import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/** A product as the sell screen needs it: enough to price a line, not the whole record. */
data class SellProduct(
    val id: String,
    val name: String,
    val unitPrice: Money,
    val onHand: Int
) {
    val isOutOfStock: Boolean get() = onHand <= 0

    /** Shown next to the name when the shelf cannot cover one more: "3 left". */
    val stockLabel: String? get() = when {
        onHand <= 0 -> "Out of stock"
        onHand <= LOW_STOCK_THRESHOLD -> "$onHand left"
        else -> null
    }

    companion object {
        const val LOW_STOCK_THRESHOLD = 5
    }
}

/** One line in the basket. The line total is derived, never stored, so it cannot drift. */
data class SellLine(
    val productId: String,
    val name: String,
    val unitPrice: Money,
    val quantity: Int
) {
    val lineTotal: Money get() = unitPrice * quantity
}

/**
 * The sell screen's state, one currency at a time.
 *
 * A basket holds one currency because `SaleMath` refuses to mix them; the screen makes that
 * impossible to get wrong by switching currency clearing the basket rather than re-pricing it.
 */
data class SellState(
    val currency: CurrencyCode = CurrencyCode.USD,
    val products: List<SellProduct> = emptyList(),
    val basket: List<SellLine> = emptyList(),
    val discount: Money = Money.zero(CurrencyCode.USD),
    val isRecording: Boolean = false
) {
    val subtotal: Money
        get() = basket.fold(Money.zero(currency)) { running, line -> running + line.lineTotal }

    val total: Money
        get() = subtotal - discount

    val canCharge: Boolean
        get() = basket.isNotEmpty() && !isRecording

    val itemCount: Int get() = basket.sumOf { it.quantity }
}

/** What the sell screen can ask the app to do. */
data class SellActions(
    val onAddProduct: (String) -> Unit = {},
    val onRemoveLine: (String) -> Unit = {},
    val onCurrencyChange: (CurrencyCode) -> Unit = {},
    val onCharge: () -> Unit = {}
)
