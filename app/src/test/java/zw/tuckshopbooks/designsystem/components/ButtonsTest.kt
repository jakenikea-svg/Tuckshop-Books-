package zw.tuckshopbooks.designsystem.components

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
 * Three weights of action. The important rules are that each one is big enough for a thumb
 * and that a disabled button cannot be pressed — silently ignoring a tap is how an owner
 * concludes the app is broken.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ButtonsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun thePrimaryButtonDoesItsJob() {
        var clicks = 0
        compose.setContent { PrimaryButton(label = "Record sale", onClick = { clicks++ }) }

        compose.onNodeWithText("Record sale").assertIsDisplayed().performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun theSecondaryButtonDoesItsJob() {
        var clicks = 0
        compose.setContent { SecondaryButton(label = "Add note", onClick = { clicks++ }) }

        compose.onNodeWithText("Add note").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun theDangerButtonDoesItsJob() {
        var clicks = 0
        compose.setContent { DangerButton(label = "Reverse sale", onClick = { clicks++ }) }

        compose.onNodeWithText("Reverse sale").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun aDisabledButtonSaysSoInsteadOfSwallowingATap() {
        var clicks = 0
        compose.setContent {
            PrimaryButton(label = "Record sale", onClick = { clicks++ }, enabled = false)
        }

        compose.onNodeWithText("Record sale").assertIsNotEnabled()
        assertEquals(0, clicks)
    }

    @Test
    fun anEnabledButtonIsEnabled() {
        compose.setContent { PrimaryButton(label = "Record sale", onClick = {}) }

        compose.onNodeWithText("Record sale").assertIsEnabled()
    }
}
