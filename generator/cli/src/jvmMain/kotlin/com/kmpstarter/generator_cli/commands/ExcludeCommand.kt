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
import com.kmpstarter.generator_cli.commands.viewmodels.ExcludeViewModel
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_cli.prompts.InteractivePrompts
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import kotlinx.coroutines.runBlocking
import com.kmpstarter.generator_cli.CliVersion
import com.kmpstarter.generator_cli.prompts.tui.Theme
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_domain.label
import org.koin.mp.KoinPlatform

class ExcludeCommand : CliktCommand(name = "exclude") {

    override fun help(context: Context) = "Exclude a starter module from an existing project"

    private val moduleChoices = ModuleCatalog.options.associate { it.id to it.module }

    private val dir: String by option("--dir", help = "Target project directory")
        .default(".")

    private val moduleOption: StarterModules? by option(
        "--module",
        help = "Starter module to exclude",
    ).choice(*moduleChoices.entries.map { (id, module) -> id to module }.toTypedArray())

    private val mode: ProjectMode? by option("--mode", help = "Project mode: lib or module")
        .choice("lib" to ProjectMode.LIB, "module" to ProjectMode.MODULE)

    private val target: String? by option(
        "--target",
        help = "Gradle module to remove the dependency from (default: from starter.json, else composeApp or shared)",
    )

    override fun run() {
        runBlocking {
            Tui.intro("exclude", CliVersion.VALUE)
            val viewModel = KoinPlatform.getKoin().get<ExcludeViewModel>()
            val module = moduleOption ?: run {
                val installed = viewModel.installedModules(dir).toSet()
                val removable = ModuleCatalog.options.filter { !it.required && it.module in installed }
                if (removable.isEmpty()) Tui.fail("No optional starter modules found in this project to exclude.")
                InteractivePrompts.promptSingleModule(removable, title = "Module to exclude")
            }
            val resolvedMode = mode ?: viewModel.readStarterJson(dir)?.mode ?: run {
                if (moduleOption != null) {
                    throw CliktError("Project mode is required. Pass --mode or run init to create starter.json.")
                }
                InteractivePrompts.promptProjectMode()
            }

            val label = ModuleCatalog.labelFor(module)
            viewModel.exclude(
                dir = dir,
                module = module,
                mode = resolvedMode,
                targetModule = target,
            ).onSuccess { result ->
                val details = buildList {
                    add("mode ${resolvedMode.label} ${Tui.glyphs.dot} target ${result.targetModule}")
                    if (result.cleanedFiles.isNotEmpty()) add("removed its code from ${result.cleanedFiles.joinToString()}")
                }
                Tui.success("Excluded $label", details.map { Theme.muted(it) })
                Tui.outro("Check your own code for other uses of it before building.")
            }.onFailure { error ->
                Tui.fail(error.message ?: "Failed to exclude module.")
            }
        }
    }
}
