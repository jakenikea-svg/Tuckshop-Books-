package zw.tuckshopbooks.designsystem.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The awning is the shop's front: a title the owner reads from arm's length. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AwningHeaderTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsTheTitleAndSubtitle() {
        compose.setContent {
            AwningHeader(title = "KwaMemory Tuckshop", subtitle = "Harare · Thursday")
        }

        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
        compose.onNodeWithText("Harare · Thursday").assertIsDisplayed()
    }

    @Test
    fun aTitleOnItsOwnIsEnough() {
        compose.setContent { AwningHeader(title = "Stock") }

        compose.onNodeWithText("Stock").assertIsDisplayed()
    }
}
