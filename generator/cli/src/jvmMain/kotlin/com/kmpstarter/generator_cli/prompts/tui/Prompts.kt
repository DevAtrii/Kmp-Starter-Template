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

import com.github.ajalt.mordant.input.KeyboardEvent

/** What a key press does to a prompt: change its state, or answer it. */
internal sealed interface KeyResult<out S, out R> {
    data class Update<S>(val state: S) : KeyResult<S, Nothing>
    data class Submit<R>(val value: R) : KeyResult<Nothing, R>
}

/** Space the prompt may draw in. */
internal data class Layout(val width: Int, val height: Int)

/**
 * A prompt as a pure state machine, so it can be tested without a terminal. [Tui] draws [render]
 * after every key, and prints [done] or [cancelled] once the prompt ends.
 */
internal interface Prompt<S, R> {
    val initial: S
    fun render(state: S, layout: Layout): List<String>
    fun onKey(state: S, key: KeyboardEvent): KeyResult<S, R>
    fun done(value: R, layout: Layout): List<String>
    fun cancelled(state: S): List<String>
}

/** One option of a select or multi-select. */
internal data class Choice<T>(
    val value: T,
    val label: String,
    /** Short text after the label, e.g. `recommended`. */
    val hint: String? = null,
    /** Longer text shown below the list while this option is focused. */
    val description: String? = null,
    /** Options with the same group are listed under one heading. */
    val group: String? = null,
) {
    /** The label with its group, for summaries: `Analytics Firebase`, or `Database` alone. */
    val fullLabel: String
        get() = when {
            group == null || group == label -> label
            else -> "$group $label"
        }
}

private fun <S> update(state: S): KeyResult<S, Nothing> = KeyResult.Update(state)

private fun <R> submit(value: R): KeyResult<Nothing, R> = KeyResult.Submit(value)

private val KeyboardEvent.isPrintable: Boolean
    get() = !ctrl && !alt && key.length == 1 && key[0].code >= 32 && key[0].code != 127

private fun KeyboardEvent.isKey(name: String) = key == name && !ctrl && !alt

private fun KeyboardEvent.isCtrl(letter: String) = ctrl && key == letter

// region Text

internal data class TextState(
    val value: String = "",
    val cursor: Int = 0,
    val error: String? = null,
)

internal class TextPrompt(
    private val message: String,
    private val default: String? = null,
    private val required: Boolean = true,
    private val validate: ((String) -> String?)? = null,
    private val blocks: Blocks,
) : Prompt<TextState, String> {

    override val initial = TextState()

    override fun onKey(state: TextState, key: KeyboardEvent): KeyResult<TextState, String> {
        val value = state.value
        val cursor = state.cursor
        val edited = state.copy(error = null)
        return when {
            key.isKey("Enter") -> submitValue(state)
            key.isKey("Tab") && value.isEmpty() && !default.isNullOrEmpty() ->
                update(TextState(default, default.length))
            key.isKey("Backspace") -> if (cursor == 0) {
                update(edited)
            } else {
                update(TextState(value.removeRange(cursor - 1, cursor), cursor - 1))
            }
            key.isKey("Delete") -> if (cursor >= value.length) {
                update(edited)
            } else {
                update(TextState(value.removeRange(cursor, cursor + 1), cursor))
            }
            key.isKey("ArrowLeft") -> update(edited.copy(cursor = (cursor - 1).coerceAtLeast(0)))
            key.isKey("ArrowRight") -> update(edited.copy(cursor = (cursor + 1).coerceAtMost(value.length)))
            key.isKey("Home") || key.isCtrl("a") -> update(edited.copy(cursor = 0))
            key.isKey("End") || key.isCtrl("e") -> update(edited.copy(cursor = value.length))
            key.isCtrl("u") -> update(TextState())
            key.isCtrl("w") -> {
                val start = value.substring(0, cursor).trimEnd().lastIndexOf(' ') + 1
                update(TextState(value.removeRange(start, cursor), start))
            }
            key.isPrintable -> update(
                TextState(value.substring(0, cursor) + key.key + value.substring(cursor), cursor + 1),
            )
            else -> update(state)
        }
    }

    private fun submitValue(state: TextState): KeyResult<TextState, String> {
        val resolved = state.value.trim().ifEmpty { default.orEmpty() }
        if (resolved.isEmpty()) {
            return if (required) update(state.copy(error = "This field is required.")) else submit("")
        }
        val error = validate?.invoke(resolved)
        return if (error != null) update(state.copy(error = error)) else submit(resolved)
    }

    override fun render(state: TextState, layout: Layout): List<String> {
        val tone = if (state.error != null) Tone.ERROR else Tone.ACTIVE
        val input = when {
            state.value.isEmpty() && !default.isNullOrEmpty() ->
                Theme.inverse(default.take(1)) + Theme.muted(default.drop(1))
            else -> {
                val before = state.value.substring(0, state.cursor)
                val at = state.value.getOrNull(state.cursor)?.toString() ?: " "
                val after = if (state.cursor < state.value.length) state.value.substring(state.cursor + 1) else ""
                before + Theme.inverse(at) + after
            }
        }
        val hint = when {
            state.error != null -> state.error
            state.value.isEmpty() && !default.isNullOrEmpty() -> "enter to accept · tab to edit · type to replace"
            else -> "enter to confirm"
        }
        return listOf(
            blocks.header(message, tone = tone),
            blocks.body(input, tone),
            blocks.footer(hint, tone),
        )
    }

    override fun done(value: String, layout: Layout): List<String> =
        blocks.done(message, listOf(value.ifEmpty { "(none)" }), layout.width)

    override fun cancelled(state: TextState): List<String> = blocks.cancelled(message)
}

