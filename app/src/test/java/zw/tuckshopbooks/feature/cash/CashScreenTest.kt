package zw.tuckshopbooks.feature.cash

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/** The tin, and the difference between what should be there and what is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CashScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val expected = Money.of(4000, CurrencyCode.USD)

    @Test
    fun theTinSaysWhatShouldBeInIt() {
        compose.setContent { CashScreen(state = CashState(expected = expected), actions = CashActions()) }

        compose.onNodeWithText("Expected").assertIsDisplayed()
        compose.onNodeWithText("US$40.00").assertIsDisplayed()
    }

    @Test
    fun anUncountedTinSaysSoRatherThanShowingZero() {
        compose.setContent { CashScreen(state = CashState(expected = expected), actions = CashActions()) }

        compose.onNodeWithText("Nobody has counted the tin yet").assertIsDisplayed()
        // The subtitle also says "Not counted yet"; the body is what proves no zero was invented.
        compose.onNodeWithText("US$0.00").assertDoesNotExist()
    }

    @Test
    fun aShortTinShowsTheDifference() {
        val state = CashState(expected = expected, counted = Money.of(3800, CurrencyCode.USD))

        compose.setContent { CashScreen(state = state, actions = CashActions()) }

        compose.onNodeWithText("Difference").assertIsDisplayed()
        assertEquals(-200L, state.difference!!.minor)
        assertFalse(state.balances)
    }

    @Test
    fun aTinThatBalancesSaysItDoes() {
        val state = CashState(expected = expected, counted = Money.of(4000, CurrencyCode.USD))

        assertTrue(state.balances)
        assertEquals(0L, state.difference!!.minor)
    }

    @Test
    fun aDifferenceIsNeverInventedWithoutACount() {
        assertNull(CashState(expected = expected).difference)
    }
}
