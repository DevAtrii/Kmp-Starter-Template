package com.kmpstarter.generator_data

import com.kmpstarter.generator_data.impl.zip.StoreZip
import java.io.File
import java.util.concurrent.TimeUnit

/** This repository's own template: its tracked files (with uncommitted edits), minus the docs. */
internal object RealTemplate {
    val repoRoot: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "composeApp").isDirectory }
        ?: error("Could not find the repository root from ${File("").absolutePath}")

    /** The template as a stored zip, the way the web generator gets it. */
    val zip: ByteArray by lazy {
        val process = ProcessBuilder("git", "ls-files", "-z")
            .directory(repoRoot)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.readBytes().decodeToString()
        check(process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0) { "git ls-files failed: $output" }
        val files = output.split('\u0000')
            .filter { it.isNotEmpty() && !it.startsWith("docs/") && !it.startsWith("site/") }
            .map { File(repoRoot, it) }
            .filter { it.isFile }
            .associate { it.relativeTo(repoRoot).invariantSeparatorsPath to it.readBytes() }
        StoreZip.pack(files)
    }
}
