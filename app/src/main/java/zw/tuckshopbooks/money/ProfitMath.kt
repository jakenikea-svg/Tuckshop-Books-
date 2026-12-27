package zw.tuckshopbooks.money

/** A completed sale, as far as profit is concerned. Estimated sales are reported apart. */
data class CompletedSale(val total: Money, val isEstimate: Boolean = false)

/** A sold line, carrying the cost it was sold at (snapshotted, never re-read). */
data class SoldItem(val costPrice: Money, val quantity: Int)

/** An expense, with the category's accounting treatment already decided by the caller. */
data class ExpenseEntry(val amount: Money, val isOperatingExpense: Boolean)

data class ProfitReport(
    val totalSales: Money,
    val estimatedSales: Money,
    val costOfGoodsSold: Money,
    val grossProfit: Money,
    val operatingExpenses: Money,
    val stockPurchases: Money,
    val netProfit: Money
)

/** Placeholder: `ProfitMathTest` states section 5 of `docs/money-rules.md`. */
object ProfitMath {

    fun report(
        sales: List<CompletedSale>,
        soldItems: List<SoldItem>,
        expenses: List<ExpenseEntry>
    ): ProfitReport {
        val zero = Money.zero(CurrencyCode.USD)
        return ProfitReport(zero, zero, zero, zero, zero, zero, zero)
    }
}
