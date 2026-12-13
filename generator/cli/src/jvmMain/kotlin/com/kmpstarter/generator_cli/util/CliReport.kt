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

import com.kmpstarter.generator_domain.WiringHint

/** Shared output for the results of include, exclude, init and upgrade. */
object CliReport {

    fun warnings(echo: (String) -> Unit, warnings: List<String>) {
        if (warnings.isEmpty()) return
        echo("")
        warnings.forEach { echo("  ! $it") }
    }

    /** The template code that wires the new modules into the app, for the user to copy. */
    fun wiring(echo: (String) -> Unit, hints: List<WiringHint>) {
        if (hints.isEmpty()) return
        echo("")
        echo("Wire it into your app. The template does it like this:")
        hints.groupBy { it.file }.forEach { (file, fileHints) ->
            echo("")
            if (fileHints.any { it.wholeFile }) {
                echo("  $file: copy this whole file from the template.")
                return@forEach
            }
            echo("  $file")
            fileHints.forEach { hint ->
                hint.code.lines().forEach { line -> echo("    $line") }
            }
        }
    }
}
