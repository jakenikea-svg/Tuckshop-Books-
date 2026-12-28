package zw.tuckshopbooks.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import zw.tuckshopbooks.designsystem.TuckshopColors
import zw.tuckshopbooks.designsystem.TuckshopRadius
import zw.tuckshopbooks.designsystem.TuckshopSpace

/**
 * Three weights of action, all at least 56 dp tall: the shop is used one-handed, in a hurry,
 * often in sunlight. The danger button is the only one that writes something an owner cannot
 * simply undo, so it is the only one that is red.
 */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = TuckshopSpace.minTouchTarget),
        enabled = enabled,
        shape = RoundedCornerShape(TuckshopRadius.card)
    ) {
        Text(text = label)
    }
}

@Composable
fun SecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = TuckshopSpace.minTouchTarget),
        enabled = enabled,
        shape = RoundedCornerShape(TuckshopRadius.card),
        border = BorderStroke(
            width = ButtonDefaults.outlinedButtonBorder(enabled).width,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Text(text = label)
    }
}

@Composable
fun DangerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = TuckshopSpace.minTouchTarget),
        enabled = enabled,
        shape = RoundedCornerShape(TuckshopRadius.card),
        colors = ButtonDefaults.buttonColors(
            containerColor = TuckshopColors.LedgerRed,
            contentColor = Color.White
        )
    ) {
        Text(text = label)
    }
}
