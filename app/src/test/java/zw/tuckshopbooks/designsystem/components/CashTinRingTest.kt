package zw.tuckshopbooks.designsystem.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The ring is decoration; the sentence attached to it is the information. A screen reader
 * user must hear the same facts an owner sees, in the order they matter: what should be in
 * the tin, what is, and whether it is short.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CashTinRingTest {

    @get:Rule
    val compose = createComposeRule()

    private fun money(minor: Long) = Money.of(minor, CurrencyCode.USD)

    @Test
    fun tellsTheTruthOutLoudWhenTheTinIsShort() {
        compose.setContent { CashTinRing(expected = money(5000), counted = money(4800)) }

        compose
            .onNodeWithContentDescription(
                "Cash tin: US$48.00 of US$50.00 expected, short by US$2.00"
            )
            .assertIsDisplayed()
    }

    @Test
    fun saysSoWhenTheTinBalances() {
        compose.setContent { CashTinRing(expected = money(5000), counted = money(5000)) }

        compose
            .onNodeWithContentDescription("Cash tin: US$50.00 of US$50.00 expected, balanced")
            .assertIsDisplayed()
    }

    @Test
    fun anUncountedTinAsksToBeCounted() {
        compose.setContent { CashTinRing(expected = money(5000), counted = null) }

        compose
            .onNodeWithContentDescription("Cash tin: US$50.00 expected, not counted yet")
            .assertIsDisplayed()
        compose.onNodeWithText("Not counted").assertIsDisplayed()
    }
}
