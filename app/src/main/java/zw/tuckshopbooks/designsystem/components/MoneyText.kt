package zw.tuckshopbooks.designsystem.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import zw.tuckshopbooks.money.Money

/** How a number should feel: plain, money coming in, money going out or short. */
enum class MoneyTone { Neutral, Positive, Danger }

/**
 * Placeholder — the tests state the contract; this renders nothing.
 */
@Composable
fun MoneyText(
    amount: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    tone: MoneyTone = MoneyTone.Neutral,
    showSign: Boolean = false
) {
    Text(text = "", modifier = modifier, style = style)
}
