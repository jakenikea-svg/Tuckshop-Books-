package zw.tuckshopbooks.architecture

import java.io.File

/**
 * One Kotlin source file, reduced to the few facts the architecture rules look at.
 *
 * Kept deliberately dumb (regex, no parser): the rules only need the package line,
 * the import lines and a line count, and a dumb scanner cannot itself break.
 */
data class SourceFile(val path: String, val text: String) {

    val lineCount: Int get() = text.lines().size

    val packageName: String
        get() = Regex("^package\\s+([\\w.]+)", RegexOption.MULTILINE)
            .find(text)?.groupValues?.get(1)
            .orEmpty()

    val imports: List<String>
        get() = Regex("^import\\s+([\\w.]+)", RegexOption.MULTILINE)
            .findAll(text)
            .map { it.groupValues[1] }
            .toList()
}

/**
 * The rules themselves, as pure functions over [SourceFile]s so they can be tested
 * with fixtures instead of against the whole tree.
 */
object SourceRules {

    /** Files whose package starts with [packagePrefix] that import anything in [forbidden]. */
    fun forbiddenImports(
        files: List<SourceFile>,
        packagePrefix: String,
        forbidden: List<String>
    ): List<String> = files
        .filter { it.packageName.startsWith(packagePrefix) }
        .flatMap { file ->
            file.imports
                .filter { import -> forbidden.any { banned -> import.startsWith(banned) } }
                .map { import -> "${file.path}: imports $import" }
        }

    /**
     * Expression-bodied `@Test` methods that contain `assertThrows(...)`.
     *
     * Such a method returns the `Throwable` instead of `Unit`, and JUnit 4 responds by
     * rejecting the entire class (`InvalidTestClassError`) — every test in the file silently
     * stops running. This repository shipped that defect in 1.1.0 and wrote it twice more
     * during the 2.0 rewrite, so it is now a rule rather than a paragraph in CONTRIBUTING.
     */
    fun expressionBodiedTestsWithAssertThrows(files: List<SourceFile>): List<String> {
        val violations = mutableListOf<String>()

        files.forEach { file ->
            val text = file.text
            var testIndex = text.indexOf("@Test")
            while (testIndex >= 0) {
                val nextTest = text.indexOf("@Test", testIndex + 5)
                val funIndex = text.indexOf("fun ", testIndex)
                if (funIndex > 0 && (nextTest < 0 || funIndex < nextTest)) {
                    val name = Regex("fun\\s+(\\w+)").find(text.substring(funIndex))?.groupValues?.get(1)
                    val equalsIndex = text.indexOf('=', funIndex)
                    val braceIndex = text.indexOf('{', funIndex)
                    val isExpressionBody = equalsIndex > 0 &&
                        (braceIndex < 0 || equalsIndex < braceIndex)

                    if (isExpressionBody && name != null) {
                        val body = bodyFrom(text, equalsIndex)
                        val finalStatement = body?.let(::lastTopLevelStatement).orEmpty()
                        if (finalStatement.startsWith("assertThrows")) {
                            violations += "${file.path}: $name() is expression-bodied and returns " +
                                "assertThrows' Throwable — JUnit 4 will reject the whole class"
                        }
                    }
                }
                testIndex = text.indexOf("@Test", testIndex + 5)
            }
        }

        return violations
    }

    /**
     * The last statement at brace depth zero inside [body], or empty when there is none.
     *
     * Only the *final* expression decides the method's return type, so `runBlocking { ...
     * assertThrows(...) ...; assertEquals(...) }` is fine and must not be flagged.
     */
    private fun lastTopLevelStatement(body: String): String {
        val structural = stripStringLiterals(body)
        var depth = 0
        val statements = mutableListOf<String>()
        var current = StringBuilder()

        structural.forEach { character ->
            when (character) {
                '{' -> {
                    depth++
                    current.append(character)
                }
                '}' -> {
                    depth--
                    current.append(character)
                }
                '\n', ';' -> {
                    if (depth == 0) {
                        statements += current.toString()
                        current = StringBuilder()
                    } else {
                        current.append(character)
                    }
                }
                else -> current.append(character)
            }
        }
        statements += current.toString()

        return statements
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("//") }
            .lastOrNull()
            .orEmpty()
    }

    /**
     * [text] with the contents of string literals replaced by spaces, so braces and newlines
     * inside them cannot be mistaken for code. Length and indices are preserved.
     *
     * This exists because a real test does `valid.replace("\"backupVersion\":1", ...)` — the
     * opening brace in that string threw the brace counter off by one for the rest of the file.
     */
    private fun stripStringLiterals(text: String): String {
        val output = StringBuilder(text.length)
        var index = 0
        var inString = false
        while (index < text.length) {
            val character = text[index]
            if (!inString && character == '"') {
                inString = true
                output.append(' ')
            } else if (inString && character == '\\' && index + 1 < text.length) {
                output.append("  ")
                index++
            } else if (inString && character == '"') {
                inString = false
                output.append(' ')
            } else if (inString && character != '\n') {
                output.append(' ')
            } else {
                output.append(character)
            }
            index++
        }
        return output.toString()
    }

    private fun bodyFrom(text: String, from: Int): String? {
        val structural = stripStringLiterals(text)
        val open = structural.indexOf('{', from)
        if (open < 0) return null
        var depth = 0
        var index = open
        while (index < structural.length) {
            when (structural[index]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(open + 1, index)
                }
            }
            index++
        }
        return null
    }

    /** Files longer than [maxLines]. */
    fun oversized(files: List<SourceFile>, maxLines: Int): List<String> =
        files.filter { it.lineCount > maxLines }
            .map { "${it.path}: ${it.lineCount} lines (limit $maxLines)" }
}

/** Loading Kotlin sources from the module, whatever directory the test happens to run in. */
object KotlinSources {

    /**
     * Paths are relative to the *package* root, so a file's path reads like
     * `ui/screens/SellScreen.kt` rather than `zw/tuckshopbooks/ui/screens/SellScreen.kt`.
     */
    private val candidateRoots = listOf(
        "src/main/java/zw/tuckshopbooks",
        "app/src/main/java/zw/tuckshopbooks"
    )

    fun root(): File {
        val workingDirectory = System.getProperty("user.dir")
        return candidateRoots.map(::File).firstOrNull { it.isDirectory }
            ?: error(
                "Cannot find the package root (working directory: $workingDirectory). " +
                    "Tried: ${candidateRoots.joinToString()}"
            )
    }

    /** Test sources, same conventions as [under]. */
    fun testSources(): List<SourceFile> = sourcesUnder(
        candidates = listOf("src/test/java/zw/tuckshopbooks", "app/src/test/java/zw/tuckshopbooks"),
        label = "test"
    )

    fun under(): List<SourceFile> {
        return sourcesUnder(candidateRoots, "main")
    }

    private fun sourcesUnder(candidates: List<String>, label: String): List<SourceFile> {
        val base = candidates.map(::File).firstOrNull { it.isDirectory }
            ?: error("Cannot find the $label source root. Tried: ${candidates.joinToString()}")
        return base.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { file -> SourceFile(file.relativeTo(base).invariantSeparatorsPath, file.readText()) }
            .sortedBy { it.path }
            .toList()
    }
}
