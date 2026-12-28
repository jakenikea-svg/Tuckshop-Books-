package zw.tuckshopbooks.feature.root

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.sell.SellLine
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.feature.setup.SetupState
import zw.tuckshopbooks.money.CurrencyCode

/** What the phone looks like before anything is drawn: is there a shop, and is it locked? */
data class Bootstrap(
    val hasShop: Boolean = false,
    val hasPin: Boolean = false,
    val shopName: String = ""
)

/** Placeholder — the tests state the contract; this renders nothing. */
@Composable
fun TuckshopRoot(
    bootstrap: suspend () -> Bootstrap,
    loadHome: suspend () -> HomeState,
    loadSell: suspend (CurrencyCode, List<SellLine>) -> SellState,
    onSetupSaved: suspend (SetupState) -> Unit,
    onPinEntered: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
}
