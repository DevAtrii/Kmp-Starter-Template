package com.kmpstarter.generator_web.presentation

import com.kmpstarter.generator_domain.AdoptResult
import com.kmpstarter.generator_domain.ExcludeResult
import com.kmpstarter.generator_domain.IncludeResult
import com.kmpstarter.generator_domain.GenerateProgress
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.ProjectZip
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProject
import com.kmpstarter.generator_domain.StarterProjectsRepository
import com.kmpstarter.generator_domain.UpgradeResult
import kotlinx.coroutines.delay

/**
 * Walks through every generation step without building anything, then returns an empty zip.
 * Used by the web app's `?demo` mode to try the UI without downloading the starter source.
 */
class DemoStarterProjectsRepository(private val stepMillis: Long = 250) : StarterProjectsRepository {

    override suspend fun generate(
        project: StarterProject,
        onProgress: GenerateProgress,
        sourceZipPath: String?,
    ): Result<ProjectZip> {
        GeneratorUiState.WEB_STEPS.forEach { step ->
            onProgress.onStep(step)
            delay(stepMillis)
        }
        return Result.success(EMPTY_ZIP)
    }

    override suspend fun includeModule(
        workingDir: String, module: StarterModules, mode: ProjectMode, packageName: String?,
        targetModule: String?, sourceZipPath: String?,
    ): Result<IncludeResult> = unsupported()

    override suspend fun excludeModule(
        workingDir: String, module: StarterModules, mode: ProjectMode, targetModule: String?,
    ): Result<ExcludeResult> = unsupported()

    override suspend fun upgrade(
        workingDir: String, modules: List<StarterModules>?, targetVersion: String?, force: Boolean,
        sourceZipPath: String?,
    ): Result<UpgradeResult> = unsupported()

    override suspend fun adoptExistingProject(
        workingDir: String, mode: ProjectMode, modules: List<StarterModules>?, packageName: String?,
        targetModule: String?, sourceZipPath: String?, starterVersion: String?,
    ): Result<AdoptResult> = unsupported()

    override suspend fun installedModules(workingDir: String): Result<List<StarterModules>> = unsupported()

    override suspend fun detectPackageName(workingDir: String): String? = null

    private fun <T> unsupported(): Result<T> =
        Result.failure(UnsupportedOperationException("The web generator only creates new projects."))

    private companion object {
        /** End-of-central-directory record of a zip with no entries. */
        val EMPTY_ZIP = byteArrayOf(0x50, 0x4b, 0x05, 0x06) + ByteArray(18)
    }
}
