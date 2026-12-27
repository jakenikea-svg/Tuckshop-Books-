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

    /** Files longer than [maxLines]. */
    fun oversized(files: List<SourceFile>, maxLines: Int): List<String> =
        files.filter { it.lineCount > maxLines }
            .map { "${it.path}: ${it.lineCount} lines (limit $maxLines)" }
}

/** Loading Kotlin sources from the module, whatever directory the test happens to run in. */
object KotlinSources {

    private val candidateRoots = listOf("src/main/java", "app/src/main/java")

    fun root(): File =
        candidateRoots.map(::File).firstOrNull { it.isDirectory }
            ?: error("Cannot find the source root. Tried: ${candidateRoots.joinToString()}")

    fun under(relativeRoot: String = "src/main/java"): List<SourceFile> {
        val base = File(relativeRoot).takeIf { it.isDirectory } ?: root()
        return base.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { file -> SourceFile(file.relativeTo(base).invariantSeparatorsPath, file.readText()) }
            .sortedBy { it.path }
            .toList()
    }
}
