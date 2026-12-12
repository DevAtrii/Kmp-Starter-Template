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
import com.kmpstarter.generator_data.interfaces.FilePath
import com.kmpstarter.generator_data.interfaces.FolderPath
import com.kmpstarter.generator_data.interfaces.Path
import com.kmpstarter.generator_data.interfaces.StarterProjectFileManager

/**
 * [StarterProjectFileManager] that keeps every file in memory.
 *
 * The browser generator runs on it (there is no disk), and the JVM tests use it to check that it
 * produces the same project as the disk-backed `FileManagerImpl`.
 *
 * - Paths are absolute and `/`-separated. `\`, `.` and `..` are resolved, so `C:\a` and `/a/./b/..`
 *   both work.
 * - Folders are tracked on their own, so empty folders exist like on disk.
 * - Zips are read and written with [StoreZip]: only stored (method 0) entries can be extracted.
 * - Not thread-safe. Callers use it from one coroutine at a time.
 */
class InMemoryFileManager(
    private val currentDir: FolderPath = DEFAULT_CURRENT_DIR,
) : StarterProjectFileManager {
    private val files = mutableMapOf<String, ByteArray>()
    private val dirs = mutableSetOf(ROOT)

    override fun getCurrentDir(): FolderPath = currentDir

    override suspend fun writeFile(
        path: FilePath,
        content: ByteArray,
    ): Result<Unit> = runCatching {
        val file = norm(path)
        require(file !in dirs) { "Is a directory: $path" }
        mkDir(parentOf(file))
        files[file] = content
    }

    override suspend fun getFilesRecursively(path: FolderPath): List<FilePath> {
        val root = norm(path)
        val prefix = childPrefix(root)
        return files.keys.filter { it == root || it.startsWith(prefix) }.sorted()
    }

    override suspend fun mkDirs(path: FolderPath): Result<Unit> = runCatching {
        mkDir(norm(path))
    }

    override suspend fun getDirectoriesRecursively(path: FolderPath): List<FolderPath> {
        val root = norm(path)
        val prefix = childPrefix(root)
        return dirs.filter { it == root || it.startsWith(prefix) }.sorted()
    }

    /**
     * Moves everything inside [path] (files and folders, at any depth) into [to], keeping the
     * relative layout. [path] itself stays, empty. Files already in [to] are replaced.
     */
    override suspend fun moveFiles(
        path: FolderPath,
        to: FolderPath,
    ): Result<Unit> = runCatching {
        val source = norm(path)
        val dest = norm(to)
        require(source in dirs) { "No such directory: $path" }
        require(dest != source && !dest.startsWith(childPrefix(source))) {
            "Cannot move $path into itself ($to)"
        }
        mkDir(dest)
        val prefix = childPrefix(source)
        files.keys.filter { it.startsWith(prefix) }.forEach { from ->
            val target = "$dest/${from.removePrefix(prefix)}"
            files[target] = files.remove(from)!!
            mkDir(parentOf(target))
        }
        dirs.filter { it.startsWith(prefix) }.forEach { from ->
            dirs.remove(from)
            mkDir("$dest/${from.removePrefix(prefix)}")
        }
    }

    override suspend fun getFiles(path: FolderPath): List<FilePath> {
        val root = norm(path)
        return files.keys.filter { parentOf(it) == root }.sorted()
    }

    override suspend fun getFile(path: FilePath): Result<ByteArray> = runCatching {
        files[norm(path)] ?: error("No such file: $path")
    }

    override suspend fun delete(path: Path): Result<Unit> = runCatching {
        val target = norm(path)
        val prefix = childPrefix(target)
        files.keys.filter { it == target || it.startsWith(prefix) }.forEach(files::remove)
        dirs.filter { it == target || it.startsWith(prefix) }.forEach(dirs::remove)
        dirs.add(ROOT)
    }

    override suspend fun extractZip(
        path: FilePath,
        output: FolderPath,
    ): Result<Unit> = runCatching {
        val zipBytes = files[norm(path)] ?: error("No such file: $path")
        val root = norm(output)
        mkDir(root)
        StoreZip.unpack(zipBytes).forEach { (entry, bytes) ->
            val dest = norm("$root/$entry")
            require(dest.startsWith(childPrefix(root))) { "Invalid ZIP entry: $entry" }
            mkDir(parentOf(dest))
            files[dest] = bytes
        }
    }

    override suspend fun createZip(path: Path): Result<ByteArray> = runCatching {
        val root = norm(path)
        val prefix = childPrefix(root)
        val payload = files
            .filterKeys { it == root || it.startsWith(prefix) }
            .mapKeys { (file, _) ->
                if (file == root) file.substringAfterLast('/') else file.removePrefix(prefix)
            }
        StoreZip.pack(payload)
    }

    /**
     * Renames a file or folder. Like `Path.resolveSibling`, a relative [to] is resolved against the
     * parent of [path] and an absolute [to] is used as is.
     */
    override suspend fun rename(
        path: Path,
        to: String,
    ): Result<Unit> = runCatching {
        val source = norm(path)
        val dest = if (to.startsWith("/") || to.startsWith("\\")) {
            norm(to)
        } else {
            norm("${parentOf(source)}/$to")
        }
        if (dest == source) return@runCatching
        if (files.containsKey(source)) {
            mkDir(parentOf(dest))
            files[dest] = files.remove(source)!!
            return@runCatching
        }
        require(source in dirs && source != ROOT) { "No such file or directory: $path" }
        require(!dest.startsWith(childPrefix(source))) { "Cannot move $path into itself ($to)" }
        val prefix = childPrefix(source)
        files.keys.filter { it.startsWith(prefix) }.forEach { from ->
            val next = "$dest/${from.removePrefix(prefix)}"
            files[next] = files.remove(from)!!
            mkDir(parentOf(next))
        }
        dirs.filter { it == source || it.startsWith(prefix) }.forEach { from ->
            dirs.remove(from)
            mkDir(if (from == source) dest else "$dest/${from.removePrefix(prefix)}")
        }
    }

    private fun mkDir(path: String) {
        var current = ""
        path.split('/').filter { it.isNotEmpty() }.forEach { part ->
            current += "/$part"
            dirs += current
        }
        dirs += ROOT
    }

    private fun parentOf(path: String): String {
        val trimmed = path.trimEnd('/')
        val index = trimmed.lastIndexOf('/')
        return if (index <= 0) ROOT else trimmed.substring(0, index)
    }

    /** Prefix shared by everything inside [dir]: `/a/` for `/a`, and `/` for the root. */
    private fun childPrefix(dir: String): String = if (dir == ROOT) ROOT else "$dir/"

    private fun norm(path: String): String {
        val parts = mutableListOf<String>()
        path.replace('\\', '/').split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return if (parts.isEmpty()) ROOT else "/${parts.joinToString("/")}"
    }

    companion object {
        const val DEFAULT_CURRENT_DIR: FolderPath = "/work"
        private const val ROOT = "/"
    }
}
