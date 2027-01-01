package zw.tuckshopbooks.feature.stockcount

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Counting the shelf, and refusing to finish a half-finished count. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class StockCountScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val uncounted = listOf(
        CountRow("milk", "Milk", expected = 12),
        CountRow("sugar", "Sugar", expected = 4)
    )

    @Test
    fun eachLineSaysWhatShouldBeThere() {
        compose.setContent { StockCountScreen(state = StockCountState(rows = uncounted), actions = StockCountActions()) }

        compose.onNodeWithText("expected 12").assertIsDisplayed()
        compose.onNodeWithText("0 of 2 counted").assertIsDisplayed()
    }

    @Test
    fun aPartialCountCannotBeFinished() {
        val partial = listOf(CountRow("milk", "Milk", 12, counted = 12), CountRow("sugar", "Sugar", 4))

        compose.setContent { StockCountScreen(state = StockCountState(rows = partial), actions = StockCountActions()) }

        compose.onNodeWithText("Finish count").assertIsNotEnabled()
    }

    @Test
    fun aFullCountCanBeFinishedAndIsHandedToTheCaller() {
        var finished = 0
        val full = listOf(CountRow("milk", "Milk", 12, counted = 12), CountRow("sugar", "Sugar", 4, counted = 4))

        compose.setContent {
            StockCountScreen(state = StockCountState(rows = full), actions = StockCountActions(onFinish = { finished++ }))
        }

        compose.onNodeWithText("Finish count").assertIsEnabled().performClick()

        assertEquals(1, finished)
    }

    @Test
    fun aShortLineSaysHowShort() {
        val short = listOf(CountRow("milk", "Milk", 12, counted = 9))

        compose.setContent { StockCountScreen(state = StockCountState(rows = short), actions = StockCountActions()) }

        compose.onNodeWithText("3 short").assertIsDisplayed()
    }
}
