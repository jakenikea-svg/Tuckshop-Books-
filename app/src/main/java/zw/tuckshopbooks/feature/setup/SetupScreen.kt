package zw.tuckshopbooks.feature.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.FormField
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.money.CurrencyCode

/**
 * First run. It asks for three things — the owner's name, the shop's name, the PIN — and
 * lets the owner say which currency the shop opens in. Nothing else, because the first screen
 * an owner ever sees should not be a form.
 */
@Composable
fun SetupScreen(
    state: SetupState,
    actions: SetupActions,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        AwningHeader(
            title = "Open the shop",
            subtitle = "Three things and you can start selling."
        )

        Column(
            modifier = Modifier.padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
        ) {
            FormField(
                label = "Your name",
                value = state.ownerName,
                onValueChange = actions.onOwnerNameChange
            )
            FormField(
                label = "Shop name",
                value = state.shopName,
                onValueChange = actions.onShopNameChange
            )
            FormField(
                label = "Phone (optional)",
                value = state.phone,
                onValueChange = actions.onPhoneChange
            )

            Text(
                text = "Which money do you price in?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)) {
                CurrencyCode.entries.forEach { currency ->
                    OutlinedButton(
                        onClick = { actions.onCurrencyChange(currency) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (currency == CurrencyCode.USD) "US$" else "ZiG",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            FormField(
                label = "PIN (4 digits)",
                value = state.pin,
                onValueChange = { typed -> actions.onPinChange(typed.filter { it.isDigit() }.take(SetupState.PIN_LENGTH)) }
            )
            FormField(
                label = "PIN again",
                value = state.confirmPin,
                onValueChange = { typed -> actions.onConfirmPinChange(typed.filter { it.isDigit() }.take(SetupState.PIN_LENGTH)) },
                error = if (state.pinIsComplete && !state.pinsMatch) "The two PINs do not match" else null
            )

            state.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            PrimaryButton(
                label = "Start selling",
                onClick = actions.onSave,
                enabled = state.canSave
            )
        }
    }
}
