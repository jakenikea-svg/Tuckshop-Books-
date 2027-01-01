package zw.tuckshopbooks.feature.debts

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

/**
 * Who owes the shop, how much, and for how long — the screen a shopkeeper opens when they are
 * deciding whether to lend to a neighbour again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class DebtsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val rows = listOf(
        DebtRow("cust-1", "Tendai", Money.of(1250, CurrencyCode.USD), daysOwing = 12)
    )

    @Test
    fun eachCustomerShowsWhatTheyOwe() {
        compose.setContent { DebtsScreen(state = DebtsState(rows = rows), actions = DebtsActions()) }

        compose.onNodeWithText("Tendai").assertIsDisplayed()
        compose.onNodeWithText("US$12.50").assertIsDisplayed()
    }

    @Test
    fun anOldDebtSaysHowLongItHasBeenOwing() {
        compose.setContent { DebtsScreen(state = DebtsState(rows = rows), actions = DebtsActions()) }

        compose.onNodeWithText("owing for 12 days").assertIsDisplayed()
    }

    @Test
    fun aDebtTakenTodayDoesNotSayZeroDays() {
        val today = listOf(DebtRow("cust-1", "Tendai", Money.of(1250, CurrencyCode.USD), daysOwing = 0))
        compose.setContent { DebtsScreen(state = DebtsState(rows = today), actions = DebtsActions()) }

        compose.onNodeWithText("Tendai").assertIsDisplayed()
        compose.onNodeWithText("owing for 0 days").assertDoesNotExist()
    }

    @Test
    fun nobodyOwingSaysSo() {
        compose.setContent { DebtsScreen(state = DebtsState(), actions = DebtsActions()) }

        compose.onNodeWithText("Nobody owes the shop money").assertIsDisplayed()
    }

    @Test
    fun openingACustomerHandsOverTheirId() {
        var opened: String? = null
        compose.setContent {
            DebtsScreen(state = DebtsState(rows = rows), actions = DebtsActions(onOpenCustomer = { opened = it }))
        }

        compose.onNodeWithText("Tendai").performClick()

        assertEquals("cust-1", opened)
    }
}
