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
import com.github.ajalt.clikt.core.PrintMessage
import com.github.ajalt.mordant.input.KeyboardEvent
import com.github.ajalt.mordant.input.interactiveMultiSelectList
import com.github.ajalt.mordant.input.interactiveSelectList
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.TextStyles.dim
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.widgets.SelectList
import com.kmpstarter.generator_domain.ModuleCatalog
import com.kmpstarter.generator_domain.ModuleOption
import com.kmpstarter.generator_domain.ProjectInputRules
import com.kmpstarter.generator_domain.description
import com.kmpstarter.generator_domain.label
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules

object InteractivePrompts {

    private val inputReader = System.`in`.bufferedReader()
    private val terminal = Terminal()

    private const val CHOICE_ALL = "All optional modules"
    private const val CHOICE_PICK = "Pick modules"
    private const val CHOICE_REQUIRED = "Required only"

    private val MODE_LIB = ProjectMode.LIB.label
    private val MODE_MODULE = ProjectMode.MODULE.label

    /** Lines the multi-select needs besides its entries: title, active description, key hints. */
    private const val SELECT_CHROME_LINES = 6

    fun promptString(
        message: String,
        default: String? = null,
        required: Boolean = true,
        validate: ((String) -> String?)? = null,
    ): String {
        while (true) {
            val suffix = default?.let { dim(" ($it)") }.orEmpty()
            val input = readInput("${bold("?")} $message$suffix: ")
            val value = when {
                input.isNotEmpty() -> input
                default != null -> default
                !required -> return ""
                else -> {
                    warn("This field is required.")
                    continue
                }
            }
            val error = validate?.invoke(value)
            if (error == null) return value
            warn(error)
        }
    }

    fun promptAppName(): String = promptString(
        message = "App name",
        validate = ProjectInputRules::validateAppName,
    ).trim()

    fun promptPackageName(default: String): String = promptString(
        message = "Package name",
        default = default,
        validate = ProjectInputRules::validatePackageName,
    ).trim()

    fun promptFeatureName(default: String): String = promptString(
        message = "Feature name",
        default = default,
        validate = ProjectInputRules::validateFeatureName,
    ).trim()

    fun promptYesNo(message: String, default: Boolean = true): Boolean {
        val hint = if (default) "Y/n" else "y/N"
        while (true) {
            when (readInput("${bold("?")} $message ${dim("($hint)")}: ").lowercase()) {
                "" -> return default
                "y", "yes" -> return true
                "n", "no" -> return false
                else -> warn("Please enter y or n.")
            }
        }
    }

    /** Arrow-key Yes/No. The [default] option is labeled Recommended and listed first. */
    fun promptYesNoChoice(message: String, default: Boolean = true): Boolean {
        if (!supportsArrowSelect()) return promptYesNo(message, default)

        val yes = SelectList.Entry(if (default) "Yes (Recommended)" else "Yes")
        val no = SelectList.Entry(if (!default) "No (Recommended)" else "No")
        val selected = selectOne(
            title = message,
            entries = if (default) listOf(yes, no) else listOf(no, yes),
        ) ?: return promptYesNo(message, default)

        return selected.startsWith("Yes")
    }

    fun promptProjectMode(default: ProjectMode = ProjectMode.LIB): ProjectMode {
        if (!supportsArrowSelect()) return promptProjectModeByText(default)

        val lib = SelectList.Entry(
            title = MODE_LIB + if (default == ProjectMode.LIB) " (Recommended)" else "",
            description = ProjectMode.LIB.description,
        )
        val module = SelectList.Entry(
            title = MODE_MODULE + if (default == ProjectMode.MODULE) " (Recommended)" else "",
            description = ProjectMode.MODULE.description,
        )
        val selected = selectOne(
            title = "Project mode",
            entries = if (default == ProjectMode.LIB) listOf(lib, module) else listOf(module, lib),
        ) ?: return promptProjectModeByText(default)

        return if (selected.startsWith(MODE_MODULE)) ProjectMode.MODULE else ProjectMode.LIB
    }

