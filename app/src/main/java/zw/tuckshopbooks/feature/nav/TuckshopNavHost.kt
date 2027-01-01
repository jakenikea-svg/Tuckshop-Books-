package zw.tuckshopbooks.feature.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.EmptyState
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.feature.home.HomeActions
import zw.tuckshopbooks.feature.home.HomeScreen
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.sell.SellActions
import zw.tuckshopbooks.feature.sell.SellLine
import zw.tuckshopbooks.feature.sell.SellScreen
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.feature.shell.MoreLink
import zw.tuckshopbooks.feature.shell.MoreScreen
import zw.tuckshopbooks.feature.shell.TuckshopShell
import zw.tuckshopbooks.feature.shell.TuckshopTab
import zw.tuckshopbooks.money.CurrencyCode

/**
 * The wiring between the shell and the screens: which tab is showing, what it has been loaded
 * with, and what a tap in the basket does to the basket.
 *
 * The loaders arrive as parameters rather than being constructed here, which keeps the app's
 * composition root in one place and lets this be tested against canned state. The basket is
 * held here, above the screen, so switching tabs does not throw away a half-built sale.
 */
@Composable
fun TuckshopNavHost(
    loadHome: suspend () -> HomeState,
    loadSell: suspend (CurrencyCode, List<SellLine>) -> SellState,
    initialTab: TuckshopTab = TuckshopTab.HOME,
    onCharge: () -> Unit = {},
    modifier: Modifier = Modifier,
    slots: Map<TuckshopTab, @Composable () -> Unit> = emptyMap(),
    moreLinks: List<Pair<MoreLink, @Composable () -> Unit>> = emptyList()
) {
    var tab by remember { mutableStateOf(initialTab) }
    var home by remember { mutableStateOf(HomeState()) }
    var sell by remember { mutableStateOf(SellState()) }
    var openMore by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tab, sell.currency) {
        when (tab) {
            TuckshopTab.HOME -> home = loadHome()
            TuckshopTab.SELL -> sell = loadSell(sell.currency, sell.basket)
            else -> Unit
        }
    }

    TuckshopShell(
        selected = tab,
        onSelect = { selected -> tab = selected },
        modifier = modifier
    ) { selected ->
        when (selected) {
            TuckshopTab.HOME -> HomeScreen(
                state = home,
                actions = HomeActions(onRecordSale = { tab = TuckshopTab.SELL })
            )

            TuckshopTab.SELL -> SellScreen(
                state = sell,
                actions = SellActions(
                    onAddProduct = { productId ->
                        sell = sell.withProductAdded(productId)
                    },
                    onRemoveLine = { productId ->
                        sell = sell.withLineRemoved(productId)
                    },
                    onCurrencyChange = { currency ->
                        // Switching currency clears the basket instead of re-pricing it: a
                        // USD line has no ZiG price without an exchange rate, and this app
                        // has none.
                        sell = sell.copy(currency = currency, basket = emptyList())
                    },
                    onCharge = onCharge
                )
            )

            TuckshopTab.MORE -> {
                val open = moreLinks.firstOrNull { (link, _) -> link.key == openMore }
                if (open == null) {
                    MoreScreen(
                        links = moreLinks.map { (link, _) -> link },
                        onOpen = { key -> openMore = key }
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        SecondaryButton(
                            label = "Back to More",
                            onClick = { openMore = null },
                            modifier = Modifier.padding(TuckshopSpace.md)
                        )
                        open.second()
                    }
                }
            }

            else -> slots[selected]?.invoke() ?: ComingInThisRewrite(tab = selected)
        }
    }
}

/** Adds one of a product to the basket, or raises the quantity if it is already there. */
private fun SellState.withProductAdded(productId: String): SellState {
    val product = products.firstOrNull { it.id == productId } ?: return this
    val existing = basket.firstOrNull { it.productId == productId }
    val updatedBasket = if (existing == null) {
        basket + SellLine(product.id, product.name, product.unitPrice, quantity = 1)
    } else {
        basket.map { line ->
            if (line.productId == productId) line.copy(quantity = line.quantity + 1) else line
        }
    }
    return copy(basket = updatedBasket)
}

private fun SellState.withLineRemoved(productId: String): SellState =
    copy(basket = basket.filterNot { it.productId == productId })

@Composable
private fun ComingInThisRewrite(tab: TuckshopTab) {
    Box(modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md), contentAlignment = Alignment.Center) {
        EmptyState(
            title = "${tab.label} is coming in this rewrite",
            message = "The rest of the shop is being rebuilt screen by screen, and this one " +
                "is still on the list. Everything on Home and Sell already works."
        )
    }
}
