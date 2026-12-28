package zw.tuckshopbooks.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopRadius
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.money.Money

/**
 * The shop's two currencies, side by side and never added together.
 *
 * There is no exchange rate anywhere in this app, so a combined total would be a number the
 * owner cannot check against their own pockets. Each ledger keeps its own symbol, its own
 * label, and its own zero.
 */
@Composable
fun DualLedgerCard(
    title: String,
    usd: Money,
    zig: Money,
    modifier: Modifier = Modifier,
    usdCaption: String = "US Dollar",
    zigCaption: String = "ZiG"
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(TuckshopRadius.card),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(TuckshopSpace.md)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(TuckshopSpace.sm))
            Row(modifier = Modifier.fillMaxWidth()) {
                LedgerColumn(
                    caption = usdCaption,
                    amount = usd,
                    modifier = Modifier.weight(1f)
                )
                LedgerColumn(
                    caption = zigCaption,
                    amount = zig,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LedgerColumn(
    caption: String,
    amount: Money,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MoneyText(amount = amount, style = MaterialTheme.typography.titleLarge)
    }
}
