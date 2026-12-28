package zw.tuckshopbooks.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.money.CurrencyCode

/** Placeholder — the tests state the contract; these render nothing. */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true
) {
}

/** Placeholder — the tests state the contract; these render nothing. */
@Composable
fun AmountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    currency: CurrencyCode,
    modifier: Modifier = Modifier,
    error: String? = null
) {
}
