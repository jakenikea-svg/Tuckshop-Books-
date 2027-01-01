package zw.tuckshopbooks.feature.expenses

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
 * Everything the shop paid for: rent, gas, airtime, the kombi.
 *
 * Recorded rather than remembered, because profit is only honest if the money that left the
 * tin is in the same book as the money that came in.
 */
@Composable
fun ExpenseScreen(
    state: ExpenseState,
    actions: ExpenseActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "Expenses",
            subtitle = if (state.isEmpty) "Nothing spent yet" else "${state.rows.size} recorded"
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            if (state.isEmpty) {
                EmptyState(
                    title = "No expenses recorded",
                    message = "Rent, gas, airtime, transport — anything the shop paid for belongs here."
                )
            } else {
                SectionCard(title = "Money out") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
                    ) {
                        state.rows.forEach { row ->
                            ExpenseRowItem(row = row, onClick = { actions.onOpenExpense(row.id) })
                        }
                    }
                }
            }

            PrimaryButton(label = "Add expense", onClick = actions.onAddExpense)
        }
    }
}

@Composable
private fun ExpenseRowItem(row: ExpenseRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = TuckshopSpace.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = row.category,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MoneyText(amount = row.amount)
    }
}
