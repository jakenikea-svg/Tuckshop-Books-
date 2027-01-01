package zw.tuckshopbooks.feature.stock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onAllNodesWithText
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
        // The field is driven by the caller, so the test has to hold the state: a no-op
        // onSearchChange would leave the list unfiltered and the assertion meaningless.
        compose.setContent {
            var state by remember { mutableStateOf(StockState(rows = rows)) }
            StockScreen(
                state = state,
                actions = StockActions(onSearchChange = { typed -> state = state.copy(search = typed) })
            )
        }

        compose.onNodeWithText("Search the shelf").performTextInput("sug")

        compose.onNodeWithText("Sugar").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("Milk").fetchSemanticsNodes().size)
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

    @Test
    fun addProductOpensARealEntryForm() {
        compose.setContent {
            var state by remember { mutableStateOf(StockState(rows = rows)) }
            StockScreen(
                state = state,
                actions = StockActions(onAddProduct = { state = state.copy(isAddingProduct = true) })
            )
        }

        compose.onNodeWithText("Add product").performClick()

        compose.onNodeWithText("Product name").assertIsDisplayed()
        compose.onNodeWithText("Selling price (US$)").assertIsDisplayed()
        compose.onNodeWithText("Save product").assertIsDisplayed()
    }

    @Test
    fun addProductCanBeCancelledWithoutChangingTheShelf() {
        compose.setContent {
            var state by remember { mutableStateOf(StockState(rows = rows)) }
            StockScreen(
                state = state,
                actions = StockActions(
                    onAddProduct = { state = state.copy(isAddingProduct = true) },
                    onCancelAdd = { state = state.copy(isAddingProduct = false, error = null) }
                )
            )
        }

        compose.onNodeWithText("Add product").performClick()
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithText("Milk").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithText("Save product").fetchSemanticsNodes().size)
    }
}
