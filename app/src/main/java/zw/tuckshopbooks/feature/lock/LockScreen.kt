package zw.tuckshopbooks.feature.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.FormField
import zw.tuckshopbooks.designsystem.components.PrimaryButton

/**
 * The gate. It shows whose shop is behind it, takes four digits, and refuses to guess: the PIN
 * is verified elsewhere against a hash, so this screen only ever knows what was typed.
 *
 * The field is masked and digit-only, and Unlock stays disabled until there are four digits
 * and the lockout is not in force — a disabled button that explains itself beats a button that
 * accepts a tap and does nothing.
 */
@Composable
fun LockScreen(
    state: LockState,
    actions: LockActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = state.shopName,
            subtitle = "Enter your PIN to open the books"
        )

        Column(
            modifier = Modifier.padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)
        ) {
            FormField(
                label = "PIN",
                value = state.pin,
                onValueChange = { typed ->
                    actions.onPinChange(typed.filter { it.isDigit() }.take(LockState.PIN_LENGTH))
                },
                error = state.error
            )

            if (state.isLockedOut) {
                Text(
                    text = "Too many wrong tries. Close the app and open it again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            PrimaryButton(
                label = "Unlock",
                onClick = actions.onUnlock,
                enabled = state.canUnlock && !state.isLockedOut
            )
        }
    }
}
