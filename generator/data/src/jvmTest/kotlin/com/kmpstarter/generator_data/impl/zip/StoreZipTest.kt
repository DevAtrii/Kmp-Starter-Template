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

package com.kmpstarter.generator_data.impl.zip

import com.kmpstarter.generator_data.readZipEntries
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDateTime
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StoreZipTest {

    private val files = mapOf(
        "gradlew" to "#!/bin/sh\necho gradle\n".encodeToByteArray(),
        "gradlew.bat" to "@echo off\r\n".encodeToByteArray(),
        "scripts/release.sh" to "#!/bin/sh\n".encodeToByteArray(),
        "composeApp/src/commonMain/kotlin/App.kt" to "fun main() {}\n".encodeToByteArray(),
        "docs/café.md" to "# café\n".encodeToByteArray(),
        "empty.txt" to ByteArray(0),
        "binary.bin" to ByteArray(4096) { it.toByte() },
    )

    @Test
    fun packedZipOpensWithJavaUtilZip() {
        val zip = StoreZip.pack(files, modifiedAtEpochMillis = DEC_12_2026)

        val read = readZipEntries(zip)
        assertEquals(files.keys.sorted(), read.keys.toList())
        files.forEach { (name, bytes) -> assertContentEquals(bytes, read.getValue(name), name) }

        val file = Files.createTempFile("store-zip", ".zip")
        Files.write(file, zip)
        ZipFile(file.toFile()).use { zipFile ->
            zipFile.entries().asSequence().forEach { entry ->
                assertEquals(ZipEntry.STORED, entry.method, entry.name)
                val crc = CRC32().apply { update(files.getValue(entry.name)) }.value
                assertEquals(crc, entry.crc, entry.name)
                assertEquals(LocalDateTime.of(2026, 12, 12, 10, 20, 30), entry.timeLocal, entry.name)
            }
        }
    }

    @Test
    fun centralDirectoryMarksUnixHostAndExecutables() {
        val central = centralDirectory(StoreZip.pack(files, modifiedAtEpochMillis = DEC_12_2026))

        assertEquals(files.keys.sorted(), central.map { it.name })
        central.forEach { entry ->
            assertEquals((3 shl 8) or 20, entry.versionMadeBy, entry.name)
            assertEquals(0x0800, entry.flags and 0x0800, "UTF-8 flag: ${entry.name}")
        }
        val modes = central.associate { it.name to (it.externalAttributes ushr 16) }
        assertEquals("100755", modes.getValue("gradlew").toString(8))
        assertEquals("100755", modes.getValue("scripts/release.sh").toString(8))
        assertEquals("100644", modes.getValue("gradlew.bat").toString(8))
        assertEquals("100644", modes.getValue("composeApp/src/commonMain/kotlin/App.kt").toString(8))
    }

    @Test
    fun packNormalizesSeparatorsAndLeadingSlash() {
        val zip = StoreZip.pack(
            mapOf("\\dir\\a.txt" to "a".encodeToByteArray(), "/b.txt" to "b".encodeToByteArray()),
        )
        assertEquals(listOf("b.txt", "dir/a.txt"), readZipEntries(zip).keys.toList())
    }

    @Test
    fun roundTripThroughUnpack() {
        val unpacked = StoreZip.unpack(StoreZip.pack(files))
        assertEquals(files.keys.sorted(), unpacked.keys.sorted())
        files.forEach { (name, bytes) -> assertContentEquals(bytes, unpacked.getValue(name), name) }
    }

    @Test
    fun unpackAcceptsBackslashSeparatorsAndSkipsFolders() {
        val zip = javaStoredZip(
            "src\\" to ByteArray(0),
            "src\\main\\App.kt" to "class App".encodeToByteArray(),
            "readme.md" to "hi".encodeToByteArray(),
        )
        val unpacked = StoreZip.unpack(zip)
        assertEquals(listOf("src/main/App.kt", "readme.md"), unpacked.keys.toList())
        assertEquals("class App", unpacked.getValue("src/main/App.kt").decodeToString())
    }

    @Test
    fun unpackReadsZipWithComment() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.setMethod(ZipOutputStream.STORED)
            zip.setComment("git archive commit id")
            zip.putNextEntry(storedEntry("a.txt", "a".encodeToByteArray()))
            zip.write("a".encodeToByteArray())
            zip.closeEntry()
        }
        assertEquals("a", StoreZip.unpack(out.toByteArray()).getValue("a.txt").decodeToString())
    }

    @Test
    fun unpackRejectsDeflatedEntries() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("a.txt"))
            zip.write("aaaaaaaaaaaaaaaaaaaa".encodeToByteArray())
            zip.closeEntry()
        }
        val error = assertFailsWith<IllegalArgumentException> { StoreZip.unpack(out.toByteArray()) }
        assertContains(error.message.orEmpty(), "method 8")
    }

    @Test
    fun unpackRejectsPathTraversal() {
        val zip = javaStoredZip("..\\evil.txt" to "x".encodeToByteArray())
        assertFailsWith<IllegalArgumentException> { StoreZip.unpack(zip) }
    }

    @Test
    fun dosDateTimeUsesUtcWithTwoSecondResolution() {
        assertEquals(dos(2026, 12, 12, 10, 20, 30), StoreZip.dosDateTime(DEC_12_2026))
        assertEquals(dos(2026, 12, 12, 10, 20, 30), StoreZip.dosDateTime(DEC_12_2026 + 1_999))
        assertEquals(
            dos(2024, 2, 29, 23, 59, 58),
            StoreZip.dosDateTime(Instant.parse("2024-02-29T23:59:59Z").toEpochMilli()),
        )
        assertEquals(dos(1980, 1, 1, 0, 0, 0), StoreZip.dosDateTime(0))
        assertEquals(dos(1980, 1, 1, 0, 0, 0), StoreZip.dosDateTime(-1))
    }

    private class CentralEntry(
        val name: String,
        val versionMadeBy: Int,
        val flags: Int,
        val externalAttributes: Int,
    )

    /** Parses the central directory by hand: `java.util.zip` does not expose the external attributes. */
    private fun centralDirectory(zip: ByteArray): List<CentralEntry> {
        val buffer = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN)
        val eocd = (zip.size - 22 downTo 0).first { buffer.getInt(it) == 0x06054b50 }
        val count = buffer.getShort(eocd + 10).toInt() and 0xFFFF
        var cursor = buffer.getInt(eocd + 16)
        return List(count) {
            check(buffer.getInt(cursor) == 0x02014b50)
            val nameLength = buffer.getShort(cursor + 28).toInt() and 0xFFFF
            val extraLength = buffer.getShort(cursor + 30).toInt() and 0xFFFF
            val commentLength = buffer.getShort(cursor + 32).toInt() and 0xFFFF
            CentralEntry(
                name = String(zip, cursor + 46, nameLength, Charsets.UTF_8),
                versionMadeBy = buffer.getShort(cursor + 4).toInt() and 0xFFFF,
                flags = buffer.getShort(cursor + 8).toInt() and 0xFFFF,
                externalAttributes = buffer.getInt(cursor + 38),
            ).also { cursor += 46 + nameLength + extraLength + commentLength }
        }
    }

    private fun javaStoredZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.setMethod(ZipOutputStream.STORED)
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(storedEntry(name, bytes))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun storedEntry(name: String, bytes: ByteArray) = ZipEntry(name).apply {
        method = ZipEntry.STORED
        size = bytes.size.toLong()
        compressedSize = bytes.size.toLong()
        crc = CRC32().apply { update(bytes) }.value
    }

    private fun dos(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Int {
        val date = ((year - 1980) shl 9) or (month shl 5) or day
        val time = (hour shl 11) or (minute shl 5) or (second / 2)
        return (date shl 16) or time
    }

    private companion object {
        val DEC_12_2026 = Instant.parse("2026-12-12T10:20:30Z").toEpochMilli()
    }
}
