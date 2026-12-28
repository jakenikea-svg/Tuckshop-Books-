package zw.tuckshopbooks.feature.settings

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

/** The few things an owner changes: the PIN, the shop's name, and knowing the version. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun state() = SettingsState(
        shopName = "KwaMemory Tuckshop",
        ownerName = "Memory Chikafu",
        currency = CurrencyCode.USD,
        version = "2.0.0"
    )

    @Test
    fun theShopAndItsMoneyAreShown() {
        compose.setContent { SettingsScreen(state = state(), actions = SettingsActions()) }

        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
        compose.onNodeWithText("Memory Chikafu").assertIsDisplayed()
        compose.onNodeWithText("US$").assertIsDisplayed()
    }

    @Test
    fun theVersionIsOnTheScreen() {
        compose.setContent { SettingsScreen(state = state(), actions = SettingsActions()) }

        compose.onNodeWithText("Tuckshop Books 2.0.0").assertIsDisplayed()
    }

    @Test
    fun changingThePinIsHandedToTheCaller() {
        var changes = 0
        compose.setContent { SettingsScreen(state = state(), actions = SettingsActions(onChangePin = { changes++ })) }

        compose.onNodeWithText("Change PIN").performClick()

        assertEquals(1, changes)
    }
}
