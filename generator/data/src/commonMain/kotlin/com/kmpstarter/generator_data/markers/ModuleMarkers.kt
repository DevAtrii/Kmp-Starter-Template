package com.kmpstarter.generator_data.markers

/**
 * Template code that only exists for one optional starter module is fenced with comment markers,
 * so the generator can drop it when that module isn't selected:
 *
 * - `// starter:module <id> file` on its own line: the whole file belongs to `<id>`.
 * - `// starter:module <id> begin` … `// starter:module <id> end`: the lines between belong to `<id>`.
 *   Blocks may nest; a block inside a dropped block is dropped too.
 *
 * `<id>` is a [com.kmpstarter.generator_domain.ModuleOption.id], e.g. `feature-purchases-data`.
 * Templates older than the markers have none: callers detect that with [hasMarkers] and fall back.
 */
object ModuleMarkers {

    enum class Kind { FILE, BEGIN, END }

    data class Marker(val line: Int, val id: String, val kind: Kind)

    private const val TOKEN = "starter:module"
    private val MARKER_LINE = Regex("""^\s*//\s*starter:module\s+([a-z0-9-]+)\s+(file|begin|end)\s*$""")
    private val IMPORT_LINE = Regex("""^\s*import\s+([\w.]+)(?:\.\*)?(?:\s+as\s+(\w+))?\s*;?\s*$""")
    private val BLOCK_COMMENT = Regex("""/\*[\s\S]*?\*/""")
    private val LINE_COMMENT = Regex("""(^|\s)//.*$""", RegexOption.MULTILINE)

    /**
     * Imports Kotlin uses without naming them in code (operator and delegate conventions).
     * Never pruned, even when the name doesn't appear in the file.
     */
    private val IMPLICIT_IMPORTS = setOf(
        "getValue", "setValue", "provideDelegate", "invoke", "iterator", "next", "hasNext",
        "get", "set", "contains", "plus", "minus", "times", "div", "rem", "rangeTo", "rangeUntil",
        "compareTo", "unaryPlus", "unaryMinus", "not", "inc", "dec",
        "plusAssign", "minusAssign", "timesAssign", "divAssign", "remAssign",
    ) + (1..9).map { "component$it" }

    /** The Kotlin package root of a starter module, e.g. `feature-purchases-data` → `com.kmpstarter.feature_purchases_data`. */
    fun packageOf(id: String): String = "com.kmpstarter." + id.replace('-', '_')

    fun hasMarkers(content: String): Boolean = content.contains(TOKEN)

    fun markers(content: String): List<Marker> =
        content.lines().mapIndexedNotNull { index, line ->
            MARKER_LINE.matchEntire(line)?.let { match ->
                Marker(
                    line = index + 1,
                    id = match.groupValues[1],
                    kind = Kind.valueOf(match.groupValues[2].uppercase()),
                )
            }
        }

    /** The module that owns the whole file (`// starter:module <id> file`), or null. */
    fun fileOwner(content: String): String? = markers(content).firstOrNull { it.kind == Kind.FILE }?.id

    /** The code inside one `begin`/`end` pair, without marker lines, common indent removed. */
    data class Block(val id: String, val code: String)

    /** Every `begin`/`end` block of the file, outer blocks first. */
    fun blocks(content: String): List<Block> {
        val lines = content.lines()
        val open = ArrayDeque<Pair<String, Int>>()
        val found = mutableListOf<Pair<Int, Block>>()
        lines.forEachIndexed { index, line ->
            val match = MARKER_LINE.matchEntire(line) ?: return@forEachIndexed
            when (match.groupValues[2]) {
                "begin" -> open.addLast(match.groupValues[1] to index)
                "end" -> {
                    val (id, start) = open.removeLastOrNull() ?: return@forEachIndexed
                    val code = lines.subList(start + 1, index)
                        .filter { MARKER_LINE.matchEntire(it) == null }
                        .joinToString("\n")
                        .trimIndent()
                    found += start to Block(id = id, code = code)
                }
            }
        }
        return found.sortedBy { it.first }.map { it.second }
    }

    /** Every module id the file's markers mention. */
    fun ids(content: String): Set<String> = markers(content).mapTo(linkedSetOf()) { it.id }

