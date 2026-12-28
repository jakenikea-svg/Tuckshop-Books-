package zw.tuckshopbooks.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.CashTinRing
import zw.tuckshopbooks.designsystem.components.DualLedgerCard
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard

/**
 * Home answers three questions an owner has before they have thought of any: did I sell
 * anything today, is anything running out, and who owes me.
 *
 * It is a pure function of [HomeState] — no database, no coroutines — so the screen can be
 * tested in milliseconds and the state can be built by anything.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    actions: HomeActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        AwningHeader(
            title = state.shopName,
            subtitle = if (state.hasSoldToday) {
                "Sold today: ${state.todaySalesCount} sale${if (state.todaySalesCount == 1) "" else "s"}"
            } else {
                "Nothing sold yet today"
            }
        )

        Column(
            modifier = Modifier.padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            // The shop's main action sits above the numbers: it is the first thing a thumb
            // reaches, and it does not need a scroll on a small phone in a hurry. (A test
            // caught the original placement below the fold, where the click went nowhere.)
            PrimaryButton(label = "Sell something", onClick = actions.onRecordSale)

            DualLedgerCard(
                title = "Takings today",
                usd = state.todayUsd,
                zig = state.todayZig
            )

            if (state.hasSoldToday) {
                Text(
                    text = "Sold today: ${state.todaySalesCount} " +
                        if (state.todaySalesCount == 1) "sale" else "sales",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.lowStockSummary?.let { summary ->
                SectionCard(title = "Stock", subtitle = summary) {
                    Text(
                        text = state.lowStockNames.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            SectionCard(title = "Cash tin") {
                CashTinRing(
                    expected = state.cashExpectedUsd,
                    counted = state.cashCountedUsd
                )
            }

            DualLedgerCard(
                title = "Owed by customers",
                usd = state.debtsUsd,
                zig = state.debtsZig
            )

            Spacer(modifier = Modifier.height(TuckshopSpace.sm))
        }
    }
}
