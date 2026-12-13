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

package com.kmpstarter.generator_data

import com.kmpstarter.generator_data.impl.LocalSourceCodeProvider
import com.kmpstarter.generator_data.interfaces.SourceCode
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager.Companion.getFileAs
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider
import com.kmpstarter.generator_domain.GenerateProgress
import com.kmpstarter.generator_domain.GenerateStep
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.ProjectZip
import com.kmpstarter.generator_domain.StarterJson
import com.kmpstarter.generator_domain.StarterJsonFormat
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProject
import com.kmpstarter.generator_domain.StarterProjectsRepository
import com.kmpstarter.generator_domain.AdoptResult
import com.kmpstarter.generator_domain.ExcludeResult
import com.kmpstarter.generator_domain.IncludeResult
import com.kmpstarter.generator_domain.WiringHint
import com.kmpstarter.generator_domain.UpgradeResult
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.DEFAULT_PACKAGE_NAME
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.DEFAULT_TARGET_MODULE
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.LIB_MODE_DELETABLE_MODULES
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.LOCAL_MODULES
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.STARTER_FOLDER
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.STARTER_JSON_FILE
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.TOOLING_SETTINGS_GRADLE_MODULES
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.TOOLING_SOURCE_CODE_FILES
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.TOOLING_SOURCE_CODE_FOLDERS
import com.kmpstarter.generator_data.markers.ModuleMarkers
import kotlin.random.Random

