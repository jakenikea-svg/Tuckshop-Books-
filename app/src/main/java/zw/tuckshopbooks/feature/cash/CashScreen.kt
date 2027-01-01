package zw.tuckshopbooks.feature.cash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.MoneyText
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard
import zw.tuckshopbooks.money.Money

/**
 * The tin at closing time: what should be there against what was counted.
 *
 * The difference is the only number that matters, and it is shown in the currency of the tin —
 * a short tin in ZiG is a short tin in ZiG.
 */
@Composable
fun CashScreen(
    state: CashState,
    actions: CashActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "Cash",
            subtitle = if (state.hasCount) "Counted" else "Not counted yet"
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            SectionCard(title = "The tin") {
                Column(verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)) {
                    LabelledMoney(label = "Expected", amount = state.expected)
                    if (state.hasCount) {
                        LabelledMoney(label = "Counted", amount = state.counted)
                    } else {
                        Text(
                            text = "Nobody has counted the tin yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.difference?.let { difference ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Difference", style = MaterialTheme.typography.bodyLarge)
                            MoneyText(amount = difference, showSign = true)
                        }
                    }
                }
            }

            PrimaryButton(label = "Count the tin", onClick = actions.onStartCounting)
        }
    }
}

@Composable
private fun LabelledMoney(label: String, amount: Money?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        if (amount != null) {
            MoneyText(amount = amount)
        } else {
            Text(text = "—", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
