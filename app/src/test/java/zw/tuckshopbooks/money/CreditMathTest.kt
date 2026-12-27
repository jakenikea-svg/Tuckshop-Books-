package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DAY = 24L * 60L * 60L * 1000L

/**
 * Section 6 of `docs/money-rules.md`. The FIFO test is the one that matters: 1.1.0 shipped
 * a rule where a customer who cleared an old balance and bought again yesterday was marked
 * overdue, because repayments were not allocated to the oldest sale first.
 */
class CreditMathTest {

    private val usd = CurrencyCode.USD

    private fun money(minor: Long) = Money.of(minor, usd)

    private fun sale(id: String, totalMinor: Long, daysAgo: Long, paidMinor: Long = 0L) = CreditSale(
        id = id,
        total = money(totalMinor),
        paidOnSale = money(paidMinor),
        createdAtMillis = 1_000_000_000_000L - daysAgo * DAY
    )

    private val now = 1_000_000_000_000L

    @Test
    fun aCustomerWithNoDebtOwesNothing() {
        val position = CreditMath.position(emptyList(), emptyList(), now)

        assertEquals(money(0), position.balance)
        assertNull(position.oldestUnpaidSaleMillis)
        assertFalse(position.isOverdue)
    }

    @Test
    fun balanceIsWhatWasNotPaidOnTheSale() {
        val position = CreditMath.position(
            sales = listOf(sale("s1", totalMinor = 1000, daysAgo = 2, paidMinor = 400)),
            repayments = emptyList(),
            nowMillis = now
        )

        assertEquals(money(600), position.balance)
        assertFalse(position.isOverdue)
    }

    @Test
    fun repaymentsReduceTheBalanceAndNeverGoBelowZero() {
        val position = CreditMath.position(
            sales = listOf(sale("s1", 1000, daysAgo = 1)),
            repayments = listOf(Repayment(money(1500), now - DAY)),
            nowMillis = now
        )

        assertEquals(money(0), position.balance)
        assertNull(position.oldestUnpaidSaleMillis)
    }

    @Test
    fun aSaleOlderThanFourteenDaysWithMoneyOutstandingIsOverdue() {
        val position = CreditMath.position(
            sales = listOf(sale("s1", 1000, daysAgo = 15)),
            repayments = emptyList(),
            nowMillis = now
        )

        assertTrue(position.isOverdue)
        assertEquals(now - 15 * DAY, position.oldestUnpaidSaleMillis)
    }

    @Test
    fun exactlyFourteenDaysIsNotYetOverdueButFifteenIs() {
        val fourteen = CreditMath.position(listOf(sale("s1", 1000, daysAgo = 14)), emptyList(), now)
        val fifteen = CreditMath.position(listOf(sale("s1", 1000, daysAgo = 15)), emptyList(), now)

        assertFalse("14 days is the boundary, not the trigger", fourteen.isOverdue)
        assertTrue(fifteen.isOverdue)
    }

    @Test
    fun repaymentsClearTheOldestSaleFirst() {
        // Old sale settled by the repayment, new sale unpaid: the customer is not overdue.
        val position = CreditMath.position(
            sales = listOf(
                sale("old", totalMinor = 1000, daysAgo = 40),
                sale("new", totalMinor = 800, daysAgo = 1)
            ),
            repayments = listOf(Repayment(money(1000), now - 30 * DAY)),
            nowMillis = now
        )

        assertEquals(money(800), position.balance)
        assertFalse("The old sale is settled; only yesterday's is unpaid", position.isOverdue)
        assertEquals(now - 1 * DAY, position.oldestUnpaidSaleMillis)
    }

    @Test
    fun aPartialRepaymentLeavesTheOldSaleUnpaid() {
        val position = CreditMath.position(
            sales = listOf(
                sale("old", totalMinor = 1000, daysAgo = 40),
                sale("new", totalMinor = 800, daysAgo = 1)
            ),
            repayments = listOf(Repayment(money(400), now - 30 * DAY)),
            nowMillis = now
        )

        assertEquals(money(1400), position.balance)
        assertTrue(position.isOverdue)
        assertEquals(now - 40 * DAY, position.oldestUnpaidSaleMillis)
    }

    @Test
    fun refusesToMixCurrenciesInOneCustomersLedger() {
        assertThrows(IllegalArgumentException::class.java) {
            CreditMath.position(
                sales = listOf(
                    CreditSale("a", money(1000), money(0), now),
                    CreditSale("b", Money.of(1000, CurrencyCode.ZIG), Money.of(0, CurrencyCode.ZIG), now)
                ),
                repayments = emptyList(),
                nowMillis = now
            )
        }
    }
}
