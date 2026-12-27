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

/**
 * Section 5 of `docs/money-rules.md`.
 *
 * Two rules do the work: COGS comes from the cost **snapshotted on the sold line**, so
 * editing a product's cost later cannot rewrite last month's profit; and stock purchases
 * are reported but **not deducted**, because their cost already arrives through COGS.
 * Deducting both is how a profitable shop gets told it is losing money.
 */
object ProfitMath {

    fun report(
        sales: List<CompletedSale>,
        soldItems: List<SoldItem>,
        expenses: List<ExpenseEntry>
    ): ProfitReport {
        val currency = sales.firstOrNull()?.total?.currency
            ?: soldItems.firstOrNull()?.costPrice?.currency
            ?: expenses.firstOrNull()?.amount?.currency
            ?: CurrencyCode.USD

        val totalSales = sales.fold(Money.zero(currency)) { running, sale -> running + sale.total }
        val estimatedSales = sales.filter { it.isEstimate }
            .fold(Money.zero(currency)) { running, sale -> running + sale.total }
        val costOfGoodsSold = soldItems.fold(Money.zero(currency)) { running, item ->
            running + item.costPrice * item.quantity
        }
        val operatingExpenses = expenses.filter { it.isOperatingExpense }
            .fold(Money.zero(currency)) { running, expense -> running + expense.amount }
        val stockPurchases = expenses.filterNot { it.isOperatingExpense }
            .fold(Money.zero(currency)) { running, expense -> running + expense.amount }

        val grossProfit = totalSales - costOfGoodsSold
        val netProfit = grossProfit - operatingExpenses

        return ProfitReport(
            totalSales = totalSales,
            estimatedSales = estimatedSales,
            costOfGoodsSold = costOfGoodsSold,
            grossProfit = grossProfit,
            operatingExpenses = operatingExpenses,
            stockPurchases = stockPurchases,
            netProfit = netProfit
        )
    }
}
