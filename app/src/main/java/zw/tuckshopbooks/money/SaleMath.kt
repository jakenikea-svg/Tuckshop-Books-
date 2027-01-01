package zw.tuckshopbooks.money

/** One product line in a basket, priced in a single currency. */
data class SaleLine(val unitPrice: Money, val quantity: Int)

/** The numbers a checkout produces, all in the sale's currency. */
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
 * Section 3 of `docs/money-rules.md`, in code.
 *
 * The subtle rule is the cash one: a customer routinely hands over a bigger note, so
 * **only the amount owed is booked** as cash. The remainder is change — never revenue,
 * never credit, never a payment row. Mobile money above the total is refused instead,
 * because change cannot be sent back through it.
 */
object SaleMath {

    fun checkout(
        lines: List<SaleLine>,
        discount: Money,
        cashTendered: Money,
        mobilePaid: Money
    ): Checkout {
        require(lines.isNotEmpty()) { "Basket is empty." }

        val currency = discount.currency
        lines.forEach { line ->
            require(line.quantity > 0) {
                "Quantity must be at least 1 (was ${line.quantity})."
            }
            require(line.unitPrice.currency == currency) {
                "Cannot sell a ${line.unitPrice.currency.code} item in a ${currency.code} sale. " +
                    "USD and ZiG are separate ledgers."
            }
            require(!line.unitPrice.isNegative) { "A unit price cannot be negative." }
        }
        require(cashTendered.currency == currency && mobilePaid.currency == currency) {
            "Payments must be in ${currency.code}."
        }
        require(!cashTendered.isNegative && !mobilePaid.isNegative) {
            "Payment amounts cannot be negative."
        }

        val subtotal = lines.fold(Money.zero(currency)) { running, line ->
            running + line.unitPrice * line.quantity
        }

        require(!discount.isNegative) { "Discount cannot be negative." }
        require(discount <= subtotal) {
            "Discount ${discount.format()} is more than the basket (${subtotal.format()})."
        }

        val total = subtotal - discount
        require(mobilePaid <= total) {
            "Mobile money ${mobilePaid.format()} exceeds the sale total ${total.format()}. " +
                "Change cannot be returned through mobile money — record the excess as cash change instead."
        }

        val owedAfterMobile = total - mobilePaid
        val appliedCash = if (cashTendered <= owedAfterMobile) cashTendered else owedAfterMobile
        val tendered = cashTendered + mobilePaid
        val changeDue = if (tendered > total) tendered - total else Money.zero(currency)
        val creditPortion = total - appliedCash - mobilePaid

        return Checkout(
            subtotal = subtotal,
            discount = discount,
            total = total,
            appliedCash = appliedCash,
            appliedMobile = mobilePaid,
            changeDue = changeDue,
            creditPortion = creditPortion
        )
    }
}
