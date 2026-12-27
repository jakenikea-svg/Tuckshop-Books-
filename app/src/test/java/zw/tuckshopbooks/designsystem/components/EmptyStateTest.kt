package zw.tuckshopbooks.designsystem.components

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

/** An empty shelf still has to tell the owner what to do next. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmptyStateTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun saysWhyItIsEmptyAndWhatToDo() {
        compose.setContent {
            EmptyState(
                title = "No debts today",
                message = "When you sell on credit, the customer appears here.",
                actionLabel = "Add a customer",
                onAction = {}
            )
        }

        compose.onNodeWithText("No debts today").assertIsDisplayed()
        compose.onNodeWithText("When you sell on credit, the customer appears here.")
            .assertIsDisplayed()
        compose.onNodeWithText("Add a customer").assertIsDisplayed()
    }

    @Test
    fun theActionDoesWhatItSays() {
        var clicks = 0
        compose.setContent {
            EmptyState(
                title = "No stock",
                message = "Add your first product to start selling.",
                actionLabel = "Add product",
                onAction = { clicks++ }
            )
        }

        compose.onNodeWithText("Add product").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun anEmptyStateWithoutAnActionStillExplainsItself() {
        compose.setContent {
            EmptyState(title = "Nothing sold yet", message = "Sales appear here as you make them.")
        }

        compose.onNodeWithText("Nothing sold yet").assertIsDisplayed()
    }
}
