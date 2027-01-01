package zw.tuckshopbooks.feature.shell

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Five tabs, in the order an owner reaches for them: Home to see the shop, Sell to serve the
 * queue, Stock to restock, Debts to chase, More for everything else. The words are 1.1.0's,
 * because an owner who has used the app already knows them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class TuckshopShellTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun allFiveTabsAreThere() {
        compose.setContent {
            // The fake content must not repeat a tab's label, or onNodeWithText finds two
            // nodes with the same text and cannot tell the tab from the screen.
            TuckshopShell(selected = TuckshopTab.HOME, onSelect = {}) { tab -> Text("screen: ${tab.label}") }
        }

        listOf("Home", "Sell", "Stock", "Debts", "More").forEach { label ->
            compose.onNodeWithText(label).assertIsDisplayed()
        }
    }

    @Test
    fun theSelectedTabSaysSo() {
        compose.setContent {
            TuckshopShell(selected = TuckshopTab.STOCK, onSelect = {}) { tab ->
                Text("screen: ${tab.label}")
            }
        }

        compose.onNodeWithText("Stock").assertIsSelected()
    }

    @Test
    fun tappingATabAsksForIt() {
        var requested: TuckshopTab? = null
        compose.setContent {
            TuckshopShell(selected = TuckshopTab.HOME, onSelect = { requested = it }) { tab ->
                Text("screen: ${tab.label}")
            }
        }

        compose.onNodeWithText("Debts").performClick()

        assertEquals(TuckshopTab.DEBTS, requested)
    }

    @Test
    fun theContentIsToldWhichTabItIs() {
        compose.setContent {
            TuckshopShell(selected = TuckshopTab.SELL, onSelect = {}) { tab ->
                Text("Showing ${tab.label}")
            }
        }

        compose.onNodeWithText("Showing Sell").assertIsDisplayed()
    }
}
