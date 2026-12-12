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

package com.kmpstarter.generator_data

import com.kmpstarter.generator_data.impl.InMemoryFileManager
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager
import com.kmpstarter.generator_domain.ProjectMode
import com.kmpstarter.generator_domain.StarterModules
import com.kmpstarter.generator_domain.StarterProject
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The web generator runs [StarterProjectsRepositoryImpl] on [InMemoryFileManager]; the CLI runs it on
 * the disk. Both must produce the same project.
 */
class InMemoryParityTest {

    @Test
    fun libModeMatchesDisk() = assertParity(
        project(mode = ProjectMode.LIB, packageName = "com.example.notes"),
    )

    @Test
    fun moduleModeMatchesDisk() = assertParity(
        project(
            mode = ProjectMode.MODULE,
            packageName = "com.example.notes",
            extra = listOf(StarterModules.Starter.Ui.Layouts),
        ),
    )

    @Test
    fun defaultPackageMatchesDisk() = assertParity(
        project(mode = ProjectMode.LIB, packageName = "com.kmpstarter"),
    )

    @Test
    fun outputZipHasNoStarterFolder() = runBlocking {
        val sourceZip = templateZip()
        val project = project(mode = ProjectMode.LIB, packageName = "com.example.notes")
        listOf(diskFileManager(), InMemoryFileManager()).forEach { fileManager ->
            val entries = generate(fileManager, sourceZip, project).keys
            val leaked = entries.filter { it == ".starter" || it.startsWith(".starter/") }
            assertTrue(leaked.isEmpty(), "${fileManager::class.simpleName} packed $leaked")
            assertTrue("settings.gradle.kts" in entries)
        }
    }

    @Test
    fun inMemoryGenerateLeavesNoFilesBehind() = runBlocking {
        val fileManager = InMemoryFileManager()
        generate(fileManager, templateZip(), project(mode = ProjectMode.MODULE, packageName = "com.example.notes"))
        assertEquals(emptyList(), fileManager.getFilesRecursively("/"))
    }

    private fun assertParity(project: StarterProject) = runBlocking {
        val sourceZip = templateZip()
        val onDisk = generate(diskFileManager(), sourceZip, project)
        val inMemory = generate(InMemoryFileManager(), sourceZip, project)

        assertEquals(onDisk.keys.toList(), inMemory.keys.toList(), "file lists differ")
        onDisk.forEach { (name, bytes) ->
            assertContentEquals(bytes, inMemory.getValue(name), "content differs: $name")
        }
    }

    private suspend fun generate(
        fileManager: StarterProjectFileManager,
        sourceZip: ByteArray,
        project: StarterProject,
    ): Map<String, ByteArray> {
        val repo = StarterProjectsRepositoryImpl(
            fileManager = fileManager,
            sourceCodeProvider = FixedSourceCodeProvider(sourceZip),
        )
        return readZipEntries(repo.generate(project).getOrThrow())
    }

    private fun diskFileManager(): StarterProjectFileManager =
        CwdFileManager(Files.createTempDirectory("starter-parity-cwd").toString())

    /** Stored, so [InMemoryFileManager] can extract it; the disk reads it with `java.util.zip`. */
    private fun templateZip(): ByteArray {
        val template = Files.createTempDirectory("starter-parity-template")
        MiniStarterTemplate.write(template)
        return storedZipOf(template)
    }

    private fun project(
        mode: ProjectMode,
        packageName: String,
        extra: List<StarterModules> = emptyList(),
    ) = StarterProject(
        projectName = "NotesApp",
        packageName = packageName,
        mode = mode,
        featureName = "notes",
        includeWorkflows = true,
        modules = listOf(
            StarterModules.Starter.Core,
            StarterModules.Starter.Utils,
            StarterModules.Starter.Native.Bindings,
            StarterModules.Starter.Ui.Utils,
            StarterModules.Starter.Ui.Components,
            StarterModules.Starter.Ui.Layouts,
            StarterModules.Features.Core.Data,
            StarterModules.Features.Core.Domain,
            StarterModules.Features.Core.Presentation,
            StarterModules.Features.Resources,
            StarterModules.Features.Navigation,
            StarterModules.Features.Locale,
        ) + extra,
    )
}
