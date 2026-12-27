package zw.tuckshopbooks.money

/** How the sale was recorded. Estimated sales come from an end-of-day count. */
enum class SaleMode { INDIVIDUAL, STOCK_COUNT }

/** Placeholder: `ReversalMathTest` states section 8 of `docs/money-rules.md`. */
object ReversalMath {

    fun stockAdjustment(mode: SaleMode, soldQuantity: Int): Int = 0
}
