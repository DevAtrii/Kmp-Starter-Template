package com.kmpstarter.generator_data

import com.kmpstarter.generator_data.impl.FileManagerImpl
import com.kmpstarter.generator_data.impl.InMemoryFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager.Companion.getFileAs
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterJsonFormat
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterModules.Features.Purchases
import com.kmpstarter.generator_domain.StarterProject
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * include, exclude, upgrade and init on real projects: ones generated from this repository's template,
 * and the JetBrains wizard project.
 */
class ExistingProjectFlowsTest {

    private val purchases = listOf(Purchases.Presentation, Purchases.Data, Purchases.Domain)

    @Test
    fun excludeRefusesAModuleOthersNeed() = runBlocking {
        val env = generated(ProjectMode.MODULE, everything())
        val error = env.repo.excludeModule(env.dir, Purchases.Domain, ProjectMode.MODULE).exceptionOrNull()
        assertContains(error?.message.orEmpty(), "feature-purchases-data")
        assertTrue(env.exists("features/purchases/domain/build.gradle.kts"), "nothing should change")
    }

    @Test
    fun excludeRemovesModulesAndTheirAppCodeInBothModes() = runBlocking {
        ProjectMode.entries.forEach { mode ->
            val env = generated(mode, everything())
            val cleaned = purchases.flatMap { module ->
                env.repo.excludeModule(env.dir, module, mode).getOrThrow().cleanedFiles
            }
            assertTrue(cleaned.isNotEmpty(), "$mode: app code of the purchases modules should be removed")
            assertNoReferences(env, purchases, "$mode")
            purchases.forEach { module ->
                assertFalse(env.exists("${module.moduleFilePath()}/build.gradle.kts"), "$mode ${module.moduleFilePath()}")
            }
        }
    }

    @Test
    fun excludeInLibModeDeletesALocalModule() = runBlocking {
        val env = generated(ProjectMode.LIB, everything())
        env.repo.excludeModule(env.dir, StarterModules.Features.Database, ProjectMode.LIB).getOrThrow()
        assertFalse(env.exists("features/database/build.gradle.kts"))
        assertFalse("include(\":features:database\")" in env.read("settings.gradle.kts"))
        assertNoReferences(env, listOf(StarterModules.Features.Database), "LIB")
    }

    @Test
    fun includeAddsModulesAndShowsHowToWireThem() = runBlocking {
        val env = generated(ProjectMode.MODULE, emptySet())
        val result = env.repo.includeModule(env.dir, Purchases.Presentation, ProjectMode.MODULE).getOrThrow()

        val expected = closure(Purchases.Presentation) - StarterModules.required().toSet()
        assertEquals("composeApp", result.targetModule)
        assertEquals(expected.map { it.moduleGradlePath() }.toSet(), result.added.toSet())
        expected.forEach { module ->
            assertTrue(env.exists("${module.moduleFilePath()}/build.gradle.kts"), module.moduleFilePath())
            assertContains(env.read("settings.gradle.kts"), "include(\"${module.moduleGradlePath()}\")")
        }
        assertContains(env.read("composeApp/build.gradle.kts"), "implementation(projects.features.purchases.presentation)")
        assertTrue(result.wiring.any { it.wholeFile }, "the paywall defaults file belongs to purchases-presentation")
        assertTrue(result.wiring.any { !it.wholeFile && it.code.isNotBlank() }, "Koin and init lines")

        val again = env.repo.includeModule(env.dir, Purchases.Presentation, ProjectMode.MODULE).getOrThrow()
        assertTrue(again.added.isEmpty(), "including twice adds nothing")
    }

    @Test
    fun includeInAModuleModeProjectWithItsOwnPackageMovesTheNewModules() = runBlocking {
        val env = generated(ProjectMode.MODULE, emptySet(), packageName = "com.example.notes")
        val added = env.repo.includeModule(env.dir, Purchases.Presentation, ProjectMode.MODULE).getOrThrow().added
        assertTrue(added.isNotEmpty())

        StarterModules.all().filter { it.moduleGradlePath() in added }.forEach { module ->
            val sources = env.files(module.moduleFilePath()).filter { it.endsWith(".kt") || it.endsWith(".kts") }
            assertTrue(sources.isNotEmpty(), module.moduleFilePath())
            sources.forEach { path ->
                assertFalse("com.kmpstarter" in env.read(path), "$path still uses com.kmpstarter")
                assertFalse("/com/kmpstarter/" in path, "$path is still in com/kmpstarter")
            }
        }
    }

    @Test
    fun upgradeOnlySkipsModulesWithLocalEdits() = runBlocking {
        val env = generated(ProjectMode.MODULE, everything(), packageName = "com.example.notes")
        env.write("features/database/build/generated.txt", "build output")
        val coreFile = env.files("starter/core").first { it.endsWith(".kt") }
        env.write(coreFile, env.read(coreFile) + "\n// edited\n")

        val result = env.repo.upgrade(env.dir, targetVersion = "0.6.0").getOrThrow()

        assertEquals(listOf(":starter:core"), result.skippedBecauseDirty)
        assertContains(result.upgraded, ":features:database")
        assertContains(env.read(coreFile), "// edited")
    }

