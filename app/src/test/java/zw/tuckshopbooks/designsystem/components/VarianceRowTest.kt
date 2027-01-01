package zw.tuckshopbooks.designsystem.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * One line of a cash reconciliation: what should be there, what was counted, and the gap
 * between them with its sign. This is the sentence an owner reads before deciding whether
 * someone has to explain themselves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VarianceRowTest {

    @get:Rule
    val compose = createComposeRule()

    private fun money(minor: Long) = Money.of(minor, CurrencyCode.USD)

    @Test
    fun aShortTinShowsAMinus() {
        compose.setContent {
            VarianceRow(label = "Cash tin (USD)", expected = money(5000), counted = money(4800))
        }

        compose.onNodeWithText("Cash tin (USD)").assertIsDisplayed()
        compose.onNodeWithText("US$50.00").assertIsDisplayed()
        compose.onNodeWithText("US$48.00").assertIsDisplayed()
        compose.onNodeWithText("-US$2.00").assertIsDisplayed()
    }

    @Test
    fun anOverTinShowsAPlus() {
        compose.setContent {
            VarianceRow(label = "Cash tin (USD)", expected = money(5000), counted = money(5200))
        }

        compose.onNodeWithText("+US$2.00").assertIsDisplayed()
    }

    @Test
    fun anUncountedTinShowsNoVarianceAtAll() {
        compose.setContent {
            VarianceRow(label = "Cash tin (USD)", expected = money(5000), counted = null)
        }

        compose.onNodeWithText("Not counted yet").assertIsDisplayed()
    }
}
