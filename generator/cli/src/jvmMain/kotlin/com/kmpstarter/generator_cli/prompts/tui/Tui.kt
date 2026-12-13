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

package com.kmpstarter.generator_cli.prompts.tui

import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.mordant.animation.Animation
import com.github.ajalt.mordant.animation.textAnimation
import com.github.ajalt.mordant.input.enterRawModeOrNull
import com.github.ajalt.mordant.input.isCtrlC
import com.github.ajalt.mordant.terminal.Terminal

/**
 * The CLI's terminal UI: a gutter down the left (`┌ │ ◆ ◇ └`) with one block per question, in the
 * style of clack. Prompts redraw in place while they are answered and collapse to a one-line
 * summary afterwards. Without an interactive terminal they fall back to plain line input.
 */
internal object Tui {

    val terminal: Terminal = Terminal()
    val glyphs: Glyphs = Glyphs.detect()
    val blocks: Blocks = Blocks(glyphs)

    private val lineReader by lazy { System.`in`.bufferedReader() }

    /** Keys can be read one at a time and the output can be redrawn. */
    val interactive: Boolean
        get() = terminal.terminalInfo.inputInteractive && terminal.terminalInfo.outputInteractive

    /** Output is a terminal, so frames can be redrawn (spinners) even if input is piped. */
    val animated: Boolean
        get() = terminal.terminalInfo.outputInteractive

    fun layout(): Layout {
        runCatching { terminal.updateSize() }
        return Layout(width = terminal.size.width.coerceAtLeast(20), height = terminal.size.height.coerceAtLeast(10))
    }

    /** Static output. Long lines wrap instead of being cut, so paths and errors stay whole. */
    fun print(lines: List<String>) {
        lines.forEach { terminal.println(it) }
    }

    // region Blocks

    fun intro(command: String, version: String) {
        val title = Theme.gradient("KMP Starter")
        val badge = Theme.pill(" v$version ")
        print(
            listOf(
                "",
                "${Theme.bar(glyphs.barStart)}  $title  ${Theme.muted(command)}  $badge",
                Theme.bar(glyphs.bar),
            ),
        )
    }

    fun outro(message: String) {
        print(listOf("${Theme.bar(glyphs.barEnd)}  $message", ""))
    }

    fun info(message: String, details: List<String> = emptyList()) =
        print(blocks.log(Theme.accent(glyphs.info), message, details.map { Theme.muted(it) }))

    fun success(message: String, details: List<String> = emptyList()) =
        print(blocks.log(Theme.success(glyphs.done), message, details))

    fun warn(message: String, details: List<String> = emptyList()) =
        print(blocks.log(Theme.warning(glyphs.error), Theme.warning(message), details.map { Theme.muted(it) }))

    /** Muted lines under the block above, e.g. what a finished step changed. */
    fun details(lines: List<String>) {
        if (lines.isEmpty()) return
        print(lines.map { "${Theme.bar(glyphs.bar)}  ${Theme.muted(it)}" } + Theme.bar(glyphs.bar))
    }

    fun note(title: String, lines: List<String>) = print(blocks.note(title, lines, layout().width))

    /** Ends the run: prints [message] as the last line and exits with [statusCode]. */
    fun fail(message: String, statusCode: Int = 1): Nothing {
        val lines = message.lines()
        print(
            buildList {
                add("${Theme.danger(glyphs.cancel)}  ${Theme.danger(lines.first())}")
                lines.drop(1).forEach { add("${Theme.bar(glyphs.bar)}  $it") }
                add(Theme.bar(glyphs.barEnd))
                add("")
            },
        )
        throw ProgramResult(statusCode)
    }

    fun cancel(): Nothing {
        outro(Theme.danger("Cancelled."))
        throw ProgramResult(130)
    }

    // endregion

    // region Prompts

