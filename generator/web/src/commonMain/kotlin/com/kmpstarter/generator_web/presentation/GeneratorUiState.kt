package com.kmpstarter.generator_web.presentation

import com.kmpstarter.generator_domain.GenerateStep
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ModuleResolution
import com.kmpstarter.generator_domain.ProjectInputRules
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProject
import com.kmpstarter.generator_domain.StarterProjectsRepository

/** The wizard's pages, in order. Same questions as `starter create`. */
enum class WizardStep(val title: String) {
    PROJECT("Project"),
    MODULES("Modules"),
    REVIEW("Review"),
}

sealed interface Generation {
    data object Idle : Generation

    data class Running(
        val current: GenerateStep?,
        val done: List<GenerateStep>,
    ) : Generation

    class Ready(val fileName: String, val zip: ByteArray) : Generation

    data class Failed(val message: String) : Generation
}

data class GeneratorUiState(
    val step: WizardStep = WizardStep.PROJECT,
    val appName: String = "",
    val packageName: String = "",
    val packageEdited: Boolean = false,
    val featureName: String = "",
    val featureEdited: Boolean = false,
    val mode: ProjectMode = ProjectMode.LIB,
    /** Optional modules the user picked. Required and auto-added modules are not in here. */
    val selected: Set<StarterModules> = ModuleCatalog.optionalOptions().map { it.module }.toSet(),
    val query: String = "",
    val includeWorkflows: Boolean = true,
    /** Set once the user tries to move on with invalid fields, so errors show even on empty fields. */
    val showErrors: Boolean = false,
    val generation: Generation = Generation.Idle,
) {
    val appNameError: String? get() = ProjectInputRules.validateAppName(appName)
    val packageError: String? get() = ProjectInputRules.validatePackageName(packageName)
    val featureError: String? get() = ProjectInputRules.validateFeatureName(featureName)
    val isProjectValid: Boolean get() = appNameError == null && packageError == null && featureError == null

    /** Every module the project gets, with the ones pulled in as dependencies. Computed once per state. */
    val resolution: ModuleResolution by lazy { ModuleCatalog.resolveWithReasons(selected) }
    val zipFileName: String get() = ProjectInputRules.zipFileName(appName)

    private val project: StarterProject by lazy {
        StarterProject(
            projectName = appName.trim(),
            packageName = packageName.trim(),
            mode = mode,
            featureName = featureName.trim(),
            includeWorkflows = includeWorkflows,
            modules = resolution.modules,
        )
    }

    fun toProject(): StarterProject = project

    /** The `include(...)` lines the generated `settings.gradle.kts` will have (besides the app modules). */
    fun settingsIncludes(): List<String> {
        val project = toProject()
        val modules = project.modules.map { it.moduleGradlePath() }
            .filter { mode == ProjectMode.MODULE || it in StarterProjectsRepository.LOCAL_MODULES }
            .sorted()
        val feature = project.featureGradleIncludeName().takeIf { it.isNotBlank() }
            ?.let { name -> listOf("data", "domain", "presentation").map { ":features:$name:$it" } }
            .orEmpty()
        return listOf(":androidApp", ":composeApp") + modules + feature
    }

    /** Starter libraries the app pulls from Maven Central (library mode only). */
    fun mavenArtifacts(): List<String> =
        if (mode != ProjectMode.LIB) emptyList()
        else toProject().modules
            .filter { it.moduleGradlePath() !in StarterProjectsRepository.LOCAL_MODULES }
            .map { it.mavenArtifactId() }

    companion object {
        /** Steps the browser runs; the CLI-only ones (saving, extracting) are left out. */
        val WEB_STEPS: List<GenerateStep> = GenerateStep.entries - setOf(GenerateStep.SAVING_ZIP, GenerateStep.EXTRACTING_OUTPUT)
    }
}
