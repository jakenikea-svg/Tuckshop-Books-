package zw.tuckshopbooks.feature.lock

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

/**
 * The gate in front of an owner's books. It has to say whose shop this is, wait for four
 * digits, and never let a wrong PIN through — while not pretending to know the PIN itself.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class LockScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun state(pin: String = "") = LockState(shopName = "KwaMemory Tuckshop", pin = pin)

    @Test
    fun saysWhoseShopThisIsAndAsksForThePin() {
        compose.setContent { LockScreen(state = state(), actions = LockActions()) }

        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
        compose.onNodeWithText("PIN").assertIsDisplayed()
    }

    @Test
    fun unlockWaitsForFourDigits() {
        compose.setContent { LockScreen(state = state(pin = "123"), actions = LockActions()) }

        compose.onNodeWithText("Unlock").assertIsNotEnabled()
    }

    @Test
    fun fourDigitsCanBeTried() {
        var unlocks = 0
        compose.setContent {
            LockScreen(state = state(pin = "1234"), actions = LockActions(onUnlock = { unlocks++ }))
        }

        compose.onNodeWithText("Unlock").assertIsEnabled().performClick()

        assertEquals(1, unlocks)
    }

    @Test
    fun aWrongPinSaysSoAndKeepsTheGateShutAfterTooManyTries() {
        compose.setContent {
            LockScreen(
                state = LockState(
                    shopName = "KwaMemory Tuckshop",
                    pin = "1234",
                    failedAttempts = LockState.MAX_ATTEMPTS,
                    error = "That PIN is not right. Try again."
                ),
                actions = LockActions()
            )
        }

        compose.onNodeWithText("That PIN is not right. Try again.").assertIsDisplayed()
        compose.onNodeWithText("Unlock").assertIsNotEnabled()
    }
}
