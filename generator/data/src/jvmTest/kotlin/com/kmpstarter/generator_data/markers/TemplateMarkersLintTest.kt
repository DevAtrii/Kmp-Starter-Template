package com.kmpstarter.generator_data.markers

import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.StarterModules
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Checks the `// starter:module` markers in this repo's own template (composeApp, androidApp):
 * they are balanced, name real optional modules, and dropping any optional module (plus whatever
 * depends on it) leaves no reference to its package in the app code.
 */
class TemplateMarkersLintTest {

    private val repoRoot: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "composeApp").isDirectory }
        ?: fail("Could not find the repository root from ${File("").absolutePath}")

    private val appSources: List<File> = listOf("composeApp/src", "androidApp/src")
        .map { File(repoRoot, it) }
        .filter { it.isDirectory }
        .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "kts") }.toList() }

    private val markedFiles = appSources.filter { ModuleMarkers.hasMarkers(it.readText()) }

    private val optionalIds = ModuleCatalog.optionalOptions().map { it.id }.toSet()

    @Test
    fun templateHasMarkers() {
        assertTrue(markedFiles.isNotEmpty(), "No starter:module markers found under composeApp/androidApp")
    }

    @Test
    fun markersAreBalancedAndNameOptionalModules() {
        val problems = markedFiles.flatMap { file ->
            val text = file.readText()
            ModuleMarkers.validate(text).map { "${file.relativeTo(repoRoot)}: $it" } +
                ModuleMarkers.ids(text).filter { it !in optionalIds }
                    .map { "${file.relativeTo(repoRoot)}: '$it' is not an optional module id" }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun droppingAnyOptionalModuleLeavesNoReferenceToIt() {
        val failures = mutableListOf<String>()
        ModuleCatalog.optionalOptions().forEach { option ->
            val removed = dependentsOf(option.module) + option.module
            val removedIds = removed.mapNotNull { ModuleCatalog.optionFor(it)?.id }.toSet()
            val keep = optionalIds - removedIds
            val removedPackages = removedIds.map(ModuleMarkers::packageOf).toSet()

            appSources.forEach { file ->
                val stripped = ModuleMarkers.strip(file.readText(), keep, removedPackages) ?: return@forEach
                removedPackages.forEach { pkg ->
                    if (Regex("""(?<![\w.])${Regex.escape(pkg)}(?![\w])""").containsMatchIn(stripped)) {
                        failures += "without ${option.id}: ${file.relativeTo(repoRoot)} still references $pkg"
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    private fun dependentsOf(module: StarterModules): Set<StarterModules> {
        val result = linkedSetOf<StarterModules>()
        var frontier = setOf(module)
        while (frontier.isNotEmpty()) {
            frontier = StarterModules.all()
                .filter { candidate -> candidate !in result && candidate.dependencies().any { it in frontier } }
                .toSet()
            result += frontier
        }
        return result
    }
}
