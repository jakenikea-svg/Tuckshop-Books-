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

/**
 * Section 6 of `docs/money-rules.md`.
 *
 * Repayments are **allocated FIFO** — oldest unpaid sale first — before anything is called
 * overdue. Without that, a customer who settled a month-old debt and bought bread
 * yesterday looks overdue the moment the old sale ages past 14 days, which is both wrong
 * and insulting to the customer.
 */
object CreditMath {

    const val OVERDUE_DAYS = 14L

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    fun position(
        sales: List<CreditSale>,
        repayments: List<Repayment>,
        nowMillis: Long,
        overdueDays: Long = OVERDUE_DAYS
    ): CreditPosition {
        val currency = sales.firstOrNull()?.total?.currency
            ?: repayments.firstOrNull()?.amount?.currency
            ?: CurrencyCode.USD

        sales.forEach { sale ->
            require(sale.total.currency == currency && sale.paidOnSale.currency == currency) {
                "A ledger holds one currency. Found ${sale.total.currency.code} " +
                    "alongside ${currency.code}."
            }
        }
        repayments.forEach { repayment ->
            require(repayment.amount.currency == currency) {
                "A ${repayment.amount.currency.code} repayment cannot settle ${currency.code} debt."
            }
        }

        require(repayments.none { it.amount.isNegative }) { "A repayment cannot be negative." }

        // Repayments are a pool spent oldest-first; a repayment's own date does not decide
        // which sale it clears.
        var pool = repayments.fold(Money.zero(currency)) { running, repayment ->
            running + repayment.amount
        }

        var outstanding = Money.zero(currency)
        var oldestUnpaidSaleMillis: Long? = null
        var overdue = false

        val oldestFirst = sales.sortedWith(compareBy({ it.createdAtMillis }, { it.id }))
        for (sale in oldestFirst) {
            val unpaidOnSale = (sale.total - sale.paidOnSale).coerceNonNegative()
            if (unpaidOnSale.isZero) continue

            val applied = if (pool <= unpaidOnSale) pool else unpaidOnSale
            pool -= applied
            val remaining = unpaidOnSale - applied
            if (remaining.isZero) continue

            outstanding += remaining
            if (oldestUnpaidSaleMillis == null) oldestUnpaidSaleMillis = sale.createdAtMillis
            if (nowMillis - sale.createdAtMillis > overdueDays * MILLIS_PER_DAY) overdue = true
        }

        return CreditPosition(
            balance = outstanding,
            oldestUnpaidSaleMillis = oldestUnpaidSaleMillis,
            isOverdue = overdue
        )
    }

    private fun Money.coerceNonNegative(): Money = if (isNegative) Money.zero(currency) else this
}
