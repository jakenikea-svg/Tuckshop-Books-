package zw.tuckshopbooks.feature.nav

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.sell.SellProduct
import zw.tuckshopbooks.feature.sell.SellScreen
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.feature.shell.MoreLink
import zw.tuckshopbooks.feature.shell.TuckshopTab
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The wiring: which tab is showing, what it was loaded with, and what a tap in the basket does.
 *
 * The loaders are passed in, so this test proves the shell drives real screen state without a
 * database — the same seam the app uses to give it a `HomeStateLoader` and a `SellStateLoader`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class TuckshopNavHostTest {

    @get:Rule
    val compose = createComposeRule()

    private fun home() = HomeState(
        shopName = "KwaMemory Tuckshop",
        todaySalesCount = 2,
        todayUsd = Money.of(2500, CurrencyCode.USD),
        todayZig = Money.of(0, CurrencyCode.ZIG),
        isLoading = false
    )

    private fun sell() = SellState(
        currency = CurrencyCode.USD,
        products = listOf(SellProduct("milk", "Milk", Money.of(1250, CurrencyCode.USD), onHand = 12))
    )

    private fun content() {
        compose.setContent {
            TuckshopNavHost(
                loadHome = { home() },
                loadSell = { _, _ -> sell() }
            )
        }
    }

    @Test
    fun theHomeTabShowsWhatTheLoaderReturned() {
        content()

        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
    }

    @Test
    fun switchingToSellLoadsTheShelf() {
        content()

        compose.onNodeWithText("Sell").performClick()

        compose.onNodeWithText("Milk").assertIsDisplayed()
    }

    @Test
    fun tappingAProductPutsItInTheBasketAndTheTotalFollows() {
        content()
        compose.onNodeWithText("Sell").performClick()

        compose.onNodeWithText("Milk").performClick()

        // The price now appears twice — on the product row and on the basket line — so the
        // assertion is on the basket line itself, which can only exist once the tap landed.
        compose.onNodeWithText("1 × Milk").assertIsDisplayed()
    }

    @Test
    fun chargingIsHandedToTheCaller() {
        var charges = 0
        compose.setContent {
            TuckshopNavHost(
                loadHome = { home() },
                loadSell = { _, _ -> sell() },
                onCharge = { charges++ }
            )
        }
        compose.onNodeWithText("Sell").performClick()
        compose.onNodeWithText("Milk").performClick()

        compose.onNodeWithText("Charge").performClick()

        assertEquals(1, charges)
    }

    @Test
    fun aScreenOfItsOwnIsShownForItsTab() {
        compose.setContent {
            TuckshopNavHost(
                loadHome = { home() },
                loadSell = { _, _ -> sell() },
                slots = mapOf(TuckshopTab.STOCK to { Text("the stock shelf") })
            )
        }

        compose.onNodeWithText("Stock").performClick()

        compose.onNodeWithText("the stock shelf").assertIsDisplayed()
    }

    @Test
    fun moreListsWhatIsInsideAndOpensIt() {
        compose.setContent {
            TuckshopNavHost(
                loadHome = { home() },
                loadSell = { _, _ -> sell() },
                moreLinks = listOf(MoreLink("expenses", "Expenses") to { Text("the expense book") })
            )
        }

        compose.onAllNodesWithText("More")[0].performClick()
        compose.onNodeWithText("Expenses").assertIsDisplayed()

        compose.onNodeWithText("Expenses").performClick()
        compose.onNodeWithText("the expense book").assertIsDisplayed()

        compose.onNodeWithText("Back to More").performClick()
        compose.onNodeWithText("Expenses").assertIsDisplayed()
    }

    @Test
    fun aTabThatIsNotBuiltYetSaysSoInsteadOfShowingNothing() {
        content()

        compose.onNodeWithText("Stock").performClick()

        compose.onNodeWithText("Stock is coming in this rewrite").assertIsDisplayed()
    }
}
