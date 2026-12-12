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

import com.kmpstarter.generator_data.CwdFileManager
import com.kmpstarter.generator_data.deflatedZipOf
import com.kmpstarter.generator_data.impl.zip.StoreZip
import com.kmpstarter.generator_data.interfaces.StarterProjectSourceCodeProvider.Companion.MAX_VERSION
import com.kmpstarter.generator_data.readZipEntries
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class LocalSourceCodeProviderTest {

    @Test
    fun readsStarterVersionAndFlattensRootFolder() = runBlocking {
        val fm = InMemoryFileManager()
        val zip = storedZip(
            "Kmp-Starter-Template-0.6.2/settings.gradle.kts" to "rootProject.name = \"KmpStarter\"",
            "Kmp-Starter-Template-0.6.2/gradle/libs.versions.toml" to TOML_WITH_STARTER,
        )
        fm.writeFile("/work/Archive.zip", zip).getOrThrow()

        val source = LocalSourceCodeProvider(fm).getSourceCode(version = "0.5.0").getOrThrow()

        assertEquals("0.6.2", source.version)
        assertEquals(
            listOf("gradle/libs.versions.toml", "settings.gradle.kts"),
            StoreZip.unpack(source.content).keys.sorted(),
        )
        assertEquals(listOf("/work/Archive.zip"), fm.getFilesRecursively("/work"), "scratch files left")
    }

    @Test
    fun fallsBackToLibVersionParts() = runBlocking {
        val fm = InMemoryFileManager()
        val toml = """
            [versions]
            lib-version-major = "0"
            lib-version-minor = "7"
            lib-version-patch = "1"
        """.trimIndent()
        fm.writeFile("/zips/src.zip", storedZip("gradle/libs.versions.toml" to toml, "a.txt" to "a")).getOrThrow()

        val source = LocalSourceCodeProvider(fm, zipPath = "/zips/src.zip").getSourceCode().getOrThrow()

        assertEquals("0.7.1", source.version)
    }

    @Test
    fun withoutTomlUsesRequestedVersionThenMax() = runBlocking {
        val fm = InMemoryFileManager()
        val zip = storedZip("settings.gradle.kts" to "x", "README.md" to "y")
        fm.writeFile("/work/Archive.zip", zip).getOrThrow()
        val provider = LocalSourceCodeProvider(fm)

        assertEquals("0.5.0", provider.getSourceCode("0.5.0").getOrThrow().version)
        val latest = provider.getSourceCode().getOrThrow()
        assertEquals(MAX_VERSION, latest.version)
        assertContentEquals(zip, latest.content, "a flat zip is returned unchanged")
    }

    @Test
    fun deflatedZipWithRootFolderOnDisk() = runBlocking {
        val cwd = Files.createTempDirectory("local-provider")
        val zipPath = cwd.resolve("starter.zip")
        Files.write(
            zipPath,
            deflatedZipOf(
                mapOf(
                    "starter/gradle/libs.versions.toml" to TOML_WITH_STARTER,
                    "starter/composeApp/build.gradle.kts" to "plugins { }",
                    "__MACOSX/starter/._build.gradle.kts" to "resource fork",
                ),
            ),
        )
        val fm = CwdFileManager(cwd.toString())

        val source = LocalSourceCodeProvider(fm, zipPath = zipPath.toString()).getSourceCode().getOrThrow()

        assertEquals("0.6.2", source.version)
        assertEquals(
            listOf("composeApp/build.gradle.kts", "gradle/libs.versions.toml"),
            readZipEntries(source.content).keys.toList(),
        )
        assertFalse(Files.exists(cwd.resolve(".starter")) && Files.list(cwd.resolve(".starter")).use { it.count() } > 0)
    }

    @Test
    fun singleFolderNextToRootFilesIsNotFlattened() = runBlocking {
        val fm = InMemoryFileManager()
        val zip = storedZip("README.md" to "readme", "src/App.kt" to "app")
        fm.writeFile("/work/Archive.zip", zip).getOrThrow()

        val source = LocalSourceCodeProvider(fm).getSourceCode().getOrThrow()

        assertEquals(listOf("README.md", "src/App.kt"), StoreZip.unpack(source.content).keys.sorted())
    }

    @Test
    fun starterVersionFromToml() {
        val parse = LocalSourceCodeProvider.Companion::starterVersionFromToml
        assertEquals("0.6.2", parse("[versions]\nstarter=\"0.6.2\"\n"))
        assertEquals("0.6.2", parse("[versions]\n  starter = \"v0.6.2\"\n"))
        assertEquals(
            "1.2.3",
            parse("starter = \"next\"\nlib-version-major = \"1\"\nlib-version-minor = \"2\"\nlib-version-patch = \"3\"\n"),
        )
        assertNull(parse("starter-core = { module = \"io.github.devatrii:starter-core\", version.ref = \"starter\" }\n"))
        assertNull(parse("lib-version-major = \"1\"\nlib-version-minor = \"2\"\n"))
    }

    private fun storedZip(vararg files: Pair<String, String>): ByteArray =
        StoreZip.pack(files.associate { (name, content) -> name to content.encodeToByteArray() })

    private companion object {
        val TOML_WITH_STARTER = """
            [versions]
            lib-version-major = "0"
            lib-version-minor = "6"
            lib-version-patch = "9"
            starter="0.6.2"

            [libraries]
            starter-core = { module = "io.github.devatrii:starter-core", version.ref = "starter" }
        """.trimIndent()
    }
}
