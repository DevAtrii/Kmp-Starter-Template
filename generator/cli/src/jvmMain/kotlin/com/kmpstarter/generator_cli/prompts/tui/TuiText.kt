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

private const val ESC = '\u001B'
private const val BEL = '\u0007'

/** Index just past the escape sequence that starts at [start], or [start] if none starts there. */
private fun String.escapeEnd(start: Int): Int {
    if (this[start] != ESC || start + 1 >= length) return start
    return when (this[start + 1]) {
        // CSI: ESC [ params final-byte
        '[' -> {
            var i = start + 2
            while (i < length && this[i].code !in 0x40..0x7E) i++
            (i + 1).coerceAtMost(length)
        }
        // OSC (hyperlinks): ESC ] ... BEL | ESC \
        ']' -> {
            var i = start + 2
            while (i < length) {
                if (this[i] == BEL) return i + 1
                if (this[i] == ESC && i + 1 < length && this[i + 1] == '\\') return i + 2
                i++
            }
            length
        }
        else -> start + 2
    }
}

/** Text without ANSI escape sequences. */
internal fun String.stripAnsi(): String = buildString {
    var i = 0
    val source = this@stripAnsi
    while (i < source.length) {
        val end = source.escapeEnd(i)
        if (end > i) {
            i = end
        } else {
            append(source[i])
            i++
        }
    }
}

/** Number of terminal cells the text takes, ignoring ANSI escape sequences. */
internal fun String.visibleWidth(): Int {
    val plain = stripAnsi()
    return plain.codePointCount(0, plain.length)
}

/**
 * Cuts the text to [width] visible cells, ending it with [ellipsis] when it was cut. Escape
 * sequences are kept, and styles are reset after a cut so they do not leak into the next line.
 */
internal fun String.fit(width: Int, ellipsis: String = "…"): String {
    if (width <= 0) return ""
    if (visibleWidth() <= width) return this
    val limit = (width - ellipsis.length).coerceAtLeast(0)
    val out = StringBuilder()
    var visible = 0
    var i = 0
    while (i < length && visible < limit) {
        val end = escapeEnd(i)
        if (end > i) {
            out.append(this, i, end)
            i = end
            continue
        }
        val step = Character.charCount(codePointAt(i))
        out.append(this, i, i + step)
        i += step
        visible++
    }
    return out.append("$ESC[0m").append(ellipsis).toString()
}

/** Word-wraps plain text to [width] cells. Words longer than a line are cut. */
internal fun wrap(text: String, width: Int): List<String> {
    if (width <= 0) return listOf(text)
    val lines = mutableListOf<String>()
    text.lines().forEach { paragraph ->
        var line = StringBuilder()
        paragraph.split(' ').filter { it.isNotEmpty() }.forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (candidate.length <= width) {
                line = StringBuilder(candidate)
            } else {
                if (line.isNotEmpty()) lines += line.toString()
                line = StringBuilder(if (word.length > width) word.take(width) else word)
            }
        }
        lines += line.toString()
    }
    return lines
}

/**
 * Rows to show from a list of [total] rows when only [capacity] fit, keeping [focus] visible and
 * roughly centred.
 */
internal fun visibleWindow(total: Int, focus: Int, capacity: Int): IntRange {
    if (total <= capacity) return 0 until total
    val size = capacity.coerceAtLeast(3).coerceAtMost(total)
    val start = (focus - size / 2).coerceIn(0, total - size)
    return start until start + size
}
