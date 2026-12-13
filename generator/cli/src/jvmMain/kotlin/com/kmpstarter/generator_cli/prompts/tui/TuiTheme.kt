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

import com.github.ajalt.mordant.rendering.TextColors
import com.github.ajalt.mordant.rendering.TextStyle
import com.github.ajalt.mordant.rendering.TextStyles

/**
 * Symbols for the prompt gutter and controls. Consoles that cannot draw box-drawing characters get
 * ASCII stand-ins.
 */
internal class Glyphs(val unicode: Boolean) {
    val active = if (unicode) "◆" else "*"
    val done = if (unicode) "◇" else "o"
    val error = if (unicode) "▲" else "!"
    val cancel = if (unicode) "■" else "x"
    val bar = if (unicode) "│" else "|"
    val barStart = if (unicode) "┌" else "+"
    val barEnd = if (unicode) "└" else "+"
    val barTee = if (unicode) "├" else "+"
    val line = if (unicode) "─" else "-"
    val cornerTopRight = if (unicode) "╮" else "+"
    val cornerBottomRight = if (unicode) "╯" else "+"
    val pointer = if (unicode) "❯" else ">"
    val checked = if (unicode) "◼" else "[x]"
    val unchecked = if (unicode) "◻" else "[ ]"
    val radioOn = if (unicode) "●" else "(*)"
    val radioOff = if (unicode) "○" else "( )"
    val info = if (unicode) "●" else "i"
    val tick = if (unicode) "✔" else "+"
    val cross = if (unicode) "✖" else "x"
    val ellipsis = if (unicode) "…" else "..."
    val up = if (unicode) "↑" else "^"
    val down = if (unicode) "↓" else "v"
    val arrow = if (unicode) "→" else "->"
    val dot = if (unicode) "·" else "-"
    val spinner: List<String> =
        if (unicode) listOf("⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏") else listOf("|", "/", "-", "\\")

    companion object {
        /** Windows consoles outside Windows Terminal or VS Code often lack these glyphs. */
        fun detect(): Glyphs {
            val os = System.getProperty("os.name").orEmpty().lowercase()
            if (!os.contains("win")) return Glyphs(unicode = true)
            val env = System.getenv()
            val modern = env["WT_SESSION"] != null ||
                env["TERM_PROGRAM"] == "vscode" ||
                env["ConEmuTask"] != null ||
                env["TERM"]?.startsWith("xterm") == true
            return Glyphs(unicode = modern)
        }
    }
}

/** Colors from the KMP Starter brand (docs and web generator). Mordant downsamples them as needed. */
internal object Theme {
    private const val CYAN = "#22C8F5"
    private const val VIOLET = "#A66CF6"

    val accent: TextStyle = TextColors.rgb(CYAN)
    val brand: TextStyle = TextColors.rgb(VIOLET)
    val success: TextStyle = TextColors.rgb("#4ADE80")
    val warning: TextStyle = TextColors.rgb("#FBBF24")
    val danger: TextStyle = TextColors.rgb("#F87171")
    val bar: TextStyle = TextColors.gray
    val muted: TextStyle = TextStyles.dim.style
    val bold: TextStyle = TextStyles.bold.style
    val inverse: TextStyle = TextStyles.inverse.style

    /** Filled pill, e.g. a version badge or a focused button. */
    val pill: TextStyle = (TextColors.black on TextColors.rgb(CYAN)) + TextStyles.bold

    /** [text] in bold, fading from the brand cyan to violet. */
    fun gradient(text: String): String {
        if (text.isEmpty()) return text
        val from = intArrayOf(0x22, 0xC8, 0xF5)
        val to = intArrayOf(0xA6, 0x6C, 0xF6)
        val last = (text.length - 1).coerceAtLeast(1)
        return text.mapIndexed { index, char ->
            if (char == ' ') return@mapIndexed " "
            val t = index.toDouble() / last
            val rgb = IntArray(3) { channel -> (from[channel] + (to[channel] - from[channel]) * t).toInt() }
            val hex = "#%02X%02X%02X".format(rgb[0], rgb[1], rgb[2])
            (TextColors.rgb(hex) + TextStyles.bold)(char.toString())
        }.joinToString("")
    }
}

