package zw.tuckshopbooks.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import zw.tuckshopbooks.designsystem.TuckshopColors
import zw.tuckshopbooks.money.Money

/** How a number should feel: plain, money coming in, money going out or short. */
enum class MoneyTone { Neutral, Positive, Danger }

/**
 * One place that decides how money looks, so a dollar sign cannot be typed by hand in a
 * screen and drift from [Money.format]. A variance can show its sign, because "+US$2.50"
 * and "US$2.50" mean different things to an owner counting a tin.
 */
@Composable
fun MoneyText(
    amount: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    tone: MoneyTone = MoneyTone.Neutral,
    showSign: Boolean = false
) {
    val color = when (tone) {
        MoneyTone.Neutral -> MaterialTheme.colorScheme.onSurface
        MoneyTone.Positive -> TuckshopColors.StorefrontGreen
        MoneyTone.Danger -> TuckshopColors.LedgerRed
    }

    val text = buildString {
        if (showSign && amount.minor > 0L) append("+")
        append(amount.format())
    }

    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1
    )
}
