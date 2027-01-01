package zw.tuckshopbooks.feature.ledger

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
import zw.tuckshopbooks.designsystem.components.MoneyTone
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard

/**
 * One customer's book: what they took on credit, what they paid back, and what is left.
 *
 * Payments are shown separately rather than netted into one figure, because the question an
 * owner asks ("did they pay anything?") is about the lines, not the balance.
 */
@Composable
fun LedgerScreen(
    state: LedgerState,
    actions: LedgerActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(title = state.customerName, subtitle = state.owesText)

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            if (state.isEmpty) {
                EmptyState(
                    title = "Nothing on this account yet",
                    message = "Credit taken and payments made will both appear here."
                )
            } else {
                SectionCard(title = "The book") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
                    ) {
                        state.entries.forEach { entry -> EntryRow(entry) }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
            ) {
                SecondaryButton(
                    label = "Add credit",
                    onClick = actions.onAddCredit,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    label = "Record payment",
                    onClick = actions.onRecordPayment,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EntryRow(entry: LedgerEntry) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = entry.description, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = entry.whenText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MoneyText(
            amount = entry.amount,
            tone = if (entry.isPayment) MoneyTone.Positive else MoneyTone.Danger,
            showSign = true
        )
    }
}
