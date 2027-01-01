package zw.tuckshopbooks.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

/**
 * Material colour schemes built from the tokens, kept separate from typography so the
 * mapping can be tested on the JVM (fonts need Android resources; colour does not).
 *
 * Only the roles the app actually uses are mapped; anything unmapped falls back to the
 * Material baseline, which is a deliberate "not yet decided" rather than a hidden choice.
 */
object TuckshopScheme {

    fun light(): ColorScheme = lightColorScheme(
        primary = TuckshopColors.StorefrontGreen,
        onPrimary = TuckshopColors.Paper,
        secondary = TuckshopColors.AwningTerracotta,
        onSecondary = TuckshopColors.Paper,
        background = TuckshopColors.Paper,
        onBackground = TuckshopColors.Ink,
        surface = TuckshopColors.Paper,
        onSurface = TuckshopColors.Ink,
        surfaceVariant = TuckshopColors.Paper,
        onSurfaceVariant = TuckshopColors.AwningTerracotta,
        tertiary = TuckshopColors.Maize,
        error = TuckshopColors.LedgerRed,
        onError = TuckshopColors.Paper
    )

    /**
     * Tonal, not inverted: surfaces lift a step above the background. Storefront green is
     * unreadable as text on this background, so maize carries the primary role.
     */
    fun dark(): ColorScheme = darkColorScheme(
        primary = TuckshopColors.Maize,
        onPrimary = TuckshopColors.Ink,
        secondary = TuckshopColors.AwningTerracotta,
        onSecondary = TuckshopColors.Paper,
        background = TuckshopColors.DarkBackground,
        onBackground = TuckshopColors.Paper,
        surface = TuckshopColors.DarkSurface,
        onSurface = TuckshopColors.Paper,
        surfaceVariant = TuckshopColors.DarkSurface,
        onSurfaceVariant = TuckshopColors.Maize,
        tertiary = TuckshopColors.StorefrontGreen,
        error = TuckshopColors.LedgerRed,
        onError = TuckshopColors.Paper
    )
}
