package zw.tuckshopbooks.designsystem.components

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A card groups one idea. If the content and the label disagree, the screen lies. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SectionCardTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsItsTitleAndContent() {
        compose.setContent {
            SectionCard(title = "Today", subtitle = "Thursday, 26 December") {
                Text("4 sales · US$126.00")
            }
        }

        compose.onNodeWithText("Today").assertIsDisplayed()
        compose.onNodeWithText("Thursday, 26 December").assertIsDisplayed()
        compose.onNodeWithText("4 sales · US$126.00").assertIsDisplayed()
    }

    @Test
    fun aTitleOnItsOwnIsEnough() {
        compose.setContent {
            SectionCard(title = "Stock") { Text("12 products") }
        }

        compose.onNodeWithText("Stock").assertIsDisplayed()
        compose.onNodeWithText("12 products").assertIsDisplayed()
    }
}
