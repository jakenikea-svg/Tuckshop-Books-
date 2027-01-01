package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Section 7 of `docs/money-rules.md`: what a till should hold, and the variance. */
class TillMathTest {

    private val usd = CurrencyCode.USD

    private fun money(minor: Long) = Money.of(minor, usd)

    @Test
    fun expectedClosingAddsReceiptsAndSubtractsExpenses() {
        val balance = TillMath.balance(
            TillMovements(
                opening = money(1000),
                saleReceipts = money(5000),
                debtReceipts = money(700),
                expensePayments = money(200)
            )
        )

        assertEquals(money(6500), balance.expectedClosing)
        assertNull("No count yet, so no variance", balance.variance)
    }

    @Test
    fun aFullTinHasNoVariance() {
        val balance = TillMath.balance(
            TillMovements(money(1000), money(500), money(0), money(0), counted = money(1500))
        )

        assertEquals(money(1500), balance.expectedClosing)
        assertEquals(money(1500), balance.counted)
        assertEquals(money(0), balance.variance)
    }

    @Test
    fun aShortTinHasANegativeVarianceAndASurplusPositive() {
        val short = TillMath.balance(
            TillMovements(money(1000), money(500), money(0), money(0), counted = money(1400))
        )
        val over = TillMath.balance(
            TillMovements(money(1000), money(500), money(0), money(0), counted = money(1600))
        )

        assertEquals(money(-100), short.variance)
        assertEquals(money(100), over.variance)
    }

    @Test
    fun expensesSpentFromTheTinLowerTheExpectation() {
        val balance = TillMath.balance(
            TillMovements(money(0), money(1000), money(0), money(900), counted = money(100))
        )

        assertEquals(money(100), balance.expectedClosing)
        assertEquals(money(0), balance.variance)
    }

    @Test
    fun refusesMovementsInAnotherCurrency() {
        assertThrows(IllegalArgumentException::class.java) {
            TillMath.balance(
                TillMovements(
                    opening = money(100),
                    saleReceipts = Money.of(100, CurrencyCode.ZIG),
                    debtReceipts = money(0),
                    expensePayments = money(0)
                )
            )
        }
    }
}
