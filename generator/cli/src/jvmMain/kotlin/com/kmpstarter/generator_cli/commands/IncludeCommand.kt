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
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.choice
import com.kmpstarter.generator_cli.commands.viewmodels.IncludeViewModel
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_cli.prompts.InteractivePrompts
import com.kmpstarter.generator_cli.util.CliReport
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import kotlinx.coroutines.runBlocking
import com.kmpstarter.generator_cli.CliVersion
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_cli.util.TerminalProgress
import com.kmpstarter.generator_domain.label
import org.koin.mp.KoinPlatform

class IncludeCommand : CliktCommand(name = "include") {

    override fun help(context: Context) = "Include a starter module into an existing project"

    private val moduleChoices = ModuleCatalog.options.associate { it.id to it.module }

    private val dir: String by option("--dir", help = "Target project directory")
        .default(".")

    private val moduleOption: StarterModules? by option(
        "--module",
        help = "Starter module to include",
    ).choice(*moduleChoices.entries.map { (id, module) -> id to module }.toTypedArray())

    private val mode: ProjectMode? by option("--mode", help = "Project mode: lib or module")
        .choice("lib" to ProjectMode.LIB, "module" to ProjectMode.MODULE)

    private val pkg: String? by option("--package", help = "Application package name")

    private val target: String? by option(
        "--target",
        help = "Gradle module to add the dependency to (default: from starter.json, else composeApp or shared)",
    )

    private val zipOption: String? by option("--zip", help = "Path to a local starter source zip")

    override fun run() {
        runBlocking {
            Tui.intro("include", CliVersion.VALUE)
            val viewModel = KoinPlatform.getKoin().get<IncludeViewModel>()
            val module = moduleOption ?: run {
                val installed = viewModel.installedModules(dir).toSet()
                val available = ModuleCatalog.options.filter { it.module !in installed }
                if (available.isEmpty()) Tui.fail("Every starter module is already in this project.")
                InteractivePrompts.promptSingleModule(available, title = "Module to include")
            }
            val resolvedMode = mode ?: viewModel.readStarterJson(dir)?.mode ?: run {
                if (moduleOption != null) {
                    throw CliktError("Project mode is required. Pass --mode or run init to create starter.json.")
                }
                InteractivePrompts.promptProjectMode()
            }

            val label = ModuleCatalog.labelFor(module)
            val progress = TerminalProgress(title = "Including $label", doneTitle = "Included $label")
            progress.step("Copying the module and its dependencies")
            val outcome = viewModel.include(
                dir = dir,
                module = module,
                mode = resolvedMode,
                packageName = pkg,
                targetModule = target,
                sourceZipPath = zipOption,
            )
            progress.finish(outcome.isSuccess)
            outcome.onSuccess { result ->
                val details = buildList {
                    add("mode ${resolvedMode.label} ${Tui.glyphs.dot} target ${result.targetModule}")
                    if (result.added.isNotEmpty()) add("added ${result.added.joinToString()}")
                }
                if (result.added.isEmpty()) {
                    Tui.info("$label was already in '$dir'. Its dependencies are checked.", details)
                } else {
                    Tui.details(details)
                }
                CliReport.warnings(result.warnings)
                CliReport.wiring(result.wiring)
                Tui.outro("Sync Gradle, then build.")
            }.onFailure { error ->
                Tui.fail(error.message ?: "Failed to include module.")
            }
        }
    }
}
