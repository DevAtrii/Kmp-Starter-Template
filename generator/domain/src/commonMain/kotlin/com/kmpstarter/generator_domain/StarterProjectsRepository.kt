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

package com.kmpstarter.generator_domain

typealias ProjectZip = ByteArray

data class UpgradeResult(
    val fromVersion: String,
    val toVersion: String,
    val upgraded: List<String>,
    val skippedBecauseDirty: List<String>,
    /** Things the user should know about, e.g. that local edits could not be told apart from version changes. */
    val warnings: List<String> = emptyList(),
)

data class AdoptResult(
    val targetModule: String,
    val packageName: String,
    val included: List<String>,
    val warnings: List<String> = emptyList(),
)

/**
 * Code from the template that wires a module into the app (Koin modules, init calls), for the user to
 * paste: `include` can't edit the app's own code.
 */
data class WiringHint(
    /** The template file the code comes from, relative to the project root. */
    val file: String,
    /** The module's lines in that file, or a note that the whole file belongs to the module. */
    val code: String,
    val wholeFile: Boolean = false,
)

data class IncludeResult(
    val targetModule: String,
    /** Gradle paths of the modules added, dependencies included; empty when all were already there. */
    val added: List<String>,
    val wiring: List<WiringHint> = emptyList(),
    val warnings: List<String> = emptyList(),
)

data class ExcludeResult(
    val targetModule: String,
    /** Files outside the module whose `starter:module` blocks for it were removed. */
    val cleanedFiles: List<String> = emptyList(),
)



interface StarterProjectsRepository {

    companion object {

        const val DEFAULT_TARGET_MODULE = "composeApp"
        const val DEFAULT_PACKAGE_NAME = "com.kmpstarter"
        const val STARTER_FOLDER = ".starter"
        const val STARTER_JSON_FILE = "starter.json"

        val TOOLING_SOURCE_CODE_FOLDERS = listOf(
            "docs",
            "generator",
            "site",
            ".git",
            // JS lockfiles of the generator's own web targets; apps made from the template have none.
            "kotlin-js-store",
        )
        val TOOLING_SOURCE_CODE_FILES = listOf(
            "zensical.toml",
            "mkdocs.yml",
            // Instructions for working on the template itself, not on apps made from it.
            "AGENTS.md",
            "CLAUDE.md",
            "temp.txt",
        )
        val TOOLING_SETTINGS_GRADLE_MODULES = listOf(
            ":generator:data",
            ":generator:domain",
            ":generator:web",
            ":generator:cli",
        )
        /** when ProjectMode.LIB then keep these modules & add rest as library*/
        val LIB_MODE_DELETABLE_MODULES = listOf(
            ":features:analytics:data",
            ":features:analytics:data-firebase",
            ":features:analytics:domain",
            ":features:locale",
            ":features:navigation",
            ":features:notifications:core",
            ":features:notifications:local",
            ":features:notifications:push",
            ":features:purchases:data",
            ":features:purchases:domain",
            ":features:purchases:presentation",
            ":features:remote_config:data",
            ":features:remote_config:domain",
            ":features:remote_config:presentation",
            ":starter:core",
            ":starter:native:bindings",
            ":starter:ui:utils",
            ":starter:ui:layouts",
            ":starter:ui:components",
            ":starter:utils",
        )

        /**Modules that aren't published on maven but can be added to project regardless of ProjectMode**/
        val LOCAL_MODULES = listOf(
            ":features:core:data",
            ":features:core:domain",
            ":features:core:presentation",
            ":features:database",
            ":features:resources",
        )
    }

    suspend fun generate(
        project: StarterProject,
        onProgress: GenerateProgress = GenerateProgress { },
        sourceZipPath: String? = null,
    ): Result<ProjectZip>

    suspend fun includeModule(
        workingDir: String,
        module: StarterModules,
        mode: ProjectMode,
        /** The app package; null reads it from starter.json. */
        packageName: String? = null,
        /** The module to add the dependency to; null reads starter.json, then looks for composeApp or shared. */
        targetModule: String? = null,
        sourceZipPath: String? = null,
    ): Result<IncludeResult>

    /**
     * Removes [module] from the project. Fails, changing nothing, when the module is required or another
     * installed module still needs it.
     */
    suspend fun excludeModule(
        workingDir: String,
        module: StarterModules,
        mode: ProjectMode,
        targetModule: String? = null,
    ): Result<ExcludeResult>

    suspend fun upgrade(
        workingDir: String,
        modules: List<StarterModules>? = null,
        targetVersion: String? = null,
        force: Boolean = false,
        sourceZipPath: String? = null,
    ): Result<UpgradeResult>

    /**
     * Add the starter template into an existing KMP app (JetBrains wizard or similar).
     * Detects the shared/composeApp module and application package when omitted.
     */
    suspend fun adoptExistingProject(
        workingDir: String,
        mode: ProjectMode,
        modules: List<StarterModules>? = null,
        packageName: String? = null,
        targetModule: String? = null,
        sourceZipPath: String? = null,
        starterVersion: String? = null,
    ): Result<AdoptResult>

    /**
     * Starter modules already in the project at [workingDir]: modules included in
     * `settings.gradle.kts`, plus starter libraries referenced from any included module's build file.
     */
    suspend fun installedModules(workingDir: String): Result<List<StarterModules>>

    /** The app package of the project at [workingDir] (Android namespace or applicationId), or null. */
    suspend fun detectPackageName(workingDir: String): String?
}