package com.kmpstarter.generator_data

import com.kmpstarter.generator_data.impl.InMemoryFileManager
import com.kmpstarter.generator_data.impl.zip.StoreZip
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProject
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.LOCAL_MODULES
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Generates projects from this repository's real template (its tracked files), for every optional
 * module group alone, required-only and everything, in both modes, and checks that nothing in the
 * output still points at a module that was left out.
 */
class RealTemplateGenerateTest {

    @Test
    fun requiredOnly() = checkBothModes(emptySet())

    @Test
    fun everything() = checkBothModes(ModuleCatalog.optionalOptions().map { it.module }.toSet())

    @Test
    fun eachOptionalGroupAlone() {
        val groups = ModuleCatalog.optionalOptions().groupBy { it.group }
        groups.forEach { (group, options) ->
            checkBothModes(options.map { it.module }.toSet(), label = group.name)
        }
    }

    @Test
    fun eachOptionalModuleAloneInModuleMode() {
        ModuleCatalog.optionalOptions().forEach { option ->
            check(generate(setOf(option.module), ProjectMode.MODULE), ProjectMode.MODULE, option.id)
        }
    }

    @Test
    fun packageInsideComKmpstarterKeepsEverySourceFile() {
        val all = ModuleCatalog.optionalOptions().map { it.module }.toSet()
        val reference = generate(all, ProjectMode.MODULE)
        val nested = generate(all, ProjectMode.MODULE, packageName = "com.kmpstarter.myapp")

        val referenceKt = reference.keys.count { it.endsWith(".kt") }
        val nestedKt = nested.keys.count { it.endsWith(".kt") }
        assertEquals(referenceKt, nestedKt, "Kotlin files lost when the package is inside com.kmpstarter")
        assertTrue(
            nested.keys.any { it.startsWith("composeApp/src/commonMain/kotlin/com/kmpstarter/myapp/") },
            "composeApp sources should move to com/kmpstarter/myapp",
        )
        assertFalse(nested.keys.any { "__starter_package_move" in it }, "temporary package folders left behind")
    }

    private fun checkBothModes(optional: Set<StarterModules>, label: String = optional.size.toString()) {
        ProjectMode.entries.forEach { mode -> check(generate(optional, mode), mode, label) }
    }

    private fun check(files: Map<String, ByteArray>, mode: ProjectMode, label: String) {
        val context = "[$mode $label]"
        val kept = keptModules()
        val dropped = StarterModules.all().toSet() - kept

        assertFalse(files.keys.any { it.startsWith(".starter/") || "/.starter/" in it }, "$context .starter/ in output")
        assertTrue("gradlew" in files, "$context gradlew missing")

        val sources = files.filterKeys { it.endsWith(".kt") || it.endsWith(".kts") }
            .mapValues { (_, bytes) -> bytes.decodeToString() }
        val problems = mutableListOf<String>()
        dropped.forEach { module ->
            val packageRef = Regex("""(?<![\w.])${Regex.escape(module.packageName)}(?![\w])""")
            val projectRef = Regex("""${Regex.escape(module.moduleGradleDep(ProjectMode.MODULE))}(?![\w])""")
            val libRef = Regex("""${Regex.escape(module.moduleGradleDep(ProjectMode.LIB))}(?![\w])""")
            sources.forEach { (path, text) ->
                if (packageRef.containsMatchIn(text)) problems += "$path uses ${module.packageName}"
                if (path.endsWith(".kts") && (projectRef.containsMatchIn(text) || libRef.containsMatchIn(text))) {
                    problems += "$path depends on dropped ${module.moduleGradlePath()}"
                }
            }
        }
        assertTrue(problems.isEmpty(), "$context references to modules left out:\n" + problems.distinct().joinToString("\n"))

        val settings = files.getValue("settings.gradle.kts").decodeToString()
        StarterModules.all().forEach { module ->
            val include = "include(\"${module.moduleGradlePath()}\")"
            val shouldInclude = module in kept && (mode == ProjectMode.MODULE || module.moduleGradlePath() in LOCAL_MODULES)
            assertEquals(shouldInclude, include in settings, "$context settings.gradle.kts $include")
            val dirKept = files.keys.any { it.startsWith(module.moduleFilePath() + "/") }
            assertEquals(shouldInclude, dirKept, "$context folder of ${module.moduleGradlePath()}")
        }

        val androidApp = files.getValue("androidApp/build.gradle.kts").decodeToString()
        val needsFirebase = listOf(
            StarterModules.Features.RemoteConfig.Data,
            StarterModules.Features.Analytics.DataFirebase,
            StarterModules.Features.Notifications.Push,
        ).any { it in kept }
        assertEquals(needsFirebase, "alias(libs.plugins.google.services)" in androidApp, "$context google-services plugin")
    }

    /** What the generator should keep: required modules, the picked ones and their dependencies. */
    private fun keptModules(): Set<StarterModules> = lastProject!!.modules.let { modules ->
        val result = linkedSetOf<StarterModules>()
        fun add(module: StarterModules) {
            if (result.add(module)) module.dependencies().forEach(::add)
        }
        modules.forEach(::add)
        result
    }

    private var lastProject: StarterProject? = null

    private fun generate(
        optional: Set<StarterModules>,
        mode: ProjectMode,
        packageName: String = "com.kmpstarter",
    ): Map<String, ByteArray> = runBlocking {
        val project = StarterProject(
            projectName = "Sample",
            packageName = packageName,
            mode = mode,
            featureName = "notes",
            includeWorkflows = false,
            modules = ModuleCatalog.ensureRequiredIncluded(optional),
        )
        lastProject = project
        val repository = StarterProjectsRepositoryImpl(
            fileManager = InMemoryFileManager(),
            sourceCodeProvider = FixedSourceCodeProvider(RealTemplate.zip),
        )
        val zip = repository.generate(project).getOrElse { fail("generate failed for $mode $optional", it) }
        assertTrue("gradlew" in StoreZip.executableEntries(zip), "gradlew should be executable")
        readZipEntries(zip)
    }
}
