package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Section 4 of `docs/money-rules.md`: the end-of-day count, and what it implies was sold. */
class StockCountMathTest {

    private val usd = CurrencyCode.USD

    private fun money(minor: Long) = Money.of(minor, usd)

    @Test
    fun estimatesSalesFromOpeningRestockClosingAndWastage() {
        // 10 on the shelf + 6 restocked - 4 counted - 1 broken = 11 sold.
        assertEquals(11, StockCountMath.estimatedSold(opening = 10, restocked = 6, closing = 4, wasted = 1))
    }

    @Test
    fun neverEstimatesANegativeSale() {
        // More stock counted than the arithmetic expects: the count is wrong, not the shelf.
        assertEquals(0, StockCountMath.estimatedSold(opening = 5, restocked = 0, closing = 9, wasted = 0))
    }

    @Test
    fun totalsTheEstimatePerCurrency() {
        val total = StockCountMath.estimatedTotal(
            listOf(
                StockCountLine(unitPrice = money(120), estimatedSold = 11),
                StockCountLine(unitPrice = money(50), estimatedSold = 4)
            )
        )

        assertEquals(money(1320 + 200), total)
    }

    @Test
    fun anEmptyCountTotalsZero() {
        assertEquals(Money.zero(usd), StockCountMath.estimatedTotal(emptyList()))
    }

    @Test
    fun refusesToTotalTwoCurrenciesTogether() {
        assertThrows(IllegalArgumentException::class.java) {
            StockCountMath.estimatedTotal(
                listOf(
                    StockCountLine(money(120), 1),
                    StockCountLine(Money.of(1000, CurrencyCode.ZIG), 1)
                )
            )
        }
    }
}
