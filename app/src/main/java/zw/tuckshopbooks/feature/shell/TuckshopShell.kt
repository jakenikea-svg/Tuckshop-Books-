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

/**
 * The shop front: five tabs at the bottom and one screen above them.
 *
 * The tab set and its words are 1.1.0's, on purpose — an owner who has used the app already
 * knows where to put their thumb, and a rewrite is no reason to make them learn the shop
 * again. The shell knows nothing about any screen; it is handed content for whichever tab is
 * selected, which is what makes it testable without a database or a navigation graph.
 */
@Composable
fun TuckshopShell(
    selected: TuckshopTab,
    onSelect: (TuckshopTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (TuckshopTab) -> Unit
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                TuckshopTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selected,
                        onClick = { onSelect(tab) },
                        icon = {},
                        label = { Text(text = tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            content(selected)
        }
    }
}