class StarterProjectsRepositoryImpl(
    private val fileManager: StarterProjectFileManager,
    private val sourceCodeProvider: StarterProjectSourceCodeProvider,
) : StarterProjectsRepository {
    /** This directory will be used temporary for creating project
     * for example workingDir could be `/Users/ahmed/Coding/note-app/.starter/generation`
     * this should be used inside `generate` function**/
    private var currentWorkingDir: String =
        fileManager.getCurrentDir() + "/$STARTER_FOLDER/generation"

    /** Whether the template being generated uses `// starter:module` markers (0.7.0 and later). */
    private var templateHasMarkers = false

    override suspend fun generate(
        project: StarterProject,
        onProgress: GenerateProgress,
        sourceZipPath: String?,
    ): Result<ProjectZip> {
        currentWorkingDir =
            "${fileManager.getCurrentDir()}/$STARTER_FOLDER/generation-${Random.nextLong().toULong().toString(radix = 16)}"
        return try {
            runCatching {
                fileManager.delete(path = currentWorkingDir).getOrThrow()

                onProgress.onStep(GenerateStep.GETTING_SOURCE_CODE)
                val sourceCode = resolveSourceCode(version = null, sourceZipPath = sourceZipPath)

                onProgress.onStep(GenerateStep.EXTRACTING_SOURCE_CODE)
                // Keep the source zip outside the work dir: everything in it is packed into the output.
                val zipPath = "$currentWorkingDir.source.zip"
                fileManager.writeFile(
                    path = zipPath,
                    content = sourceCode.content,
                ).getOrThrow()
                try {
                    fileManager.extractZip(path = zipPath, output = currentWorkingDir).getOrThrow()
                } finally {
                    fileManager.delete(path = zipPath)
                }

                onProgress.onStep(GenerateStep.REMOVING_TOOLING)
                removeToolingSourceCode(project = project).getOrThrow()

                onProgress.onStep(GenerateStep.CONFIGURING_WORKFLOWS)
                configureGitHubWorkflows(project = project).getOrThrow()

                onProgress.onStep(GenerateStep.CONFIGURING_MODULES)
                configureProjectModules(project = project, sourceCode = sourceCode).getOrThrow()
                onProgress.onStep(GenerateStep.CONFIGURING_GRADLE_PLUGINS)
                configureGradlePlugins(project = project).getOrThrow()

                onProgress.onStep(GenerateStep.CONFIGURING_FEATURE)
                configureYourFeature(project = project).getOrThrow()

                onProgress.onStep(GenerateStep.CONFIGURING_PROJECT_NAME)
                configureProjectName(project = project).getOrThrow()

                onProgress.onStep(GenerateStep.CONFIGURING_PACKAGE_NAME)
                configurePackageName(project = project).getOrThrow()

                onProgress.onStep(GenerateStep.CREATING_STARTER_JSON)
                createStarterJson(project = project, sourceCode = sourceCode).getOrThrow()

                onProgress.onStep(GenerateStep.PACKAGING_ZIP)
                fileManager.createZip(path = currentWorkingDir).getOrThrow()
            }
        } finally {
            onProgress.onStep(GenerateStep.CLEANING_UP)
            fileManager.delete(path = currentWorkingDir)
        }
    }

    private suspend fun resolveSourceCode(
        version: String?,
        sourceZipPath: String?,
    ): SourceCode {
        if (sourceZipPath != null) {
            return LocalSourceCodeProvider(
                fileManager = fileManager,
                zipPath = sourceZipPath,
            ).getSourceCode(version).getOrThrow()
        }
        return sourceCodeProvider.getSourceCode(version).getOrThrow()
    }


    private suspend fun createStarterJson(
        project: StarterProject,
        sourceCode: SourceCode,
    ): Result<Unit> =
        runCatching {
            val content = StarterJson(
                packageName = project.packageName,
                starterVersion = sourceCode.version,
                mode = project.mode
            )
            val jsonStr = StarterJsonFormat.encode(content)
            fileManager.writeFile(
                path = "$currentWorkingDir/$STARTER_JSON_FILE",
                content = jsonStr.encodeToByteArray()
            ).getOrThrow()

        }

    /**remove plugins when not needed like google-services etc**/
    private suspend fun configureGradlePlugins(project: StarterProject): Result<Unit> =
        runCatching {

            // removing google-services plugin
            configureRemoteConfigForPlugins(project = project).getOrThrow()


            // later add more plugins logic
        }

    private suspend fun configureRemoteConfigForPlugins(project: StarterProject): Result<Unit> =
        runCatching {
            // Every module that talks to Firebase needs the google-services plugin on Android.
            val modules = expandSelectedModules(project.modules)
            if (FIREBASE_MODULES.any { it in modules })
                return@runCatching

            val content = fileManager.getFileAs(
                path = "$currentWorkingDir/androidApp/build.gradle.kts"
            ).getOrThrow()
            val updated = content.replace(
                "alias(libs.plugins.google.services)",
                ""
            )
            fileManager.writeFile(
                path = "$currentWorkingDir/androidApp/build.gradle.kts",
                content = updated.encodeToByteArray()
            ).getOrThrow()

            if (templateHasMarkers || StarterModules.Features.RemoteConfig.Domain in modules)
                return@runCatching

            // remote config doesn't exist even remove initialization code
            val initKmpPath =
                "$currentWorkingDir/composeApp/src/commonMain/kotlin/com/kmpstarterapp/core/InitKmpApp.kt"
            val initKmpContent = fileManager.getFileAs(path = initKmpPath).getOrThrow()
            val updatedInitKmpContent = initKmpContent
                .replace(
                    Regex(
                        """private\s+fun\s+initRemoteConfig\(\)\s*\{\s*CoroutineScope\(Dispatchers\.IO\)\.launch\s*\{[\s\S]*?^\s*}\s*^\s*}""",
                        setOf(RegexOption.MULTILINE)
                    ),
                    ""
                )
                .replace(
                    Regex("""^\s*initRemoteConfig\(\)\s*$""", setOf(RegexOption.MULTILINE)),
                    ""
                )
            fileManager.writeFile(
                path = initKmpPath,
                content = updatedInitKmpContent.encodeToByteArray()
            ).getOrThrow()
        }

    /**
     *  Step 5: rename your-feature inside:
     *   - settings-gradle.kts
     *   - feature dir
     *   - KOIN modules
     *   - imports
     *   */
    private suspend fun configureYourFeature(project: StarterProject): Result<Unit> = runCatching {
        if (project.featureName == null)
            return@runCatching


        val includeName = project.featureGradleIncludeName()
        val accessorName = project.featureGradleAccessorName()
        val packageSegment = project.featurePackageSegment()
        val pascalName = project.getFeatureNameAsPascalCasing()

        listOf(
            ":features:your-feature:presentation",
            ":features:your-feature:domain",
            ":features:your-feature:data",
        ).forEach { module ->
            removeModuleFromSettingsGradleKts(
                module = module
            ).getOrThrow()
        }

        listOf(
            ":features:$includeName:presentation",
            ":features:$includeName:domain",
            ":features:$includeName:data",
        ).forEach { module ->
            addModuleInsideSettingsGradleKts(
                module = module
            ).getOrThrow()
        }

        // replacing gradle deps
        listOf(
            "${currentWorkingDir}/features/your-feature/data/build.gradle.kts",
            "${currentWorkingDir}/features/your-feature/presentation/build.gradle.kts",
        ).forEach { filePath ->
            val fileContent = fileManager.getFileAs(filePath).getOrThrow()
            val replacedContent = fileContent.replace(
                ".yourFeature",
                ".$accessorName"
            )
            fileManager.writeFile(
                path = filePath,
                content = replacedContent.encodeToByteArray()
            ).getOrThrow()
        }


        // rename KOIN modules & file
        listOf(
            "${currentWorkingDir}/features/your-feature/data/src/commonMain/kotlin/com/kmpstarter/feature_your_feature_data/di/FeatureYourDataModule.kt",
            "${currentWorkingDir}/features/your-feature/domain/src/commonMain/kotlin/com/kmpstarter/feature_your_feature_domain/di/FeatureYourDomainModule.kt",
            "${currentWorkingDir}/features/your-feature/presentation/src/commonMain/kotlin/com/kmpstarter/feature_your_feature_presentation/di/FeatureYourPresentationModule.kt",
        ).forEach { filePath ->
            // rename module name inside
            val fileContent = fileManager.getFileAs(filePath).getOrThrow()
            // language="kotlin"
            val replacedContent = fileContent.replace(
                "val featureYour",
                "val feature$pascalName"
            )
            fileManager.writeFile(
                path = filePath,
                content = replacedContent.encodeToByteArray()
            ).getOrThrow()

            // rename file names
            val toFileName = filePath.split("/").last().replace(
                "FeatureYour",
                "Feature$pascalName"
            )
            fileManager.rename(
                path = filePath,
                to = toFileName
            ).getOrThrow()


        }

        // replacing package name inside sourceFiles
        listOf(
            "$currentWorkingDir/features/your-feature",
            "$currentWorkingDir/composeApp/src/commonMain/kotlin/com/kmpstarterapp/core/di"
        ).forEach { path ->
            fileManager.getFilesRecursively(
                path = path
            ).filter {
                it.endsWith(".kt") || it.endsWith(".kts")
            }.forEach { filePath ->
                val content = fileManager.getFileAs(path = filePath).getOrThrow()
                val updated = content
                    .replace(".feature_your_feature", ".feature_$packageSegment")
                    .let {
                        if (filePath.endsWith(".kts")) {
                            it.replace(
                                ":featureYour",
                                ":feature$pascalName"
                            )
                        } else {
                            it
                        }
                    }
                fileManager.writeFile(
                    path = filePath,
                    content = updated.encodeToByteArray()
                ).getOrThrow()
            }
        }


        // replace packageName inside sourceSets
        fileManager.getDirectoriesRecursively(
            path = "$currentWorkingDir/features/your-feature"
        ).filter {
            it.split("/").last().startsWith("feature_your_feature")
        }.forEach { path ->
            val newPath = path.replace("/feature_your_feature", "/feature_$packageSegment")
            fileManager.rename(
                path = path,
                to = newPath
            ).getOrThrow()
        }
        // fix KOIN modules import inside composeApp/di
        val initKtFilePath =
            "${currentWorkingDir}/composeApp/src/commonMain/kotlin/com/kmpstarterapp/core/di/InitKoin.kt"
        val initKtContent = fileManager.getFileAs(path = initKtFilePath).getOrThrow()
        val updated = initKtContent.replace(
            "featureYour",
            "feature$pascalName",
        )

        fileManager.writeFile(
            path = initKtFilePath,
            content = updated.encodeToByteArray()
        ).getOrThrow()


        // renaming module name
        listOf(
            "${currentWorkingDir}/features/your-feature"
        ).forEach { dir ->
            fileManager.rename(
                path = dir,
                to = includeName
            ).getOrThrow()
        }

        // update composeApp/build.gradle.kts

        val composeAppGradlePath = "$currentWorkingDir/composeApp/build.gradle.kts"
        val composeAppGradleContent = fileManager.getFileAs(composeAppGradlePath).getOrThrow()
        val yourFeatureDeps = buildString {
            appendLine("implementation(projects.features.$accessorName.data)")
            appendLine("implementation(projects.features.$accessorName.domain)")
            appendLine("implementation(projects.features.$accessorName.presentation)")
        }
        val updatedComposeAppGradleContent = buildString {
            val parts = composeAppGradleContent.split("// External Libraries")
            append(parts[0])
            append(yourFeatureDeps)
            append(parts[1])
        }
        fileManager.writeFile(
            path = composeAppGradlePath,
            content = updatedComposeAppGradleContent.encodeToByteArray()
        ).getOrThrow()
    }

    private fun replacePackageInLine(
        line: String,
        targetPackageName: String,
        preserveStarterImports: Boolean,
    ): String {
        if (preserveStarterImports && line.startsWith("import ")) {
            val isStarterImport = StarterModules.all()
                .filter { it.moduleGradlePath() !in LOCAL_MODULES }
                .any { line.startsWith("import ${it.packageName}") }
            if (isStarterImport) return line
        }

        val fromPackage = if (line.contains("${DEFAULT_PACKAGE_NAME}app")) {
            "${DEFAULT_PACKAGE_NAME}app"
        } else {
            DEFAULT_PACKAGE_NAME
        }
        return line.replace(fromPackage, targetPackageName)
    }

    private suspend fun configurePackageName(project: StarterProject): Result<Unit> = runCatching {
        /** replace package name across project including:
         *      - builds.gradle.kts files
         *      - source files
         *      - sourceSet folders like composeApp/src/commonMain/kotlin/com/kmpstarterapp/ -> com/your/packageName etc
         *          - keep in mind the depth of source folders
         * */
        if (project.packageName == DEFAULT_PACKAGE_NAME)
            return@runCatching

        val preserveStarterImports = project.mode == ProjectMode.LIB

        // rename from source-code files
        val allFiles = fileManager
            .getFilesRecursively(path = currentWorkingDir)
            .filter {
                val isTooling = it.startsWith("$currentWorkingDir/$STARTER_FOLDER") ||
                        it.startsWith("$currentWorkingDir/build-logic") ||
                        it.startsWith("$currentWorkingDir/build.gradle.kts")
                val isSource = PACKAGE_REWRITE_EXTENSIONS.any { extension -> it.endsWith(extension) }
                isSource && !isTooling
            }

        allFiles.forEach { codeFile ->
            val fileContent = fileManager.getFileAs(path = codeFile).getOrThrow()
            val updated = fileContent.split("\n").joinToString("\n") { line ->
                replacePackageInLine(
                    line = line,
                    targetPackageName = project.packageName,
                    preserveStarterImports = preserveStarterImports,
                )
            }
            fileManager.writeFile(
                path = codeFile,
                content = updated.encodeToByteArray()
            ).getOrThrow()
        }

        // rename source-sets folders
        relocatePackageFolders(roots = listOf(currentWorkingDir), targetPackageName = project.packageName)
    }

    private suspend fun configureProjectName(project: StarterProject): Result<Unit> = runCatching {
        val path = "${currentWorkingDir}/settings.gradle.kts"
        val settingsGradleKtsContent = fileManager.getFileAs(path = path).getOrThrow()
        val newSettingsGradleKtsContent = settingsGradleKtsContent
            .replace(
                "rootProject.name = \"KmpStarter\"",
                "rootProject.name = \"${project.projectName}\""
            )
        fileManager.writeFile(
            path = path,
            content = newSettingsGradleKtsContent.encodeToByteArray()
        ).getOrThrow()
    }

    /**Step 4: If Library mode then add dependencies to composeApp/build.gradle.kts & delete modules
     *         else keep selected modules @see com.kmpstarter.generator_domain.StarterModules*/
    private suspend fun configureProjectModules(
        project: StarterProject,
        sourceCode: SourceCode,
    ): Result<Unit> = runCatching {
        // Before any package rename, while module packages are still com.kmpstarter.*.
        templateHasMarkers = stripModuleMarkers(project = project).getOrThrow()

        if (project.mode == ProjectMode.LIB) {
            configureProjectModulesForLibMode(
                project = project,
                sourceCode = sourceCode
            ).getOrThrow()
            return@runCatching
        }

        configureProjectModulesForModuleMode(project = project).getOrThrow()
    }

    /**
     * Removes app code that belongs to optional modules the project leaves out, using the
     * `// starter:module` markers in the template (see [ModuleMarkers]).
     *
     * @return false when the template has no markers (older than 0.7.0): callers then fall back
     * to the legacy clean-up, which only knows the Koin entries and the remote config init.
     */
    private suspend fun stripModuleMarkers(project: StarterProject): Result<Boolean> = runCatching {
        val kept = expandSelectedModules(project.modules)
        val keepIds = kept.mapTo(hashSetOf()) { it.mavenArtifactId() }
        val removedPackages = (StarterModules.all() - kept).mapTo(hashSetOf()) { it.packageName }
        var found = false
        fileManager.getFilesRecursively(currentWorkingDir)
            .filter { it.endsWith(".kt") || it.endsWith(".kts") }
            .forEach { path ->
                val content = fileManager.getFileAs(path).getOrThrow()
                if (!ModuleMarkers.hasMarkers(content)) return@forEach
                found = true
                val stripped = runCatching { ModuleMarkers.strip(content, keepIds, removedPackages) }
                    .getOrElse { error -> throw IllegalStateException("${path.removePrefix("$currentWorkingDir/")}: ${error.message}", error) }
                when {
                    stripped == null -> fileManager.delete(path).getOrThrow()
                    stripped != content -> fileManager.writeFile(path, stripped.encodeToByteArray()).getOrThrow()
                }
            }
        found
    }

    private suspend fun configureProjectModulesForLibMode(
        project: StarterProject,
        sourceCode: SourceCode,
    ): Result<Unit> = runCatching {
        // delete extra modules dirs
        val moduleDirs = LIB_MODE_DELETABLE_MODULES.map {
            it.replaceFirst(":", "")
                .replace(":", "/")
        }

        moduleDirs.forEach { dir ->
            val path = "$currentWorkingDir/$dir"
            fileManager.delete(path = path).getOrThrow()
        }

        // removing modules from settings.gradle.kts
        LIB_MODE_DELETABLE_MODULES.forEach { module ->
            removeModuleFromSettingsGradleKts(module = module).getOrThrow()
        }

        // keep or remove non-lib modules i.e database
        val expandedModules = expandSelectedModules(project.modules)
        val selectedModules = expandedModules
            .map { it.moduleGradlePath() }
            .toSet()

        StarterModules.all().forEach { module ->
            val gradlePath = module.moduleGradlePath()

            // Keep every selected module.
            if (gradlePath in selectedModules) {
                return@forEach
            }

            // Only local modules need to be physically removed.
            if (gradlePath !in LOCAL_MODULES) {
                return@forEach
            }


            fileManager.delete("$currentWorkingDir/${module.moduleFilePath()}").getOrThrow()
            removeModuleFromSettingsGradleKts(gradlePath).getOrThrow()
        }
        // add selected modules inside composeApp/build.gradle.kts as libs
        val libsDeps = buildString {
            appendLine("/** Added By KMP Starter Template **/")
            expandedModules.filter {
                it.moduleGradlePath() !in LOCAL_MODULES
            }.forEach { module ->
                appendLine("implementation(${module.moduleGradleDep(mode = project.mode)})")
            }
        }
        // local selected modules as module
        val localDeps = buildString {
            appendLine("// Local Modules")
            expandedModules.filter { it.moduleGradlePath() in LOCAL_MODULES }
                .forEach { module ->
                    appendLine("implementation(${module.moduleGradleDep(mode = ProjectMode.MODULE)})")
                }
        }
        val deps = libsDeps + localDeps
        val path = "$currentWorkingDir/composeApp/build.gradle.kts"
        val buildGradleContent: String = fileManager.getFileAs(path = path).getOrThrow()

        val updated = buildGradleContent.replace(
            Regex(
                """(?s)(commonMain\.dependencies\s*\{\s*)(.*?)(\s*// External Libraries)"""
            )
        ) { match ->
            buildString {
                append(match.groupValues[1])      // commonMain.dependencies {
                append(deps)
                append(match.groupValues[3])      // // External Libraries
            }
        }

        // updating other modules build gradle to add modules as library
        val ignoredBuildGradleFiles = setOf(
            "composeApp/build.gradle.kts",
            "build-logic/build.gradle.kts",
            "build-logic/plugins/build.gradle.kts",
            "build.gradle.kts",
        )

        val localModuleDeps = expandedModules
            .filter { it.moduleGradlePath() in LOCAL_MODULES }
            .map { it.moduleGradleDep(ProjectMode.MODULE) }
            .toSet()

        fileManager.getFilesRecursively(currentWorkingDir)
            .filter { path ->
                path.endsWith("build.gradle.kts") &&
                        path.removePrefix("$currentWorkingDir/")
                            .removePrefix(currentWorkingDir) !in ignoredBuildGradleFiles
            }
            .forEach { path ->
                val content = fileManager.getFileAs(path).getOrThrow()

                var updated = content

                StarterModules.all().forEach { module ->
                    val projectDep = module.moduleGradleDep(ProjectMode.MODULE)

                    // Keep local modules as project dependencies.
                    if (projectDep in localModuleDeps) {
                        return@forEach
                    }

                    updated = updated.replace(
                        projectDep,
                        module.moduleGradleDep(ProjectMode.LIB)
                    )
                }

                if (updated != content) {
                    fileManager.writeFile(
                        path = path,
                        content = updated.encodeToByteArray()
                    ).getOrThrow()
                }
            }

        fileManager.writeFile(
            path = path,
            content = updated.encodeToByteArray()
        ).getOrThrow()

        // Templates without markers: at least drop the Koin entries of modules left out.
        if (!templateHasMarkers) configureKoinModulesForModuleMode(expandedModules).getOrThrow()

        // update library version inside libs.versions.toml
        val libsFilePath = "$currentWorkingDir/gradle/libs.versions.toml"
        val updatedLibs = fileManager.getFileAs(libsFilePath).getOrThrow().replace(
            Regex("""(starter\s*=\s*")([^"]+)(")"""),
            """$1${sourceCode.version}$3"""
        )
        fileManager.writeFile(
            path = libsFilePath,
            content = updatedLibs.encodeToByteArray()
        ).getOrThrow()
    }

    private suspend fun configureProjectModulesForModuleMode(
        project: StarterProject,
    ): Result<Unit> = runCatching {
        val selectedModules = expandSelectedModules(project.modules)
        val selectedDeps = selectedModules
            .map { it.moduleGradleDep(ProjectMode.MODULE) }
            .toSet()

        StarterModules.all().forEach { module ->
            if (module in selectedModules) return@forEach

            fileManager.delete("$currentWorkingDir/${module.moduleFilePath()}").getOrThrow()
            removeModuleFromSettingsGradleKts(module = module.moduleGradlePath()).getOrThrow()
        }

        val composeAppGradlePath = "$currentWorkingDir/composeApp/build.gradle.kts"
        val composeAppGradleContent = fileManager.getFileAs(composeAppGradlePath).getOrThrow()
        val updatedComposeApp = composeAppGradleContent.replace(
            Regex("""(?s)(commonMain\.dependencies\s*\{\s*)(.*?)(\s*// External Libraries)""")
        ) { match ->
            buildString {
                append(match.groupValues[1])
                append(filterProjectDependencies(match.groupValues[2], selectedDeps))
                append(match.groupValues[3])
            }
        }
        fileManager.writeFile(
            path = composeAppGradlePath,
            content = updatedComposeApp.encodeToByteArray()
        ).getOrThrow()

        if (!templateHasMarkers) configureKoinModulesForModuleMode(selectedModules).getOrThrow()

        val libsFilePath = "$currentWorkingDir/gradle/libs.versions.toml"
        val updatedLibs = removeStarterLibrariesFromToml(
            fileManager.getFileAs(libsFilePath).getOrThrow()
        )
        fileManager.writeFile(
            path = libsFilePath,
            content = updatedLibs.encodeToByteArray()
        ).getOrThrow()
    }

    private fun expandSelectedModules(modules: List<StarterModules>): Set<StarterModules> {
        val expanded = linkedSetOf<StarterModules>()
        modules.forEach { module ->
            collectModulesWithDependencies(module).forEach(expanded::add)
        }
        return expanded
    }

    private fun filterProjectDependencies(
        dependenciesBlock: String,
        selectedDeps: Set<String>,
    ): String =
        dependenciesBlock.lineSequence()
            .filter { line ->
                val projectRef = Regex("""projects\.[\w.]+""").find(line)?.value
                projectRef == null || projectRef in selectedDeps
            }
            .joinToString("\n")

    private fun removeStarterLibrariesFromToml(toml: String): String =
        toml
            .replace(Regex("""(?m)^starter\s*=.*\n"""), "")
            .replace(Regex("""(?s)\n# STARTER LIBRARIES.*?(?=\n\[plugins\])"""), "")

    private suspend fun configureKoinModulesForModuleMode(
        selectedModules: Set<StarterModules>,
    ): Result<Unit> = runCatching {
        val initKoinPath =
            "$currentWorkingDir/composeApp/src/commonMain/kotlin/com/kmpstarterapp/core/di/InitKoin.kt"
        var content = fileManager.getFileAs(initKoinPath).getOrThrow()

        KOIN_MODULE_ENTRIES.forEach { entry ->
            if (entry.starterModule in selectedModules) return@forEach

            content = content.lineSequence()
                .filterNot { line -> line.trim() == entry.importLine.trim() }
                .joinToString("\n")

            content = content.replace(
                Regex("""^\s*${Regex.escape(entry.moduleSymbol)},?\s*$""", RegexOption.MULTILINE),
                ""
            )
        }

        fileManager.writeFile(
            path = initKoinPath,
            content = content.encodeToByteArray()
        ).getOrThrow()
    }

    private data class KoinModuleEntry(
        val importLine: String,
        val moduleSymbol: String,
        val starterModule: StarterModules,
    )

    private companion object {
        /** Modules that use Firebase, so the app keeps the google-services Gradle plugin. */
        val FIREBASE_MODULES = setOf(
            StarterModules.Features.RemoteConfig.Data,
            StarterModules.Features.Analytics.DataFirebase,
            // Alarmee push uses Firebase Cloud Messaging on Android.
            StarterModules.Features.Notifications.Push,
        )

        /** Package folders are moved here first, so a package inside com.kmpstarter can't swallow itself. */
        const val PACKAGE_MOVE_TEMP = "__starter_package_move"

        /** Files whose `com.kmpstarter` mentions follow the app package. */
        val PACKAGE_REWRITE_EXTENSIONS = listOf(".kt", ".kts", ".xcconfig", ".plist", ".pbxproj", ".json")

        /** Where the starter's `build-logic` goes when the project has a different one of its own. */
        const val BUILD_LOGIC_FALLBACK_FOLDER = "build-logic-starter"

        /** A plugin only the starter's `build-logic` registers. */
        const val STARTER_CONVENTION_PLUGIN_ID = "com.kmpstarter.plugins.common"

        /** Template folders whose `starter:module` blocks show how a module is wired into the app. */
        val APP_MODULE_FOLDERS = listOf("composeApp", "androidApp")

        /** Folders never read or compared in a user's project. */
        val IGNORED_PROJECT_FOLDERS = setOf("build", ".gradle", ".git", ".starter", ".idea", ".kotlin", "node_modules")

        val IGNORED_FILE_NAMES = setOf(".DS_Store", "Thumbs.db")

        val KOIN_MODULE_ENTRIES = listOf(
            KoinModuleEntry(
                importLine = "import com.kmpstarter.core.datastore.di.dataStoreModule",
                moduleSymbol = "dataStoreModule",
                starterModule = StarterModules.Starter.Core,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.core.events.di.eventsModule",
                moduleSymbol = "eventsModule",
                starterModule = StarterModules.Starter.Core,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.utils.di.utilsModule",
                moduleSymbol = "utilsModule",
                starterModule = StarterModules.Starter.Utils,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_analytics_domain.di.analyticsDomainModule",
                moduleSymbol = "analyticsDomainModule",
                starterModule = StarterModules.Features.Analytics.Domain,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_analytics_data.di.analyticsDataModule",
                moduleSymbol = "analyticsDataModule",
                starterModule = StarterModules.Features.Analytics.Data,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_analytics_data_firebase.di.analyticsFirebaseDataModule",
                moduleSymbol = "analyticsFirebaseDataModule",
                starterModule = StarterModules.Features.Analytics.DataFirebase,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_core_data.di.coreDataModule",
                moduleSymbol = "coreDataModule",
                starterModule = StarterModules.Features.Core.Data,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_core_domain.di.coreDomainModule",
                moduleSymbol = "coreDomainModule",
                starterModule = StarterModules.Features.Core.Domain,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_core_presentation.di.corePresentationModule",
                moduleSymbol = "corePresentationModule",
                starterModule = StarterModules.Features.Core.Presentation,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_database.di.databaseModule",
                moduleSymbol = "databaseModule",
                starterModule = StarterModules.Features.Database,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_notifications_core.notificationsCoreModule",
                moduleSymbol = "notificationsCoreModule",
                starterModule = StarterModules.Features.Notifications.Core,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_notifications_local.notificationsLocalModule",
                moduleSymbol = "notificationsLocalModule",
                starterModule = StarterModules.Features.Notifications.Local,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_notifications_push.notificationsPushModule",
                moduleSymbol = "notificationsPushModule",
                starterModule = StarterModules.Features.Notifications.Push,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_purchases_data.di.purchasesDataModule",
                moduleSymbol = "purchasesDataModule",
                starterModule = StarterModules.Features.Purchases.Data,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_purchases_domain.di.purchasesDomainModule",
                moduleSymbol = "purchasesDomainModule",
                starterModule = StarterModules.Features.Purchases.Domain,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_purchases_presentation.di.purchasesPresentationModule",
                moduleSymbol = "purchasesPresentationModule",
                starterModule = StarterModules.Features.Purchases.Presentation,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_remote_config_data.di.remoteConfigDataModule",
                moduleSymbol = "remoteConfigDataModule",
                starterModule = StarterModules.Features.RemoteConfig.Data,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarter.feature_remote_config_domain.di.remoteConfigDomainModule",
                moduleSymbol = "remoteConfigDomainModule",
                starterModule = StarterModules.Features.RemoteConfig.Domain,
            ),
            KoinModuleEntry(
                importLine = "import com.kmpstarterapp.core.navigation.appNavigationModule",
                moduleSymbol = "appNavigationModule",
                starterModule = StarterModules.Features.Navigation,
            ),
        )
    }

    private suspend fun configureGitHubWorkflows(project: StarterProject): Result<Unit> =
        runCatching {
            val workflowsPath = "$currentWorkingDir/.github/workflows"
            if (!project.includeWorkflows) {
                fileManager.delete(
                    path = workflowsPath
                ).getOrThrow()
                fileManager.delete(
                    path = "$currentWorkingDir/publish"
                ).getOrThrow()
                return@runCatching
            }

            val files = fileManager.getFiles(path = workflowsPath)

            files.filter { it.startsWith("$workflowsPath/publish-") }.forEach { file ->
                fileManager.delete(
                    path = file
                ).getOrThrow()
            }


        }


    private suspend fun removeToolingSourceCode(project: StarterProject): Result<Unit> =
        runCatching {
            // Remove folders
            TOOLING_SOURCE_CODE_FOLDERS.forEach { folder ->
                fileManager.delete("$currentWorkingDir/$folder").getOrThrow()
            }

            // Remove files
            TOOLING_SOURCE_CODE_FILES.forEach { file ->
                fileManager.delete("$currentWorkingDir/$file").getOrThrow()
            }

            // Remove modules from settings.gradle.kts
            TOOLING_SETTINGS_GRADLE_MODULES.forEach { module ->
                removeModuleFromSettingsGradleKts(module).getOrThrow()
            }

            // Remove starter-libs Maven repository
            val settingsGradle = "$currentWorkingDir/settings.gradle.kts"
            val content = fileManager.getFileAs(settingsGradle)
                .getOrThrow()

            val updated = stripStarterLibsLocalRepo(content)

            // todo remove build-logic KmpLibraryPublishPlugin

            fileManager.writeFile(
                path = settingsGradle,
                content = updated.encodeToByteArray()
            ).getOrThrow()
        }

    private fun stripStarterLibsLocalRepo(content: String): String {
        val marker = "val starterLibsDir"
        val start = content.indexOf(marker)
        if (start < 0) return content
        val lineStart = content.lastIndexOf('\n', start).let { if (it < 0) 0 else it + 1 }
        val ifIndex = content.indexOf("if", start)
        if (ifIndex < 0) return content
        val openBrace = content.indexOf('{', ifIndex)
        if (openBrace < 0) return content
        var depth = 0
        var i = openBrace
        while (i < content.length) {
            when (content[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        var end = i + 1
                        if (end < content.length && content[end] == '\n') end++
                        return content.removeRange(lineStart, end)
                    }
                }
            }
            i++
        }
        return content
    }

    /** enter module like `:starter:core`*/
    private suspend fun removeModuleFromSettingsGradleKts(
        module: String,
        workingDir: String = currentWorkingDir,
    ): Result<Unit> {
        val path = "$workingDir/settings.gradle.kts"
        val settingsGradleKtsContent = fileManager.getFileAs(path = path).getOrThrow()
        val textToReplace = "include(\"$module\")"
        val newSettingsGradleKtsContent = settingsGradleKtsContent.replace(textToReplace, "")
        return fileManager.writeFile(
            path = path,
            content = newSettingsGradleKtsContent.encodeToByteArray()
        )
    }

    /** enter module like `:starter:core`*/
    private suspend fun addModuleInsideSettingsGradleKts(
        module: String,
        workingDir: String = currentWorkingDir,
    ): Result<Unit> {
        val path = "$workingDir/settings.gradle.kts"
        val settingsGradleKtsContent = fileManager.getFileAs(path = path).getOrThrow()
        val textToAdd = "include(\"$module\")"
        if (textToAdd in settingsGradleKtsContent) {
            return Result.success(Unit)
        }
        val newSettingsGradleKtsContent = settingsGradleKtsContent + "\n$textToAdd"
        return fileManager.writeFile(
            path = path,
            content = newSettingsGradleKtsContent.encodeToByteArray()
        )
    }

    private fun addDependencyToCommonMain(
        content: String,
        dependency: String,
        targetModule: String,
    ): String {
        val externalLibrariesRegex = Regex(
            """(?s)(commonMain\.dependencies\s*\{\s*)(.*?)(\s*// External Libraries)"""
        )
        externalLibrariesRegex.find(content)?.let { match ->
            return content.replaceRange(match.range, buildString {
                append(match.groupValues[1])
                append(match.groupValues[2].trimEnd())
                appendLine()
                appendLine("            $dependency")
                appendLine()
                append(match.groupValues[3])
            })
        }

        val dotNotationRegex = Regex(
            """(?s)(commonMain\.dependencies\s*\{\s*)([\s\S]*?)(\n\s*\})"""
        )
        dotNotationRegex.find(content)?.let { match ->
            return content.replaceRange(match.range, buildString {
                append(match.groupValues[1])
                append(match.groupValues[2].trimEnd())
                appendLine()
                append("            $dependency")
                append(match.groupValues[3])
            })
        }

        val nestedRegex = Regex(
            """(?s)(commonMain\s*\{\s*dependencies\s*\{\s*)([\s\S]*?)(\n\s*\})"""
        )
        nestedRegex.find(content)?.let { match ->
            return content.replaceRange(match.range, buildString {
                append(match.groupValues[1])
                append(match.groupValues[2].trimEnd())
                appendLine()
                append("                $dependency")
                append(match.groupValues[3])
            })
        }

        throw IllegalStateException(
            "Could not find commonMain.dependencies block in '$targetModule/build.gradle.kts'."
        )
    }

    private fun collectModulesWithDependencies(module: StarterModules): List<StarterModules> {
        val ordered = linkedSetOf<StarterModules>()
        fun visit(current: StarterModules) {
            current.dependencies().forEach(::visit)
            ordered.add(current)
        }
        visit(module)
        return ordered.toList()
    }

    private suspend fun extractSourceCodeTo(
        workingDir: String,
        version: String,
        zipBytes: ByteArray,
    ): String {
        val zipPath = "${workingDir}/$STARTER_FOLDER/source_code/$version/code.zip"
        val sourceCodePath = "${workingDir}/$STARTER_FOLDER/source_code/$version/code"
        fileManager.writeFile(path = zipPath, content = zipBytes).getOrThrow()
        try {
            fileManager.extractZip(path = zipPath, output = sourceCodePath).getOrThrow()
        } finally {
            fileManager.delete(path = zipPath)
        }
        return sourceCodePath
    }

    /**
     * [extractSourceCodeTo] writes into the user's project, where `.starter` may not be gitignored.
     * Remove those trees once the command is done.
     */
    private suspend fun deleteExtractedSourceCode(workingDir: String) {
        fileManager.delete(path = "$workingDir/$STARTER_FOLDER/source_code")
    }

    private suspend fun copyDirectory(from: String, to: String): Result<Unit> = runCatching {
        fileManager.mkDirs(to).getOrThrow()
        fileManager.getFilesRecursively(from).forEach { filePath ->
            val relativePath = filePath.removePrefix(from).trimStart('/')
            val destination = "$to/$relativePath"
            val parent = destination.substringBeforeLast('/', missingDelimiterValue = "")
            if (parent.isNotEmpty()) {
                fileManager.mkDirs(parent).getOrThrow()
            }
            val bytes = fileManager.getFile(filePath).getOrThrow()
            fileManager.writeFile(destination, bytes).getOrThrow()
        }
    }

    private suspend fun updatePackageNameInModulePaths(
        modulePaths: List<String>,
        targetPackageName: String,
        preserveStarterImports: Boolean,
    ): Result<Unit> = runCatching {
        if (targetPackageName == DEFAULT_PACKAGE_NAME) return@runCatching

        modulePaths
            .flatMap { modulePath -> filesUnder(modulePath) }
            .filter { path -> PACKAGE_REWRITE_EXTENSIONS.any { path.endsWith(it) } }
            .forEach { codeFile ->
                val fileContent = fileManager.getFileAs(path = codeFile).getOrThrow()
                val updated = fileContent.split("\n").joinToString("\n") { line ->
                    replacePackageInLine(
                        line = line,
                        targetPackageName = targetPackageName,
                        preserveStarterImports = preserveStarterImports,
                    )
                }
                if (updated != fileContent) {
                    fileManager.writeFile(path = codeFile, content = updated.encodeToByteArray()).getOrThrow()
                }
            }

        relocatePackageFolders(roots = modulePaths, targetPackageName = targetPackageName)
    }

    /**
     * Moves every `com/kmpstarter` and `com/kmpstarterapp` folder under [roots] to the folder of
     * [targetPackageName]. Folders go to a temporary place first: with a package inside com.kmpstarter
     * (com.kmpstarter.myapp) the target is inside the folder being moved.
     */
    private suspend fun relocatePackageFolders(roots: List<String>, targetPackageName: String) {
        val oldPath = DEFAULT_PACKAGE_NAME.replace('.', '/')
        val newPath = targetPackageName.replace('.', '/')
        val moves = roots
            .flatMap { root -> runCatching { fileManager.getDirectoriesRecursively(root) }.getOrDefault(emptyList()) }
            .filter { dir -> dir.endsWith("/$oldPath") || dir.endsWith("/${oldPath}app") }
            .distinct()
            .mapIndexed { index, packageDir ->
                val suffix = if (packageDir.endsWith("app")) oldPath + "app" else oldPath
                val sourceRoot = packageDir.removeSuffix(suffix)
                Triple(packageDir, "$sourceRoot$PACKAGE_MOVE_TEMP$index", sourceRoot + newPath)
            }
        moves.forEach { (packageDir, temp, _) ->
            fileManager.mkDirs(temp).getOrThrow()
            fileManager.moveFiles(path = packageDir, to = temp).getOrThrow()
            fileManager.delete(packageDir).getOrThrow()
        }
        moves.forEach { (_, temp, newPackageDir) ->
            fileManager.mkDirs(newPackageDir).getOrThrow()
            fileManager.moveFiles(path = temp, to = newPackageDir).getOrThrow()
            fileManager.delete(temp).getOrThrow()
        }
    }

    /** Catalog entries a build file or build-logic source uses, as (section, key). */
    private fun extractCatalogKeys(content: String): Set<Pair<String, String>> {
        val accessorKeys = Regex("""libs\.[A-Za-z][\w.]*""")
            .findAll(content)
            .map { match ->
                match.value
                    .removeSuffix(".get")
                    .substringBefore(".pluginId")
            }
            .filterNot { it.startsWith("libs.starter") || it.startsWith("libs.find") }
            .mapNotNull(::catalogRefToTomlKey)
        val lookupKeys = Regex("""find(Library|Plugin|Version|Bundle)\(\s*"([^"]+)"\s*\)""")
            .findAll(content)
            .map { match ->
                val section = when (match.groupValues[1]) {
                    "Library" -> "libraries"
                    "Plugin" -> "plugins"
                    "Version" -> "versions"
                    else -> "bundles"
                }
                section to match.groupValues[2].replace('.', '-')
            }
        return (accessorKeys + lookupKeys).toSet()
    }

    private fun catalogRefToTomlKey(ref: String): Pair<String, String>? {
        val path = ref.removePrefix("libs.")
        return when {
            path.startsWith("plugins.") ->
                "plugins" to path.removePrefix("plugins.").replace('.', '-')

            path.startsWith("versions.") ->
                "versions" to path.removePrefix("versions.").replace('.', '-')

            path.startsWith("bundles.") ->
                "bundles" to path.removePrefix("bundles.").replace('.', '-')

            else ->
                "libraries" to path.replace('.', '-')
        }
    }

    /** The entries of a toml section as (key, value); multi-line array values are kept whole. */
    private fun tomlEntries(toml: String, section: String): List<Pair<String, String>> {
        val lines = extractTomlSectionBody(toml, section).lines()
        val entries = mutableListOf<Pair<String, String>>()
        var index = 0
        while (index < lines.size) {
            val match = Regex("""^\s*([A-Za-z0-9_.-]+)\s*=\s*(.*)$""").find(lines[index])
            if (match == null) {
                index++
                continue
            }
            var value = match.groupValues[2].trimEnd()
            if (value.startsWith("[") && !value.contains("]")) {
                while (index + 1 < lines.size) {
                    index++
                    value += "\n" + lines[index].trimEnd()
                    if (lines[index].contains("]")) break
                }
            }
            entries += match.groupValues[1] to value
            index++
        }
        return entries
    }

    private fun tomlHasEntry(toml: String, section: String, key: String): Boolean =
        Regex("""(?m)^${Regex.escape(key)}\s*=""").containsMatchIn(
            extractTomlSectionBody(
                toml,
                section
            )
        )

    private fun extractTomlSectionBody(toml: String, section: String): String {
        val sectionHeader = "[$section]"
        val sectionIndex = toml.indexOf(sectionHeader)
        if (sectionIndex < 0) return ""
        val afterSection = toml.substring(sectionIndex + sectionHeader.length)
        val nextSection = Regex("""(?m)^\[[^\]]+\]\s*$""").find(afterSection)
        return if (nextSection != null) {
            afterSection.substring(0, nextSection.range.first)
        } else {
            afterSection
        }
    }

    private fun findTomlEntry(toml: String, section: String, key: String): Pair<String, String>? =
        tomlEntries(toml, section).firstOrNull { it.first == key }?.let { (entryKey, value) -> entryKey to value.trim() }

    /** The library keys of a bundle value (`["a", "b"]`). */
    private fun bundleLibraries(entryValue: String): List<String> =
        Regex(""""([^"]+)"""").findAll(entryValue).map { it.groupValues[1] }.toList()

    private fun extractVersionRefs(entryValue: String): List<String> =
        Regex("""version\.ref\s*=\s*"([^"]+)"""")
            .findAll(entryValue)
            .map { it.groupValues[1] }
            .toList()

    private fun appendTomlEntry(
        toml: String,
        section: String,
        key: String,
        value: String,
    ): String {
        if (tomlHasEntry(toml, section, key)) return toml

        val sectionHeader = "[$section]"
        val line = "$key = $value\n"
        if (!toml.contains(sectionHeader)) {
            return toml.trimEnd() + "\n\n$sectionHeader\n$line"
        }

        val sectionIndex = toml.indexOf(sectionHeader)
        val afterHeader = toml.substring(sectionIndex + sectionHeader.length)
        val nextSection = Regex("""(?m)^\[[^\]]+\]\s*$""").find(afterHeader)
        val insertAt = if (nextSection != null) {
            sectionIndex + sectionHeader.length + nextSection.range.first
        } else {
            toml.length
        }
        return toml.substring(0, insertAt) + line + toml.substring(insertAt)
    }

    private suspend fun mergeExternalCatalogEntries(
        workingDir: String,
        sourceTomlPath: String,
        gradleFilePaths: List<String>,
    ): Result<Unit> = runCatching {
        val sourceToml = fileManager.getFileAs(sourceTomlPath).getOrThrow()
        val targetTomlPath = "$workingDir/gradle/libs.versions.toml"
        var targetToml = fileManager.getFileAs(targetTomlPath).getOrThrow()

        val pendingKeys = ArrayDeque(
            gradleFilePaths
                .flatMap { path -> fileManager.getFileAs(path).getOrThrow().let(::extractCatalogKeys) }
                .toSet(),
        )
        val pendingVersionRefs = ArrayDeque<String>()

        while (pendingKeys.isNotEmpty()) {
            val (section, key) = pendingKeys.removeFirst()
            if (tomlHasEntry(targetToml, section, key)) continue
            val entry = findTomlEntry(sourceToml, section, key) ?: continue
            targetToml = appendTomlEntry(targetToml, section, entry.first, entry.second)
            when (section) {
                "libraries", "plugins" -> pendingVersionRefs.addAll(extractVersionRefs(entry.second))
                "bundles" -> bundleLibraries(entry.second).forEach { pendingKeys.addLast("libraries" to it) }
            }
        }

        while (pendingVersionRefs.isNotEmpty()) {
            val versionKey = pendingVersionRefs.removeFirst()
            if (tomlHasEntry(targetToml, "versions", versionKey)) continue
            val entry = findTomlEntry(sourceToml, "versions", versionKey) ?: continue
            targetToml = appendTomlEntry(targetToml, "versions", entry.first, entry.second)
        }

        fileManager.writeFile(
            path = targetTomlPath,
            content = targetToml.encodeToByteArray()
        ).getOrThrow()
    }

    private suspend fun addModuleDependencyToTarget(
        workingDir: String,
        targetModule: String,
        dependency: String,
    ) {
        val targetGradlePath = "$workingDir/$targetModule/build.gradle.kts"
        val targetModuleGradleContent = fileManager.getFileAs(path = targetGradlePath).getOrThrow()
        val updated = if (dependency in targetModuleGradleContent) {
            targetModuleGradleContent
        } else {
            addDependencyToCommonMain(
                content = targetModuleGradleContent,
                dependency = dependency,
                targetModule = targetModule,
            )
        }

        check(dependency in updated) {
            "Failed to add '$dependency' to commonMain.dependencies in '$targetModule/build.gradle.kts'."
        }

        if (updated != targetModuleGradleContent) {
            fileManager.writeFile(
                path = targetGradlePath,
                content = updated.encodeToByteArray()
            ).getOrThrow()
        }
    }


    override suspend fun includeModule(
        workingDir: String,
        module: StarterModules,
        mode: ProjectMode,
        packageName: String?,
        targetModule: String?,
        sourceZipPath: String?,
    ): Result<IncludeResult> = runCatching {
        requireKotlinDslSettings(workingDir)
        val starterJson = readStarterJsonOrNull(workingDir)
        check(mode != ProjectMode.LIB || starterJson != null) {
            "Please call init first & init starter.json"
        }
        val target = resolveTargetModule(workingDir, targetModule)
        val source = extractSource(
            workingDir = workingDir,
            version = starterJson?.starterVersion,
            sourceZipPath = sourceZipPath,
        )
        includeModulesFrom(
            workingDir = workingDir,
            modules = listOf(module),
            mode = mode,
            packageName = packageName ?: starterJson?.packageName ?: DEFAULT_PACKAGE_NAME,
            target = target,
            source = source,
        )
    }.also { deleteExtractedSourceCode(workingDir) }

    /**
     * Adds [modules] and everything they depend on to the project, from an already extracted template
     * ([source]), so `init` can add several modules with one download.
     */
    private suspend fun includeModulesFrom(
        workingDir: String,
        modules: List<StarterModules>,
        mode: ProjectMode,
        packageName: String,
        target: String,
        source: ExtractedSource,
    ): IncludeResult {
        val installedBefore = installedModules(workingDir).getOrDefault(emptyList()).toSet()
        val graph = linkedSetOf<StarterModules>()
            .apply { modules.forEach { addAll(collectModulesWithDependencies(it)) } }
            .toList()
        ensureTypeSafeProjectAccessors(workingDir)
        val rewrite = packageRewriteFor(workingDir, mode, packageName)

        if (mode == ProjectMode.LIB) {
            ensureStarterLibrariesInCatalog(workingDir, source.version)
            graph.filterNot { it.isLocal() }.forEach { starterModule ->
                addModuleDependencyToTarget(
                    workingDir = workingDir,
                    targetModule = target,
                    dependency = "implementation(${starterModule.moduleGradleDep(ProjectMode.LIB)})",
                )
            }
        }

        // In lib mode only the modules that aren't published are copied in as source.
        val sourceModules = if (mode == ProjectMode.LIB) graph.filter { it.isLocal() } else graph
        val warnings = if (sourceModules.isEmpty()) {
            emptyList()
        } else {
            copySourceModules(
                workingDir = workingDir,
                source = source,
                modulesToCopy = sourceModules,
                mode = mode,
                rewrite = rewrite,
            )
        }

        modules.filter { mode == ProjectMode.MODULE || it.isLocal() }.forEach { starterModule ->
            addModuleDependencyToTarget(
                workingDir = workingDir,
                targetModule = target,
                dependency = "implementation(${starterModule.moduleGradleDep(ProjectMode.MODULE)})",
            )
        }

        val added = graph.filter { it !in installedBefore }
        return IncludeResult(
            targetModule = target,
            added = added.map { it.moduleGradlePath() },
            wiring = wiringHints(sourcePath = source.path, modules = added, rewrite = rewrite),
            warnings = warnings,
        )
    }

    override suspend fun excludeModule(
        workingDir: String,
        module: StarterModules,
        mode: ProjectMode,
        targetModule: String?,
    ): Result<ExcludeResult> = runCatching {
        requireKotlinDslSettings(workingDir)
        val target = resolveTargetModule(workingDir, targetModule)
        val id = module.mavenArtifactId()
        check(module !in StarterModules.required()) {
            "'$id' is required by the starter template and can't be removed."
        }
        val dependents = installedModules(workingDir).getOrThrow()
            .filter { it != module && module in collectModulesWithDependencies(it) }
        check(dependents.isEmpty()) {
            "Can't remove '$id': ${dependents.joinToString { "'${it.mavenArtifactId()}'" }} " +
                "${if (dependents.size == 1) "needs" else "need"} it. Remove ${if (dependents.size == 1) "that" else "those"} first."
        }

        val moduleDir = "$workingDir/${module.moduleFilePath()}"
        // Module mode copies every module in as source; lib mode only the ones that aren't published.
        val ownsSources = mode == ProjectMode.MODULE || module.isLocal()
        val dependencyRefs = setOf(
            module.moduleGradleDep(ProjectMode.LIB),
            module.moduleGradleDep(ProjectMode.MODULE),
        )
        projectFiles(workingDir)
            .filter { it.endsWith(".gradle.kts") && !it.startsWith("$moduleDir/") }
            .forEach { path -> removeDependencyLines(path, dependencyRefs) }

        val cleaned = stripModuleBlocks(workingDir = workingDir, module = module, skipDir = moduleDir)

        if (ownsSources) {
            removeModuleFromSettingsGradleKts(
                module = module.moduleGradlePath(),
                workingDir = workingDir,
            ).getOrThrow()
            fileManager.delete(moduleDir).getOrThrow()
        }
        ExcludeResult(targetModule = target, cleanedFiles = cleaned)
    }

    /** Removes `implementation(<ref>)`-style lines for any of [refs] from the build file at [path]. */
    private suspend fun removeDependencyLines(path: String, refs: Set<String>) {
        val content = fileManager.getFileAs(path).getOrThrow()
        val pattern = Regex(
            """^\s*(?:implementation|api|compileOnly|runtimeOnly|testImplementation)\(\s*(?:${
                refs.joinToString("|") { Regex.escape(it) }
            })\s*\)\s*$""",
        )
        val updated = content.lines()
            .filterNot { pattern.matches(it) }
            .joinToString("\n")
        if (updated != content) {
            fileManager.writeFile(path = path, content = updated.encodeToByteArray()).getOrThrow()
        }
    }

    /**
     * Drops the `starter:module` blocks of [module] from the app's own files (Koin modules, init calls),
     * and deletes files that belong to it whole. Returns the files changed, relative to [workingDir].
     */
    private suspend fun stripModuleBlocks(
        workingDir: String,
        module: StarterModules,
        skipDir: String,
    ): List<String> {
        val id = module.mavenArtifactId()
        val packageName = readStarterJsonOrNull(workingDir)?.packageName ?: DEFAULT_PACKAGE_NAME
        val removedPackages = setOf(
            module.packageName,
            module.packageName.replaceFirst(DEFAULT_PACKAGE_NAME, packageName),
        )
        val changed = mutableListOf<String>()
        projectFiles(workingDir)
            .filter { (it.endsWith(".kt") || it.endsWith(".kts")) && !it.startsWith("$skipDir/") }
            .forEach { path ->
                val content = fileManager.getFileAs(path).getOrThrow()
                if (!ModuleMarkers.hasMarkers(content)) return@forEach
                val ids = ModuleMarkers.ids(content)
                if (id !in ids) return@forEach
                val relative = path.removePrefix("$workingDir/")
                val stripped = runCatching { ModuleMarkers.strip(content, ids - id, removedPackages) }
                    .getOrElse { error -> throw IllegalStateException("$relative: ${error.message}", error) }
                when {
                    stripped == null -> fileManager.delete(path).getOrThrow()
                    stripped != content -> fileManager.writeFile(path, stripped.encodeToByteArray()).getOrThrow()
                    else -> return@forEach
                }
                changed += relative
            }
        return changed
    }

    override suspend fun upgrade(
        workingDir: String,
        modules: List<StarterModules>?,
        targetVersion: String?,
        force: Boolean,
        sourceZipPath: String?,
    ): Result<UpgradeResult> = runCatching {
        val starterJson = readStarterJsonOrNull(workingDir)
            ?: throw IllegalStateException("Please call init first & init starter.json")
        val mode = starterJson.mode
        val fromVersion = starterJson.starterVersion
        val newSource = extractSource(
            workingDir = workingDir,
            version = targetVersion,
            sourceZipPath = sourceZipPath,
            label = "upgrade-to-",
        )
        val toVersion = newSource.version
        val warnings = mutableListOf<String>()
        val upgraded = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        if (mode == ProjectMode.LIB) {
            bumpStarterVersionInToml(workingDir, toVersion)
            upgraded += "starter"
        }

        // Lib mode has only the modules that aren't published as source; module mode has them all.
        val candidates = (modules ?: discoverIncludedStarterModules(workingDir))
            .filter { mode == ProjectMode.MODULE || it.isLocal() }
            .filter { fileManager.getFile("$workingDir/${it.moduleFilePath()}/build.gradle.kts").isSuccess }

        if (candidates.isNotEmpty()) {
            val baseline = if (force) null else upgradeBaseline(workingDir, fromVersion, sourceZipPath, warnings)
            val rewrite = packageRewriteFor(workingDir, mode, starterJson.packageName)
            val pluginAliases = pluginAliasRewrites(workingDir, "${newSource.path}/gradle/libs.versions.toml")

            candidates.forEach { starterModule ->
                val moduleDir = "$workingDir/${starterModule.moduleFilePath()}"
                val newModuleDir = "${newSource.path}/${starterModule.moduleFilePath()}"
                if (fileManager.getFile("$newModuleDir/build.gradle.kts").isFailure) {
                    warnings += "${starterModule.moduleGradlePath()} is not in starter $toVersion; left as it is."
                    return@forEach
                }
                if (!force) {
                    val dirty = baseline == null || isModuleDirty(
                        workingDir = workingDir,
                        module = starterModule,
                        baseline = baseline,
                        mode = mode,
                        rewrite = rewrite,
                        pluginAliases = pluginAliases,
                    )
                    if (dirty) {
                        skipped += starterModule.moduleGradlePath()
                        return@forEach
                    }
                }
                fileManager.delete(moduleDir).getOrThrow()
                copyDirectory(from = newModuleDir, to = moduleDir).getOrThrow()
                prepareModuleDirs(
                    dirs = mapOf(starterModule to moduleDir),
                    mode = mode,
                    rewrite = rewrite,
                    pluginAliases = pluginAliases,
                )
                upgraded += starterModule.moduleGradlePath()
            }

            val gradleFiles = candidates.flatMap { starterModule ->
                filesUnder("$workingDir/${starterModule.moduleFilePath()}")
                    .filter { it.endsWith(".gradle.kts") }
            }
            if (gradleFiles.isNotEmpty()) {
                mergeExternalCatalogEntries(
                    workingDir = workingDir,
                    sourceTomlPath = "${newSource.path}/gradle/libs.versions.toml",
                    gradleFilePaths = gradleFiles,
                ).getOrThrow()
            }
        }

        writeStarterJson(workingDir, starterJson.copy(starterVersion = toVersion))
        UpgradeResult(
            fromVersion = fromVersion,
            toVersion = toVersion,
            upgraded = upgraded,
            skippedBecauseDirty = skipped,
            warnings = warnings,
        )
    }.also { deleteExtractedSourceCode(workingDir) }

    /**
     * The template the project's modules were copied from, to tell local edits from template changes.
     * A `--zip` holds only the new version, so the old one is fetched; null (with a warning) when that fails.
     */
    private suspend fun upgradeBaseline(
        workingDir: String,
        fromVersion: String,
        sourceZipPath: String?,
        warnings: MutableList<String>,
    ): ExtractedSource? = runCatching {
        val sourceCode = sourceCodeProvider.getSourceCode(fromVersion).getOrThrow()
        val path = extractSourceCodeTo(
            workingDir = workingDir,
            version = "upgrade-from-${sourceCode.version}",
            zipBytes = sourceCode.content,
        )
        ExtractedSource(version = sourceCode.version, path = path)
    }.getOrElse { error ->
        warnings += "Couldn't get starter $fromVersion to check the modules for local edits" +
            "${if (sourceZipPath != null) " (--zip holds only the new version)" else ""}: ${error.message}. " +
            "Modules were left as they are; pass --yes to overwrite them."
        null
    }

    override suspend fun adoptExistingProject(
        workingDir: String,
        mode: ProjectMode,
        modules: List<StarterModules>?,
        packageName: String?,
        targetModule: String?,
        sourceZipPath: String?,
        starterVersion: String?,
    ): Result<AdoptResult> = runCatching {
        requireKotlinDslSettings(workingDir)
        val target = resolveTargetModule(workingDir, targetModule)
        val resolvedPackage = packageName ?: detectPackageName(workingDir) ?: DEFAULT_PACKAGE_NAME
        val source = extractSource(
            workingDir = workingDir,
            version = starterVersion,
            sourceZipPath = sourceZipPath,
        )

        writeStarterJson(
            workingDir = workingDir,
            starterJson = StarterJson(
                packageName = resolvedPackage,
                starterVersion = source.version,
                mode = mode,
                targetModule = target.takeIf { it != DEFAULT_TARGET_MODULE },
            ),
        )
        ensureGitignoreStarterFolder(workingDir)

        val toInclude = modules ?: StarterModules.required()
        val result = includeModulesFrom(
            workingDir = workingDir,
            modules = toInclude,
            mode = mode,
            packageName = resolvedPackage,
            target = target,
            source = source,
        )

        AdoptResult(
            targetModule = target,
            packageName = resolvedPackage,
            included = toInclude.map { it.moduleGradlePath() },
            warnings = result.warnings,
        )
    }.also { deleteExtractedSourceCode(workingDir) }

    /** A template version extracted under `.starter/source_code` for the length of one command. */
    private class ExtractedSource(val version: String, val path: String)

    private suspend fun extractSource(
        workingDir: String,
        version: String?,
        sourceZipPath: String?,
        label: String = "",
    ): ExtractedSource {
        val sourceCode = resolveSourceCode(version = version, sourceZipPath = sourceZipPath)
        val path = extractSourceCodeTo(
            workingDir = workingDir,
            version = label + sourceCode.version,
            zipBytes = sourceCode.content,
        )
        return ExtractedSource(version = sourceCode.version, path = path)
    }

    /**
     * How copied template sources get the app package, matching what `create` did for this project:
     * lib mode and adopted projects move only the modules that aren't published ([allModules] false);
     * a project created in module mode with its own package moved every starter module.
     */
    private class PackageRewrite(val packageName: String, val allModules: Boolean)

    private suspend fun packageRewriteFor(
        workingDir: String,
        mode: ProjectMode,
        packageName: String,
    ): PackageRewrite? {
        if (packageName == DEFAULT_PACKAGE_NAME) return null
        val allModules = mode == ProjectMode.MODULE && starterSourcesUsePackage(workingDir, packageName)
        return PackageRewrite(packageName = packageName, allModules = allModules)
    }

    /** True when the project's copies of published starter modules were moved to [packageName]. */
    private suspend fun starterSourcesUsePackage(workingDir: String, packageName: String): Boolean =
        StarterModules.all().filterNot { it.isLocal() }.any { starterModule ->
            filesUnder("$workingDir/${starterModule.moduleFilePath()}/src")
                .filter { it.endsWith(".kt") }
                .take(5)
                .any { file ->
                    fileManager.getFileAs(file).getOrNull()?.let { content ->
                        Regex("""(?m)^package\s+${Regex.escape(packageName)}(\.|\s|$)""").containsMatchIn(content)
                    } == true
                }
        }

    private suspend fun ensureStarterLibrariesInCatalog(workingDir: String, version: String) {
        val tomlFilePath = "$workingDir/gradle/libs.versions.toml"
        var tomlFileContent = fileManager.getFileAs(tomlFilePath).getOrThrow()

        if (!Regex("""(?m)^starter\s*=""").containsMatchIn(tomlFileContent)) {
            tomlFileContent = tomlFileContent.replaceFirst(
                Regex("""(?m)^\[versions]$"""),
                "[versions]\nstarter=\"$version\"",
            )
        }

        val missingEntries = StarterModules.all()
            .filterNot { it.isLocal() }
            .map { starterModule ->
                val alias = starterModule.moduleGradleDep(ProjectMode.LIB)
                    .removePrefix("libs.")
                    .replace('.', '-')
                val artifact = starterModule.mavenArtifactId()
                alias to """$alias = { module = "io.github.devatrii:$artifact", version.ref = "starter" }"""
            }
            .filter { (alias, _) ->
                !Regex("""(?m)^${Regex.escape(alias)}\s*=""").containsMatchIn(tomlFileContent)
            }
            .map { it.second }

        if (missingEntries.isNotEmpty()) {
            tomlFileContent = tomlFileContent.replaceFirst(
                Regex("""(?m)^\[libraries]$"""),
                buildString {
                    appendLine("[libraries]")
                    missingEntries.forEach(::appendLine)
                }.trimEnd(),
            )
        }

        fileManager.writeFile(
            path = tomlFilePath,
            content = tomlFileContent.encodeToByteArray(),
        ).getOrThrow()
    }

    /**
     * Copies the template's [modulesToCopy] that the project doesn't have yet, includes them in
     * settings.gradle.kts, adds `build-logic` when needed and merges their catalog entries.
     * Returns warnings for the user.
     */
    private suspend fun copySourceModules(
        workingDir: String,
        source: ExtractedSource,
        modulesToCopy: List<StarterModules>,
        mode: ProjectMode,
        rewrite: PackageRewrite?,
    ): List<String> {
        val copied = linkedMapOf<StarterModules, String>()
        modulesToCopy.forEach { starterModule ->
            val moduleDir = "$workingDir/${starterModule.moduleFilePath()}"
            val sourceModuleDir = "${source.path}/${starterModule.moduleFilePath()}"
            if (fileManager.getFile("$moduleDir/build.gradle.kts").isFailure) {
                check(fileManager.getFile("$sourceModuleDir/build.gradle.kts").isSuccess) {
                    "Module '${starterModule.moduleGradlePath()}' not found in source code."
                }
                copyDirectory(from = sourceModuleDir, to = moduleDir).getOrThrow()
                copied[starterModule] = moduleDir
            }
            addModuleInsideSettingsGradleKts(
                module = starterModule.moduleGradlePath(),
                workingDir = workingDir,
            ).getOrThrow()
        }

        val sourceToml = "${source.path}/gradle/libs.versions.toml"
        val gradleFiles = modulesToCopy.flatMap { starterModule ->
            filesUnder("$workingDir/${starterModule.moduleFilePath()}").filter { it.endsWith(".gradle.kts") }
        }
        val warnings = ensureBuildLogic(workingDir = workingDir, sourcePath = source.path, gradleFiles = gradleFiles)
        val pluginAliases = pluginAliasRewrites(workingDir, sourceToml)
        prepareModuleDirs(dirs = copied, mode = mode, rewrite = rewrite, pluginAliases = pluginAliases)
        if (gradleFiles.isNotEmpty()) {
            mergeExternalCatalogEntries(
                workingDir = workingDir,
                sourceTomlPath = sourceToml,
                gradleFilePaths = gradleFiles,
            ).getOrThrow()
        }
        // Version advice only matters when modules were just added, not on every rerun.
        return if (copied.isEmpty()) warnings else warnings + pluginVersionWarnings(workingDir, sourceToml, pluginAliases)
    }

    /**
     * Makes freshly copied template modules ([dirs], by module) fit the project: the app package, library
     * dependencies instead of project ones in lib mode, and the project's own plugin aliases.
     */
    private suspend fun prepareModuleDirs(
        dirs: Map<StarterModules, String>,
        mode: ProjectMode,
        rewrite: PackageRewrite?,
        pluginAliases: Map<String, String>,
    ) {
        if (dirs.isEmpty()) return
        if (rewrite != null) {
            val toRewrite = dirs.filterKeys { rewrite.allModules || it.isLocal() }.values.toList()
            if (toRewrite.isNotEmpty()) {
                updatePackageNameInModulePaths(
                    modulePaths = toRewrite,
                    targetPackageName = rewrite.packageName,
                    preserveStarterImports = !rewrite.allModules,
                ).getOrThrow()
            }
        }
        dirs.values.flatMap { filesUnder(it) }
            .filter { it.endsWith(".gradle.kts") }
            .forEach { path ->
                val content = fileManager.getFileAs(path).getOrThrow()
                var updated = if (mode == ProjectMode.LIB) projectDepsToLibraries(content) else content
                pluginAliases.forEach { (from, to) ->
                    updated = updated.replace(Regex("""${Regex.escape(from)}(?![\w.])""")) { to }
                }
                if (updated != content) {
                    fileManager.writeFile(path = path, content = updated.encodeToByteArray()).getOrThrow()
                }
            }
    }

    /** `projects.starter.core` → `libs.starter.core` for every published module; local modules stay project deps. */
    private fun projectDepsToLibraries(content: String): String =
        StarterModules.all().filterNot { it.isLocal() }.fold(content) { acc, starterModule ->
            val libraryDep = starterModule.moduleGradleDep(ProjectMode.LIB)
            acc.replace(Regex("""${Regex.escape(starterModule.moduleGradleDep(ProjectMode.MODULE))}(?![\w.])""")) {
                libraryDep
            }
        }

    /**
     * Template modules apply the convention plugins of `build-logic` (`libs.plugins.build.*`). A project
     * without them (a JetBrains wizard project) gets the template's copy, included from settings, and the
     * catalog entries it reads. A project with a `build-logic` of its own gets ours as `build-logic-starter`.
     */
    private suspend fun ensureBuildLogic(
        workingDir: String,
        sourcePath: String,
        gradleFiles: List<String>,
    ): List<String> {
        val usesConventionPlugins = gradleFiles.any { path ->
            "libs.plugins.build." in fileManager.getFileAs(path).getOrThrow()
        }
        if (!usesConventionPlugins) return emptyList()
        if (fileManager.getFile("$sourcePath/build-logic/plugins/build.gradle.kts").isFailure) return emptyList()

        val folder = listOf("build-logic", BUILD_LOGIC_FALLBACK_FOLDER).firstOrNull { candidate ->
            val pluginsBuild = fileManager.getFileAs("$workingDir/$candidate/plugins/build.gradle.kts").getOrNull()
            pluginsBuild == null || STARTER_CONVENTION_PLUGIN_ID in pluginsBuild
        } ?: error("Both build-logic/ and $BUILD_LOGIC_FALLBACK_FOLDER/ exist and neither holds the starter's convention plugins.")
        val warnings = mutableListOf<String>()

        if (fileManager.getFile("$workingDir/$folder/plugins/build.gradle.kts").isFailure) {
            copyDirectory(from = "$sourcePath/build-logic", to = "$workingDir/$folder").getOrThrow()
            warnings += "Added $folder/ (the starter's Gradle convention plugins)."
        }

        val settingsPath = "$workingDir/settings.gradle.kts"
        val settings = fileManager.getFileAs(settingsPath).getOrThrow()
        if (!Regex("""includeBuild\(\s*"${Regex.escape(folder)}"\s*\)""").containsMatchIn(settings)) {
            val updated = settings.trimEnd() + "\n\nincludeBuild(\"$folder\")\n"
            fileManager.writeFile(path = settingsPath, content = updated.encodeToByteArray()).getOrThrow()
            warnings += "Added includeBuild(\"$folder\") to settings.gradle.kts."
        }

        val buildLogicFiles = filesUnder("$workingDir/$folder")
            .filter { it.endsWith(".kts") || it.endsWith(".kt") || it.endsWith(".gradle") }
        mergeExternalCatalogEntries(
            workingDir = workingDir,
            sourceTomlPath = "$sourcePath/gradle/libs.versions.toml",
            gradleFilePaths = buildLogicFiles,
        ).getOrThrow()
        return warnings
    }

    /**
     * Template plugin aliases the project already has under another name (same plugin id), as
     * `libs.plugins.<template accessor>` → `libs.plugins.<project accessor>`. Applying one plugin through
     * two aliases with different versions breaks the build, so copied modules use the project's alias.
     */
    private suspend fun pluginAliasRewrites(workingDir: String, sourceTomlPath: String): Map<String, String> {
        val sourceToml = fileManager.getFileAs(sourceTomlPath).getOrNull() ?: return emptyMap()
        val targetToml = fileManager.getFileAs("$workingDir/gradle/libs.versions.toml").getOrNull() ?: return emptyMap()
        val targetIds = tomlEntries(targetToml, "plugins").mapNotNull { (key, value) ->
            pluginId(value)?.let { it to key }
        }.toMap()
        return tomlEntries(sourceToml, "plugins").mapNotNull { (key, value) ->
            if (tomlHasEntry(targetToml, "plugins", key)) return@mapNotNull null
            val targetKey = pluginId(value)?.let(targetIds::get) ?: return@mapNotNull null
            "libs.plugins.${catalogAccessor(key)}" to "libs.plugins.${catalogAccessor(targetKey)}"
        }.toMap()
    }

    /** Warns when the project pins a plugin the template also uses to an older version. */
    private suspend fun pluginVersionWarnings(
        workingDir: String,
        sourceTomlPath: String,
        pluginAliases: Map<String, String>,
    ): List<String> {
        if (pluginAliases.isEmpty()) return emptyList()
        val sourceToml = fileManager.getFileAs(sourceTomlPath).getOrNull() ?: return emptyList()
        val targetToml = fileManager.getFileAs("$workingDir/gradle/libs.versions.toml").getOrNull() ?: return emptyList()
        val sourcePlugins = tomlEntries(sourceToml, "plugins").associate { it }
        val targetPlugins = tomlEntries(targetToml, "plugins").associate { it }
        val accessorToKey = { toml: Map<String, String>, accessor: String ->
            toml.keys.firstOrNull { "libs.plugins.${catalogAccessor(it)}" == accessor }
        }
        return pluginAliases.mapNotNull { (from, to) ->
            val sourceKey = accessorToKey(sourcePlugins, from) ?: return@mapNotNull null
            val targetKey = accessorToKey(targetPlugins, to) ?: return@mapNotNull null
            val id = pluginId(sourcePlugins.getValue(sourceKey)) ?: return@mapNotNull null
            val wanted = pluginVersion(sourceToml, sourcePlugins.getValue(sourceKey)) ?: return@mapNotNull null
            val have = pluginVersion(targetToml, targetPlugins.getValue(targetKey)) ?: return@mapNotNull null
            if (compareVersions(have, wanted) >= 0) return@mapNotNull null
            "Your project uses $id $have; the starter modules are built with $wanted. Raise it in " +
                "gradle/libs.versions.toml if the build fails."
        }.distinct()
    }

    private fun pluginId(entryValue: String): String? =
        Regex("""id\s*=\s*"([^"]+)"""").find(entryValue)?.groupValues?.get(1)

    private fun pluginVersion(toml: String, entryValue: String): String? {
        Regex("""version\s*=\s*"([^"]+)"""").find(entryValue)?.let { return it.groupValues[1] }
        val ref = Regex("""version\.ref\s*=\s*"([^"]+)"""").find(entryValue)?.groupValues?.get(1) ?: return null
        return findTomlEntry(toml, "versions", ref)?.second?.trim()?.trim('"')
    }

    /** Compares dotted versions number by number (`2.1.20` < `2.2.0`); suffixes like `-RC` are ignored. */
    private fun compareVersions(a: String, b: String): Int {
        val left = Regex("""\d+""").findAll(a.substringBefore('-')).map { it.value.toLong() }.toList()
        val right = Regex("""\d+""").findAll(b.substringBefore('-')).map { it.value.toLong() }.toList()
        for (index in 0 until maxOf(left.size, right.size)) {
            val compared = (left.getOrElse(index) { 0 }).compareTo(right.getOrElse(index) { 0 })
            if (compared != 0) return compared
        }
        return 0
    }

    /** The Gradle accessor of a catalog key: `kotlin-multiplatform` → `kotlin.multiplatform`. */
    private fun catalogAccessor(key: String): String = key.replace('-', '.').replace('_', '.')

    /**
     * Template code that wires [modules] into the app, from the `starter:module` blocks of the
     * template's app modules. `include` prints it: it doesn't edit the app's own code.
     */
    private suspend fun wiringHints(
        sourcePath: String,
        modules: List<StarterModules>,
        rewrite: PackageRewrite?,
    ): List<WiringHint> {
        if (modules.isEmpty()) return emptyList()
        val ids = modules.mapTo(hashSetOf()) { it.mavenArtifactId() }
        return APP_MODULE_FOLDERS
            .flatMap { filesUnder("$sourcePath/$it") }
            .filter { it.endsWith(".kt") || it.endsWith(".kts") }
            .sorted()
            .flatMap { path ->
                val content = fileManager.getFileAs(path).getOrThrow()
                if (!ModuleMarkers.hasMarkers(content)) return@flatMap emptyList()
                val relative = path.removePrefix("$sourcePath/")
                val owner = ModuleMarkers.fileOwner(content)
                if (owner != null) {
                    return@flatMap if (owner in ids) {
                        listOf(WiringHint(file = relative, code = "", wholeFile = true))
                    } else {
                        emptyList()
                    }
                }
                ModuleMarkers.blocks(content)
                    .filter { it.id in ids }
                    .map { block ->
                        val code = if (rewrite?.allModules == true) {
                            block.code.lines().joinToString("\n") { line ->
                                replacePackageInLine(line, rewrite.packageName, preserveStarterImports = false)
                            }
                        } else {
                            block.code
                        }
                        WiringHint(file = relative, code = code)
                    }
            }
            .distinct()
    }

    /** Every file of the project, without build outputs, Gradle caches, git and `.starter`. */
    private suspend fun projectFiles(workingDir: String): List<String> =
        filesUnder(workingDir).filter { path ->
            val relative = path.removePrefix("$workingDir/")
            relative.split('/').none { it in IGNORED_PROJECT_FOLDERS }
        }

    /** The files under [dir], or none when it doesn't exist. */
    private suspend fun filesUnder(dir: String): List<String> =
        runCatching { fileManager.getFilesRecursively(dir) }.getOrDefault(emptyList())

    private suspend fun requireKotlinDslSettings(workingDir: String) {
        if (fileManager.getFile("$workingDir/settings.gradle.kts").isSuccess) return
        check(fileManager.getFile("$workingDir/settings.gradle").isFailure) {
            "This project uses settings.gradle (Groovy), which isn't supported yet. " +
                "Convert it to settings.gradle.kts and run the command again."
        }
        error("No settings.gradle.kts in $workingDir. Run this in the root folder of a Gradle project.")
    }

    /**
     * The module starter modules are added to: [requested] when given, else the one starter.json names,
     * else composeApp or shared.
     */
    private suspend fun resolveTargetModule(workingDir: String, requested: String?): String {
        if (requested != null) {
            check(fileManager.getFile("$workingDir/$requested/build.gradle.kts").isSuccess) {
                "There is no $requested/build.gradle.kts in this project. Pass the app module with --target."
            }
            return requested
        }
        readStarterJsonOrNull(workingDir)?.targetModule
            ?.takeIf { fileManager.getFile("$workingDir/$it/build.gradle.kts").isSuccess }
            ?.let { return it }
        return detectKmpAppModule(workingDir)
    }

    private fun StarterModules.isLocal(): Boolean = moduleGradlePath() in LOCAL_MODULES

    private suspend fun detectKmpAppModule(workingDir: String): String {
        listOf("composeApp", "shared").forEach { name ->
            val content = fileManager.getFileAs("$workingDir/$name/build.gradle.kts").getOrNull()
            if (content != null && "commonMain" in content) return name
        }
        throw IllegalStateException(
            "Could not find a KMP app module. Expected composeApp/ or shared/ with commonMain.dependencies."
        )
    }

    override suspend fun detectPackageName(workingDir: String): String? {
        val namespaceOrId = listOf("androidApp", "composeApp").firstNotNullOfOrNull { module ->
            val content = fileManager.getFileAs("$workingDir/$module/build.gradle.kts").getOrNull()
                ?: return@firstNotNullOfOrNull null
            listOf("applicationId", "namespace").firstNotNullOfOrNull { key ->
                Regex("""$key\s*=\s*"([^"]+)"""").find(content)?.groupValues?.get(1)
            }
        }
        if (namespaceOrId != null) return namespaceOrId
        val shared = fileManager.getFileAs("$workingDir/shared/build.gradle.kts").getOrNull() ?: return null
        return Regex("""namespace\s*=\s*"([^"]+)"""").find(shared)?.groupValues?.get(1)?.removeSuffix(".shared")
    }

    private suspend fun ensureTypeSafeProjectAccessors(workingDir: String) {
        val path = "$workingDir/settings.gradle.kts"
        val content = fileManager.getFileAs(path).getOrThrow()
        if ("TYPESAFE_PROJECT_ACCESSORS" in content) return
        val nameMatch = Regex("""rootProject\.name\s*=\s*"[^"]*"""").find(content)
        val updated = if (nameMatch != null) {
            content.replaceRange(
                nameMatch.range,
                nameMatch.value + "\n\nenableFeaturePreview(\"TYPESAFE_PROJECT_ACCESSORS\")",
            )
        } else {
            "enableFeaturePreview(\"TYPESAFE_PROJECT_ACCESSORS\")\n$content"
        }
        fileManager.writeFile(path = path, content = updated.encodeToByteArray()).getOrThrow()
    }

    private suspend fun ensureGitignoreStarterFolder(workingDir: String) {
        val path = "$workingDir/.gitignore"
        val existing = fileManager.getFileAs(path).getOrNull().orEmpty()
        if (existing.lineSequence().any { it.trim() == ".starter" }) return
        val updated = if (existing.isBlank()) {
            ".starter\n"
        } else {
            existing.trimEnd() + "\n.starter\n"
        }
        fileManager.writeFile(path = path, content = updated.encodeToByteArray()).getOrThrow()
    }

    private suspend fun readStarterJsonOrNull(workingDir: String): StarterJson? {
        val raw = fileManager.getFileAs("$workingDir/$STARTER_JSON_FILE").getOrNull() ?: return null
        return StarterJsonFormat.decode(raw)
    }

    private suspend fun writeStarterJson(workingDir: String, starterJson: StarterJson) {
        fileManager.writeFile(
            path = "$workingDir/$STARTER_JSON_FILE",
            content = StarterJsonFormat.encode(starterJson).encodeToByteArray(),
        ).getOrThrow()
    }

    private suspend fun bumpStarterVersionInToml(workingDir: String, version: String) {
        val tomlPath = "$workingDir/gradle/libs.versions.toml"
        var toml = fileManager.getFileAs(tomlPath).getOrThrow()
        toml = if (Regex("""(?m)^starter\s*=""").containsMatchIn(toml)) {
            toml.replace(Regex("""(?m)^starter\s*=\s*".*?""""), """starter="$version"""")
        } else {
            toml.replaceFirst(
                Regex("""(?m)^\[versions]$"""),
                """
                [versions]
                starter="$version"
                """.trimIndent(),
            )
        }
        fileManager.writeFile(path = tomlPath, content = toml.encodeToByteArray()).getOrThrow()
    }

    override suspend fun installedModules(workingDir: String): Result<List<StarterModules>> = runCatching {
        val settings = fileManager.getFileAs("$workingDir/settings.gradle.kts").getOrThrow()
        val includedPaths = Regex("""include\(\s*"(:[^"]+)"\s*\)""")
            .findAll(settings)
            .map { it.groupValues[1] }
            .toList()
        val buildFiles = includedPaths.mapNotNull { path ->
            val dir = path.trimStart(':').replace(':', '/')
            fileManager.getFileAs("$workingDir/$dir/build.gradle.kts").getOrNull()
        }
        StarterModules.all().filter { module ->
            val libRef = module.moduleGradleDep(ProjectMode.LIB)
            module.moduleGradlePath() in includedPaths ||
                buildFiles.any { content -> Regex("""(?<![\w.])${Regex.escape(libRef)}(?![\w.])""").containsMatchIn(content) }
        }
    }

    private suspend fun discoverIncludedStarterModules(workingDir: String): List<StarterModules> {
        val settings = fileManager.getFileAs("$workingDir/settings.gradle.kts").getOrThrow()
        return StarterModules.all().filter { module ->
            """include("${module.moduleGradlePath()}")""" in settings
        }
    }

    /**
     * True when the project's copy of [module] differs from what the template ([baseline]) gave it,
     * after the same package and dependency rewrites. Build outputs are ignored.
     */
    private suspend fun isModuleDirty(
        workingDir: String,
        module: StarterModules,
        baseline: ExtractedSource,
        mode: ProjectMode,
        rewrite: PackageRewrite?,
        pluginAliases: Map<String, String>,
    ): Boolean {
        val templateDir = "${baseline.path}/${module.moduleFilePath()}"
        if (fileManager.getFile("$templateDir/build.gradle.kts").isFailure) return true
        val expectedDir = "${baseline.path}-expected/${module.moduleFilePath()}"
        fileManager.delete(expectedDir)
        copyDirectory(from = templateDir, to = expectedDir).getOrThrow()
        prepareModuleDirs(dirs = mapOf(module to expectedDir), mode = mode, rewrite = rewrite, pluginAliases = pluginAliases)

        val existing = moduleSnapshot("$workingDir/${module.moduleFilePath()}")
        val expected = moduleSnapshot(expectedDir)
        if (existing.keys != expected.keys) return true
        return existing.any { (relative, bytes) -> !bytes.contentEquals(expected.getValue(relative)) }
    }

    /** The files of a module folder by relative path, without build outputs and OS clutter. */
    private suspend fun moduleSnapshot(moduleDir: String): Map<String, ByteArray> =
        filesUnder(moduleDir)
            .map { it to it.removePrefix(moduleDir).trimStart('/') }
            .filter { (_, relative) ->
                relative.split('/').none { it in IGNORED_PROJECT_FOLDERS } &&
                    relative.substringAfterLast('/') !in IGNORED_FILE_NAMES
            }
            .associate { (path, relative) -> relative to fileManager.getFile(path).getOrThrow() }
}
