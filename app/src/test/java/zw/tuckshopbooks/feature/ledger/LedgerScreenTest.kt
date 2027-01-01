package zw.tuckshopbooks.feature.ledger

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

/** One customer's book, with credit and payments kept apart. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class LedgerScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val entries = listOf(
        LedgerEntry("l1", "Mon 08:00", "Bread and milk", Money.of(1250, CurrencyCode.USD)),
        LedgerEntry("l2", "Tue 17:20", "Paid", Money.of(500, CurrencyCode.USD), isPayment = true)
    )

    private fun state() = LedgerState(
        customerName = "Tendai",
        entries = entries,
        owes = Money.of(750, CurrencyCode.USD)
    )

    @Test
    fun theBookShowsCreditAndPayments() {
        compose.setContent { LedgerScreen(state = state(), actions = LedgerActions()) }

        compose.onNodeWithText("Tendai").assertIsDisplayed()
        compose.onNodeWithText("Bread and milk").assertIsDisplayed()
        compose.onNodeWithText("Paid").assertIsDisplayed()
        compose.onNodeWithText("Owing").assertIsDisplayed()
    }

    @Test
    fun aSettledAccountSaysPaidUp() {
        val settled = state().copy(owes = Money.of(0, CurrencyCode.USD))

        compose.setContent { LedgerScreen(state = settled, actions = LedgerActions()) }

        compose.onNodeWithText("Paid up").assertIsDisplayed()
    }

    @Test
    fun recordingAPaymentIsHandedToTheCaller() {
        var payments = 0
        compose.setContent {
            LedgerScreen(state = state(), actions = LedgerActions(onRecordPayment = { payments++ }))
        }

        compose.onNodeWithText("Record payment").performClick()

        assertEquals(1, payments)
    }

    @Test
    fun anEmptyAccountSaysSo() {
        compose.setContent { LedgerScreen(state = LedgerState(customerName = "Tendai"), actions = LedgerActions()) }

        compose.onNodeWithText("Nothing on this account yet").assertIsDisplayed()
    }
}
