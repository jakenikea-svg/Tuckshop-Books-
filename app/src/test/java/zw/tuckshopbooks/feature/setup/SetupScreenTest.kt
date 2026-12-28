package zw.tuckshopbooks.feature.setup

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.money.CurrencyCode

/**
 * First run, on a phone, by someone who has never seen the app. It asks for three things,
 * refuses to save half of them, and never accepts a PIN that does not match its confirmation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SetupScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun complete() = SetupState(
        ownerName = "Memory",
        shopName = "KwaMemory Tuckshop",
        pin = "1234",
        confirmPin = "1234"
    )

    @Test
    fun asksForTheThreeThingsItNeeds() {
        compose.setContent { SetupScreen(state = SetupState(), actions = SetupActions()) }

        compose.onNodeWithText("Your name").assertIsDisplayed()
        compose.onNodeWithText("Shop name").assertIsDisplayed()
        compose.onNodeWithText("PIN (4 digits)").assertIsDisplayed()
        compose.onNodeWithText("PIN again").assertIsDisplayed()
    }

    @Test
    fun willNotSaveUntilEverythingIsThere() {
        compose.setContent { SetupScreen(state = SetupState(), actions = SetupActions()) }

        compose.onNodeWithText("Start selling").assertIsNotEnabled()
    }

    @Test
    fun aMismatchedPinKeepsItClosed() {
        compose.setContent {
            SetupScreen(
                state = complete().copy(confirmPin = "4321"),
                actions = SetupActions()
            )
        }

        compose.onNodeWithText("Start selling").assertIsNotEnabled()
        compose.onNodeWithText("The two PINs do not match").assertIsDisplayed()
    }

    @Test
    fun aCompleteFormCanStartAndDoesWhatItSays() {
        var saved = 0
        compose.setContent {
            SetupScreen(state = complete(), actions = SetupActions(onSave = { saved++ }))
        }

        compose.onNodeWithText("Start selling").assertIsEnabled().performClick()

        assertEquals(1, saved)
    }

    @Test
    fun theOwnerCanPickWhichCurrencyTheShopOpensIn() {
        var currency: CurrencyCode? = null
        compose.setContent {
            SetupScreen(
                state = SetupState(),
                actions = SetupActions(onCurrencyChange = { currency = it })
            )
        }

        compose.onNodeWithText("ZiG").performClick()

        assertEquals(CurrencyCode.ZIG, currency)
    }
}