    /**
     * Runs [prompt] with raw key input, redrawing it after each key. Returns `null` when the
     * terminal cannot enter raw mode, so the caller can fall back to line input.
     */
    fun <S, R> run(prompt: Prompt<S, R>): R? {
        if (!interactive) return null
        val rawMode = terminal.enterRawModeOrNull() ?: return null

        val frame: Animation<List<String>> = terminal.textAnimation { lines -> lines.joinToString("\n") }
        var state = prompt.initial
        var result: Result<R>? = null
        var cancelled = false

        terminal.cursor.hide(showOnExit = true)
        try {
            rawMode.use { raw ->
                while (result == null && !cancelled) {
                    val layout = layout()
                    frame.update(prompt.render(state, layout).map { it.fit(layout.width - 1, glyphs.ellipsis) })
                    val key = try {
                        raw.readKey()
                    } catch (error: RuntimeException) {
                        result = Result.failure(error)
                        break
                    }
                    if (key.isCtrlC || (key.ctrl && key.key == "d")) {
                        cancelled = true
                        break
                    }
                    when (val outcome = prompt.onKey(state, key)) {
                        is KeyResult.Update -> state = outcome.state
                        is KeyResult.Submit -> result = Result.success(outcome.value)
                    }
                }
            }
        } finally {
            frame.clear()
            terminal.cursor.show()
        }

        if (cancelled) {
            print(prompt.cancelled(state))
            cancel()
        }
        val value = result!!.getOrElse { throw CliktError("Could not read the keyboard: ${it.message}") }
        print(prompt.done(value, layout()))
        return value
    }

    fun text(
        message: String,
        default: String? = null,
        required: Boolean = true,
        validate: ((String) -> String?)? = null,
    ): String = run(TextPrompt(message, default, required, validate, blocks))
        ?: textByLine(message, default, required, validate)

    fun confirm(message: String, default: Boolean = true): Boolean =
        run(ConfirmPrompt(message, default, blocks)) ?: confirmByLine(message, default)

    fun <T> select(
        message: String,
        choices: List<Choice<T>>,
        initial: T? = null,
        filterable: Boolean = false,
    ): T {
        val initialIndex = choices.indexOfFirst { it.value == initial }.coerceAtLeast(0)
        return run(SelectPrompt(message, choices, initialIndex, filterable, blocks))
            ?: selectByLine(message, choices, initialIndex)
    }

    fun <T> multiSelect(
        message: String,
        choices: List<Choice<T>>,
        initial: Set<T>,
        autoSelected: (Set<T>) -> Map<T, String> = { emptyMap() },
        note: String? = null,
        continueLabel: (Int) -> String = { "Continue" },
    ): Set<T> = run(MultiSelectPrompt(message, choices, initial, autoSelected, note, continueLabel, blocks))
        ?: multiSelectByLine(message, choices, initial)

    // endregion

    // region Line input (no interactive terminal)

    private fun ask(prompt: String): String {
        terminal.print(prompt)
        System.out.flush()
        val line = System.console()?.readLine() ?: runCatching { lineReader.readLine() }.getOrNull()
        // Piped input is not echoed, so show the answer to finish the line.
        if (line != null && !terminal.terminalInfo.inputInteractive) terminal.println(line)
        return line?.trim() ?: throw CliktError(
            buildString {
                appendLine("Could not read input (stdin is not connected).")
                appendLine("Pass every option on the command line, for example:")
                appendLine("  starter create --name MyApp --package com.example.myapp --feature notes --modules all")
            },
        )
    }

    private fun linePrompt(message: String, suffix: String = ""): String =
        "${Theme.accent(glyphs.active)}  ${Theme.bold(message)}$suffix ${Theme.accent(glyphs.pointer)} "

