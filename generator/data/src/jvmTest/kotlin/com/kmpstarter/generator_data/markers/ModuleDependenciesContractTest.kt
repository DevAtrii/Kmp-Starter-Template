package com.kmpstarter.generator_data.markers

import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * [StarterModules.dependencies] must match the `projects.*` dependencies in each module's real
 * build.gradle.kts, or the generator leaves out a module the project needs to compile.
 */
class ModuleDependenciesContractTest {

    private val repoRoot: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "composeApp").isDirectory }
        ?: fail("Could not find the repository root from ${File("").absolutePath}")

    private val byAccessor: Map<String, StarterModules> =
        StarterModules.all().associateBy { it.moduleGradleDep(ProjectMode.MODULE) }

    @Test
    fun dependenciesMatchBuildFiles() {
        val mismatches = StarterModules.all().mapNotNull { module ->
            val buildFile = File(repoRoot, module.moduleFilePath().let(::realDir) + "/build.gradle.kts")
            if (!buildFile.isFile) return@mapNotNull "${module.moduleGradlePath()}: no build file at ${buildFile.relativeTo(repoRoot)}"
            val actual = Regex("""projects(?:\.[A-Za-z0-9]+)+""").findAll(buildFile.readText())
                .map { it.value }
                .filter { it in byAccessor }
                .map { byAccessor.getValue(it) }
                .filter { it != module }
                .toSet()
            val declared = module.dependencies().toSet()
            if (actual == declared) null
            else "${module.moduleGradlePath()}: build file uses ${actual.names()}, dependencies() says ${declared.names()}"
        }
        assertTrue(mismatches.isEmpty(), mismatches.joinToString("\n"))
    }

    /** moduleFilePath() lowercases; map it back to the folder that exists on disk. */
    private fun realDir(path: String): String {
        var dir = repoRoot
        path.split('/').forEach { segment ->
            dir = dir.listFiles()?.firstOrNull { it.isDirectory && it.name.replace("_", "").replace("-", "").equals(segment.replace("_", "").replace("-", ""), ignoreCase = true) }
                ?: return path
        }
        return dir.relativeTo(repoRoot).path
    }

    private fun Set<StarterModules>.names() = map { it.moduleGradlePath() }.sorted().toString()
}
