package zw.tuckshopbooks.money

/** A completed credit sale: what it was for, what has been paid against it, and when. */
data class CreditSale(
    val id: String,
    val total: Money,
    val paidOnSale: Money,
    val createdAtMillis: Long
)

/** Money handed to the shop against a customer's balance. Not revenue. */
data class Repayment(val amount: Money, val createdAtMillis: Long)

data class CreditPosition(
    val balance: Money,
    val oldestUnpaidSaleMillis: Long?,
    val isOverdue: Boolean
)

/** Placeholder: `CreditMathTest` states section 6 of `docs/money-rules.md`. */
object CreditMath {

    const val OVERDUE_DAYS = 14L

    fun position(
        sales: List<CreditSale>,
        repayments: List<Repayment>,
        nowMillis: Long,
        overdueDays: Long = OVERDUE_DAYS
    ): CreditPosition = CreditPosition(
        balance = Money.zero(sales.firstOrNull()?.total?.currency ?: CurrencyCode.USD),
        oldestUnpaidSaleMillis = null,
        isOverdue = false
    )
}
