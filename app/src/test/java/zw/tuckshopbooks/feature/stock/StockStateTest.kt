package zw.tuckshopbooks.feature.stock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class StockStateTest {
    @Test
    fun committedProductIsAddedToTheShelfAndClosesTheFormWithoutDroppingSearch() {
        val before = StockState(
            rows = listOf(StockRow("milk", "Milk", 4)),
            search = "ma",
            isAddingProduct = true,
            isSaving = true,
            error = "old error"
        )

        val after = before.withAddedProduct("maize", "Maize meal", 6)

        assertEquals(listOf("Maize meal", "Milk"), after.rows.map { it.name })
        assertEquals("ma", after.search)
        assertEquals("Maize meal added to the shelf.", after.notice)
        assertFalse(after.isAddingProduct)
        assertFalse(after.isSaving)
        assertNull(after.error)
    }

    @Test
    fun applyingTheSameCommittedResultTwiceDoesNotDuplicateTheShelfRow() {
        val once = StockState().withAddedProduct("milk", "Milk", 3)

        val twice = once.withAddedProduct("milk", "Milk", 3)

        assertEquals(listOf(StockRow("milk", "Milk", 3)), twice.rows)
    }
}
