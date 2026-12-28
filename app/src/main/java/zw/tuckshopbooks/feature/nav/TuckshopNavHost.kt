package zw.tuckshopbooks.feature.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.feature.sell.SellLine
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.shell.TuckshopTab
import zw.tuckshopbooks.money.CurrencyCode

/** Placeholder — the tests state the contract; this renders nothing. */
@Composable
fun TuckshopNavHost(
    loadHome: suspend () -> HomeState,
    loadSell: suspend (CurrencyCode, List<SellLine>) -> SellState,
    initialTab: TuckshopTab = TuckshopTab.HOME,
    onCharge: () -> Unit = {},
    modifier: Modifier = Modifier
) {
}
