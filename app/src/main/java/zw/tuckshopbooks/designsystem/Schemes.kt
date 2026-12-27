package zw.tuckshopbooks.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

/**
 * Material colour schemes built from the tokens, kept separate from typography so the
 * mapping can be tested on the JVM (fonts need Android resources; colour does not).
 *
 * Placeholder mapping for now — `SchemeTest` says what it should be.
 */
object TuckshopScheme {

    fun light(): ColorScheme = lightColorScheme(
        primary = TuckshopColors.Ink,
        background = TuckshopColors.Ink,
        onBackground = TuckshopColors.Ink,
        surface = TuckshopColors.Ink,
        error = TuckshopColors.Ink
    )

    fun dark(): ColorScheme = darkColorScheme(
        primary = TuckshopColors.Ink,
        background = TuckshopColors.Ink,
        onBackground = TuckshopColors.Ink,
        surface = TuckshopColors.Ink,
        error = TuckshopColors.Ink
    )
}
