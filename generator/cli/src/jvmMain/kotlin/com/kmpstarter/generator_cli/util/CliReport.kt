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

import com.kmpstarter.generator_cli.prompts.tui.Theme
import com.kmpstarter.generator_cli.prompts.tui.Tui
import com.kmpstarter.generator_domain.WiringHint

/** Shared output for the results of include, exclude, init and upgrade. */
object CliReport {

    fun warnings(warnings: List<String>) {
        warnings.forEach { Tui.warn(it) }
    }

    /** The template code that wires the new modules into the app, for the user to copy. */
    fun wiring(hints: List<WiringHint>) {
        if (hints.isEmpty()) return
        val g = Tui.glyphs
        val lines = buildList {
            hints.groupBy { it.file }.forEach { (file, fileHints) ->
                add("")
                add(Theme.accent(file))
                if (fileHints.any { it.wholeFile }) {
                    add(Theme.muted("Copy this whole file from the template."))
                } else {
                    fileHints.forEach { hint -> hint.code.lines().forEach { add("  $it") } }
                }
            }
        }
        Tui.print(
            listOf("${Theme.accent(g.info)}  Wire it into your app. The template does it like this:") +
                lines.map { if (it.isEmpty()) Theme.bar(g.bar) else "${Theme.bar(g.bar)}  $it" } +
                Theme.bar(g.bar),
        )
    }
}
