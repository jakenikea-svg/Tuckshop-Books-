package zw.tuckshopbooks.feature.sell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.EmptyState
import zw.tuckshopbooks.designsystem.components.MoneyText
import zw.tuckshopbooks.designsystem.components.PrimaryButton

/**
 * Selling, which is the whole job: tap what the customer holds, watch the total, take the
 * money.
 *
 * Products sit above the basket and both scroll, while the total and the Charge button are
 * pinned to the bottom — a queue does not wait for an owner to scroll to the right button.
 * Every number here is derived from [SellState]; the screen performs no arithmetic of its own.
 */
@Composable
fun SellScreen(
    state: SellState,
    actions: SellActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "Sell",
            subtitle = "${state.currency.displayLabel} · ${state.itemCount} in the basket"
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
        ) {
            if (state.products.isEmpty()) {
                EmptyState(
                    title = "No products yet",
                    message = "Add what you sell on the Stock tab and it appears here."
                )
            } else {
                state.products.forEach { product ->
                    ProductRow(
                        product = product,
                        onClick = { actions.onAddProduct(product.id) }
                    )
                }
            }

            if (state.basket.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "In the basket",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                state.basket.forEach { line ->
                    BasketRow(
                        line = line,
                        onClick = { actions.onRemoveLine(line.productId) }
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(TuckshopSpace.md)) {
            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = TuckshopSpace.sm)) {
                Text(
                    text = "Total",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                MoneyText(
                    amount = state.total,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            PrimaryButton(
                label = "Charge",
                onClick = actions.onCharge,
                enabled = state.canCharge
            )
        }
    }
}

@Composable
private fun ProductRow(product: SellProduct, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = TuckshopSpace.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            product.stockLabel?.let { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        MoneyText(amount = product.unitPrice, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun BasketRow(line: SellLine, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = TuckshopSpace.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${line.quantity} × ${line.name}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        MoneyText(amount = line.lineTotal, style = MaterialTheme.typography.bodyMedium)
    }
}
