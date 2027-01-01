package zw.tuckshopbooks.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import zw.tuckshopbooks.designsystem.TuckshopRadius
import zw.tuckshopbooks.money.CurrencyCode

/**
 * A labelled input. The label sits inside the field so it cannot scroll away from what it
 * describes, and the error replaces the helper line rather than pushing the form around.
 */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(text = label) },
        isError = error != null,
        supportingText = error?.let { message ->
            {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        singleLine = singleLine,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(TuckshopRadius.card)
    )
}

/**
 * An amount input. It decides what a number may look like — digits and at most one decimal
 * point — before [zw.tuckshopbooks.money.Money.parse] is asked, so the owner never types a
 * character that the money layer would have to reject later.
 */
@Composable
fun AmountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    currency: CurrencyCode,
    modifier: Modifier = Modifier,
    error: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onValueChange(sanitizeAmount(typed)) },
        modifier = modifier.fillMaxWidth(),
        // The currency sits in the label rather than as a `prefix`: Material 3 only draws a
        // prefix once the field is focused or filled, so an empty amount field would show no
        // currency at all — exactly when the owner is deciding what to type.
        label = { Text(text = "$label (${currency.symbol.trim()})") },
        isError = error != null,
        supportingText = error?.let { message ->
            {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(TuckshopRadius.card)
    )
}

/** Digits and at most one decimal point; anything else an owner types by accident is dropped. */
internal fun sanitizeAmount(typed: String): String {
    val kept = StringBuilder()
    var sawDot = false
    typed.forEach { character ->
        when {
            character.isDigit() -> kept.append(character)
            character == '.' && !sawDot -> {
                sawDot = true
                kept.append(character)
            }
        }
    }
    return kept.toString()
}
