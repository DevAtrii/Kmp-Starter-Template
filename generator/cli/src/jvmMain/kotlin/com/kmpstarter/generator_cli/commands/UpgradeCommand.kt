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
import com.kmpstarter.generator_cli.commands.viewmodels.UpgradeViewModel
import com.kmpstarter.generator_cli.util.CliReport
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.StarterModules
import kotlinx.coroutines.runBlocking
import com.kmpstarter.generator_cli.CliVersion
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_cli.util.TerminalProgress
import org.koin.mp.KoinPlatform

class UpgradeCommand : CliktCommand(name = "upgrade") {

    override fun help(context: Context) =
        "Upgrade starter libraries or module sources to a newer template version"

    private val moduleChoices = ModuleCatalog.options.associate { it.id to it.module }

    private val dir: String by option("--dir", help = "Target project directory")
        .default(".")

    private val moduleOption: StarterModules? by option(
        "--module",
        help = "Upgrade a single module (module mode). Omit to upgrade all included modules",
    ).choice(*moduleChoices.entries.map { (id, module) -> id to module }.toTypedArray())

    private val versionOption: String? by option("--version", help = "Target starter version")

    private val yes: Boolean by option("--yes", help = "Overwrite locally modified module sources")
        .flag(default = false)

    private val zipOption: String? by option("--zip", help = "Path to a local starter source zip")

    override fun run() {
        runBlocking {
            Tui.intro("upgrade", CliVersion.VALUE)
            val viewModel = KoinPlatform.getKoin().get<UpgradeViewModel>()
            val progress = TerminalProgress(title = "Upgrading", doneTitle = "Upgraded")
            progress.step("Comparing your modules with the new template")
            val outcome = viewModel.upgrade(
                dir = dir,
                module = moduleOption,
                targetVersion = versionOption,
                force = yes,
                sourceZipPath = zipOption,
            )
            progress.finish(outcome.isSuccess)
            outcome.onSuccess { result ->
                val details = buildList {
                    if (result.upgraded.isNotEmpty()) add("updated ${result.upgraded.joinToString()}")
                    if (result.skippedBecauseDirty.isNotEmpty()) {
                        add("skipped, changed locally (pass --yes to overwrite): ${result.skippedBecauseDirty.joinToString()}")
                    }
                }
                Tui.info("Starter ${result.fromVersion} ${Tui.glyphs.arrow} ${result.toVersion}", details)
                CliReport.warnings(result.warnings)
                Tui.outro("Sync Gradle, then build.")
            }.onFailure { error ->
                Tui.fail(error.message ?: "Failed to upgrade starter.")
            }
        }
    }
}
