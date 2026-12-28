package zw.tuckshopbooks.feature.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The five places a tuckshop lives in, in the order an owner reaches for them. */
enum class TuckshopTab(val label: String) {
    HOME("Home"),
    SELL("Sell"),
    STOCK("Stock"),
    DEBTS("Debts"),
    MORE("More")
}

/** Placeholder — the tests state the contract; this renders nothing. */
@Composable
fun TuckshopShell(
    selected: TuckshopTab,
    onSelect: (TuckshopTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (TuckshopTab) -> Unit
) {
}