/** How a prompt block is drawn: in progress, or waiting on the user to fix an invalid answer. */
internal enum class Tone { ACTIVE, ERROR }

/** Builds the gutter lines shared by every prompt and log line. */
internal class Blocks(val g: Glyphs) {

    private fun barStyle(tone: Tone): TextStyle = when (tone) {
        Tone.ACTIVE -> Theme.accent
        Tone.ERROR -> Theme.warning
    }

    fun header(message: String, hint: String? = null, tone: Tone = Tone.ACTIVE): String {
        val symbol = if (tone == Tone.ERROR) Theme.warning(g.error) else Theme.accent(g.active)
        val suffix = hint?.let { "  " + Theme.muted(it) }.orEmpty()
        return "$symbol  ${Theme.bold(message)}$suffix"
    }

    fun body(text: String = "", tone: Tone = Tone.ACTIVE): String =
        if (text.isEmpty()) barStyle(tone)(g.bar) else "${barStyle(tone)(g.bar)}  $text"

    fun footer(text: String, tone: Tone = Tone.ACTIVE): String {
        val styled = if (tone == Tone.ERROR) Theme.warning(text) else Theme.muted(text)
        return "${barStyle(tone)(g.barEnd)}  $styled"
    }

    /** Key hints joined by dots, in priority order, keeping only as many as fit in [width]. */
    fun hints(parts: List<String>, width: Int): String {
        val separator = " ${g.dot} "
        val kept = mutableListOf<String>()
        for (part in parts) {
            val candidate = (kept + part).joinToString(separator)
            if (candidate.length + 3 > width && kept.isNotEmpty()) break
            kept += part
        }
        return kept.joinToString(separator)
    }

    /** A finished prompt: the question, its answer and a spacer for the next block. */
    fun done(message: String, answer: List<String>, width: Int = Int.MAX_VALUE): List<String> = buildList {
        add("${Theme.success(g.done)}  $message")
        answer.flatMap { wrap(it, width - 4) }.forEach { add("${Theme.bar(g.bar)}  ${Theme.muted(it)}") }
        add(Theme.bar(g.bar))
    }

    fun cancelled(message: String): List<String> = listOf(
        "${Theme.danger(g.cancel)}  $message",
        Theme.bar(g.bar),
    )

    /** A log line in the gutter, followed by a spacer. */
    fun log(symbol: String, message: String, details: List<String> = emptyList()): List<String> = buildList {
        val lines = message.lines()
        add("$symbol  ${lines.first()}")
        lines.drop(1).forEach { add("${Theme.bar(g.bar)}  $it") }
        details.forEach { add("${Theme.bar(g.bar)}  $it") }
        add(Theme.bar(g.bar))
    }

    /** Label/value rows with the labels aligned, e.g. a review. */
    fun keyValues(rows: List<Pair<String, String>>): List<String> {
        if (rows.isEmpty()) return emptyList()
        val width = rows.maxOf { it.first.length }
        return rows.map { (label, value) -> "${Theme.muted(label.padEnd(width))}   $value" }
    }

    /** A titled box hanging off the gutter, as in `◇  Title ──╮ … ├──╯`. */
    fun note(title: String, lines: List<String>, maxWidth: Int): List<String> {
        val inner = (lines.maxOfOrNull { it.visibleWidth() } ?: 0)
            .coerceAtLeast(title.length + 2)
            .coerceAtMost((maxWidth - 6).coerceAtLeast(10))
        val bar = Theme.bar
        val topRule = g.line.repeat((inner + 2 - title.length - 1).coerceAtLeast(1))
        return buildList {
            add("${Theme.success(g.done)}  ${Theme.bold(title)} ${bar(topRule + g.cornerTopRight)}")
            add("${bar(g.bar)}${" ".repeat(inner + 4)}${bar(g.bar)}")
            lines.forEach { line ->
                val fitted = line.fit(inner, g.ellipsis)
                val pad = " ".repeat((inner - fitted.visibleWidth()).coerceAtLeast(0))
                add("${bar(g.bar)}  $fitted$pad  ${bar(g.bar)}")
            }
            add("${bar(g.bar)}${" ".repeat(inner + 4)}${bar(g.bar)}")
            add(bar(g.barTee + g.line.repeat(inner + 4) + g.cornerBottomRight))
            add(bar(g.bar))
        }
    }
}
