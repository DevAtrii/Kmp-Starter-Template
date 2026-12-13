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

package com.kmpstarter.generator_cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.choice
import com.kmpstarter.generator_cli.CliVersion
import com.kmpstarter.generator_cli.commands.viewmodels.CreateResult
import com.kmpstarter.generator_cli.commands.viewmodels.CreateViewModel
import com.kmpstarter.generator_cli.prompts.InteractivePrompts
import com.kmpstarter.generator_cli.prompts.tui.Theme
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_cli.util.CliUpdateGuard
import com.kmpstarter.generator_cli.util.TerminalProgress
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ProjectInputRules
import com.kmpstarter.generator_domain.ProjectReview
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterProject
import kotlinx.coroutines.runBlocking
import org.koin.mp.KoinPlatform
import java.nio.file.Paths

class CreateCommand : CliktCommand(name = "create") {

    override fun help(context: Context) = "Create a new KMP starter project as a zip archive"

    private val nameOption: String? by option("--name", help = "Project name")

    private val pkgOption: String? by option("--package", help = "Application package name")

    private val modeOption: ProjectMode? by option("--mode", help = "Project mode: lib or module")
        .choice("lib" to ProjectMode.LIB, "module" to ProjectMode.MODULE)

    private val featureOption: String? by option("--feature", help = "Feature module name")

    private val workflowsFlag: Boolean by option("--workflows", help = "Include GitHub workflows")
        .flag(default = false)

    private val noWorkflows: Boolean by option("--no-workflows", help = "Exclude GitHub workflows")
        .flag(default = false)

    private val modulesOption: String? by option(
        "--modules",
        help = "Comma-separated module ids, or 'all' (required modules are always included)",
    )

    private val outputOption: String? by option("--output", help = "Output zip file path")

    private val noExtract: Boolean by option("--no-extract", help = "Save zip only; do not extract")
        .flag(default = false)

    private val zipOption: String? by option("--zip", help = "Path to a local starter source zip")

    override fun run() {
        runBlocking {
            val interactive = nameOption == null || pkgOption == null || featureOption == null || modulesOption == null
            Tui.intro("create", CliVersion.VALUE)
            CliUpdateGuard.offerUpdateIfNeeded()

            val name = nameOption?.also { requireValid(ProjectInputRules.validateAppName(it)) }
                ?: InteractivePrompts.promptAppName()
            val pkg = pkgOption?.also { requireValid(ProjectInputRules.validatePackageName(it)) }
                ?: InteractivePrompts.promptPackageName(default = ProjectInputRules.suggestPackageName(name))
            val mode = modeOption ?: if (interactive) {
                InteractivePrompts.promptProjectMode()
            } else {
                ProjectMode.LIB
            }
            val feature = featureOption?.also { requireValid(ProjectInputRules.validateFeatureName(it)) }
                ?: InteractivePrompts.promptFeatureName(default = ProjectInputRules.suggestFeatureName(name))

            val selectedModules = when {
                modulesOption != null -> try {
                    ModuleCatalog.resolveModules(modulesOption!!)
                } catch (error: IllegalArgumentException) {
                    throw CliktError(error.message ?: "Unknown module.")
                }
                interactive -> InteractivePrompts.promptModules()
                else -> ModuleCatalog.requiredModules()
            }

            val includeWorkflows = when {
                noWorkflows -> false
                workflowsFlag -> true
                interactive -> InteractivePrompts.promptYesNoChoice("Include GitHub workflows?", default = true)
                else -> true
            }

            val defaultZip = ProjectInputRules.zipFileName(name)
            val output = outputOption ?: if (interactive) {
                InteractivePrompts.promptString(
                    message = "Output zip",
                    default = defaultZip,
                    required = false,
                ).ifBlank { null }
            } else {
                null
            } ?: defaultZip

            val extract = if (interactive && outputOption == null) {
                InteractivePrompts.promptYesNoChoice("Extract the zip too?", default = true)
            } else {
                !noExtract
            }

            val project = StarterProject(
                projectName = name,
                packageName = pkg,
                mode = mode,
                featureName = feature,
                includeWorkflows = includeWorkflows,
                modules = selectedModules,
            )

            if (interactive) {
                InteractivePrompts.printSummary(
                    title = "Review",
                    rows = ProjectReview.rows(project, output = output + if (extract) " (extracted)" else ""),
                )
                if (!InteractivePrompts.promptYesNoChoice("Create the project?", default = true)) {
                    Tui.cancel()
                }
            }

            val viewModel = KoinPlatform.getKoin().get<CreateViewModel>()
            viewModel.create(
                project = project,
                outputZipPath = output,
                extract = extract,
                sourceZipPath = zipOption,
                progress = TerminalProgress(title = "Creating $name", doneTitle = "Created $name"),
            ).onSuccess { result ->
                printNextSteps(result)
            }.onFailure { error ->
                Tui.fail(error.message ?: "Failed to create the project.")
            }
        }
    }

    private fun printNextSteps(result: CreateResult) {
        val cwd = Paths.get("").toAbsolutePath()
        fun shown(path: String): String {
            val absolute = Paths.get(path).toAbsolutePath().normalize()
            return if (absolute.startsWith(cwd) && absolute != cwd) cwd.relativize(absolute).toString() else absolute.toString()
        }

        val rows = buildList {
            add("Zip" to shown(result.zipPath))
            result.extractPath?.let { add("Folder" to shown(it)) }
        }
        val next = result.extractPath?.let { shown(it) }
        val steps = buildList {
            if (next != null) add(Theme.accent("cd ${quoted(next)}"))
            add("Open it in Android Studio to run Android.")
            add("For iOS, open ${Theme.accent("iosApp/iosApp.xcodeproj")} in Xcode.")
        }
        Tui.note("Next steps", Tui.blocks.keyValues(rows) + "" + steps)
        Tui.outro("Docs: ${Theme.accent(DOCS_URL)}")
    }

    private fun quoted(path: String): String = if (path.any { it.isWhitespace() }) "\"$path\"" else path

    private fun requireValid(error: String?) {
        if (error != null) throw CliktError(error)
    }

    private companion object {
        const val DOCS_URL = "https://starter.atherio.dev/getting-started/"
    }
}
