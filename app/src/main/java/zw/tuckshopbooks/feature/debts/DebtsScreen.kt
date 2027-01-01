package zw.tuckshopbooks.feature.debts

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
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard

/**
 * Who owes the shop, how much, and how long it has been owing.
 *
 * No total across currencies is shown: a shop that lends in US$ and ZiG has two debts books,
 * and adding them together would invent a number the owner cannot collect.
 */
@Composable
fun DebtsScreen(
    state: DebtsState,
    actions: DebtsActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "Debts",
            subtitle = state.subtitle
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            if (state.isEmpty) {
                EmptyState(
                    title = "Nobody owes the shop money",
                    message = "When you lend on credit, the customer and what they owe will show up here."
                )
            } else {
                SectionCard(title = "Owing to the shop") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
                    ) {
                        state.rows.forEach { row ->
                            DebtRowItem(row = row, onClick = { actions.onOpenCustomer(row.customerId) })
                        }
                    }
                }
            }

            PrimaryButton(label = "Lend on credit", onClick = actions.onLend)
        }
    }
}

@Composable
private fun DebtRowItem(row: DebtRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = TuckshopSpace.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.customerName, style = MaterialTheme.typography.bodyLarge)
            row.owesSince?.let { since ->
                Text(
                    text = since,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        MoneyText(amount = row.owing)
    }
}
