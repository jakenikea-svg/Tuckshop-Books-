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
 * Money on screen must read exactly like money on a till slip. A component that renders
 * `1250` or `$12.5` teaches the owner to distrust every other number in the app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MoneyTextTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dollarsReadLikeATillSlip() {
        compose.setContent { MoneyText(Money.of(1250, CurrencyCode.USD)) }

        compose.onNodeWithText("US$12.50").assertIsDisplayed()
    }

    @Test
    fun ziGKeepsItsOwnSymbolAndSpacing() {
        compose.setContent { MoneyText(Money.of(4000, CurrencyCode.ZIG)) }

        compose.onNodeWithText("ZiG 40.00").assertIsDisplayed()
    }

    @Test
    fun aVarianceCanShowItsSign() {
        compose.setContent {
            MoneyText(Money.of(-200, CurrencyCode.USD), showSign = true, tone = MoneyTone.Danger)
        }

        compose.onNodeWithText("-US$2.00").assertIsDisplayed()
    }

    @Test
    fun aPositiveVarianceCanShowAPlus() {
        compose.setContent {
            MoneyText(Money.of(250, CurrencyCode.USD), showSign = true, tone = MoneyTone.Positive)
        }

        compose.onNodeWithText("+US$2.50").assertIsDisplayed()
    }
}
