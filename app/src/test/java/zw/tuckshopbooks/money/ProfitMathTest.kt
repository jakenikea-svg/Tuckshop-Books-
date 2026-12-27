package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Section 5 of `docs/money-rules.md`: profit, and why stock purchases are not an expense. */
class ProfitMathTest {

    private val usd = CurrencyCode.USD

    private fun money(minor: Long) = Money.of(minor, usd)

    private fun report(
        sales: List<CompletedSale> = emptyList(),
        items: List<SoldItem> = emptyList(),
        expenses: List<ExpenseEntry> = emptyList()
    ) = ProfitMath.report(sales, items, expenses)

    @Test
    fun emptyBooksReportZeros() {
        val result = report()

        assertEquals(money(0), result.totalSales)
        assertEquals(money(0), result.grossProfit)
        assertEquals(money(0), result.netProfit)
    }

    @Test
    fun grossProfitIsSalesMinusCostOfGoodsSold() {
        val result = report(
            sales = listOf(CompletedSale(money(1000))),
            items = listOf(SoldItem(costPrice = money(400), quantity = 1))
        )

        assertEquals(money(1000), result.totalSales)
        assertEquals(money(400), result.costOfGoodsSold)
        assertEquals(money(600), result.grossProfit)
        assertEquals(money(600), result.netProfit)
    }

    @Test
    fun stockPurchasesAreNotDeductedTwice() {
        // Their cost already arrives through COGS when the goods sell.
        val result = report(
            sales = listOf(CompletedSale(money(1000))),
            items = listOf(SoldItem(costPrice = money(400), quantity = 1)),
            expenses = listOf(
                ExpenseEntry(amount = money(100), isOperatingExpense = true),
                ExpenseEntry(amount = money(300), isOperatingExpense = false)
            )
        )

        assertEquals(money(100), result.operatingExpenses)
        assertEquals(money(300), result.stockPurchases)
        assertEquals(money(600), result.grossProfit)
        assertEquals(money(500), result.netProfit)
    }

    @Test
    fun reportsEstimatedSalesSeparatelyButInsideTheTotal() {
        val result = report(
            sales = listOf(
                CompletedSale(money(500), isEstimate = true),
                CompletedSale(money(500), isEstimate = false)
            )
        )

        assertEquals(money(1000), result.totalSales)
        assertEquals(money(500), result.estimatedSales)
    }

    @Test
    fun costsUseTheQuantitySoldNotTheUnitCost() {
        val result = report(
            sales = listOf(CompletedSale(money(1000))),
            items = listOf(SoldItem(costPrice = money(150), quantity = 4))
        )

        assertEquals(money(600), result.costOfGoodsSold)
        assertEquals(money(400), result.grossProfit)
    }

    @Test
    fun aLossIsNegativeNotClamped() {
        val result = report(
            sales = listOf(CompletedSale(money(100))),
            items = listOf(SoldItem(costPrice = money(400), quantity = 1))
        )

        assertEquals(money(-300), result.grossProfit)
        assertEquals(true, result.netProfit.isNegative)
    }

    @Test
    fun refusesToMixCurrenciesInOneReport() {
        assertThrows(IllegalArgumentException::class.java) {
            report(
                sales = listOf(CompletedSale(money(100)), CompletedSale(Money.of(100, CurrencyCode.ZIG))),
                items = emptyList()
            )
        }
    }

    @Test
    fun averageMarginIsNotInventedWhenThereAreNoSales() {
        val result = report(sales = emptyList(), items = listOf(SoldItem(money(100), 1)))

        assertEquals(money(0), result.totalSales)
        assertEquals(money(100), result.costOfGoodsSold)
        assertEquals(money(-100), result.grossProfit)
    }
}
