package zw.tuckshopbooks.feature.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.EmptyState
import zw.tuckshopbooks.designsystem.components.MoneyText
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.Period

/**
 * The four questions a tuckshop owner asks: what did I sell today, this week, this month, ever.
 *
 * Both currencies are always shown, even at zero, because an owner who prices in ZiG and gets
 * paid in US$ needs to see both sides rather than whichever one happens to be non-zero.
 */
@Composable
fun ReportScreen(
    state: ReportState,
    actions: ReportActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(title = "Reports", subtitle = state.period.label)

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
            ) {
                Period.entries.forEach { period ->
                    SecondaryButton(
                        label = period.label,
                        onClick = { actions.onPeriodChange(period) },
                        modifier = Modifier.weight(1f),
                        enabled = period != state.period
                    )
                }
            }

            if (state.hasSales) {
                SectionCard(title = "Sold in ${state.period.label.lowercase()}") {
                    Column(verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)) {
                        Text(text = state.countText, style = MaterialTheme.typography.bodyLarge)
                        CurrencyRow(label = "US$", amount = state.totals?.usdSales)
                        CurrencyRow(label = "ZiG", amount = state.totals?.zigSales)
                    }
                }
            } else {
                EmptyState(
                    title = state.countText,
                    message = "Sell something and the totals for this period will appear here."
                )
            }
        }
    }
}

@Composable
private fun CurrencyRow(label: String, amount: Money?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        MoneyText(amount = amount ?: Money.of(0, CurrencyCode.USD))
    }
}
