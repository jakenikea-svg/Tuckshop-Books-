package zw.tuckshopbooks.feature.stockcount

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
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.EmptyState
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard

/**
 * Counting the shelf against the books.
 *
 * The count cannot be finished until every line has been counted: half a count silently
 * writes off the products nobody got to, which is how a shop loses stock it never sold.
 */
@Composable
fun StockCountScreen(
    state: StockCountState,
    actions: StockCountActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(title = "Stock count", subtitle = state.subtitle)

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            if (state.rows.isEmpty()) {
                EmptyState(
                    title = "Nothing to count",
                    message = "Add products to the shelf and they will appear here on the next count."
                )
            } else {
                SectionCard(title = "On the shelf") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
                    ) {
                        state.rows.forEach { row -> CountRowItem(row) }
                    }
                }
            }

            PrimaryButton(
                label = "Finish count",
                onClick = actions.onFinish,
                enabled = state.canFinish
            )
        }
    }
}

@Composable
private fun CountRowItem(row: CountRow) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(text = row.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (row.counted == null) "expected ${row.expected}" else "counted ${row.counted}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        row.varianceText?.let { text ->
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