// endregion

// region Confirm

internal class ConfirmPrompt(
    private val message: String,
    private val default: Boolean,
    private val blocks: Blocks,
) : Prompt<Boolean, Boolean> {

    override val initial = default

    override fun onKey(state: Boolean, key: KeyboardEvent): KeyResult<Boolean, Boolean> = when {
        key.isKey("Enter") || key.isKey(" ") -> submit(state)
        key.key.equals("y", ignoreCase = true) && !key.ctrl -> submit(true)
        key.key.equals("n", ignoreCase = true) && !key.ctrl -> submit(false)
        key.key in setOf("ArrowLeft", "ArrowRight", "ArrowUp", "ArrowDown", "Tab", "h", "l") -> update(!state)
        else -> update(state)
    }

    override fun render(state: Boolean, layout: Layout): List<String> {
        val g = blocks.g
        fun option(label: String, on: Boolean) =
            if (on) "${Theme.accent(g.radioOn)} ${Theme.bold(label)}" else "${Theme.muted(g.radioOff)} ${Theme.muted(label)}"
        return listOf(
            blocks.header(message),
            blocks.body("${option("Yes", state)}${Theme.muted("  /  ")}${option("No", !state)}"),
            blocks.footer("←/→ switch · y/n · enter confirm"),
        )
    }

    override fun done(value: Boolean, layout: Layout): List<String> =
        blocks.done(message, listOf(if (value) "Yes" else "No"), layout.width)

    override fun cancelled(state: Boolean): List<String> = blocks.cancelled(message)
}

// endregion

// region Select

internal data class SelectState(val cursor: Int = 0, val filter: String = "")

