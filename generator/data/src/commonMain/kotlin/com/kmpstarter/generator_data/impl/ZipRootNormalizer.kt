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

import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_domain.StarterProjectsRepository.Companion.STARTER_FOLDER
import kotlin.random.Random

/**
 * Moves a zip's content to its root when everything sits in one folder, as in GitHub zipballs
 * (`Repo-sha/...`) or a zipped template folder (`starter/...`).
 *
 * The zip is extracted through [fileManager], so the JVM reads deflated zips and the browser reads
 * stored ones. Scratch files go to `<cwd>/.starter/zip_root-<random>` and are always deleted.
 */
class ZipRootNormalizer(
    private val fileManager: StarterProjectFileManager,
) {
    /**
     * [content] is the zip with its files at the root. It is the input zip, unchanged, when it was
     * already flat. [texts] holds the files asked for in [normalize] that exist, by relative path.
     */
    class NormalizedZip(
        val content: ByteArray,
        val texts: Map<String, String>,
    )

    /**
     * Flattens [zipBytes]. Also reads [readTexts] (paths relative to the flattened root) so callers
     * can inspect the content without extracting the zip a second time.
     */
    suspend fun normalize(
        zipBytes: ByteArray,
        readTexts: Collection<String> = emptyList(),
    ): NormalizedZip {
        val scratchDir = "${fileManager.getCurrentDir()}/$STARTER_FOLDER/zip_root-" +
            Random.nextLong().toULong().toString(radix = 16)
        val zipPath = "$scratchDir/source.zip"
        val extractDir = "$scratchDir/extracted"

        try {
            fileManager.writeFile(path = zipPath, content = zipBytes).getOrThrow()
            fileManager.extractZip(path = zipPath, output = extractDir).getOrThrow()
            fileManager.delete(zipPath)

            val contentRoot = resolveContentRoot(extractDir)
            val texts = readTexts.mapNotNull { relative ->
                fileManager.getFile("$contentRoot/$relative").getOrNull()
                    ?.let { relative to it.decodeToString() }
            }.toMap()
            val content = if (contentRoot == extractDir) {
                zipBytes
            } else {
                fileManager.createZip(path = contentRoot).getOrThrow()
            }
            return NormalizedZip(content = content, texts = texts)
        } finally {
            fileManager.delete(scratchDir)
        }
    }

    /**
     * The single top-level folder when the zip has nothing else at its root (macOS `__MACOSX`
     * metadata aside), otherwise [extractDir] itself.
     */
    private suspend fun resolveContentRoot(extractDir: String): String {
        fun relativeName(path: String): String = path.removePrefix(extractDir).trimStart('/', '\\')
        fun isTopLevel(path: String): Boolean {
            val relative = relativeName(path)
            return relative.isNotEmpty() && '/' !in relative && '\\' !in relative
        }

        val topLevelDirs = fileManager.getDirectoriesRecursively(extractDir)
            .filter { isTopLevel(it) && relativeName(it) != MACOS_METADATA_DIR }
        val topLevelFiles = fileManager.getFiles(extractDir)

        return if (topLevelDirs.size == 1 && topLevelFiles.isEmpty()) topLevelDirs.single() else extractDir
    }

    private companion object {
        const val MACOS_METADATA_DIR = "__MACOSX"
    }
}