    /**
     * Asks which optional modules to add. Returns every module to include: required modules,
     * the user's picks and their dependencies (dependencies first).
     */
    fun promptModules(): List<StarterModules> {
        val required = ModuleCatalog.options.filter { it.required }
        val optional = ModuleCatalog.optionalOptions()

        terminal.println(bold("Required modules") + dim(" (always included)"))
        required.forEach { option ->
            terminal.println(dim("  ✓ ${option.group.label} · ${option.label}"))
        }
        terminal.println()

        val picked = when {
            optional.isEmpty() -> emptyList()
            !supportsArrowSelect() -> {
                info("Arrow-key selection needs a real terminal. Using number input.")
                promptOptionalByNumber(optional)
            }
            else -> promptOptionalInteractive(optional)
        }

        val resolution = ModuleCatalog.resolveWithReasons(picked)
        if (resolution.autoAdded.isNotEmpty()) {
            terminal.println()
            terminal.println(bold("Also adding") + dim(" (needed by your selection)"))
            resolution.autoAdded.forEach { (added, neededBy) ->
                terminal.println(
                    "  ${green("+")} ${ModuleCatalog.labelFor(added)}" +
                        dim(" ← needed by ${ModuleCatalog.labelFor(neededBy)}"),
                )
            }
        }
        return resolution.modules
    }

    fun promptSingleModule(options: List<ModuleOption>, title: String): StarterModules {
        if (options.isEmpty()) throw CliktError("There are no modules to choose from.")
        if (!supportsArrowSelect() || !fitsOnScreen(options.size)) {
            return promptSingleModuleByNumber(options, title)
        }

        val selected = try {
            terminal.interactiveSelectList {
                title(title)
                entries(options.map { SelectList.Entry(title = it.title, description = it.description) })
                onlyShowActiveDescription(true)
                filterable(true)
            }
        } catch (_: IllegalStateException) {
            return promptSingleModuleByNumber(options, title)
        } ?: cancel()

        return options.first { it.title == selected }.module
    }

    fun printSummary(title: String, rows: List<Pair<String, String>>) {
        val width = rows.maxOf { it.first.length }
        terminal.println()
        terminal.println(bold(title))
        rows.forEach { (label, value) ->
            terminal.println("  ${dim(label.padEnd(width))}  $value")
        }
        terminal.println()
    }

    fun info(message: String) = terminal.println(cyan(message))

    fun warn(message: String) = terminal.println(yellow(message))

    private fun promptOptionalInteractive(optional: List<ModuleOption>): List<StarterModules> {
        val choice = selectOne(
            title = "Optional modules",
            entries = listOf(
                SelectList.Entry(CHOICE_PICK, description = "Choose modules one by one, with descriptions."),
                SelectList.Entry(CHOICE_ALL, description = "Add all ${optional.size} optional modules."),
                SelectList.Entry(CHOICE_REQUIRED, description = "Skip optional modules. You can add them later with `starter include`."),
            ),
        ) ?: return promptOptionalByNumber(optional)

        return when (choice) {
            CHOICE_ALL -> optional.map { it.module }
            CHOICE_REQUIRED -> emptyList()
            else -> pickOptional(optional)
        }
    }

    private fun pickOptional(optional: List<ModuleOption>): List<StarterModules> {
        if (!fitsOnScreen(optional.size)) {
            info("The terminal is too short for the module list. Using number input.")
            return promptOptionalByNumber(optional)
        }

        val titles = try {
            terminal.interactiveMultiSelectList {
                title("Pick optional modules")
                entries(optional.map { SelectList.Entry(title = it.title, description = it.description) })
                keyToggle(KeyboardEvent(" "))
                onlyShowActiveDescription(true)
                filterable(true)
            }
        } catch (_: IllegalStateException) {
            return promptOptionalByNumber(optional)
        } ?: cancel()

        return optional.filter { it.title in titles }.map { it.module }
    }

