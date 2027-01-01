package zw.tuckshopbooks.feature.history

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

/** What sold, newest first, with the cancelled ones still in the list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class HistoryScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val rows = listOf(
        HistoryRow("s1", "S-0002", "Today 09:14", Money.of(1250, CurrencyCode.USD)),
        HistoryRow("s2", "S-0001", "Today 08:02", Money.of(800, CurrencyCode.USD), isReversed = true)
    )

    @Test
    fun eachSaleShowsItsNumberAndTotal() {
        compose.setContent { HistoryScreen(state = HistoryState(rows = rows), actions = HistoryActions()) }

        compose.onNodeWithText("S-0002").assertIsDisplayed()
        compose.onNodeWithText("US$12.50").assertIsDisplayed()
    }

    @Test
    fun aReversedSaleIsMarkedRatherThanHidden() {
        compose.setContent { HistoryScreen(state = HistoryState(rows = rows), actions = HistoryActions()) }

        compose.onNodeWithText("Reversed").assertIsDisplayed()
        compose.onNodeWithText("S-0001").assertIsDisplayed()
    }

    @Test
    fun tappingASaleHandsOverItsId() {
        var opened: String? = null
        compose.setContent {
            HistoryScreen(state = HistoryState(rows = rows), actions = HistoryActions(onOpenSale = { opened = it }))
        }

        compose.onNodeWithText("S-0002").performClick()

        assertEquals("s1", opened)
    }

    @Test
    fun nothingSoldSaysSo() {
        compose.setContent { HistoryScreen(state = HistoryState(), actions = HistoryActions()) }

        compose.onNodeWithText("No sales yet").assertIsDisplayed()
    }
}
