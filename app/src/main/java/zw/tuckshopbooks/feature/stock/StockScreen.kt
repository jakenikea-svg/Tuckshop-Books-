package zw.tuckshopbooks.feature.stock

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
import zw.tuckshopbooks.designsystem.components.FormField
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard

/**
 * Everything on the shelf, searchable, with the products running out called out.
 *
 * The search field sits above the list rather than behind an icon because a tuckshop owner
 * holds the phone in one hand while a customer waits, and hiding the way to find a product
 * behind a tap is how a queue forms.
 */
@Composable
fun StockScreen(
    state: StockState,
    actions: StockActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "Stock",
            subtitle = if (state.rows.isEmpty()) {
                "Nothing on the shelf yet"
            } else {
                "${state.countText} · ${state.lowText}"
            }
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            FormField(
                label = "Search the shelf",
                value = state.search,
                onValueChange = actions.onSearchChange
            )

            if (state.visibleRows.isEmpty()) {
                EmptyState(
                    title = state.emptyMessage,
                    message = "Add a product and it will show up here, ready to sell."
                )
            } else {
                SectionCard(title = "On the shelf") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
                    ) {
                        state.visibleRows.forEach { row ->
                            StockRowItem(row = row, onClick = { actions.onOpenProduct(row.id) })
                        }
                    }
                }
            }

            PrimaryButton(label = "Add product", onClick = actions.onAddProduct)
        }
    }
}

@Composable
private fun StockRowItem(row: StockRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = TuckshopSpace.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = row.onHandText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (row.isLow) {
            Text(
                text = "Running low",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
