package com.kmpstarter.generator_data.markers

import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.LIB_MODE_DELETABLE_MODULES
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.LOCAL_MODULES
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Every `:starter:*` and `:features:*` module in the template must be known to the generator, or the
 * CLI and the web generator can't offer it. See generator/ADDING_A_MODULE.md.
 */
class TemplateModulesCoverageTest {

    private val repoRoot: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "composeApp").isDirectory }
        ?: fail("Could not find the repository root from ${File("").absolutePath}")

    private val modulePaths: Set<String> = StarterModules.all().map { it.moduleGradlePath() }.toSet()

    /** The feature module the template ships as an example; the generator renames it, it isn't a starter module. */
    private val exampleFeaturePrefix = ":features:your-feature:"

    @Test
    fun everyTemplateModuleIsAStarterModule() {
        val included = Regex("""include\("(:[^"]+)"\)""")
            .findAll(File(repoRoot, "settings.gradle.kts").readText())
            .map { it.groupValues[1] }
            .filter { it.startsWith(":starter:") || it.startsWith(":features:") }
            .filterNot { it.startsWith(exampleFeaturePrefix) }
            .toSet()
        assertEquals(
            expected = included.sorted(),
            actual = modulePaths.sorted(),
            message = "settings.gradle.kts and StarterModules.all() disagree. " +
                "Missing from StarterModules: ${included - modulePaths}. Not in settings: ${modulePaths - included}.",
        )
    }

    @Test
    fun everyModuleIsEitherPublishedOrLocal() {
        val local = LOCAL_MODULES.toSet()
        val libDeletable = LIB_MODE_DELETABLE_MODULES.toSet()
        val published = publishablePaths()
        val problems = modulePaths.sorted().mapNotNull { path ->
            when {
                path in local && path in published -> "$path is in LOCAL_MODULES and also published"
                path in local && path in libDeletable -> "$path is in LOCAL_MODULES and LIB_MODE_DELETABLE_MODULES"
                path !in local && path !in published -> "$path is neither published (KmpLibraryPublishPlugin) nor in LOCAL_MODULES"
                path !in local && path !in libDeletable -> "$path is published but missing from LIB_MODE_DELETABLE_MODULES"
                else -> null
            }
        }
        val unknown = (published + libDeletable + local) - modulePaths
        assertTrue(problems.isEmpty() && unknown.isEmpty(), (problems + unknown.map { "$it is not a StarterModules entry" }).joinToString("\n"))
    }

    @Test
    fun publishedArtifactIdsMatchTheGenerator() {
        val published = publishablePaths()
        val artifactIds = Regex(""""(:[^"]+)"\s*->\s*"([^"]+)"""")
            .findAll(publishPluginSource())
            .associate { it.groupValues[1] to it.groupValues[2] }
        val mismatches = StarterModules.all()
            .filter { it.moduleGradlePath() in published }
            .mapNotNull { module ->
                val path = module.moduleGradlePath()
                val publishedId = artifactIds[path]
                if (publishedId == module.mavenArtifactId()) null
                else "$path: KmpLibraryPublishPlugin publishes '$publishedId', generator expects '${module.mavenArtifactId()}'"
            }
        assertTrue(mismatches.isEmpty(), mismatches.joinToString("\n"))
    }

    private fun publishPluginSource(): String =
        File(repoRoot, "build-logic/plugins/src/main/kotlin/KmpLibraryPublishPlugin.kt").readText()

    private fun publishablePaths(): Set<String> {
        val source = publishPluginSource()
        val start = source.indexOf("PUBLISHABLE_MODULE_PATHS")
        val end = source.indexOf("fun mavenArtifactId", startIndex = start)
        if (start < 0 || end < 0) fail("PUBLISHABLE_MODULE_PATHS not found in KmpLibraryPublishPlugin.kt")
        return Regex(""""(:[^"]+)"""").findAll(source.substring(start, end)).map { it.groupValues[1] }.toSet()
    }
}
