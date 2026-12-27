package zw.tuckshopbooks.money

/** How the sale was recorded. Estimated sales come from an end-of-day count. */
enum class SaleMode { INDIVIDUAL, STOCK_COUNT }

/**
 * Section 8 of `docs/money-rules.md`: what a reversal does to stock.
 *
 * An individual sale deducted stock at checkout, so reversing it gives the units back. An
 * estimated sale never deducted anything — the count already set the quantity to what is
 * physically on the shelf — so reversing it must change nothing. 1.1.0 added the estimate
 * back and invented stock that did not exist.
 */
object ReversalMath {

    fun stockAdjustment(mode: SaleMode, soldQuantity: Int): Int {
        require(soldQuantity >= 0) { "A sold quantity cannot be negative (was $soldQuantity)." }
        return when (mode) {
            SaleMode.INDIVIDUAL -> soldQuantity
            SaleMode.STOCK_COUNT -> 0
        }
    }
}
