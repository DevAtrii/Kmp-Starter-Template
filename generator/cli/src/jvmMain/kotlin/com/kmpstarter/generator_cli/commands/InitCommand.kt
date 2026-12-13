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
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.choice
import com.kmpstarter.generator_cli.commands.viewmodels.InitViewModel
import com.kmpstarter.generator_cli.prompts.InteractivePrompts
import com.kmpstarter.generator_cli.util.CliReport
import com.kmpstarter.generator_cli.util.CliUpdateGuard
import com.kmpstarter.generator_domain.ProjectInputRules
import com.kmpstarter.generator_domain.ProjectMode
import kotlinx.coroutines.runBlocking
import com.kmpstarter.generator_cli.CliVersion
import com.kmpstarter.generator_cli.prompts.tui.Theme
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_cli.util.TerminalProgress
import com.kmpstarter.generator_domain.label
import org.koin.mp.KoinPlatform

class InitCommand : CliktCommand(name = "init") {

    override fun help(context: Context) =
        "Add KMP Starter to an existing project (writes starter.json and includes required modules)"

    private val dirOption: String? by option("--dir", help = "Target project directory")

    private val pkgOption: String? by option("--package", help = "Application package name")

    private val modeOption: ProjectMode? by option("--mode", help = "Project mode: lib or module")
        .choice("lib" to ProjectMode.LIB, "module" to ProjectMode.MODULE)

    private val versionOption: String? by option("--version", help = "Starter template version")

    private val zipOption: String? by option("--zip", help = "Path to a local starter source zip")

    private val force: Boolean by option("--force", help = "Replace an existing starter.json without asking")
        .flag()

    override fun run() {
        runBlocking {
            Tui.intro("init", CliVersion.VALUE)
            CliUpdateGuard.offerUpdateIfNeeded()
            val viewModel = KoinPlatform.getKoin().get<InitViewModel>()
            val interactive = dirOption == null || pkgOption == null || modeOption == null

            val dir = dirOption ?: InteractivePrompts.promptString(
                message = "Project directory",
                default = ".",
            )
            if (viewModel.hasStarterJson(dir) && !force) {
                val replace = interactive && InteractivePrompts.promptYesNoChoice(
                    message = "$dir already has a starter.json. Replace it?",
                    default = false,
                )
                if (!replace) {
                    Tui.fail("starter.json already exists in '$dir'. Pass --force to replace it.")
                }
            }
            val pkg = pkgOption ?: InteractivePrompts.promptString(
                message = "Package name",
                default = viewModel.defaultPackageName(dir),
                validate = ProjectInputRules::validatePackageName,
            )
            val mode = modeOption ?: InteractivePrompts.promptProjectMode()
            // A --zip fixes the version; otherwise offer the newest supported release.
            val version = versionOption ?: if (interactive && zipOption == null) {
                InteractivePrompts.promptString(
                    message = "Starter version",
                    default = viewModel.defaultStarterVersion(),
                    required = false,
                ).ifBlank { null }
            } else {
                null
            }

            val progress = TerminalProgress(title = "Adding KMP Starter", doneTitle = "Added KMP Starter")
            progress.step("Writing starter.json and the required modules")
            val outcome = viewModel.init(
                dir = dir,
                packageName = pkg,
                mode = mode,
                starterVersion = version,
                sourceZipPath = zipOption,
            )
            progress.finish(outcome.isSuccess)
            outcome.onSuccess { result ->
                val details = buildList {
                    add("created ${result.starterJsonPath}")
                    if (result.adopted) add("included the required modules into ${result.targetModule ?: "the app module"}")
                    add("package ${result.packageName} ${Tui.glyphs.dot} mode ${mode.label} ${Tui.glyphs.dot} starter ${result.starterVersion}")
                }
                Tui.details(details)
                CliReport.warnings(result.warnings)
                Tui.outro("Next: ${Theme.accent("starter include")} to add optional modules.")
            }.onFailure { error ->
                Tui.fail(error.message ?: "Failed to initialize starter.json.")
            }
        }
    }
}
