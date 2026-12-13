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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptsTest {

    private val blocks = Blocks(Glyphs(unicode = true))

    private fun key(name: String, shift: Boolean = false) = KeyboardEvent(name, shift = shift)

    /** Feeds [keys] to [prompt]; returns the final state, or the answer if one was given. */
    private fun <S, R> press(prompt: Prompt<S, R>, vararg keys: KeyboardEvent, from: S = prompt.initial): KeyResult<S, R> {
        var state = from
        keys.forEachIndexed { index, key ->
            when (val result = prompt.onKey(state, key)) {
                is KeyResult.Update -> state = result.state
                is KeyResult.Submit -> {
                    assertEquals(keys.lastIndex, index, "The prompt ended before the last key")
                    return result
                }
            }
        }
        return KeyResult.Update(state)
    }

    private val modules = listOf(
        Choice("db", "Database", group = "Database"),
        Choice("purchases-domain", "Domain", group = "Purchases"),
        Choice("purchases-data", "Data", group = "Purchases"),
    )

    private fun multi(initial: Set<String> = emptySet()) = MultiSelectPrompt(
        message = "Optional modules",
        choices = modules,
        initialSelected = initial,
        autoSelected = { picked ->
            if ("purchases-data" in picked && "purchases-domain" !in picked) {
                mapOf("purchases-domain" to "needed by Purchases Data")
            } else {
                emptyMap()
            }
        },
        blocks = blocks,
    )

    @Test
    fun enterOnAnOptionTicksItAndKeepsThePromptOpen() {
        val result = press(multi(), key("Enter"))

        val state = assertIs<KeyResult.Update<MultiState<String>>>(result).state
        assertEquals(setOf("db"), state.selected)
    }

    @Test
    fun pickingSeveralOptionsNeedsTheContinueButton() {
        val result = press(multi(), key(" "), key("ArrowDown"), key("ArrowDown"), key("Enter"), key("Tab"), key("Enter"))

        assertEquals(setOf("db", "purchases-data"), assertIs<KeyResult.Submit<Set<String>>>(result).value)
    }

    @Test
    fun shortcutsSelectAllNoneAndInvert() {
        val prompt = multi()
        val all = assertIs<KeyResult.Update<MultiState<String>>>(press(prompt, key("a"))).state
        assertEquals(modules.map { it.value }.toSet(), all.selected)

        val none = assertIs<KeyResult.Update<MultiState<String>>>(press(prompt, key("a"), from = all)).state
        assertTrue(none.selected.isEmpty())

        val inverted = assertIs<KeyResult.Update<MultiState<String>>>(press(prompt, key(" "), key("i"))).state
        assertEquals(setOf("purchases-domain", "purchases-data"), inverted.selected)
    }

    @Test
    fun anOptionNeededByAPickCannotBeUnticked() {
        val prompt = multi(initial = setOf("purchases-data"))
        val state = assertIs<KeyResult.Update<MultiState<String>>>(press(prompt, key("ArrowDown"), key(" "))).state

        assertEquals(setOf("purchases-data"), state.selected)
        assertNotNull(state.flash)
        assertEquals(2, prompt.includedCount(state))

        val next = assertIs<KeyResult.Update<MultiState<String>>>(press(prompt, key("ArrowDown"), from = state)).state
        assertNull(next.flash)
    }

    @Test
    fun cursorWrapsFromTheTopToContinue() {
        val state = assertIs<KeyResult.Update<MultiState<String>>>(press(multi(), key("ArrowUp"))).state
        assertEquals(modules.size, state.cursor)
    }

    @Test
    fun multiSelectFitsShortTerminals() {
        val choices = (1..30).map { Choice("m$it", "Module $it", description = "Description $it", group = "Group ${it / 5}") }
        val prompt = MultiSelectPrompt("Modules", choices, note = "Always included: a lot", blocks = blocks)
        val layout = Layout(width = 60, height = 20)

        val lines = prompt.render(prompt.initial.copy(cursor = 17), layout)

        assertTrue(lines.size <= layout.height, "rendered ${lines.size} lines for ${layout.height} rows")
        assertTrue(lines.any { "Module 18" in it.stripAnsi() }, "focused option is visible")
        assertTrue(lines.any { "Continue" in it.stripAnsi() }, "the Continue button stays visible")
    }

    @Test
    fun textUsesTheDefaultAndValidates() {
        val prompt = TextPrompt(
            message = "Package",
            default = "com.example.app",
            validate = { if (it.contains('-')) "No dashes." else null },
            blocks = blocks,
        )
        assertEquals("com.example.app", assertIs<KeyResult.Submit<String>>(press(prompt, key("Enter"))).value)

        val invalid = assertIs<KeyResult.Update<TextState>>(press(prompt, key("a"), key("-"), key("b"), key("Enter"))).state
        assertEquals("No dashes.", invalid.error)

        val fixed = press(prompt, key("ArrowLeft"), key("Backspace"), key("Enter"), from = invalid)
        assertEquals("ab", assertIs<KeyResult.Submit<String>>(fixed).value)
    }

    @Test
    fun textTabCopiesTheDefaultForEditing() {
        val prompt = TextPrompt("Name", default = "notes", blocks = blocks)
        val result = press(prompt, key("Tab"), key("2"), key("Enter"))
        assertEquals("notes2", assertIs<KeyResult.Submit<String>>(result).value)
    }

    @Test
    fun requiredTextRejectsBlank() {
        val prompt = TextPrompt("App name", blocks = blocks)
        val state = assertIs<KeyResult.Update<TextState>>(press(prompt, key(" "), key("Enter"))).state
        assertNotNull(state.error)
    }

    @Test
    fun selectFiltersAsYouType() {
        val prompt = SelectPrompt("Module", modules, filterable = true, blocks = blocks)
        assertEquals("purchases-domain", assertIs<KeyResult.Submit<String>>(press(prompt, key("d"), key("o"), key("m"), key("Enter"))).value)
        // "data" also matches "Database", which comes first.
        assertEquals("purchases-data", assertIs<KeyResult.Submit<String>>(press(prompt, key("d"), key("a"), key("t"), key("a"), key("ArrowDown"), key("Enter"))).value)
    }

    @Test
    fun selectMovesAndWraps() {
        val prompt = SelectPrompt("Module", modules, blocks = blocks)
        assertEquals("purchases-data", assertIs<KeyResult.Submit<String>>(press(prompt, key("ArrowUp"), key("Enter"))).value)
        assertEquals("purchases-domain", assertIs<KeyResult.Submit<String>>(press(prompt, key("j"), key("Enter"))).value)
    }

    @Test
    fun confirmAnswersWithLetters() {
        val prompt = ConfirmPrompt("Create?", default = true, blocks = blocks)
        assertEquals(false, assertIs<KeyResult.Submit<Boolean>>(press(prompt, key("n"))).value)
        assertEquals(false, assertIs<KeyResult.Submit<Boolean>>(press(prompt, key("ArrowRight"), key("Enter"))).value)
        assertEquals(true, assertIs<KeyResult.Submit<Boolean>>(press(prompt, key("Enter"))).value)
    }

    @Test
    fun fitCutsVisibleTextButKeepsStyles() {
        val styled = "\u001B[36mabcdefghij\u001B[0m"
        val cut = styled.fit(5)

        assertEquals(5, cut.visibleWidth())
        assertTrue(cut.startsWith("\u001B[36m"))
        assertEquals("abcd…", cut.stripAnsi())
        assertEquals(styled, styled.fit(10))
    }

    @Test
    fun noteBoxLinesShareOneWidth() {
        val lines = blocks.note("Review", blocks.keyValues(listOf("App name" to "MyApp", "Package" to "com.example.myapp")), maxWidth = 80)
        val widths = lines.dropLast(1).map { it.visibleWidth() }.toSet()
        assertEquals(1, widths.size, "box lines: ${lines.map { it.stripAnsi() }}")
    }
}
