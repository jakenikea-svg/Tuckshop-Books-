package zw.tuckshopbooks.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Section 8 of `docs/money-rules.md`. 1.1.0 shipped the phantom-stock bug: reversing an
 * estimated sale added the estimated quantity back on top of the physical count.
 */
class ReversalMathTest {

    @Test
    fun reversingAnIndividualSalePutsTheStockBack() {
        assertEquals(3, ReversalMath.stockAdjustment(SaleMode.INDIVIDUAL, soldQuantity = 3))
    }

    @Test
    fun reversingAnEstimatedSaleChangesNoStock() {
        // The count already set the quantity physically; adding it back invents stock.
        assertEquals(0, ReversalMath.stockAdjustment(SaleMode.STOCK_COUNT, soldQuantity = 3))
    }

    @Test
    fun zeroSoldAdjustsNothing() {
        assertEquals(0, ReversalMath.stockAdjustment(SaleMode.INDIVIDUAL, soldQuantity = 0))
    }

    @Test
    fun refusesANegativeQuantity() {
        assertThrows(IllegalArgumentException::class.java) {
            ReversalMath.stockAdjustment(SaleMode.INDIVIDUAL, soldQuantity = -1)
        }
    }
}