    @Test
    fun adoptAddsBuildLogicAndUsesTheProjectsPluginAliases() = runBlocking {
        val root = Files.createTempDirectory("adopt-real")
        val fileManager = FileManagerImpl()
        fileManager.extractZip(locateKotlinProjectZip().toString(), root.toString()).getOrThrow()
        val project = root.resolve("KotlinProject")
        val repo = StarterProjectsRepositoryImpl(
            fileManager = CwdFileManager(root.toString()),
            sourceCodeProvider = FixedSourceCodeProvider(RealTemplate.zip),
        )

        val result = repo.adoptExistingProject(project.toString(), ProjectMode.MODULE).getOrThrow()

        assertEquals("shared", result.targetModule)
        assertEquals("shared", StarterJsonFormat.decode(project.resolve("starter.json").readText()).targetModule)
        assertTrue(Files.exists(project.resolve("build-logic/plugins/build.gradle.kts")))
        assertContains(project.resolve("settings.gradle.kts").readText(), "includeBuild(\"build-logic\")")
        val toml = project.resolve("gradle/libs.versions.toml").readText()
        assertContains(toml, "build-common = ")
        assertContains(toml, "gradle-plugins = [")
        assertContains(toml, "kotlin-plugin = ")
        val core = project.resolve("starter/core/build.gradle.kts").readText()
        assertContains(core, "libs.plugins.kotlinMultiplatform")
        assertFalse("libs.plugins.kotlin.multiplatform" in core)
    }

    @Test
    fun commandsRefuseGroovySettings() = runBlocking {
        val fileManager = InMemoryFileManager()
        fileManager.writeFile("/groovy/settings.gradle", "rootProject.name = 'app'\n".encodeToByteArray()).getOrThrow()
        val repo = StarterProjectsRepositoryImpl(fileManager, FixedSourceCodeProvider(RealTemplate.zip))
        val error = repo.adoptExistingProject("/groovy", ProjectMode.LIB).exceptionOrNull()
        assertContains(error?.message.orEmpty(), "Groovy")
    }

    /** No file of the project still mentions [modules]: no package imports, no Gradle references. */
    private suspend fun assertNoReferences(env: Env, modules: List<StarterModules>, context: String) {
        val problems = mutableListOf<String>()
        env.files("").filter { it.endsWith(".kt") || it.endsWith(".kts") }.forEach { path ->
            val text = env.read(path)
            modules.forEach { module ->
                if (Regex("""(?<![\w.])${Regex.escape(module.packageName)}(?!\w)""").containsMatchIn(text)) {
                    problems += "$path uses ${module.packageName}"
                }
                ProjectMode.entries.forEach { mode ->
                    if (Regex("""${Regex.escape(module.moduleGradleDep(mode))}(?![\w.])""").containsMatchIn(text)) {
                        problems += "$path depends on ${module.moduleGradlePath()}"
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), "$context:\n" + problems.joinToString("\n"))
    }

    private fun closure(module: StarterModules): Set<StarterModules> =
        setOf(module) + module.dependencies().flatMap(::closure)

    private fun everything(): Set<StarterModules> = ModuleCatalog.optionalOptions().map { it.module }.toSet()

    private suspend fun generated(
        mode: ProjectMode,
        optional: Set<StarterModules>,
        packageName: String = "com.kmpstarter",
    ): Env {
        val fileManager = InMemoryFileManager()
        val repo = StarterProjectsRepositoryImpl(fileManager, FixedSourceCodeProvider(RealTemplate.zip))
        val zip = repo.generate(
            StarterProject(
                projectName = "Sample",
                packageName = packageName,
                mode = mode,
                featureName = "notes",
                includeWorkflows = false,
                modules = ModuleCatalog.ensureRequiredIncluded(optional),
            ),
        ).getOrThrow()
        fileManager.writeFile("/project.zip", zip).getOrThrow()
        fileManager.extractZip("/project.zip", "/app").getOrThrow()
        fileManager.delete("/project.zip").getOrThrow()
        return Env(fileManager, repo, "/app")
    }

    private class Env(
        val fileManager: InMemoryFileManager,
        val repo: StarterProjectsRepositoryImpl,
        val dir: String,
    ) {
        suspend fun read(relative: String): String = fileManager.getFileAs("$dir/$relative").getOrThrow()
        suspend fun exists(relative: String): Boolean = fileManager.getFile("$dir/$relative").isSuccess
        suspend fun write(relative: String, text: String) {
            fileManager.writeFile("$dir/$relative", text.encodeToByteArray()).getOrThrow()
        }

        /** Files under [relative], relative to the project. */
        suspend fun files(relative: String): List<String> =
            fileManager.getFilesRecursively(if (relative.isEmpty()) dir else "$dir/$relative")
                .map { it.removePrefix("$dir/") }
    }

    private fun locateKotlinProjectZip(): Path =
        RealTemplate.repoRoot.toPath().resolve("generator/KotlinProject.zip")
            .also { check(Files.isRegularFile(it)) { "generator/KotlinProject.zip not found" } }
}
