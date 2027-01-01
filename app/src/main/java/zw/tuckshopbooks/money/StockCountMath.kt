package zw.tuckshopbooks.money

/** A counted product line: what it sells for, and how many the count says were sold. */
data class StockCountLine(val unitPrice: Money, val estimatedSold: Int)

/**
 * Section 4 of `docs/money-rules.md`: turning a physical count into sales.
 *
 * The subtraction is clamped at zero on purpose. If more stock is on the shelf than the
 * arithmetic expects, the count (or a restock entry) is wrong — inventing negative sales
 * would corrupt the day's takings instead of just being visibly odd.
 */
object StockCountMath {

    fun estimatedSold(opening: Int, restocked: Int, closing: Int, wasted: Int): Int =
        (opening + restocked - closing - wasted).coerceAtLeast(0)

    fun estimatedTotal(lines: List<StockCountLine>): Money {
        if (lines.isEmpty()) return Money.zero(CurrencyCode.USD)

        val currency = lines.first().unitPrice.currency
        lines.forEach { line ->
            require(line.unitPrice.currency == currency) {
                "A count cannot mix ${currency.code} and ${line.unitPrice.currency.code} products. " +
                    "Each currency is reconciled on its own."
            }
        }

        return lines.fold(Money.zero(currency)) { running, line ->
            running + line.unitPrice * line.estimatedSold
        }
    }
}
