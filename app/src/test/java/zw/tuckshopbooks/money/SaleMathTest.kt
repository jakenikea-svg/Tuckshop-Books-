package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Section 3 of `docs/money-rules.md`, as tests. The cash-change cases are the ones the
 * 1.1.0 release fixed; they must stay fixed.
 */
class SaleMathTest {

    private val usd = CurrencyCode.USD
    private val zig = CurrencyCode.ZIG

    private fun money(minor: Long) = Money.of(minor, usd)

    private fun line(unitPriceMinor: Long, quantity: Int) = SaleLine(money(unitPriceMinor), quantity)

    @Test
    fun chargesTheSubtotalAndNothingElseWhenPaidExactly() {
        val checkout = SaleMath.checkout(
            lines = listOf(line(120, 2)),
            discount = money(0),
            cashTendered = money(240),
            mobilePaid = money(0)
        )

        assertEquals(money(240), checkout.subtotal)
        assertEquals(money(240), checkout.total)
        assertEquals(money(240), checkout.appliedCash)
        assertEquals(money(0), checkout.changeDue)
        assertEquals(money(0), checkout.creditPortion)
    }

    @Test
    fun handsBackChangeWhenANoteIsBiggerThanTheTotal() {
        // US$5 note for a US$2.40 basket: only what is owed is booked, the rest is change.
        val checkout = SaleMath.checkout(
            lines = listOf(line(120, 2)),
            discount = money(0),
            cashTendered = money(500),
            mobilePaid = money(0)
        )

        assertEquals(money(240), checkout.appliedCash)
        assertEquals(money(260), checkout.changeDue)
        assertEquals(money(0), checkout.creditPortion)
    }

    @Test
    fun splitsCashAndMobileAndStillGivesChange() {
        val checkout = SaleMath.checkout(
            lines = listOf(line(200, 1)),
            discount = money(0),
            cashTendered = money(80),
            mobilePaid = money(150)
        )

        assertEquals(money(200), checkout.total)
        assertEquals(money(50), checkout.appliedCash)
        assertEquals(money(150), checkout.appliedMobile)
        assertEquals(money(30), checkout.changeDue)
        assertEquals(money(0), checkout.creditPortion)
    }

    @Test
    fun putsTheUnpaidRemainderOnCredit() {
        val checkout = SaleMath.checkout(
            lines = listOf(line(1000, 2)),
            discount = money(0),
            cashTendered = money(500),
            mobilePaid = money(0)
        )

        assertEquals(money(2000), checkout.total)
        assertEquals(money(500), checkout.appliedCash)
        assertEquals(money(1500), checkout.creditPortion)
        assertEquals(money(0), checkout.changeDue)
    }

    @Test
    fun appliesADiscountBeforePayments() {
        val checkout = SaleMath.checkout(
            lines = listOf(line(1000, 1)),
            discount = money(250),
            cashTendered = money(1000),
            mobilePaid = money(0)
        )

        assertEquals(money(1000), checkout.subtotal)
        assertEquals(money(250), checkout.discount)
        assertEquals(money(750), checkout.total)
        assertEquals(money(750), checkout.appliedCash)
        assertEquals(money(250), checkout.changeDue)
    }

    @Test
    fun rejectsADiscountLargerThanTheBasket() {
        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(listOf(line(100, 1)), money(101), money(0), money(0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(listOf(line(100, 1)), money(-1), money(0), money(0))
        }
    }

    @Test
    fun rejectsMobileMoneyAboveTheTotal() {
        // Change cannot be handed back through mobile money.
        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(listOf(line(150, 1)), money(0), money(0), money(500))
        }
    }

    @Test
    fun rejectsNegativePaymentsAnEmptyBasketAndNonPositiveQuantities() {
        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(listOf(line(100, 1)), money(0), money(-1), money(0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(emptyList(), money(0), money(0), money(0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(listOf(line(100, 0)), money(0), money(0), money(0))
        }
    }

    @Test
    fun refusesALinePricedInAnotherCurrency() {
        val zigLine = SaleLine(Money.of(1000, zig), 1)

        assertThrows(IllegalArgumentException::class.java) {
            SaleMath.checkout(listOf(line(100, 1), zigLine), money(0), money(0), money(0))
        }
    }
}
