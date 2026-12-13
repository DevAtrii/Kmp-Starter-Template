package com.kmpstarter.generator_web.presentation

import com.kmpstarter.generator_domain.GenerateProgress
import com.kmpstarter.generator_domain.GenerateStep
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.ProjectZip
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProject
import com.kmpstarter.generator_domain.StarterProjectsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GeneratorViewModelTest {

    private class FakeRepository(
        private val result: Result<ProjectZip>,
    ) : StarterProjectsRepository by DemoStarterProjectsRepository(stepMillis = 0) {
        var project: StarterProject? = null
        val steps = mutableListOf<GenerateStep>()

        override suspend fun generate(
            project: StarterProject,
            onProgress: GenerateProgress,
            sourceZipPath: String?,
        ): Result<ProjectZip> {
            this.project = project
            listOf(GenerateStep.GETTING_SOURCE_CODE, GenerateStep.PACKAGING_ZIP).forEach {
                steps += it
                onProgress.onStep(it)
            }
            return result
        }
    }

    private fun runWithViewModel(
        repository: StarterProjectsRepository = FakeRepository(Result.success(byteArrayOf(1, 2, 3))),
        block: suspend (GeneratorViewModel, suspend () -> Unit) -> Unit,
    ) = runBlocking {
        val job = Job()
        val scope = CoroutineScope(coroutineContext + job)
        val viewModel = GeneratorViewModel(repository = repository, scope = scope, stepDelayMillis = 0)
        block(viewModel) { job.children.toList().joinAll() }
        job.cancel()
    }

    @Test
    fun appNameSuggestsPackageAndFeatureUntilEdited() = runWithViewModel { viewModel, _ ->
        viewModel.onAppNameChange("Notes Pro")
        assertEquals("com.example.notespro", viewModel.state.packageName)
        assertEquals("notes-pro", viewModel.state.featureName)

        viewModel.onPackageChange("com.acme.notes")
        viewModel.onAppNameChange("Notes Max")
        assertEquals("com.acme.notes", viewModel.state.packageName)
        assertEquals("notes-max", viewModel.state.featureName)

        viewModel.resetPackage()
        assertEquals("com.example.notesmax", viewModel.state.packageName)
    }

    @Test
    fun nextStaysOnProjectUntilInputIsValid() = runWithViewModel { viewModel, _ ->
        assertFalse(viewModel.next())
        assertEquals(WizardStep.PROJECT, viewModel.state.step)
        assertTrue(viewModel.state.showErrors)

        viewModel.onAppNameChange("Notes Pro")
        assertTrue(viewModel.next())
        assertEquals(WizardStep.MODULES, viewModel.state.step)
    }

    @Test
    fun pickingAModuleAddsWhatItNeeds() = runWithViewModel { viewModel, _ ->
        viewModel.selectRequiredOnly()
        viewModel.toggleModule(StarterModules.Features.Notifications.Push)
        val resolution = viewModel.state.resolution
        assertTrue(StarterModules.Features.Notifications.Core in resolution.modules)
        assertEquals(
            StarterModules.Features.Notifications.Push,
            resolution.autoAdded[StarterModules.Features.Notifications.Core],
        )
    }

    @Test
    fun generateHandsTheProjectToTheRepositoryAndKeepsTheZip() {
        val repository = FakeRepository(Result.success(byteArrayOf(1, 2, 3)))
        runWithViewModel(repository) { viewModel, awaitGeneration ->
            viewModel.onAppNameChange("Notes Pro")
            viewModel.onModeChange(ProjectMode.MODULE)
            viewModel.onWorkflowsChange(false)
            viewModel.generate()
            awaitGeneration()

            val ready = assertIs<Generation.Ready>(viewModel.state.generation)
            assertEquals("notes-pro.zip", ready.fileName)
            assertContentEquals(byteArrayOf(1, 2, 3), ready.zip)

            val project = repository.project!!
            assertEquals("Notes Pro", project.projectName)
            assertEquals("com.example.notespro", project.packageName)
            assertEquals(ProjectMode.MODULE, project.mode)
            assertFalse(project.includeWorkflows)
            assertEquals(viewModel.state.resolution.modules.toSet(), project.modules.toSet())
            assertEquals(listOf(GenerateStep.GETTING_SOURCE_CODE, GenerateStep.PACKAGING_ZIP), repository.steps)
        }
    }

    @Test
    fun failedGenerationShowsTheError() = runWithViewModel(
        FakeRepository(Result.failure(IllegalStateException("No source zip"))),
    ) { viewModel, awaitGeneration ->
        viewModel.onAppNameChange("Notes Pro")
        viewModel.generate()
        awaitGeneration()
        assertEquals(Generation.Failed("No source zip"), viewModel.state.generation)

        viewModel.editAgain()
        assertEquals(Generation.Idle, viewModel.state.generation)
        assertEquals(WizardStep.REVIEW, viewModel.state.step)
    }
}
