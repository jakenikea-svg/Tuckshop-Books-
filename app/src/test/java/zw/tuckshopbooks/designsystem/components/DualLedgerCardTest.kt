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
 * The shop's two currencies, side by side and never added together. There is no exchange rate
 * anywhere in this app, so a card that summed them would be inventing a number the owner
 * cannot check against their own pockets.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DualLedgerCardTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsBothLedgersWithTheirOwnSymbols() {
        compose.setContent {
            DualLedgerCard(
                title = "Takings today",
                usd = Money.of(12650, CurrencyCode.USD),
                zig = Money.of(84000, CurrencyCode.ZIG)
            )
        }

        compose.onNodeWithText("Takings today").assertIsDisplayed()
        compose.onNodeWithText("US$126.50").assertIsDisplayed()
        compose.onNodeWithText("ZiG 840.00").assertIsDisplayed()
    }

    @Test
    fun labelsEachLedgerSoNobodyHasToGuess() {
        compose.setContent {
            DualLedgerCard(
                title = "Debts owed",
                usd = Money.of(0, CurrencyCode.USD),
                zig = Money.of(0, CurrencyCode.ZIG),
                usdCaption = "US Dollar",
                zigCaption = "ZiG"
            )
        }

        compose.onNodeWithText("US Dollar").assertIsDisplayed()
        compose.onNodeWithText("ZiG").assertIsDisplayed()
    }

    @Test
    fun anEmptyLedgerStillPrintsZeroInItsOwnCurrency() {
        compose.setContent {
            DualLedgerCard(
                title = "Takings today",
                usd = Money.of(0, CurrencyCode.USD),
                zig = Money.of(0, CurrencyCode.ZIG)
            )
        }

        compose.onNodeWithText("US$0.00").assertIsDisplayed()
        compose.onNodeWithText("ZiG 0.00").assertIsDisplayed()
    }
}
