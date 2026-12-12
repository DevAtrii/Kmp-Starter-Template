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

package com.kmpstarter.generator_data.impl

import com.kmpstarter.generator_data.interfaces.SourceCode
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider

/**
 * Reads starter source from a zip on disk (`--zip`, default `<cwd>/Archive.zip`).
 *
 * A single root folder in the zip is flattened. The version is read from the zip's
 * `gradle/libs.versions.toml` (`starter = "x.y.z"`, else `lib-version-major/minor/patch`); only
 * when the toml has neither is the requested version, then [StarterProjectSourceCodeProvider.MAX_VERSION], used.
 */
class LocalSourceCodeProvider(
    private val fileManager: StarterProjectFileManager,
    private val zipPath: String? = null,
) : StarterProjectSourceCodeProvider {
    override suspend fun getSourceCode(version: String?): Result<SourceCode> = runCatching {
        val path = zipPath ?: (fileManager.getCurrentDir() + "/Archive.zip")
        val arr = fileManager.getFile(path).getOrThrow()
        val normalized = ZipRootNormalizer(fileManager).normalize(
            zipBytes = arr,
            readTexts = listOf(VERSIONS_TOML),
        )
        val zipVersion = normalized.texts[VERSIONS_TOML]?.let(::starterVersionFromToml)

        SourceCode(
            version = zipVersion ?: version ?: StarterProjectSourceCodeProvider.MAX_VERSION,
            content = normalized.content,
        )
    }

    companion object {
        internal const val VERSIONS_TOML = "gradle/libs.versions.toml"

        private val starterVersionRegex = Regex("""(?m)^\s*starter\s*=\s*"([^"]*)"""")

        /** `starter = "x.y.z"` first, then `lib-version-major/minor/patch`; `null` if neither parses. */
        internal fun starterVersionFromToml(toml: String): String? {
            starterVersionRegex.find(toml)
                ?.groupValues?.get(1)
                ?.let(SemanticVersion::parse)
                ?.let { return it.toString() }

            fun part(name: String): Int? =
                Regex("""(?m)^\s*${Regex.escape(name)}\s*=\s*"(\d+)"""").find(toml)
                    ?.groupValues?.get(1)?.toIntOrNull()

            val major = part("lib-version-major") ?: return null
            val minor = part("lib-version-minor") ?: return null
            val patch = part("lib-version-patch") ?: return null
            return SemanticVersion(major, minor, patch).toString()
        }
    }
}
