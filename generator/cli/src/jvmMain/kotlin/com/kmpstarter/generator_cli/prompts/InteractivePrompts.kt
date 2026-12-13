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

package com.kmpstarter.generator_cli.prompts

import com.github.ajalt.clikt.core.CliktError
import com.kmpstarter.generator_cli.prompts.tui.Choice
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ModuleOption
import com.kmpstarter.generator_domain.ProjectInputRules
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.description
import com.kmpstarter.generator_domain.label

/** The questions the CLI asks, drawn with [Tui]. */
object InteractivePrompts {

    fun promptString(
        message: String,
        default: String? = null,
        required: Boolean = true,
        validate: ((String) -> String?)? = null,
    ): String = Tui.text(message, default, required, validate)

    fun promptAppName(): String = Tui.text(
        message = "App name",
        validate = ProjectInputRules::validateAppName,
    ).trim()

    fun promptPackageName(default: String): String = Tui.text(
        message = "Package name",
        default = default,
        validate = ProjectInputRules::validatePackageName,
    ).trim()

    fun promptFeatureName(default: String): String = Tui.text(
        message = "Feature name",
        default = default,
        validate = ProjectInputRules::validateFeatureName,
    ).trim()

    fun promptYesNoChoice(message: String, default: Boolean = true): Boolean = Tui.confirm(message, default)

    fun promptProjectMode(default: ProjectMode = ProjectMode.LIB): ProjectMode = Tui.select(
        message = "Project mode",
        // The recommended mode first.
        choices = ProjectMode.entries.sortedBy { it != default }.map { mode ->
            Choice(
                value = mode,
                label = mode.label,
                hint = listOfNotNull(
                    if (mode == ProjectMode.LIB) "Maven artifacts" else "source copied in",
                    "recommended".takeIf { mode == default },
                ).joinToString(" · "),
                description = mode.description,
            )
        },
        initial = default,
    )

    /**
     * Asks which optional modules to add, all ticked to start with, as on the web. Returns every
     * module to include: required modules, the user's picks and their dependencies (dependencies
     * first).
     */
    fun promptModules(): List<StarterModules> {
        val optional = ModuleCatalog.optionalOptions()
        if (optional.isEmpty()) return ModuleCatalog.requiredModules()

        val picked = Tui.multiSelect(
            message = "Optional modules",
            choices = optional.map(::moduleChoice),
            initial = optional.map { it.module }.toSet(),
            autoSelected = ::autoAdded,
            note = "Always included: ${requiredSummary()}",
            continueLabel = { count -> "Continue with $count optional module" + if (count == 1) "" else "s" },
        )
        return ModuleCatalog.resolveWithReasons(picked).modules
    }

    fun promptSingleModule(options: List<ModuleOption>, title: String): StarterModules {
        if (options.isEmpty()) throw CliktError("There are no modules to choose from.")
        return Tui.select(
            message = title,
            choices = options.map(::moduleChoice),
            filterable = options.size > FILTER_THRESHOLD,
        )
    }

    fun printSummary(title: String, rows: List<Pair<String, String>>) =
        Tui.note(title, Tui.blocks.keyValues(rows))

    fun info(message: String) = Tui.info(message)

    fun warn(message: String) = Tui.warn(message)

    private fun moduleChoice(option: ModuleOption) = Choice(
        value = option.module,
        label = option.label,
        description = "${option.description} (${option.id})",
        group = option.group.label,
    )

    /** Optional modules a pick needs but the user did not tick, with the reason. */
    private fun autoAdded(picked: Set<StarterModules>): Map<StarterModules, String> =
        ModuleCatalog.resolveWithReasons(picked).autoAdded
            .filterKeys { ModuleCatalog.optionFor(it)?.required == false }
            .mapValues { (_, neededBy) -> "needed by ${ModuleCatalog.labelFor(neededBy)}" }

    /** `Foundation (6), Core (6), Analytics Domain`: whole groups by count, others by name. */
    private fun requiredSummary(): String =
        ModuleCatalog.options.groupBy { it.group }.mapNotNull { (group, options) ->
            val required = options.filter { it.required }
            when {
                required.isEmpty() -> null
                required.size == options.size -> "${group.label} (${required.size})"
                else -> required.joinToString { "${group.label} ${it.label}" }
            }
        }.joinToString()

    private const val FILTER_THRESHOLD = 8
}