    /** Problems with the file's markers (unbalanced, mismatched, malformed), with 1-based line numbers. Empty when valid. */
    fun validate(content: String): List<String> {
        val problems = mutableListOf<String>()
        val stack = ArrayDeque<Marker>()
        content.lines().forEachIndexed { index, line ->
            if (line.contains(TOKEN) && MARKER_LINE.matchEntire(line) == null) {
                problems += "line ${index + 1}: malformed marker '${line.trim()}'"
            }
        }
        val all = markers(content)
        if (all.count { it.kind == Kind.FILE } > 1) problems += "more than one 'file' marker"
        all.forEach { marker ->
            when (marker.kind) {
                Kind.FILE -> Unit
                Kind.BEGIN -> stack.addLast(marker)
                Kind.END -> {
                    val open = stack.removeLastOrNull()
                    when {
                        open == null -> problems += "line ${marker.line}: '${marker.id} end' without begin"
                        open.id != marker.id ->
                            problems += "line ${marker.line}: '${marker.id} end' closes '${open.id} begin' (line ${open.line})"
                    }
                }
            }
        }
        stack.forEach { problems += "line ${it.line}: '${it.id} begin' is never closed" }
        return problems
    }

    /**
     * Drops the code of every module not in [keep]:
     * - returns null when the whole file belongs to a dropped module;
     * - removes dropped blocks (with their markers) and keeps the markers of kept blocks,
     *   so a later `exclude` can still find them;
     * - when something was removed, also removes imports that are now unused or point into a dropped
     *   module's package ([removedPackages]).
     *
     * @throws IllegalArgumentException when the markers are unbalanced (see [validate]).
     */
    fun strip(content: String, keep: Set<String>, removedPackages: Set<String> = emptySet()): String? {
        if (!hasMarkers(content)) return content
        val problems = validate(content)
        require(problems.isEmpty()) { "Invalid starter:module markers: ${problems.joinToString("; ")}" }
        fileOwner(content)?.let { owner -> if (owner !in keep) return null }

        val newline = if (content.contains("\r\n")) "\r\n" else "\n"
        val out = mutableListOf<String>()
        val dropping = ArrayDeque<Boolean>()
        var removedAny = false
        var skipBlankAfterRemoval = false

        content.split(newline).forEach { line ->
            val marker = MARKER_LINE.matchEntire(line)
            val insideDropped = dropping.lastOrNull() == true
            when (marker?.groupValues?.get(2)) {
                "begin" -> {
                    val drop = insideDropped || marker.groupValues[1] !in keep
                    dropping.addLast(drop)
                    if (drop) removedAny = true else out += line
                }

                "end" -> {
                    val drop = dropping.removeLast()
                    if (!drop) out += line
                    // Removing a block that sat between two blank lines would leave a double gap.
                    skipBlankAfterRemoval = drop && dropping.lastOrNull() != true && out.lastOrNull()?.isBlank() == true
                }

                else -> when {
                    insideDropped -> Unit
                    skipBlankAfterRemoval && line.isBlank() -> skipBlankAfterRemoval = false
                    else -> {
                        skipBlankAfterRemoval = false
                        out += line
                    }
                }
            }
        }

        val stripped = out.joinToString(newline)
        return if (removedAny) pruneImports(stripped, removedPackages, newline) else stripped
    }

    private fun pruneImports(content: String, removedPackages: Set<String>, newline: String): String {
        val lines = content.split(newline)
        val code = lines.filterNot { IMPORT_LINE.matches(it) || it.trimStart().startsWith("package ") }
            .joinToString("\n")
            .replace(BLOCK_COMMENT, " ")
            .replace(LINE_COMMENT, "$1")
        return lines.filter { line ->
            val import = IMPORT_LINE.matchEntire(line) ?: return@filter true
            val path = import.groupValues[1]
            if (removedPackages.any { path == it || path.startsWith("$it.") }) return@filter false
            if (line.contains(".*")) return@filter true
            val name = import.groupValues[2].ifEmpty { path.substringAfterLast('.') }
            // `x.name` can be an imported extension; `Outer.Name` is a nested type, not the import.
            val before = if (name.first().isUpperCase()) """(?<![\w$.])""" else """(?<![\w$])"""
            name in IMPLICIT_IMPORTS || Regex("""$before${Regex.escape(name)}(?![\w$])""").containsMatchIn(code)
        }.joinToString(newline)
    }
}
