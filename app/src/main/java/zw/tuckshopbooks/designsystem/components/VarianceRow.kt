package zw.tuckshopbooks.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.money.Money

/**
 * One line of a cash reconciliation: what should be in the tin, what was counted, and the
 * gap with its sign. An uncounted tin says so instead of pretending the gap is zero.
 */
@Composable
fun VarianceRow(
    label: String,
    expected: Money,
    counted: Money?,
    modifier: Modifier = Modifier
) {
    val variance = counted?.let { it - expected }
    val tone = when {
        variance == null || variance.isZero -> MoneyTone.Neutral
        variance.minor < 0L -> MoneyTone.Danger
        else -> MoneyTone.Positive
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = TuckshopSpace.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Expected",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MoneyText(amount = expected, style = MaterialTheme.typography.bodyMedium)
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Counted",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (counted == null) {
                Text(
                    text = "Not counted yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                MoneyText(amount = counted, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (variance != null) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Variance",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyText(
                    amount = variance,
                    style = MaterialTheme.typography.titleMedium,
                    tone = tone,
                    showSign = true
                )
            }
        }
    }
}
