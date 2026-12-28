package zw.tuckshopbooks.designsystem.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.money.CurrencyCode

/**
 * The two fields an owner types into all day. The amount field is the one place that decides
 * what a number may look like before `Money.parse` is even asked, so it must not accept
 * letters or a second decimal point.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FormFieldsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aFormFieldShowsItsLabelAndError() {
        compose.setContent {
            FormField(
                label = "Customer name",
                value = "",
                onValueChange = {},
                error = "A customer needs a name"
            )
        }

        compose.onNodeWithText("Customer name").assertIsDisplayed()
        compose.onNodeWithText("A customer needs a name").assertIsDisplayed()
    }

    @Test
    fun typingReachesTheCaller() {
        compose.setContent {
            var value by remember { mutableStateOf("") }
            FormField(label = "Customer name", value = value, onValueChange = { value = it })
        }

        compose.onNodeWithText("Customer name").performTextInput("Tendai")

        compose.onNodeWithText("Tendai").assertIsDisplayed()
    }

    @Test
    fun theAmountFieldShowsTheCurrency() {
        compose.setContent {
            AmountField(
                label = "Price",
                value = "",
                onValueChange = {},
                currency = CurrencyCode.ZIG
            )
        }

        // Material 3 draws a text-field prefix only once the field is focused or filled, so
        // the currency is part of the label and is visible on an empty field too.
        compose.onNodeWithText("Price (ZiG)").assertIsDisplayed()
    }

    @Test
    fun theAmountFieldKeepsDigitsAndOneDecimalPoint() {
        compose.setContent {
            var value by remember { mutableStateOf("") }
            AmountField(
                label = "Price",
                value = value,
                onValueChange = { value = it },
                currency = CurrencyCode.USD
            )
        }

        compose.onNodeWithText("Price (US$)").performTextInput("12a.5x6")

        compose.onNodeWithText("12.56").assertIsDisplayed()
    }
}
