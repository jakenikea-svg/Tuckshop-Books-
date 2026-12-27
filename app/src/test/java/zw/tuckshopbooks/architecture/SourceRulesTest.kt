package zw.tuckshopbooks.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The detector is tested with fixtures rather than only against the tree: a rule that
 * never finds anything because it is broken is worse than no rule.
 */
class SourceRulesTest {

    /**
     * Fixtures below are assembled from pieces on purpose: written literally, this file would
     * contain the very patterns the rules look for, so the live rule would flag its own
     * fixtures the moment it scanned this package.
     */
    private val atTest = "@" + "Test"
    private val assertThrowsCall = "assert" + "Throws("

    private fun source(
        path: String,
        packageName: String,
        imports: List<String> = emptyList(),
        body: String = "class Thing"
    ) = SourceFile(
        path = path,
        text = buildString {
            appendLine("package $packageName")
            appendLine()
            imports.forEach { appendLine("import $it") }
            appendLine()
            appendLine(body)
        }
    )

    @Test
    fun findsForbiddenImportInTheGuardedPackage() {
        val files = listOf(
            source("money/Money.kt", "zw.tuckshopbooks.money", listOf("android.content.Context")),
            source("money/MoneyMath.kt", "zw.tuckshopbooks.money", listOf("java.math.BigDecimal"))
        )

        val violations = SourceRules.forbiddenImports(
            files = files,
            packagePrefix = "zw.tuckshopbooks.money",
            forbidden = listOf("android.", "androidx.compose")
        )

        assertEquals(listOf("money/Money.kt: imports android.content.Context"), violations)
    }

    @Test
    fun ignoresFilesOutsideTheGuardedPackage() {
        val files = listOf(
            source("feature/sell/SellScreen.kt", "zw.tuckshopbooks.feature.sell", listOf("androidx.compose.ui.Modifier"))
        )

        val violations = SourceRules.forbiddenImports(
            files = files,
            packagePrefix = "zw.tuckshopbooks.money",
            forbidden = listOf("android.")
        )

        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun doesNotConfuseAndroidxWithAndroid() {
        val files = listOf(
            source("money/MoneyMath.kt", "zw.tuckshopbooks.money", listOf("androidx.room.Entity"))
        )

        val violations = SourceRules.forbiddenImports(
            files = files,
            packagePrefix = "zw.tuckshopbooks.money",
            forbidden = listOf("android.")
        )

        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun readsPackageAndImportsFromSourceText() {
        val file = source(
            path = "data/Foo.kt",
            packageName = "zw.tuckshopbooks.data",
            imports = listOf("androidx.room.RoomDatabase", "kotlinx.coroutines.flow.Flow")
        )

        assertEquals("zw.tuckshopbooks.data", file.packageName)
        assertEquals(
            listOf("androidx.room.RoomDatabase", "kotlinx.coroutines.flow.Flow"),
            file.imports
        )
    }

    @Test
    fun flagsAnExpressionBodiedTestThatEndsInAssertThrows() {
        val file = SourceFile(
            path = "SomeTest.kt",
            text = """
                package a

                class SomeTest {
                    $atTest
                    fun refusesBadInput() = runBlocking {
                        ${assertThrowsCall}IllegalArgumentException::class.java) { thing() }
                    }
                }
            """.trimIndent()
        )

        val violations = SourceRules.expressionBodiedTestsWithAssertThrows(listOf(file))

        assertEquals(1, violations.size)
        assertTrue(violations.first(), violations.first().contains("refusesBadInput"))
    }

    @Test
    fun allowsAnExpressionBodiedTestThatReturnsUnit() {
        val file = SourceFile(
            path = "SomeTest.kt",
            text = """
                package a

                class SomeTest {
                    $atTest
                    fun addsUp() = runBlocking {
                        assertEquals(2, 1 + 1)
                    }
                }
            """.trimIndent()
        )

        assertEquals(emptyList<String>(), SourceRules.expressionBodiedTestsWithAssertThrows(listOf(file)))
    }

    @Test
    fun allowsAnExpressionBodyThatChecksAFailureAndThenAsserts() {
        // The shape that produced this rule's first false positive: assertThrows in the middle,
        // a Unit-returning assertion last, so the method returns Unit and JUnit is happy.
        val file = SourceFile(
            path = "SomeTest.kt",
            text = """
                package a

                class SomeTest {
                    $atTest
                    fun reversingTwiceIsRejected() = runBlocking {
                        ${assertThrowsCall}IllegalStateException::class.java) {
                            runBlocking { repo.reverse() }
                        }
                        // Stock is restored once, not twice.
                        assertEquals(5, quantity)
                    }
                }
            """.trimIndent()
        )

        assertEquals(emptyList<String>(), SourceRules.expressionBodiedTestsWithAssertThrows(listOf(file)))
    }

    @Test
    fun ignoresBracesInsideStringLiterals() {
        // A real test does valid.replace("\"backupVersion\":1", ...); the brace inside that
        // string used to throw the brace counter off for the rest of the method, so a test that
        // ends in assertNotNull looked like it ended in assertThrows.
        val file = SourceFile(
            path = "SomeTest.kt",
            text = """
                package a

                class SomeTest {
                    $atTest
                    fun rejectsANewerBackup() = runBlocking {
                        ${assertThrowsCall}IllegalStateException::class.java) {
                            runBlocking { repo.inspect("{not json") }
                        }
                        val fromTheFuture = json.replace("backupVersion":1", "backupVersion":42")
                        assertNotNull(shop)
                    }
                }
            """.trimIndent()
        )

        assertEquals(emptyList<String>(), SourceRules.expressionBodiedTestsWithAssertThrows(listOf(file)))
    }

    @Test
    fun allowsABlockBodiedTestContainingAssertThrows() {
        val file = SourceFile(
            path = "SomeTest.kt",
            text = """
                package a

                class SomeTest {
                    $atTest
                    fun refusesBadInput() {
                        ${assertThrowsCall}IllegalArgumentException::class.java) { thing() }
                    }
                }
            """.trimIndent()
        )

        assertEquals(emptyList<String>(), SourceRules.expressionBodiedTestsWithAssertThrows(listOf(file)))
    }

    @Test
    fun flagsFilesOverTheLineLimit() {
        val small = SourceFile("small/Small.kt", "package a\nclass A")
        val big = SourceFile("big/Big.kt", (1..10).joinToString("\n") { "line $it" })

        assertEquals(
            emptyList<String>(),
            SourceRules.oversized(listOf(small), maxLines = 10)
        )
        assertEquals(
            listOf("big/Big.kt: 10 lines (limit 9)"),
            SourceRules.oversized(listOf(big), maxLines = 9)
        )
    }
}
