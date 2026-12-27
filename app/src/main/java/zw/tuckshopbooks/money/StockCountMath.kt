package zw.tuckshopbooks.money

/** A counted product line: what it sells for, and how many the count says were sold. */
data class StockCountLine(val unitPrice: Money, val estimatedSold: Int)

/** Placeholder: `StockCountMathTest` states section 4 of `docs/money-rules.md`. */
object StockCountMath {

    fun estimatedSold(opening: Int, restocked: Int, closing: Int, wasted: Int): Int = 0

    fun estimatedTotal(lines: List<StockCountLine>): Money =
        Money.zero(lines.firstOrNull()?.unitPrice?.currency ?: CurrencyCode.USD)
}
