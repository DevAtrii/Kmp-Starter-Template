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

import com.kmpstarter.generator_data.deflatedZipOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InMemoryFileManagerTest {

    @Test
    fun moveFilesMovesNestedFilesAndFolders() = runBlocking {
        val fm = InMemoryFileManager()
        val from = "/work/app/src/kotlin/com/kmpstarter"
        val to = "/work/app/src/kotlin/com/example/notes"
        fm.write("$from/App.kt", "app")
        fm.write("$from/feature_notes/di/NotesModule.kt", "di")
        fm.write("$from/feature_notes/data/deep/Repo.kt", "repo")
        fm.mkDirs("$from/empty/inner").getOrThrow()

        fm.moveFiles(path = from, to = to).getOrThrow()

        assertEquals(
            listOf(
                "$to/App.kt",
                "$to/feature_notes/data/deep/Repo.kt",
                "$to/feature_notes/di/NotesModule.kt",
            ),
            fm.getFilesRecursively("/work/app"),
        )
        assertEquals("repo", fm.read("$to/feature_notes/data/deep/Repo.kt"))
        assertTrue("$to/empty/inner" in fm.getDirectoriesRecursively(to))
        // Like Files.move of each child: the source folder stays, empty.
        assertEquals(listOf(from), fm.getDirectoriesRecursively(from))
    }

    @Test
    fun moveFilesMergesIntoExistingFolderAndReplacesFiles() = runBlocking {
        val fm = InMemoryFileManager()
        fm.write("/work/a/same.txt", "new")
        fm.write("/work/a/sub/x.txt", "x")
        fm.write("/work/b/same.txt", "old")
        fm.write("/work/b/keep.txt", "keep")

        fm.moveFiles(path = "/work/a", to = "/work/b").getOrThrow()

        assertEquals(
            listOf("/work/b/keep.txt", "/work/b/same.txt", "/work/b/sub/x.txt"),
            fm.getFilesRecursively("/work"),
        )
        assertEquals("new", fm.read("/work/b/same.txt"))
    }

    @Test
    fun moveFilesRefusesMissingSourceAndMoveIntoItself() = runBlocking {
        val fm = InMemoryFileManager()
        fm.write("/work/a/x.txt", "x")
        assertTrue(fm.moveFiles(path = "/work/missing", to = "/work/b").isFailure)
        assertTrue(fm.moveFiles(path = "/work/a", to = "/work/a/inner").isFailure)
        assertEquals(listOf("/work/a/x.txt"), fm.getFilesRecursively("/work"))
    }

    @Test
    fun renameFolderMovesNestedContent() = runBlocking {
        val fm = InMemoryFileManager()
        fm.write("/work/features/your-feature/data/src/Data.kt", "data")
        fm.write("/work/features/your-feature/build.gradle.kts", "gradle")
        fm.mkDirs("/work/features/your-feature/empty").getOrThrow()

        fm.rename(path = "/work/features/your-feature", to = "notes").getOrThrow()

        assertEquals(
            listOf(
                "/work/features/notes/build.gradle.kts",
                "/work/features/notes/data/src/Data.kt",
            ),
            fm.getFilesRecursively("/work"),
        )
        val dirs = fm.getDirectoriesRecursively("/work/features")
        assertTrue("/work/features/notes/empty" in dirs)
        assertFalse(dirs.any { it.contains("your-feature") })
    }

    @Test
    fun renameResolvesTargetLikeResolveSibling() = runBlocking {
        val fm = InMemoryFileManager()
        fm.write("/work/a/old.txt", "1")
        fm.write("/work/a/dir/x.txt", "2")

        fm.rename(path = "/work/a/old.txt", to = "new.txt").getOrThrow()
        fm.rename(path = "/work/a/dir", to = "/work/moved/dir").getOrThrow()
        fm.rename(path = "/work/a/new.txt", to = "nested/new.txt").getOrThrow()

        assertEquals(
            listOf("/work/a/nested/new.txt", "/work/moved/dir/x.txt"),
            fm.getFilesRecursively("/work"),
        )
        assertTrue(fm.rename(path = "/work/missing", to = "x").isFailure)
    }

    @Test
    fun pathsAreNormalized() = runBlocking {
        val fm = InMemoryFileManager()
        fm.write("\\work\\win\\a.txt", "a")
        fm.write("/work/./dots/../b.txt", "b")
        assertEquals(listOf("/work/b.txt", "/work/win/a.txt"), fm.getFilesRecursively("/work/"))
        assertEquals(listOf("/work/b.txt"), fm.getFiles("/work"))
    }

    @Test
    fun zipRoundTripAndDelete() = runBlocking {
        val fm = InMemoryFileManager()
        fm.write("/work/src/gradlew", "#!/bin/sh")
        fm.write("/work/src/nested/inner.txt", "inner")
        val zip = fm.createZip("/work/src").getOrThrow()
        fm.writeFile("/work/pack.zip", zip).getOrThrow()

        fm.extractZip(path = "/work/pack.zip", output = "/work/out").getOrThrow()

        assertEquals("inner", fm.read("/work/out/nested/inner.txt"))
        assertEquals("#!/bin/sh", fm.read("/work/out/gradlew"))

        fm.delete("/work/out").getOrThrow()
        assertEquals(emptyList(), fm.getFilesRecursively("/work/out"))
        assertEquals(emptyList(), fm.getDirectoriesRecursively("/work/out"))
    }

    @Test
    fun extractZipExplainsThatOnlyStoredZipsWork() = runBlocking {
        val fm = InMemoryFileManager()
        fm.writeFile("/work/deflated.zip", deflatedZipOf(mapOf("a.txt" to "aaaaaaaaaaaaaaaa"))).getOrThrow()
        val error = fm.extractZip(path = "/work/deflated.zip", output = "/work/out").exceptionOrNull()
        assertContains(error?.message.orEmpty(), "zip -0")
    }

    private suspend fun InMemoryFileManager.write(path: String, content: String) =
        writeFile(path, content.encodeToByteArray()).getOrThrow()

    private suspend fun InMemoryFileManager.read(path: String): String =
        getFile(path).getOrThrow().decodeToString()
}
