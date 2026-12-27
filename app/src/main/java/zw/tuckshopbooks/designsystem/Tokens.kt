package zw.tuckshopbooks.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Raw design tokens. Every value here comes from
 * `docs/superpowers/designs/2026-12-27-app-rewrite-v2.md`, and `TokensTest` holds the
 * two in step: change a number here only after changing the design.
 *
 * Nothing in this file may depend on `data` — a design token does not know what a sale
 * is. `ArchitectureRulesTest` enforces that.
 */

/** Palette drawn from the app's own artwork: storefront green awning, terracotta stripe. */
object TuckshopColors {
    /** Near-black with a green cast — text and the awning stripe's dark half. */
    val Ink = Color(0xFF141A17)

    /** Warm off-white, not pure white: kinder under a shop's fluorescent tube. */
    val Paper = Color(0xFFFAF7F0)

    /** Primary: brand, primary actions, positive money. */
    val StorefrontGreen = Color(0xFF0F5132)

    /** Secondary and the stripe motif; warning-adjacent without being alarming. */
    val AwningTerracotta = Color(0xFFB4532A)

    /** Attention only: stock running low, credit overdue soon. Never decoration. */
    val Maize = Color(0xFFF4B942)

    /** Negative money: losses, variances, reversals, destructive actions. */
    val LedgerRed = Color(0xFFA3232B)

    /** Dark theme: green-tinted near-black behind everything. */
    val DarkBackground = Color(0xFF000000)

    /** Dark theme: one step lighter than the background, so cards lift without shadows. */
    val DarkSurface = Color(0xFF000000)
}

/** 4pt scale. Screens use these four steps and no ad-hoc values. */
object TuckshopSpace {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp

    /** One hand, at a counter, possibly in a hurry: 56dp minimum, not Material's 48dp. */
    val minTouchTarget: Dp = 56.dp
}

object TuckshopRadius {
    val card: Dp = 12.dp
    val sheet: Dp = 20.dp
}
