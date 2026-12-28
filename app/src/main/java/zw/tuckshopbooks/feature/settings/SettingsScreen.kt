package zw.tuckshopbooks.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard
import zw.tuckshopbooks.money.CurrencyCode

data class SettingsState(
    val shopName: String = "",
    val ownerName: String = "",
    val currency: CurrencyCode = CurrencyCode.USD,
    val version: String = "",
    val isLoading: Boolean = false
)

data class SettingsActions(
    val onChangePin: () -> Unit = {},
    val onRenameShop: () -> Unit = {}
)

/**
 * Who owns the shop, what money it prices in, and the two things an owner actually changes:
 * the PIN and the shop's name.
 */
@Composable
fun SettingsScreen(
    state: SettingsState,
    actions: SettingsActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(title = "Settings", subtitle = state.shopName)

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            SectionCard(title = "The shop") {
                Column(verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)) {
                    Labelled(label = "Shopkeeper", value = state.ownerName)
                    Labelled(
                        label = "Money",
                        value = if (state.currency == CurrencyCode.USD) "US$" else "ZiG"
                    )
                }
            }

            SecondaryButton(label = "Change PIN", onClick = actions.onChangePin)
            SecondaryButton(label = "Rename the shop", onClick = actions.onRenameShop)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Text(
                    text = "Tuckshop Books ${state.version}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Labelled(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}
