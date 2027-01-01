package zw.tuckshopbooks.feature.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.EmptyState
import zw.tuckshopbooks.designsystem.components.MoneyText
import zw.tuckshopbooks.designsystem.components.SectionCard

/**
 * Everything sold, newest first.
 *
 * Reversed sales stay in the list rather than disappearing: an owner checking the day's takings
 * needs to see the sale that was cancelled and why the total is smaller than they remember.
 */
@Composable
fun HistoryScreen(
    state: HistoryState,
    actions: HistoryActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "History",
            subtitle = if (state.isEmpty) "Nothing sold yet" else "${state.rows.size} sales"
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            if (state.isEmpty) {
                EmptyState(
                    title = "No sales yet",
                    message = "Every sale you make will be listed here, newest first."
                )
            } else {
                SectionCard(title = "Sold") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
                    ) {
                        state.rows.forEach { row ->
                            HistoryRowItem(row = row, onClick = { actions.onOpenSale(row.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRowItem(row: HistoryRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = TuckshopSpace.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.saleNumber, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (row.isReversed) "Reversed" else row.whenText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MoneyText(amount = row.total)
    }
}