/** A single choice. With [filterable], typing narrows the list. */
internal class SelectPrompt<T>(
    private val message: String,
    private val choices: List<Choice<T>>,
    initialIndex: Int = 0,
    private val filterable: Boolean = false,
    private val blocks: Blocks,
) : Prompt<SelectState, T> {

    init {
        require(choices.isNotEmpty()) { "A select needs at least one choice." }
    }

    override val initial = SelectState(cursor = initialIndex.coerceIn(choices.indices))

    fun visibleChoices(state: SelectState): List<Choice<T>> {
        if (state.filter.isEmpty()) return choices
        val needle = state.filter.lowercase()
        return choices.filter { choice ->
            listOfNotNull(choice.label, choice.group, choice.hint, choice.description)
                .any { it.lowercase().contains(needle) }
        }
    }

    override fun onKey(state: SelectState, key: KeyboardEvent): KeyResult<SelectState, T> {
        val visible = visibleChoices(state)
        val count = visible.size
        fun move(to: Int) = update(state.copy(cursor = if (count == 0) 0 else Math.floorMod(to, count)))
        return when {
            key.isKey("Enter") -> if (count == 0) update(state) else submit(visible[state.cursor.coerceIn(0, count - 1)].value)
            key.isKey("ArrowUp") || key.isCtrl("p") || (!filterable && key.isKey("k")) -> move(state.cursor - 1)
            key.isKey("ArrowDown") || key.isCtrl("n") || (!filterable && key.isKey("j")) -> move(state.cursor + 1)
            key.isKey("Home") -> update(state.copy(cursor = 0))
            key.isKey("End") -> update(state.copy(cursor = (count - 1).coerceAtLeast(0)))
            key.isKey("PageUp") -> update(state.copy(cursor = (state.cursor - PAGE).coerceAtLeast(0)))
            key.isKey("PageDown") -> update(state.copy(cursor = (state.cursor + PAGE).coerceAtMost((count - 1).coerceAtLeast(0))))
            filterable && key.isKey("Backspace") -> update(SelectState(cursor = 0, filter = state.filter.dropLast(1)))
            filterable && key.isKey("Escape") -> update(SelectState(cursor = 0, filter = ""))
            filterable && key.isPrintable -> update(SelectState(cursor = 0, filter = state.filter + key.key))
            !filterable && key.key.length == 1 && key.key[0] in '1'..'9' && !key.ctrl -> {
                val index = key.key[0] - '1'
                if (index < count) update(state.copy(cursor = index)) else update(state)
            }
            else -> update(state)
        }
    }

    override fun render(state: SelectState, layout: Layout): List<String> {
        val g = blocks.g
        val visible = visibleChoices(state)
        val cursor = state.cursor.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
        val focused = visible.getOrNull(cursor)

        val rows = mutableListOf<Pair<String, Boolean>>() // line, is the focused row
        var group: String? = null
        visible.forEachIndexed { index, choice ->
            if (choice.group != null && choice.group != group) {
                group = choice.group
                rows += Theme.brand(Theme.bold(choice.group)) to false
            }
            val isFocused = index == cursor
            val pointer = if (isFocused) Theme.accent(g.pointer) else " "
            val radio = if (isFocused) Theme.accent(g.radioOn) else Theme.muted(g.radioOff)
            val label = if (isFocused) Theme.bold(choice.label) else choice.label
            val hint = choice.hint?.let { "  " + Theme.muted(it) }.orEmpty()
            rows += "$pointer $radio $label$hint" to isFocused
        }

        val description = focused?.description?.let { wrap(it, layout.width - 6).take(3) }.orEmpty()
        val chrome = 1 + (if (filterable) 1 else 0) + 1 + description.size + 1 + 2 + 1
        val capacity = (layout.height - chrome).coerceAtLeast(3)
        val focusRow = rows.indexOfFirst { it.second }.coerceAtLeast(0)
        val window = visibleWindow(rows.size, focusRow, capacity)

        return buildList {
            add(blocks.header(message, hint = if (filterable && state.filter.isEmpty()) "type to filter" else null))
            if (filterable && state.filter.isNotEmpty()) {
                add(blocks.body("${Theme.accent("/")} ${state.filter}${Theme.inverse(" ")}  ${Theme.muted("${visible.size} match" + if (visible.size == 1) "" else "es")}"))
            }
            if (visible.isEmpty()) add(blocks.body(Theme.muted("No matches. Backspace to edit the filter.")))
            if (window.first > 0) add(blocks.body(Theme.muted("${g.up} ${window.first} more")))
            window.forEach { add(blocks.body(rows[it].first)) }
            if (window.last < rows.size - 1) add(blocks.body(Theme.muted("${g.down} ${rows.size - 1 - window.last} more")))
            if (description.isNotEmpty()) {
                add(blocks.body())
                description.forEach { add(blocks.body(Theme.muted(it))) }
            }
            val keys = buildString {
                append("${g.up}${g.down} move ${g.dot} enter select")
                if (filterable) append(" ${g.dot} type to filter ${g.dot} esc clear")
            }
            add(blocks.footer(keys))
        }
    }

    override fun done(value: T, layout: Layout): List<String> {
        val choice = choices.first { it.value == value }
        return blocks.done(message, listOf(choice.fullLabel), layout.width)
    }

    override fun cancelled(state: SelectState): List<String> = blocks.cancelled(message)

    private companion object {
        const val PAGE = 5
    }
}

