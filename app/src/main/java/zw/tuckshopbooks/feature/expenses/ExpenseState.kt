package zw.tuckshopbooks.feature.expenses

import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/** One thing the shop paid for. */
data class ExpenseRow(
    val id: String,
    val label: String,
    val category: String,
    val amount: Money
)

data class ExpenseState(
    val rows: List<ExpenseRow> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val isEmpty: Boolean get() = rows.isEmpty()

    /**
     * Per currency, never summed together: a US$50 rent and a ZiG 500 gas bill are two
     * numbers, and adding them would invent one the owner cannot spend.
     */
    val totals: List<Money>
        get() = rows.map { it.amount }
            .groupBy { it.currency }
            .map { (currency, amounts) ->
                Money.of(amounts.sumOf { it.minor }, currency)
            }
}

data class ExpenseActions(
    val onAddExpense: () -> Unit = {},
    val onOpenExpense: (String) -> Unit = {}
)
