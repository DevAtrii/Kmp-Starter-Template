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

package com.kmpstarter.generator_cli.util

import com.github.ajalt.mordant.animation.Animation
import com.github.ajalt.mordant.animation.textAnimation
import com.kmpstarter.generator_cli.prompts.tui.Theme
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_cli.prompts.tui.fit
import com.kmpstarter.generator_domain.GenerateProgress
import com.kmpstarter.generator_domain.GenerateStep
import java.util.Locale
import kotlin.concurrent.thread

/** Generation progress that can be closed with a final result. */
interface CliProgress : GenerateProgress {
    fun finish(success: Boolean)
}

/**
 * A live checklist of generation steps: finished steps get a tick, the running one a spinner. On a
 * terminal that cannot redraw, each step is printed once it finishes.
 */
class TerminalProgress(
    private val title: String = "Generating",
    private val doneTitle: String = "Done",
) : CliProgress {

    private class Step(val message: String, val startedAt: Long) {
        var endedAt: Long? = null
    }

    private val lock = Any()
    private val steps = mutableListOf<Step>()
    private val startedAt = System.nanoTime()
    private val animated = Tui.animated
    private var frame: Animation<List<String>>? = null
    private var ticker: Thread? = null
    private var spin = 0
    private var finished = false
    private var headerPrinted = false

    override suspend fun onStep(step: GenerateStep) = step(step.message)

    /** Marks the running step done and starts [message]. */
    fun step(message: String) {
        synchronized(lock) {
            if (finished) return
            val now = System.nanoTime()
            steps.lastOrNull()?.let { current ->
                current.endedAt = now
                if (!animated) printStatic(current, ok = true)
            }
            steps += Step(message, now)
            if (animated) {
                startTicker()
                redraw()
            } else if (!headerPrinted) {
                headerPrinted = true
                Tui.print(listOf(Tui.blocks.header(title)))
            }
        }
    }

    override fun finish(success: Boolean) {
        synchronized(lock) {
            if (finished) return
            finished = true
            val now = System.nanoTime()
            steps.lastOrNull()?.takeIf { it.endedAt == null }?.endedAt = now
            frame?.clear()
            frame = null
        }
        ticker?.interrupt()
        ticker?.join(200)

        val g = Tui.glyphs
        val elapsed = seconds(startedAt, System.nanoTime())
        if (success) {
            if (!animated) steps.lastOrNull()?.let { printStatic(it, ok = true) }
            Tui.print(
                listOf(
                    "${Theme.success(g.done)}  $doneTitle  ${Theme.muted(summary(elapsed))}",
                    Theme.bar(g.bar),
                ),
            )
        } else {
            val lines = buildList {
                add("${Theme.danger(g.cancel)}  ${Theme.danger("$title failed")}  ${Theme.muted(elapsed)}")
                steps.forEachIndexed { index, step ->
                    val failed = index == steps.lastIndex
                    val mark = if (failed) Theme.danger(g.cross) else Theme.success(g.tick)
                    val text = if (failed) Theme.danger(step.message) else Theme.muted(step.message)
                    add("${Theme.bar(g.bar)}  $mark $text")
                }
                add(Theme.bar(g.bar))
            }
            Tui.print(lines)
        }
    }

    private fun startTicker() {
        if (ticker != null) return
        ticker = thread(isDaemon = true, name = "starter-progress") {
            try {
                while (true) {
                    Thread.sleep(SPIN_INTERVAL_MS)
                    synchronized(lock) {
                        if (finished) return@thread
                        spin++
                        redraw()
                    }
                }
            } catch (_: InterruptedException) {
                // finished
            }
        }
    }

    /** Draws the checklist. Call with [lock] held. */
    private fun redraw() {
        val g = Tui.glyphs
        val width = Tui.layout().width - 1
        val now = System.nanoTime()
        val lines = buildList {
            add("${Theme.accent(g.active)}  ${Theme.bold(title)}  ${Theme.muted(seconds(startedAt, now))}")
            steps.forEach { step ->
                val ended = step.endedAt
                if (ended != null) {
                    add("${Theme.bar(g.bar)}  ${Theme.success(g.tick)} ${Theme.muted(step.message)}  ${Theme.muted(seconds(step.startedAt, ended))}")
                } else {
                    val spinner = Theme.accent(g.spinner[spin % g.spinner.size])
                    add("${Theme.accent(g.bar)}  $spinner ${step.message}${Theme.muted(g.ellipsis)}")
                }
            }
        }.map { it.fit(width, g.ellipsis) }
        val animation = frame ?: Tui.terminal.textAnimation<List<String>> { it.joinToString("\n") }.also { frame = it }
        animation.update(lines)
    }

    private fun summary(elapsed: String): String {
        val g = Tui.glyphs
        return if (steps.size > 1) "${g.dot} ${steps.size} steps ${g.dot} $elapsed" else "${g.dot} $elapsed"
    }

    private fun printStatic(step: Step, ok: Boolean) {
        val g = Tui.glyphs
        val mark = if (ok) Theme.success(g.tick) else Theme.danger(g.cross)
        val time = step.endedAt?.let { Theme.muted("  " + seconds(step.startedAt, it)) }.orEmpty()
        Tui.print(listOf("${Theme.bar(g.bar)}  $mark ${step.message}$time"))
    }

    private fun seconds(from: Long, to: Long): String =
        String.format(Locale.ROOT, "%.1fs", (to - from) / 1_000_000_000.0)

    private companion object {
        const val SPIN_INTERVAL_MS = 80L
    }
}
