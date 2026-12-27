package zw.tuckshopbooks.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Boundaries that the 2.0 rewrite promised, enforced on the real tree.
 *
 * 1.1.0 is allowed to violate the file-size rule for a while: the rewrite deletes those
 * files one by one, and [legacyOversizedFiles] is the list that must shrink to nothing.
 * Anything *not* on the list is a new violation and fails immediately. The layer rules
 * apply to the new packages only, so they cannot be satisfied by accident either.
 */
class ArchitectureRulesTest {

    private val sources by lazy { KotlinSources.under() }

    /** Files over the limit in 1.1.0. Every 2.0 phase removes some; by 2.0.0 this is empty. */
    private val legacyOversizedFiles = setOf(
        "data/repository/FinancialEngine.kt",
        "data/repository/TuckshopRepository.kt",
        "ui/components/CommonComponents.kt",
        "ui/navigation/AppNavigation.kt",
        "ui/screens/CustomerLedgerScreen.kt",
        "ui/screens/ExpensesScreen.kt",
        "ui/screens/HomeScreen.kt",
        "ui/screens/SellScreen.kt",
        "ui/screens/StockCountScreen.kt",
        "ui/screens/StockScreen.kt",
        "ui/screens/SetupWizardScreen.kt",
        "ui/state/TuckshopViewModel.kt"
    )

    @Test
    fun loadsTheSourceTree() {
        assertTrue(
            "Expected the scanner to find the app sources, found ${sources.size} files",
            sources.size > 20
        )
        assertTrue(sources.any { it.path == "MainActivity.kt" })
    }

    @Test
    fun onlyLegacyFilesExceedTheLineLimit() {
        val violations = SourceRules.oversized(sources, maxLines = 400)
        val newViolations = violations.filterNot { violation ->
            legacyOversizedFiles.any { legacy -> violation.startsWith("$legacy:") }
        }

        assertEquals(
            "Split new files instead of growing them; the legacy list is for 1.1.0 code only",
            emptyList<String>(),
            newViolations
        )
    }

    @Test
    fun legacyListDoesNotRot() {
        val existing = sources.map { it.path }.toSet()
        val missing = legacyOversizedFiles.filterNot { it in existing }

        assertEquals(
            "These files are gone (or were split): remove them from legacyOversizedFiles",
            emptyList<String>(),
            missing
        )
    }

    @Test
    fun noTestIsExpressionBodiedWhenItContainsAssertThrows() {
        // JUnit 4 rejects the whole class when a @Test returns a Throwable, so every test in
        // the file silently stops running. Shipped once in 1.1.0; written twice more during
        // the 2.0 rewrite; now impossible to merge without failing here.
        val violations = SourceRules.expressionBodiedTestsWithAssertThrows(KotlinSources.testSources())

        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun moneyLayerImportsNoAndroid() {
        val violations = SourceRules.forbiddenImports(
            files = sources,
            packagePrefix = "zw.tuckshopbooks.money",
            forbidden = listOf("android.", "androidx.")
        )

        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun designSystemDoesNotKnowAboutData() {
        val violations = SourceRules.forbiddenImports(
            files = sources,
            packagePrefix = "zw.tuckshopbooks.designsystem",
            forbidden = listOf("zw.tuckshopbooks.data")
        )

        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun featuresDoNotTouchDaosOrTheDatabase() {
        val violations = SourceRules.forbiddenImports(
            files = sources,
            packagePrefix = "zw.tuckshopbooks.feature.",
            forbidden = listOf("zw.tuckshopbooks.data.local", "androidx.room")
        )

        assertEquals(emptyList<String>(), violations)
    }
}