// endregion

// region Multi-select

internal data class MultiState<T>(
    /** Focused row: an index into the choices, or the choices' size for the Continue button. */
    val cursor: Int = 0,
    /** Values the user picked. Values pulled in by them are reported by `autoSelected`. */
    val selected: Set<T> = emptySet(),
    /** One-off message, e.g. why an option cannot be unticked. Cleared on the next key. */
    val flash: String? = null,
)

/**
 * A checklist that only ends on its Continue button. Space and Enter both tick the focused option,
 * so picking one option never ends the prompt by accident.
 */
internal class MultiSelectPrompt<T>(
    private val message: String,
    private val choices: List<Choice<T>>,
    initialSelected: Set<T> = emptySet(),
    /** Options added because a picked option needs them, mapped to the reason, e.g. `needed by X`. */
    private val autoSelected: (Set<T>) -> Map<T, String> = { emptyMap() },
    /** Muted line under the title, e.g. which modules are always included. */
    private val note: String? = null,
    /** Text of the Continue button, given how many options end up included. */
    private val continueLabel: (Int) -> String = { "Continue" },
    private val blocks: Blocks,
) : Prompt<MultiState<T>, Set<T>> {

    override val initial = MultiState(selected = initialSelected.filterTo(linkedSetOf()) { value -> choices.any { it.value == value } })

    private val continueIndex get() = choices.size

    fun includedCount(state: MultiState<T>): Int = (state.selected + autoSelected(state.selected).keys).size

    override fun onKey(state: MultiState<T>, key: KeyboardEvent): KeyResult<MultiState<T>, Set<T>> {
        val cleared = state.copy(flash = null)
        val rows = choices.size + 1
        fun move(to: Int) = update(cleared.copy(cursor = Math.floorMod(to, rows)))
        val onContinue = state.cursor == continueIndex
        return when {
            (key.isKey("Enter") || key.isKey(" ")) && onContinue -> submit(state.selected)
            key.isKey("Enter") || key.isKey(" ") -> toggle(cleared)
            key.isKey("ArrowUp") || key.isKey("k") || key.isCtrl("p") -> move(state.cursor - 1)
            key.isKey("ArrowDown") || key.isKey("j") || key.isCtrl("n") -> move(state.cursor + 1)
            key.key == "Tab" && key.shift -> update(cleared.copy(cursor = 0))
            key.isKey("Tab") || key.isKey("ArrowRight") || key.isKey("End") -> update(cleared.copy(cursor = continueIndex))
            key.isKey("Home") -> update(cleared.copy(cursor = 0))
            key.isKey("PageUp") -> update(cleared.copy(cursor = (state.cursor - PAGE).coerceAtLeast(0)))
            key.isKey("PageDown") -> update(cleared.copy(cursor = (state.cursor + PAGE).coerceAtMost(continueIndex)))
            key.isKey("a") -> {
                val all = choices.map { it.value }.toSet()
                update(cleared.copy(selected = if (state.selected.containsAll(all)) emptySet() else all))
            }
            key.isKey("n") -> update(cleared.copy(selected = emptySet()))
            key.isKey("i") -> update(
                cleared.copy(selected = choices.map { it.value }.filterTo(linkedSetOf()) { it !in state.selected }),
            )
            else -> update(cleared)
        }
    }

    private fun toggle(state: MultiState<T>): KeyResult<MultiState<T>, Set<T>> {
        val choice = choices[state.cursor]
        if (choice.value in state.selected) {
            return update(state.copy(selected = state.selected - choice.value))
        }
        val reason = autoSelected(state.selected)[choice.value]
        if (reason != null) {
            return update(state.copy(flash = "${choice.fullLabel} is included because it is $reason. Untick that first."))
        }
        return update(state.copy(selected = state.selected + choice.value))
    }

    override fun render(state: MultiState<T>, layout: Layout): List<String> {
        val g = blocks.g
        val auto = autoSelected(state.selected)
        val included = includedCount(state)

        val rows = mutableListOf<Pair<String, Boolean>>()
        var group: String? = null
        choices.forEachIndexed { index, choice ->
            if (choice.group != null && choice.group != group) {
                group = choice.group
                rows += Theme.brand(Theme.bold(choice.group)) to false
            }
            val isFocused = index == state.cursor
            val picked = choice.value in state.selected
            val reason = auto[choice.value]?.takeIf { !picked }
            val pointer = if (isFocused) Theme.accent(g.pointer) else " "
            val box = when {
                picked -> Theme.accent(g.checked)
                reason != null -> Theme.brand(g.checked)
                else -> Theme.muted(g.unchecked)
            }
            val label = when {
                isFocused -> Theme.bold(choice.label)
                picked || reason != null -> choice.label
                else -> Theme.muted(choice.label)
            }
            val tag = reason?.let { "  " + Theme.brand("auto") + Theme.muted(" ${g.dot} $it") }.orEmpty()
            rows += "$pointer $box $label$tag" to isFocused
        }

        val onContinue = state.cursor == continueIndex
        val button = if (onContinue) {
            "${Theme.accent(g.pointer)} ${Theme.pill(" ${continueLabel(included)} ${g.arrow} ")}  ${Theme.muted("enter to confirm")}"
        } else {
            "  ${Theme.accent("${continueLabel(included)} ${g.arrow}")}  ${Theme.muted("tab")}"
        }

        val noteLines = note?.let { wrap(it, layout.width - 6).take(2) }.orEmpty()
        val detail = when {
            state.flash != null -> wrap(state.flash, layout.width - 6).take(3).map { Theme.warning(it) }
            onContinue -> emptyList()
            else -> choices[state.cursor].description?.let { wrap(it, layout.width - 6).take(3) }
                .orEmpty().map { Theme.muted(it) }
        }

        // header, note + spacer, spacer, button, spacer, detail, footer, scroll hints, margin
        val chrome = 1 + (if (noteLines.isEmpty()) 0 else noteLines.size + 1) + 3 + detail.size + 1 + 2 + 1
        val capacity = (layout.height - chrome).coerceAtLeast(3)
        val focusRow = if (onContinue) rows.size - 1 else rows.indexOfFirst { it.second }.coerceAtLeast(0)
        val window = visibleWindow(rows.size, focusRow, capacity)

        return buildList {
            add(blocks.header(message, hint = "$included of ${choices.size} selected"))
            if (noteLines.isNotEmpty()) {
                noteLines.forEach { add(blocks.body(Theme.muted(it))) }
                add(blocks.body())
            }
            if (window.first > 0) add(blocks.body(Theme.muted("${g.up} ${window.first} more")))
            window.forEach { add(blocks.body(rows[it].first)) }
            if (window.last < rows.size - 1) add(blocks.body(Theme.muted("${g.down} ${rows.size - 1 - window.last} more")))
            add(blocks.body())
            add(blocks.body(button))
            if (detail.isNotEmpty()) {
                add(blocks.body())
                detail.forEach { add(blocks.body(it)) }
            }
            val keys = listOf("space/enter toggle", "tab continue", "a all", "n none", "i invert", "${g.up}${g.down} move")
            add(blocks.footer(blocks.hints(keys, layout.width)))
        }
    }

    override fun done(value: Set<T>, layout: Layout): List<String> {
        val picked = choices.filter { it.value in value }.map { it.fullLabel }
        val auto = autoSelected(value)
        val added = choices.filter { it.value in auto && it.value !in value }.map { it.fullLabel }
        val answer = buildList {
            add(if (picked.isEmpty()) "None" else picked.joinToString(", "))
            if (added.isNotEmpty()) add("+ ${added.joinToString(", ")} (needed by your picks)")
        }
        return blocks.done(message, answer, layout.width)
    }

    override fun cancelled(state: MultiState<T>): List<String> = blocks.cancelled(message)

    private companion object {
        const val PAGE = 5
    }
}

// endregion
