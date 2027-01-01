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
import zw.tuckshopbooks.designsystem.components.AmountField
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.EmptyState
import zw.tuckshopbooks.designsystem.components.FormField
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard
import zw.tuckshopbooks.money.CurrencyCode

/** Everything on the shelf, searchable, with an audited way to add new products. */
@Composable
fun StockScreen(
    state: StockState,
    actions: StockActions,
    modifier: Modifier = Modifier
) {
    if (state.isAddingProduct) {
        AddProductScreen(state = state, actions = actions, modifier = modifier)
        return
    }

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
            state.notice?.let { Text(text = it, color = MaterialTheme.colorScheme.primary) }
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
private fun AddProductScreen(state: StockState, actions: StockActions, modifier: Modifier) {
    val draft = state.draft
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(title = "Add product", subtitle = "Put a new item on the shelf")
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
        ) {
            FormField("Product name", draft.name, { actions.onDraftChange(draft.copy(name = it)) })
            FormField("Category", draft.category, { actions.onDraftChange(draft.copy(category = it)) })
            FormField("Unit", draft.unit, { actions.onDraftChange(draft.copy(unit = it)) })
            Row(horizontalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)) {
                listOf(CurrencyCode.USD, CurrencyCode.ZIG).forEach { currency ->
                    SecondaryButton(
                        label = if (draft.currency == currency) "✓ ${currency.code}" else currency.code,
                        onClick = {
                            actions.onDraftChange(
                                draft.copy(currency = currency, costPrice = "", sellingPrice = "")
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            AmountField(
                label = "Cost price",
                value = draft.costPrice,
                onValueChange = { actions.onDraftChange(draft.copy(costPrice = it)) },
                currency = draft.currency
            )
            AmountField(
                label = "Selling price",
                value = draft.sellingPrice,
                onValueChange = { actions.onDraftChange(draft.copy(sellingPrice = it)) },
                currency = draft.currency
            )
            FormField(
                label = "Opening quantity",
                value = draft.openingQuantity,
                onValueChange = { actions.onDraftChange(draft.copy(openingQuantity = it.filter(Char::isDigit))) }
            )
            FormField(
                label = "Low-stock alert at",
                value = draft.lowStockLevel,
                onValueChange = { actions.onDraftChange(draft.copy(lowStockLevel = it.filter(Char::isDigit))) }
            )
            state.error?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(
                label = if (state.isSaving) "Saving…" else "Save product",
                onClick = { actions.onSaveProduct(draft) },
                enabled = !state.isSaving
            )
            SecondaryButton(label = "Cancel", onClick = actions.onCancelAdd, enabled = !state.isSaving)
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
