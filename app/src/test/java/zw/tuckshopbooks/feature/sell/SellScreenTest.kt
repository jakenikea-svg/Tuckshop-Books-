package zw.tuckshopbooks.feature.sell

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
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The screen an owner uses a hundred times a day. It has to be quick enough to use with a
 * queue waiting and honest enough that the total on screen is the total the books will hold.
 */
@RunWith(RobolectricTestRunner::class)
// A real phone-sized window: Robolectric's default viewport is small enough that a list
// scrolled off it would fail `assertIsDisplayed` for reasons that have nothing to do with
// the layout an owner sees.
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SellScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun milk() = SellProduct("milk", "Milk", Money.of(1250, CurrencyCode.USD), onHand = 12)
    private fun bread() = SellProduct("bread", "Bread", Money.of(500, CurrencyCode.USD), onHand = 3)

    private fun state(basket: List<SellLine> = emptyList()) = SellState(
        products = listOf(milk(), bread()),
        basket = basket
    )

    @Test
    fun showsTheProductsWithWhatIsLeftOnTheShelf() {
        compose.setContent { SellScreen(state = state(), actions = SellActions()) }

        compose.onNodeWithText("Milk").assertIsDisplayed()
        compose.onNodeWithText("US$12.50").assertIsDisplayed()
        compose.onNodeWithText("3 left").assertIsDisplayed()
    }

    @Test
    fun aLineShowsItsOwnTotalAndTheBasketAddsUp() {
        val basket = listOf(
            SellLine("milk", "Milk", Money.of(1250, CurrencyCode.USD), quantity = 2),
            SellLine("bread", "Bread", Money.of(500, CurrencyCode.USD), quantity = 1)
        )
        compose.setContent { SellScreen(state = state(basket), actions = SellActions()) }

        compose.onNodeWithText("US$25.00").assertIsDisplayed()
        compose.onNodeWithText("US$30.00").assertIsDisplayed()
    }

    @Test
    fun anEmptyBasketCannotBeCharged() {
        compose.setContent { SellScreen(state = state(), actions = SellActions()) }

        compose.onNodeWithText("Charge").assertIsNotEnabled()
    }

    @Test
    fun aFilledBasketCanBeCharged() {
        var charges = 0
        val basket = listOf(SellLine("milk", "Milk", Money.of(1250, CurrencyCode.USD), quantity = 1))
        compose.setContent {
            SellScreen(state = state(basket), actions = SellActions(onCharge = { charges++ }))
        }

        compose.onNodeWithText("Charge").assertIsEnabled().performClick()

        assertEquals(1, charges)
    }

    @Test
    fun tappingAProductAddsIt() {
        var added = ""
        compose.setContent {
            SellScreen(state = state(), actions = SellActions(onAddProduct = { added = it }))
        }

        compose.onNodeWithText("Bread").performClick()

        assertEquals("bread", added)
    }
}
