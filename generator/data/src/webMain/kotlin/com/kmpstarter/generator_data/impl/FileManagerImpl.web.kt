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

import com.kmpstarter.generator_data.interfaces.FilePath
import com.kmpstarter.generator_data.interfaces.FolderPath
import com.kmpstarter.generator_data.interfaces.Path
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager

/** The browser has no disk: every file lives in an [InMemoryFileManager]. */
actual class FileManagerImpl : StarterProjectFileManager {
    private val delegate = InMemoryFileManager()

    actual override fun getCurrentDir(): FolderPath = delegate.getCurrentDir()

    actual override suspend fun writeFile(
        path: FilePath,
        content: ByteArray,
    ): Result<Unit> = delegate.writeFile(path = path, content = content)

    actual override suspend fun getFilesRecursively(path: FolderPath): List<FilePath> =
        delegate.getFilesRecursively(path)

    actual override suspend fun mkDirs(path: FolderPath): Result<Unit> = delegate.mkDirs(path)

    actual override suspend fun getDirectoriesRecursively(path: FolderPath): List<FolderPath> =
        delegate.getDirectoriesRecursively(path)

    actual override suspend fun moveFiles(
        path: FolderPath,
        to: FolderPath,
    ): Result<Unit> = delegate.moveFiles(path = path, to = to)

    actual override suspend fun getFiles(path: FolderPath): List<FilePath> = delegate.getFiles(path)

    actual override suspend fun getFile(path: FilePath): Result<ByteArray> = delegate.getFile(path)

    actual override suspend fun delete(path: Path): Result<Unit> = delegate.delete(path)

    actual override suspend fun extractZip(
        path: FilePath,
        output: FolderPath,
    ): Result<Unit> = delegate.extractZip(path = path, output = output)

    actual override suspend fun createZip(path: Path): Result<ByteArray> = delegate.createZip(path)

    actual override suspend fun rename(
        path: Path,
        to: String,
    ): Result<Unit> = delegate.rename(path = path, to = to)
}
