/*
 *
 *  *
 *  *  * Copyright (c) 2026
 *  *  *
 *  *  * Author: Athar Gul
 *  *  * GitHub: https://github.com/DevAtrii/Kmp-Starter-Template
 *  *  * YouTube: https://www.youtube.com/@devatrii/videos
 *  *  *
 *  *  * All rights reserved.
 *  *
 *  *
 *
 */

package com.kmpstarter.generator_cli.commands.viewmodels

import androidx.lifecycle.ViewModel
import com.kmpstarter.generator_cli.util.CliPaths
import com.kmpstarter.generator_data.impl.LocalSourceCodeProvider
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterJson
import com.kmpstarter.generator_domain.StarterJsonFormat
import com.kmpstarter.generator_domain.StarterProjectsRepository
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.DEFAULT_PACKAGE_NAME
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.STARTER_JSON_FILE
import kotlinx.serialization.encodeToString

data class InitResult(
    val starterJsonPath: String,
    val adopted: Boolean,
    val packageName: String,
    val starterVersion: String,
    val targetModule: String? = null,
    val warnings: List<String> = emptyList(),
)

class InitViewModel(
    private val fileManager: StarterProjectFileManager,
    private val sourceCodeProvider: StarterProjectSourceCodeProvider,
    private val repository: StarterProjectsRepository,
) : ViewModel() {

    suspend fun init(
        dir: String,
        packageName: String,
        mode: ProjectMode,
        starterVersion: String?,
        sourceZipPath: String? = null,
    ): Result<InitResult> = runCatching {
        val workingDir = CliPaths.resolve(fileManager.getCurrentDir(), dir)
        val zip = sourceZipPath?.let { CliPaths.resolve(fileManager.getCurrentDir(), it) }

        if (fileManager.getFile("$workingDir/settings.gradle.kts").isSuccess) {
            val adopted = repository.adoptExistingProject(
                workingDir = workingDir,
                mode = mode,
                packageName = packageName,
                sourceZipPath = zip,
                starterVersion = starterVersion,
            ).getOrThrow()
            return@runCatching InitResult(
                starterJsonPath = "$workingDir/$STARTER_JSON_FILE",
                adopted = true,
                packageName = adopted.packageName,
                starterVersion = fileManager.getFile("$workingDir/$STARTER_JSON_FILE").getOrThrow()
                    .decodeToString()
                    .let(StarterJsonFormat::decode)
                    .starterVersion,
                targetModule = adopted.targetModule,
                warnings = adopted.warnings,
            )
        }

        val version = starterVersion ?: sourceCodeProvider.getSourceCode().getOrThrow().version
        val starterJson = StarterJson(
            packageName = packageName,
            starterVersion = version,
            mode = mode,
        )
        val path = "$workingDir/$STARTER_JSON_FILE"
        fileManager.writeFile(
            path = path,
            content = StarterJsonFormat.encode(starterJson).encodeToByteArray(),
        ).getOrThrow()

        InitResult(starterJsonPath = path, adopted = false, packageName = packageName, starterVersion = version)
    }

    /**
     * The version `init` uses when none is given: the one in [sourceZipPath], else the newest release
     * this CLI supports. Reads release names only, never downloads the source. Null when offline.
     */
    suspend fun defaultStarterVersion(sourceZipPath: String? = null): String? {
        if (sourceZipPath != null) {
            val zip = CliPaths.resolve(fileManager.getCurrentDir(), sourceZipPath)
            return LocalSourceCodeProvider(fileManager = fileManager, zipPath = zip)
                .getSourceCode(null)
                .getOrNull()
                ?.version
        }
        val support = sourceCodeProvider.getSourceVersionSupport().getOrNull() ?: return null
        return if (support.cliSupportsLatest) support.newestAvailable else support.maxSupported
    }

    /** The package of the project in [dir] (Android namespace or applicationId), else the starter's. */
    suspend fun defaultPackageName(dir: String = "."): String {
        val workingDir = CliPaths.resolve(fileManager.getCurrentDir(), dir)
        return repository.detectPackageName(workingDir) ?: DEFAULT_PACKAGE_NAME
    }

    /** True when [dir] already has a starter.json. */
    suspend fun hasStarterJson(dir: String): Boolean {
        val workingDir = CliPaths.resolve(fileManager.getCurrentDir(), dir)
        return fileManager.getFile("$workingDir/$STARTER_JSON_FILE").isSuccess
    }
}
