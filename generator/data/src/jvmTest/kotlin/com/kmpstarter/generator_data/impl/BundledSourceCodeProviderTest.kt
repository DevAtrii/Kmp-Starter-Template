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

import com.kmpstarter.generator_data.impl.zip.StoreZip
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider.Companion.MAX_VERSION
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BundledSourceCodeProviderTest {

    private val routes = ConcurrentHashMap<String, ByteArray>()
    private val hits = ConcurrentHashMap<String, AtomicInteger>()
    private lateinit var server: HttpServer
    private lateinit var httpClient: HttpClient
    private val baseUrl get() = "http://127.0.0.1:${server.address.port}/generator/source/"

    @BeforeTest
    fun startServer() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            hits.getOrPut(path) { AtomicInteger() }.incrementAndGet()
            val body = routes[path]
            if (body == null) {
                exchange.sendResponseHeaders(404, -1)
            } else {
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            exchange.close()
        }
        server.start()
        httpClient = GithubSourceCodeProvider.defaultHttpClient()
    }

    @AfterTest
    fun stopServer() {
        httpClient.close()
        server.stop(0)
    }

    @Test
    fun downloadsManifestThenZipFromSameFolderOnce() = runBlocking {
        serve(manifest = """{"version":"0.6.1","file":"0.6.1.zip","sha":"ignored"}""")
        routes["/generator/source/0.6.1.zip"] = StoreZip.pack(
            mapOf(
                "Kmp-Starter-Template-0.6.1/settings.gradle.kts" to "x".encodeToByteArray(),
                "Kmp-Starter-Template-0.6.1/gradlew" to "#!/bin/sh".encodeToByteArray(),
            ),
        )
        val fm = InMemoryFileManager()
        val provider = BundledSourceCodeProvider(baseUrl = baseUrl, httpClient = httpClient, fileManager = fm)

        val first = provider.getSourceCode().getOrThrow()
        val second = provider.getSourceCode("0.6.1").getOrThrow()

        assertEquals("0.6.1", first.version)
        assertEquals(listOf("gradlew", "settings.gradle.kts"), StoreZip.unpack(first.content).keys.sorted())
        assertTrue(first === second)
        assertEquals(1, hits.getValue("/generator/source/manifest.json").get())
        assertEquals(1, hits.getValue("/generator/source/0.6.1.zip").get())
        assertEquals(emptyList(), fm.getFilesRecursively("/"), "scratch files left")
    }

    @Test
    fun baseUrlWithoutTrailingSlash() = runBlocking {
        serve(manifest = """{"version":"0.6.1","file":"bundle/0.6.1.zip"}""")
        routes["/generator/source/bundle/0.6.1.zip"] = StoreZip.pack(mapOf("a.txt" to "a".encodeToByteArray()))
        val provider = BundledSourceCodeProvider(
            baseUrl = baseUrl.removeSuffix("/"),
            httpClient = httpClient,
            fileManager = InMemoryFileManager(),
        )

        assertEquals("0.6.1", provider.getSourceCode().getOrThrow().version)
    }

    @Test
    fun refusesOtherVersions() = runBlocking {
        serve(manifest = """{"version":"0.6.1","file":"0.6.1.zip"}""")
        val provider = BundledSourceCodeProvider(baseUrl = baseUrl, httpClient = httpClient, fileManager = InMemoryFileManager())

        val error = provider.getSourceCode("0.6.0").exceptionOrNull()

        assertContains(error?.message.orEmpty(), "ships starter 0.6.1")
        assertFalse(hits.containsKey("/generator/source/0.6.1.zip"))
    }

    @Test
    fun versionSupportComparesBundleWithMaxVersion() = runBlocking {
        serve(manifest = """{"version":"99.0.0","file":"99.0.0.zip"}""")
        val provider = BundledSourceCodeProvider(baseUrl = baseUrl, httpClient = httpClient, fileManager = InMemoryFileManager())

        val support = provider.getSourceVersionSupport().getOrThrow()

        assertEquals("99.0.0", support.newestAvailable)
        assertEquals(MAX_VERSION, support.maxSupported)
        assertFalse(support.cliSupportsLatest)
    }

    @Test
    fun rejectsManifestPointingElsewhere() = runBlocking {
        listOf("https://evil.example/x.zip", "//evil.example/x.zip", "../x.zip", "/x.zip").forEach { file ->
            serve(manifest = """{"version":"0.6.1","file":"$file"}""")
            val provider = BundledSourceCodeProvider(baseUrl = baseUrl, httpClient = httpClient, fileManager = InMemoryFileManager())
            val error = provider.getSourceCode().exceptionOrNull()
            assertContains(error?.message.orEmpty(), "relative path", message = file)
        }
    }

    @Test
    fun reportsHttpErrors() = runBlocking {
        val provider = BundledSourceCodeProvider(baseUrl = baseUrl, httpClient = httpClient, fileManager = InMemoryFileManager())

        val error = provider.getSourceCode().exceptionOrNull()

        assertContains(error?.message.orEmpty(), "HTTP 404")
    }

    @Test
    fun sameOriginRelativePath() {
        val ok = BundledSourceCodeProvider.Companion::isSameOriginRelativePath
        assertTrue(ok("0.6.1.zip"))
        assertTrue(ok("bundles/kmp-starter-0.6.1.zip"))
        listOf("", " ", "/a.zip", "\\a.zip", "a/../b.zip", "./a.zip", "a//b.zip", "http://x/a.zip", "a.zip?x=1", "a.zip#f")
            .forEach { assertFalse(ok(it), it) }
    }

    private fun serve(manifest: String) {
        routes["/generator/source/manifest.json"] = manifest.encodeToByteArray()
    }
}
