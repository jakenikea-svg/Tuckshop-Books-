package zw.tuckshopbooks.feature.home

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
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * Home is the screen an owner opens without a question in mind, so it answers three:
 * did I sell anything today, is anything running out, and who owes me. It never answers with
 * arithmetic the owner cannot check.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun state() = HomeState(
        shopName = "KwaMemory Tuckshop",
        todaySalesCount = 4,
        todayUsd = Money.of(12650, CurrencyCode.USD),
        todayZig = Money.of(84000, CurrencyCode.ZIG),
        debtsUsd = Money.of(5000, CurrencyCode.USD),
        debtsZig = Money.of(0, CurrencyCode.ZIG),
        cashExpectedUsd = Money.of(5000, CurrencyCode.USD),
        cashCountedUsd = null,
        lowStockNames = listOf("Milk", "Bread"),
        isLoading = false
    )

    @Test
    fun greetsTheShopByItsNameAndShowsTodaysTwoTakings() {
        compose.setContent { HomeScreen(state = state(), actions = HomeActions()) }

        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
        compose.onNodeWithText("US$126.50").assertIsDisplayed()
        compose.onNodeWithText("ZiG 840.00").assertIsDisplayed()
    }

    @Test
    fun namesWhatIsRunningOutRatherThanShowingACount() {
        compose.setContent { HomeScreen(state = state(), actions = HomeActions()) }

        compose.onNodeWithText("Milk and Bread are running out").assertIsDisplayed()
    }

    @Test
    fun saysSoWhenNothingHasBeenSoldYet() {
        compose.setContent {
            HomeScreen(
                state = state().copy(todaySalesCount = 0),
                actions = HomeActions()
            )
        }

        compose.onNodeWithText("Nothing sold yet today").assertIsDisplayed()
    }

    @Test
    fun theSellButtonStartsASale() {
        var sales = 0
        compose.setContent {
            HomeScreen(state = state(), actions = HomeActions(onRecordSale = { sales++ }))
        }

        compose.onNodeWithText("Sell something").performClick()

        assertEquals(1, sales)
    }
}