    private fun promptOptionalByNumber(optional: List<ModuleOption>): List<StarterModules> {
        terminal.println(bold("Optional modules"))
        optional.forEachIndexed { index, option ->
            terminal.println("  ${index + 1}. ${option.group.label} · ${option.label} ${dim("(${option.id})")}")
            terminal.println(dim("     ${option.description}"))
        }
        terminal.println("  a. All optional modules")
        terminal.println()

        while (true) {
            val input = readInput(
                "${bold("?")} Numbers (comma-separated), 'a' for all, or Enter for required only: ",
            )
            when {
                input.isEmpty() -> return emptyList()
                input.equals("a", ignoreCase = true) || input.equals("all", ignoreCase = true) ->
                    return optional.map { it.module }
                else -> {
                    val indexes = input.split(',').map { it.trim().toIntOrNull()?.minus(1) }
                    if (indexes.isEmpty() || indexes.any { it == null || it !in optional.indices }) {
                        warn("Enter numbers from the list, 'a', or press Enter.")
                        continue
                    }
                    return indexes.filterNotNull().distinct().map { optional[it].module }
                }
            }
        }
    }

    private fun promptSingleModuleByNumber(options: List<ModuleOption>, title: String): StarterModules {
        terminal.println(bold(title))
        options.forEachIndexed { index, option ->
            terminal.println("  ${index + 1}. ${option.group.label} · ${option.label} ${dim("(${option.id})")}")
            terminal.println(dim("     ${option.description}"))
        }

        while (true) {
            val index = readInput("${bold("?")} Enter number: ").toIntOrNull()?.minus(1)
            if (index != null && index in options.indices) return options[index].module
            warn("Enter a number between 1 and ${options.size}.")
        }
    }

    private fun promptProjectModeByText(default: ProjectMode): ProjectMode {
        while (true) {
            val answer = readInput(
                "${bold("?")} Project mode [lib/module] ${dim("(${default.name.lowercase()})")}: ",
            ).lowercase()
            when (answer) {
                "" -> return default
                "lib", "library" -> return ProjectMode.LIB
                "module", "modules" -> return ProjectMode.MODULE
                else -> warn("Enter 'lib' or 'module'.")
            }
        }
    }

    /** Single choice with descriptions. Returns `null` when arrow selection is unavailable. */
    private fun selectOne(title: String, entries: List<SelectList.Entry>): String? = try {
        terminal.interactiveSelectList {
            title(title)
            entries(entries)
            onlyShowActiveDescription(true)
        } ?: cancel()
    } catch (_: IllegalStateException) {
        null
    }

    private fun fitsOnScreen(entryCount: Int): Boolean =
        entryCount + SELECT_CHROME_LINES <= terminal.size.height

    private fun supportsArrowSelect(): Boolean =
        terminal.terminalInfo.inputInteractive && System.console() != null

    private fun cancel(): Nothing = throw PrintMessage("Cancelled.", statusCode = 130, printError = true)

    private fun readInput(prompt: String): String {
        terminal.print(prompt)
        System.out.flush()

        val line = System.console()?.readLine()
            ?: runCatching { inputReader.readLine() }.getOrNull()

        if (line == null) {
            throw CliktError(
                buildString {
                    appendLine("Could not read input (stdin is not connected).")
                    appendLine("Pass options on the command line, for example:")
                    appendLine("  create --name MyApp --package com.example.myapp --feature notes --modules all")
                    appendLine()
                    appendLine("Or run the CLI outside Gradle for arrow-key selection:")
                    appendLine("  ./gradlew :generator:cli:assembleStarterCliNpm")
                    appendLine("  node generator/cli/npm-package/bin/starter.js create")
                },
            )
        }

        return line.trim()
    }
}
