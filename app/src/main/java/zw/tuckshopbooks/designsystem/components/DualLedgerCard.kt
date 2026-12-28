package zw.tuckshopbooks.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.money.Money

/** Placeholder — the tests state the contract; this renders nothing. */
@Composable
fun DualLedgerCard(
    title: String,
    usd: Money,
    zig: Money,
    modifier: Modifier = Modifier,
    usdCaption: String = "US Dollar",
    zigCaption: String = "ZiG"
) {
}
