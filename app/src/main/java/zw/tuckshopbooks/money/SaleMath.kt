package zw.tuckshopbooks.money

/**
 * One product line in a basket, priced in a single currency.
 */
data class SaleLine(val unitPrice: Money, val quantity: Int)

/**
 * The numbers a checkout produces, all in the sale's currency.
 */
data class Checkout(
    val subtotal: Money,
    val discount: Money,
    val total: Money,
    val appliedCash: Money,
    val appliedMobile: Money,
    val changeDue: Money,
    val creditPortion: Money
)

/**
 * Placeholder: `SaleMathTest` states the rules; implementing is the next commit.
 */
object SaleMath {

    fun checkout(
        lines: List<SaleLine>,
        discount: Money,
        cashTendered: Money,
        mobilePaid: Money
    ): Checkout = Checkout(
        subtotal = Money.zero(discount.currency),
        discount = Money.zero(discount.currency),
        total = Money.zero(discount.currency),
        appliedCash = Money.zero(discount.currency),
        appliedMobile = Money.zero(discount.currency),
        changeDue = Money.zero(discount.currency),
        creditPortion = Money.zero(discount.currency)
    )
}
