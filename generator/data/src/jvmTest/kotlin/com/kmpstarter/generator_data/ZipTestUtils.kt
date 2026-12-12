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

import com.kmpstarter.generator_data.impl.zip.StoreZip
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.io.path.isRegularFile
import kotlin.io.path.readBytes

/** File entries of [bytes] read with `java.util.zip` (folders skipped), by entry name. */
internal fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
    val entries = sortedMapOf<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        generateSequence { zip.nextEntry }.forEach { entry ->
            if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
        }
    }
    return entries
}

/** Every file under [dir] as a stored zip, the format the web generator can read. */
internal fun storedZipOf(dir: Path): ByteArray {
    val files = Files.walk(dir).use { paths ->
        paths.filter { it.isRegularFile() }.toList()
    }.associate { file ->
        dir.relativize(file).toString().replace('\\', '/') to file.readBytes()
    }
    return StoreZip.pack(files)
}

/** [files] as a deflated zip, like GitHub zipballs and `java.util.zip` output. */
internal fun deflatedZipOf(files: Map<String, String>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        files.forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.encodeToByteArray())
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}
