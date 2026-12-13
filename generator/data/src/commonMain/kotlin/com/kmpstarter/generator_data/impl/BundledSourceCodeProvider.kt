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
import com.kmpstarter.generator_data.interfaces.SourceVersionSupport
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider.Companion.MAX_VERSION
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Serves the starter source that is deployed next to the web generator.
 *
 * GitHub's zipball redirect (codeload) sends no CORS headers, so a browser cannot download
 * releases directly. The Pages workflow therefore publishes, on the same origin:
 * - `<baseUrl>manifest.json`: `{"version": "0.6.1", "file": "0.6.1.zip"}`
 * - `<baseUrl><file>`: the template as a stored zip (`zip -0`), which [ZipRootNormalizer] flattens
 *   if it still has a root folder.
 *
 * A relative [baseUrl] is resolved against the page URL in the browser. Only the bundled version
 * can be served. The zip is downloaded once and kept for later calls.
 */
class BundledSourceCodeProvider(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val httpClient: HttpClient,
    private val fileManager: StarterProjectFileManager,
) : StarterProjectSourceCodeProvider {

    @Serializable
    internal data class Manifest(
        val version: String,
        val file: String,
    )

    private var cachedManifest: Manifest? = null
    private var cachedSourceCode: SourceCode? = null

    override suspend fun getSourceCode(version: String?): Result<SourceCode> = runCatching {
        val manifest = fetchManifest()
        if (version != null) {
            val requested = SemanticVersion.parse(version) ?: error("Invalid version: $version")
            require(requested == SemanticVersion.parse(manifest.version)) {
                "Starter $version is not available here. This generator ships starter ${manifest.version}."
            }
        }
        cachedSourceCode?.let { return@runCatching it }

        val zipBytes = download(url = urlFor(manifest.file), what = "starter source")
        val normalized = ZipRootNormalizer(fileManager).normalize(zipBytes)
        SourceCode(version = manifest.version, content = normalized.content)
            .also { cachedSourceCode = it }
    }

    override suspend fun getSourceVersionSupport(): Result<SourceVersionSupport> = runCatching {
        val manifest = fetchManifest()
        val bundled = SemanticVersion.parse(manifest.version)
            ?: error("Invalid version in manifest.json: ${manifest.version}")
        val maxVersion = SemanticVersion.parse(MAX_VERSION)
            ?: error("Invalid MAX_VERSION: $MAX_VERSION")

        SourceVersionSupport(
            newestAvailable = manifest.version,
            maxSupported = MAX_VERSION,
            cliSupportsLatest = bundled <= maxVersion,
        )
    }

    private suspend fun fetchManifest(): Manifest {
        cachedManifest?.let { return it }

        val text = download(url = urlFor(MANIFEST_FILE), what = MANIFEST_FILE).decodeToString()
        val manifest = runCatching { manifestJson.decodeFromString<Manifest>(text) }
            .getOrElse { error("Invalid $MANIFEST_FILE: ${it.message}") }
        require(SemanticVersion.parse(manifest.version) != null) {
            "Invalid version in $MANIFEST_FILE: ${manifest.version}"
        }
        require(isSameOriginRelativePath(manifest.file)) {
            "$MANIFEST_FILE must name a relative path next to it, got: ${manifest.file}"
        }
        return manifest.also { cachedManifest = it }
    }

    private fun urlFor(file: String): String {
        val base = if (baseUrl.isEmpty() || baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return resolveAgainstPage("$base$file")
    }

    private suspend fun download(url: String, what: String): ByteArray {
        val response = httpClient.get(url)
        if (!response.status.isSuccess()) {
            error("Downloading $what from $url failed: HTTP ${response.status.value}")
        }
        return response.bodyAsBytes()
    }

    companion object {
        const val DEFAULT_BASE_URL = "source/"
        internal const val MANIFEST_FILE = "manifest.json"

        private val manifestJson = Json { ignoreUnknownKeys = true }

        /** A plain relative path: no scheme, host, query, fragment, leading `/` or `..`. */
        internal fun isSameOriginRelativePath(file: String): Boolean {
            if (file.isBlank() || file.startsWith("/") || file.startsWith("\\")) return false
            if (file.any { it == ':' || it == '?' || it == '#' || it == '\\' || it.isWhitespace() }) return false
            return file.split('/').none { it.isEmpty() || it == "." || it == ".." }
        }
    }
}
