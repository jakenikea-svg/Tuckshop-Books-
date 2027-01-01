package zw.tuckshopbooks.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The design named these values before any screen existed; this test is how they stay
 * true. Change a number here only by changing the design first.
 */
class TokensTest {

    @Test
    fun paletteMatchesTheApprovedDesign() {
        assertEquals(Color(0xFF141A17), TuckshopColors.Ink)
        assertEquals(Color(0xFFFAF7F0), TuckshopColors.Paper)
        assertEquals(Color(0xFF0F5132), TuckshopColors.StorefrontGreen)
        assertEquals(Color(0xFFB4532A), TuckshopColors.AwningTerracotta)
        assertEquals(Color(0xFFF4B942), TuckshopColors.Maize)
        assertEquals(Color(0xFFA3232B), TuckshopColors.LedgerRed)
        assertEquals(Color(0xFF0E1512), TuckshopColors.DarkBackground)
        assertEquals(Color(0xFF16211C), TuckshopColors.DarkSurface)
    }

    @Test
    fun spacingUsesTheFourStepScale() {
        assertEquals(4.dp, TuckshopSpace.xs)
        assertEquals(8.dp, TuckshopSpace.sm)
        assertEquals(16.dp, TuckshopSpace.md)
        assertEquals(24.dp, TuckshopSpace.lg)
    }

    @Test
    fun touchTargetIsLargeEnoughForOneHandedShopUse() {
        assertEquals(56.dp, TuckshopSpace.minTouchTarget)
    }

    @Test
    fun cornerRadiiMatchTheDesign() {
        assertEquals(12.dp, TuckshopRadius.card)
        assertEquals(20.dp, TuckshopRadius.sheet)
    }
}
