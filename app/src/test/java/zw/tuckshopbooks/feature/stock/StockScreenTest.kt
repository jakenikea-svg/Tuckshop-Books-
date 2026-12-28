package zw.tuckshopbooks.feature.stock

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The shelf: what is on it, what is running out, and how the shopkeeper finds a product when
 * there are eighty of them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class StockScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val rows = listOf(
        StockRow("milk", "Milk", 12),
        StockRow("sugar", "Sugar", 2)
    )

    private fun setScreen(
        state: StockState = StockState(rows = rows),
        actions: StockActions = StockActions()
    ) {
        compose.setContent { StockScreen(state = state, actions = actions) }
    }

    @Test
    fun theShelfSaysWhatIsOnHand() {
        setScreen()

        compose.onNodeWithText("Milk").assertIsDisplayed()
        compose.onNodeWithText("12 on hand").assertIsDisplayed()
    }

    @Test
    fun aProductRunningOutIsCalledOut() {
        setScreen()

        compose.onNodeWithText("Running low").assertIsDisplayed()
    }

    @Test
    fun typingNarrowsTheShelf() {
        setScreen()

        compose.onNodeWithText("Search the shelf").performTextInput("sug")

        compose.onNodeWithText("Sugar").assertIsDisplayed()
        compose.onNodeWithText("Milk").assertDoesNotExist()
    }

    @Test
    fun anEmptySearchSaysNothingMatches() {
        setScreen(state = StockState(rows = rows, search = "cement"))

        compose.onNodeWithText("Nothing matches \"cement\"").assertIsDisplayed()
    }

    @Test
    fun addingAProductIsHandedToTheCaller() {
        var taps = 0
        setScreen(actions = StockActions(onAddProduct = { taps++ }))

        compose.onNodeWithText("Add product").performClick()

        assertEquals(1, taps)
    }

    @Test
    fun openingAProductHandsOverItsId() {
        var opened: String? = null
        setScreen(actions = StockActions(onOpenProduct = { opened = it }))

        compose.onNodeWithText("Milk").performClick()

        assertEquals("milk", opened)
    }
}
