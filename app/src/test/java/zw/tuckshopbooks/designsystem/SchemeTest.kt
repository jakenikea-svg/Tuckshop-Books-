package zw.tuckshopbooks.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class SchemeTest {

    @Test
    fun lightSchemeIsPaperAndInkWithStorefrontGreenForActions() {
        val scheme = TuckshopScheme.light()

        assertEquals(TuckshopColors.StorefrontGreen, scheme.primary)
        assertEquals(TuckshopColors.Paper, scheme.onPrimary)
        assertEquals(TuckshopColors.Paper, scheme.background)
        assertEquals(TuckshopColors.Ink, scheme.onBackground)
        assertEquals(TuckshopColors.Paper, scheme.surface)
        assertEquals(TuckshopColors.Ink, scheme.onSurface)
        assertEquals(TuckshopColors.LedgerRed, scheme.error)
    }

    @Test
    fun darkSchemeLiftsSurfacesAndSwitchesPrimaryToMaize() {
        val scheme = TuckshopScheme.dark()

        // Storefront green cannot be text or icons on a dark surface; maize can.
        assertEquals(TuckshopColors.Maize, scheme.primary)
        assertEquals(TuckshopColors.Ink, scheme.onPrimary)
        assertEquals(TuckshopColors.DarkBackground, scheme.background)
        assertEquals(TuckshopColors.DarkSurface, scheme.surface)
        assertEquals(TuckshopColors.Paper, scheme.onBackground)
        assertEquals(TuckshopColors.Paper, scheme.onSurface)
        assertEquals(TuckshopColors.LedgerRed, scheme.error)
    }

    @Test
    fun theTwoThemesAreActuallyDifferent() {
        val light = TuckshopScheme.light()
        val dark = TuckshopScheme.dark()

        assertEquals(true, light.background != dark.background)
        assertEquals(true, light.primary != dark.primary)
    }
}
