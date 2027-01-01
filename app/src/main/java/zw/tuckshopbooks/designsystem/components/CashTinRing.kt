package zw.tuckshopbooks.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import zw.tuckshopbooks.designsystem.TuckshopColors
import zw.tuckshopbooks.money.Money

/**
 * How full the tin is, as a ring — plus the sentence that carries the actual information.
 *
 * The ring is decoration and is not the only way to read the state: a screen reader hears
 * "US$48.00 of US$50.00 expected, short by US$2.00", which is the same fact in the same order
 * an owner sees it.
 */
@Composable
fun CashTinRing(
    expected: Money,
    counted: Money?,
    modifier: Modifier = Modifier
) {
    val variance = counted?.let { it - expected }
    val description = describe(expected = expected, counted = counted, variance = variance)
    val fraction = when {
        counted == null -> 0f
        expected.minor <= 0L -> 1f
        else -> (counted.minor.toFloat() / expected.minor.toFloat()).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .size(132.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(132.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2f
            val ringSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)

            drawArc(
                color = TuckshopColors.Ink.copy(alpha = 0.12f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = ringSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            if (fraction > 0f) {
                drawArc(
                    color = when {
                        variance != null && variance.minor < 0L -> TuckshopColors.LedgerRed
                        variance != null && variance.minor > 0L -> TuckshopColors.Maize
                        else -> TuckshopColors.StorefrontGreen
                    },
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = ringSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (counted == null) {
                Text(
                    text = "Not counted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                MoneyText(amount = counted, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun describe(expected: Money, counted: Money?, variance: Money?): String = when {
    counted == null -> "Cash tin: ${expected.format()} expected, not counted yet"
    variance == null || variance.isZero ->
        "Cash tin: ${counted.format()} of ${expected.format()} expected, balanced"
    variance.minor < 0L ->
        "Cash tin: ${counted.format()} of ${expected.format()} expected, short by ${variance.absoluteValue.format()}"
    else ->
        "Cash tin: ${counted.format()} of ${expected.format()} expected, over by ${variance.format()}"
}