    private fun textByLine(
        message: String,
        default: String?,
        required: Boolean,
        validate: ((String) -> String?)?,
    ): String {
        while (true) {
            val suffix = default?.takeIf { it.isNotEmpty() }?.let { Theme.muted(" ($it)") }.orEmpty()
            val value = ask(linePrompt(message, suffix)).ifEmpty { default.orEmpty() }
            if (value.isEmpty()) {
                if (!required) return ""
                print(listOf("${Theme.warning(glyphs.error)}  ${Theme.warning("This field is required.")}"))
                continue
            }
            val error = validate?.invoke(value)
            if (error == null) {
                print(listOf(Theme.bar(glyphs.bar)))
                return value
            }
            print(listOf("${Theme.warning(glyphs.error)}  ${Theme.warning(error)}"))
        }
    }

    private fun confirmByLine(message: String, default: Boolean): Boolean {
        val hint = Theme.muted(if (default) " (Y/n)" else " (y/N)")
        while (true) {
            when (ask(linePrompt(message, hint)).lowercase()) {
                "" -> return default.also { print(listOf(Theme.bar(glyphs.bar))) }
                "y", "yes" -> return true.also { print(listOf(Theme.bar(glyphs.bar))) }
                "n", "no" -> return false.also { print(listOf(Theme.bar(glyphs.bar))) }
                else -> print(listOf("${Theme.warning(glyphs.error)}  ${Theme.warning("Enter y or n.")}"))
            }
        }
    }

    private fun numbered(choices: List<Choice<*>>, marks: (Int) -> String) {
        var group: String? = null
        val lines = mutableListOf<String>()
        choices.forEachIndexed { index, choice ->
            if (choice.group != null && choice.group != group) {
                group = choice.group
                lines += blocks.body(Theme.brand(Theme.bold(choice.group)))
            }
            val number = Theme.accent("${index + 1}".padStart(2))
            lines += blocks.body("$number ${marks(index)}${choice.label}${choice.hint?.let { "  " + Theme.muted(it) }.orEmpty()}")
            choice.description?.let { lines += blocks.body("     ${Theme.muted(it)}") }
        }
        print(lines)
    }

    private fun <T> selectByLine(message: String, choices: List<Choice<T>>, initialIndex: Int): T {
        print(listOf(blocks.header(message)))
        numbered(choices) { "" }
        while (true) {
            val input = ask(linePrompt("Number", Theme.muted(" (${initialIndex + 1})")))
            val index = if (input.isEmpty()) initialIndex else input.toIntOrNull()?.minus(1)
            if (index != null && index in choices.indices) {
                print(listOf(Theme.bar(glyphs.bar)))
                return choices[index].value
            }
            print(listOf("${Theme.warning(glyphs.error)}  ${Theme.warning("Enter a number from 1 to ${choices.size}.")}"))
        }
    }

    private fun <T> multiSelectByLine(message: String, choices: List<Choice<T>>, initial: Set<T>): Set<T> {
        print(listOf(blocks.header(message)))
        numbered(choices) { index -> if (choices[index].value in initial) "${glyphs.checked} " else "${glyphs.unchecked} " }
        while (true) {
            val input = ask(
                linePrompt(
                    "Numbers",
                    Theme.muted(" (comma-separated, 'a' all, 'n' none, enter keeps the ticked ones)"),
                ),
            )
            when {
                input.isEmpty() -> return initial.also { print(listOf(Theme.bar(glyphs.bar))) }
                input.equals("a", true) || input.equals("all", true) ->
                    return choices.map { it.value }.toSet().also { print(listOf(Theme.bar(glyphs.bar))) }
                input.equals("n", true) || input.equals("none", true) ->
                    return emptySet<T>().also { print(listOf(Theme.bar(glyphs.bar))) }
                else -> {
                    val indexes = input.split(',', ' ').filter { it.isNotBlank() }.map { it.trim().toIntOrNull()?.minus(1) }
                    if (indexes.isNotEmpty() && indexes.all { it != null && it in choices.indices }) {
                        print(listOf(Theme.bar(glyphs.bar)))
                        return indexes.filterNotNull().map { choices[it].value }.toSet()
                    }
                    print(listOf("${Theme.warning(glyphs.error)}  ${Theme.warning("Enter numbers from the list, 'a' or 'n'.")}"))
                }
            }
        }
    }

    // endregion
}
