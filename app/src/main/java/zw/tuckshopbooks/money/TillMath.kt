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

/**
 * Section 7 of `docs/money-rules.md`.
 *
 * `expectedClosing = opening + sale receipts + debt receipts − expenses`, and
 * `variance = counted − expected`: positive means the tin holds more than the books say,
 * negative means it is short. Debt receipts count because a repayment puts real money in
 * the tin even though it is not a sale.
 */
object TillMath {

    fun balance(movements: TillMovements): TillBalance {
        val currency = movements.opening.currency
        listOf(
            "sale receipts" to movements.saleReceipts,
            "debt receipts" to movements.debtReceipts,
            "expense payments" to movements.expensePayments
        ).forEach { (label, amount) ->
            require(amount.currency == currency) {
                "This till holds ${currency.code} but $label are in ${amount.currency.code}. " +
                    "Each of the four tills is reconciled on its own."
            }
        }
        movements.counted?.let { counted ->
            require(counted.currency == currency) { "The count must be in ${currency.code}." }
        }

        val expected = movements.opening + movements.saleReceipts +
            movements.debtReceipts - movements.expensePayments
        val variance = movements.counted?.let { it - expected }

        return TillBalance(
            expectedClosing = expected,
            counted = movements.counted,
            variance = variance
        )
    }
}
