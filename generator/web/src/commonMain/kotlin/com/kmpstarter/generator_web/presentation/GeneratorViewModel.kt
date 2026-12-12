package com.kmpstarter.generator_web.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ModuleGroup
import com.kmpstarter.generator_domain.ProjectInputRules
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProjectsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * State and actions of the web generator. Asks what `starter create` asks, in the same order:
 * app name, package, mode, feature, modules, workflows, then a review.
 *
 * @param stepDelayMillis pause after each generation step, so the browser (single-threaded) can draw it.
 */
class GeneratorViewModel(
    private val repository: StarterProjectsRepository,
    private val scope: CoroutineScope,
    private val stepDelayMillis: Long = 120,
) {
    /** Snapshot state, so text fields see every keystroke in the same frame. */
    var state: GeneratorUiState by mutableStateOf(GeneratorUiState())
        private set

    private inline fun update(transform: (GeneratorUiState) -> GeneratorUiState) {
        state = transform(state)
    }

    private var generationJob: Job? = null

    fun onAppNameChange(value: String) = update { state ->
        val name = value.take(ProjectInputRules.MAX_APP_NAME_LENGTH)
        state.copy(
            appName = name,
            packageName = if (state.packageEdited) state.packageName else suggestedPackage(name),
            featureName = if (state.featureEdited) state.featureName else suggestedFeature(name),
        )
    }

    fun onPackageChange(value: String) = update {
        it.copy(packageName = value.lowercase().filterNot(Char::isWhitespace), packageEdited = true)
    }

    fun resetPackage() = update { it.copy(packageName = suggestedPackage(it.appName), packageEdited = false) }

    fun onFeatureChange(value: String) = update {
        it.copy(featureName = value.lowercase().replace(' ', '-'), featureEdited = true)
    }

    fun resetFeature() = update { it.copy(featureName = suggestedFeature(it.appName), featureEdited = false) }

    fun onModeChange(mode: ProjectMode) = update { it.copy(mode = mode) }

    /**
     * Picks or drops an optional module. Returns its new state, or null when it can't be toggled
     * (required, or pulled in by another selected module).
     */
    fun toggleModule(module: StarterModules): Boolean? {
        val state = this.state
        val option = ModuleCatalog.optionFor(module) ?: return null
        if (option.required) return null
        if (module !in state.selected && module in state.resolution.autoAdded) return null
        val nowSelected = module !in state.selected
        update { it.copy(selected = if (nowSelected) it.selected + module else it.selected - module) }
        return nowSelected
    }

    /** Picks every optional module of [group], or drops them all when they're all picked already. Returns true when it picked. */
    fun toggleGroup(group: ModuleGroup): Boolean {
        val modules = ModuleCatalog.optionalOptions().filter { it.group == group }.map { it.module }
        val pickAll = !state.selected.containsAll(modules)
        update { it.copy(selected = if (pickAll) it.selected + modules else it.selected - modules.toSet()) }
        return pickAll
    }

    fun selectAllModules() = update { state ->
        state.copy(selected = ModuleCatalog.optionalOptions().map { it.module }.toSet())
    }

    fun selectRequiredOnly() = update { it.copy(selected = emptySet()) }

    fun onQueryChange(value: String) = update { it.copy(query = value) }

    fun onWorkflowsChange(include: Boolean) = update { it.copy(includeWorkflows = include) }

    /** Moves to the next page, or starts generating from the review. Returns false when the current page has errors. */
    fun next(): Boolean {
        val state = this.state
        return when (state.step) {
            WizardStep.PROJECT -> if (state.isProjectValid) {
                update { it.copy(step = WizardStep.MODULES, showErrors = false) }
                true
            } else {
                update { it.copy(showErrors = true) }
                false
            }

            WizardStep.MODULES -> {
                update { it.copy(step = WizardStep.REVIEW) }
                true
            }

            WizardStep.REVIEW -> {
                generate()
                true
            }
        }
    }

    fun back() = update { state ->
        state.copy(step = WizardStep.entries.getOrElse(state.step.ordinal - 1) { state.step })
    }

    /** Jumps to [step] from the stepper. Forward jumps need a valid project page. Returns false when refused. */
    fun goTo(step: WizardStep): Boolean {
        val state = this.state
        if (step.ordinal > WizardStep.PROJECT.ordinal && !state.isProjectValid) {
            update { it.copy(step = WizardStep.PROJECT, showErrors = true) }
            return false
        }
        update { it.copy(step = step) }
        return true
    }

    fun generate() {
        val state = this.state
        if (state.generation is Generation.Running || !state.isProjectValid) return
        val project = state.toProject()
        val fileName = state.zipFileName
        update { it.copy(generation = Generation.Running(current = null, done = emptyList())) }
        generationJob = scope.launch {
            val result = repository.generate(
                project = project,
                onProgress = { step ->
                    update { current ->
                        val running = current.generation as? Generation.Running ?: return@update current
                        current.copy(
                            generation = Generation.Running(
                                current = step,
                                done = running.done + listOfNotNull(running.current),
                            ),
                        )
                    }
                    delay(stepDelayMillis)
                },
            )
            update { current ->
                current.copy(
                    generation = result.fold(
                        onSuccess = { zip -> Generation.Ready(fileName = fileName, zip = zip) },
                        onFailure = { error -> Generation.Failed(error.message ?: error::class.simpleName ?: "Unknown error") },
                    ),
                )
            }
        }
    }

    /** Leaves the result screen and returns to the review, keeping every answer. */
    fun editAgain() = update { it.copy(step = WizardStep.REVIEW, generation = Generation.Idle) }

    /** Clears every answer. */
    fun startOver() {
        generationJob?.cancel()
        state = GeneratorUiState()
    }

    private fun suggestedPackage(appName: String) =
        if (appName.isBlank()) "" else ProjectInputRules.suggestPackageName(appName)

    private fun suggestedFeature(appName: String) =
        if (appName.isBlank()) "" else ProjectInputRules.suggestFeatureName(appName)
}
