package zw.tuckshopbooks.money

/** What has moved through one till since it opened. Every amount is in the till's currency. */
data class TillMovements(
    val opening: Money,
    val saleReceipts: Money,
    val debtReceipts: Money,
    val expensePayments: Money,
    val counted: Money? = null
)

data class TillBalance(
    val expectedClosing: Money,
    val counted: Money?,
    val variance: Money?
)

/** Placeholder: `TillMathTest` states section 7 of `docs/money-rules.md`. */
object TillMath {

    fun balance(movements: TillMovements): TillBalance = TillBalance(
        expectedClosing = Money.zero(movements.opening.currency),
        counted = movements.counted,
        variance = null
    )
}
