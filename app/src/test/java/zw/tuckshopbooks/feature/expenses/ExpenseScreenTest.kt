package zw.tuckshopbooks.feature.expenses

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/** Money that left the tin: what it was for, and how much. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExpenseScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val rows = listOf(
        ExpenseRow("e1", "Rent", "Shop", Money.of(5000, CurrencyCode.USD)),
        ExpenseRow("e2", "Gas", "Transport", Money.of(300, CurrencyCode.USD))
    )

    @Test
    fun eachExpenseSaysWhatItWasFor() {
        compose.setContent { ExpenseScreen(state = ExpenseState(rows = rows), actions = ExpenseActions()) }

        compose.onNodeWithText("Rent").assertIsDisplayed()
        compose.onNodeWithText("US$50.00").assertIsDisplayed()
    }

    @Test
    fun totalsNeverAddTwoCurrenciesTogether() {
        val mixed = listOf(
            ExpenseRow("e1", "Rent", "Shop", Money.of(5000, CurrencyCode.USD)),
            ExpenseRow("e2", "Gas", "Transport", Money.of(300, CurrencyCode.ZIG))
        )

        val totals = ExpenseState(rows = mixed).totals

        assertEquals(2, totals.size)
        assertEquals(5000L, totals.first { it.currency == CurrencyCode.USD }.minor)
        assertEquals(300L, totals.first { it.currency == CurrencyCode.ZIG }.minor)
    }

    @Test
    fun addingAnExpenseIsHandedToTheCaller() {
        var taps = 0
        compose.setContent {
            ExpenseScreen(state = ExpenseState(rows = rows), actions = ExpenseActions(onAddExpense = { taps++ }))
        }

        compose.onNodeWithText("Add expense").performClick()

        assertEquals(1, taps)
    }

    @Test
    fun nothingRecordedSaysSo() {
        compose.setContent { ExpenseScreen(state = ExpenseState(), actions = ExpenseActions()) }

        compose.onNodeWithText("No expenses recorded").assertIsDisplayed()
    }
}
