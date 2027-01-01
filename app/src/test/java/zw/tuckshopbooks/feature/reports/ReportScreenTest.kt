package zw.tuckshopbooks.feature.reports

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
import zw.tuckshopbooks.money.Period

/** The four periods, and the two currencies side by side. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ReportScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val totals = PeriodTotals(
        sales = 3,
        usdSales = Money.of(3750, CurrencyCode.USD),
        zigSales = Money.of(12000, CurrencyCode.ZIG)
    )

    @Test
    fun thePeriodShowsWhatSold() {
        compose.setContent {
            ReportScreen(state = ReportState(period = Period.TODAY, totals = totals), actions = ReportActions())
        }

        compose.onNodeWithText("3 sales").assertIsDisplayed()
        compose.onNodeWithText("US$37.50").assertIsDisplayed()
    }

    @Test
    fun zeroSalesIsNotZeroDollars() {
        compose.setContent {
            ReportScreen(state = ReportState(period = Period.TODAY, totals = PeriodTotals()), actions = ReportActions())
        }

        compose.onNodeWithText("No sales in this period").assertIsDisplayed()
    }

    @Test
    fun choosingAPeriodIsHandedToTheCaller() {
        var chosen: Period? = null
        compose.setContent {
            ReportScreen(
                state = ReportState(period = Period.TODAY, totals = totals),
                actions = ReportActions(onPeriodChange = { chosen = it })
            )
        }

        compose.onNodeWithText("This week").performClick()

        assertEquals(Period.WEEK, chosen)
    }
}
