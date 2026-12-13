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

package com.kmpstarter.generator_data.interfaces

class SourceCode(
    val version: String,
    val content: ByteArray,
) {
    override fun toString(): String {
        return "SourceCode[version=$version, contentSize=${content.size}]"
    }
}

interface StarterProjectSourceCodeProvider {
    companion object {
        // 0.7.0 is the first template with starter:module markers. Older templates leave imports of
        // deselected modules behind, so projects made from them without every module do not compile.
        const val MIN_VERSION = "0.7.0"
        const val MAX_VERSION = "0.7.0"
    }

    suspend fun getSourceCode(version: String? = null): Result<SourceCode>

    /**
     * Whether this CLI's [MAX_VERSION] covers the newest published starter source.
     * Default: assume latest is supported (local zip / unknown providers).
     */
    suspend fun getSourceVersionSupport(): Result<SourceVersionSupport> = Result.success(
        SourceVersionSupport(
            newestAvailable = MAX_VERSION,
            maxSupported = MAX_VERSION,
            cliSupportsLatest = true,
        ),
    )
}