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

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Minimal ZIP reader and writer for stored (uncompressed, method 0) entries, used where
 * `java.util.zip` is not available (the browser).
 *
 * [pack] writes zips that `unzip`, macOS Archive Utility and `java.util.zip` open, with Unix file
 * modes so `gradlew` and `*.sh` stay executable. [unpack] reads stored entries only; the starter
 * source bundled for the web is zipped with `zip -0` for that reason. ZIP64 is not supported.
 */
internal object StoreZip {

    private const val LOCAL_HEADER_SIGNATURE = 0x04034b50
    private const val CENTRAL_HEADER_SIGNATURE = 0x02014b50
    private const val EOCD_SIGNATURE = 0x06054b50
    private const val LOCAL_HEADER_SIZE = 30
    private const val CENTRAL_HEADER_SIZE = 46
    private const val EOCD_SIZE = 22

    /** ZIP spec 2.0: enough for stored entries in folders. */
    private const val VERSION_NEEDED = 20

    /** High byte 3 = Unix host, so readers apply the mode in the external attributes. */
    private const val VERSION_MADE_BY = (3 shl 8) or VERSION_NEEDED

    /** General purpose bit 11: names are UTF-8. */
    private const val FLAG_UTF8 = 0x0800
    private const val FLAG_ENCRYPTED = 0x0001
    private const val METHOD_STORED = 0

    /** Regular file, `rw-r--r--` (octal 0100644). */
    private const val MODE_FILE = 0x81A4

    /** Regular file, `rwxr-xr-x` (octal 0100755). */
    private const val MODE_EXECUTABLE = 0x81ED

    /** Directory, `rwxr-xr-x` (octal 040755). */
    private const val MODE_DIRECTORY = 0x41ED

    private const val MAX_ENTRIES = 0xFFFF

    /**
     * Packs [files] (path to content) into a stored zip. Entries are sorted by path; `\` and
     * leading `/` in paths are normalized. Every entry gets [modifiedAtEpochMillis] as its DOS
     * date and time, in UTC.
     */
    fun pack(
        files: Map<String, ByteArray>,
        modifiedAtEpochMillis: Long = currentEpochMillis(),
    ): ByteArray {
        val entries = files.entries
            .associate { (name, data) -> normalizeEntryName(name) to data }
            .entries
            .sortedBy { it.key }
            .map { (name, data) -> PackedEntry(name = name.encodeToByteArray(), data = data, mode = modeOf(name)) }
        require(entries.size < MAX_ENTRIES) { "Too many ZIP entries: ${entries.size} (max ${MAX_ENTRIES - 1})" }

        var totalSize = EOCD_SIZE.toLong()
        entries.forEach { entry ->
            require(entry.name.isNotEmpty()) { "ZIP entry name must not be empty" }
            totalSize += LOCAL_HEADER_SIZE + CENTRAL_HEADER_SIZE + 2L * entry.name.size + entry.data.size
        }
        require(totalSize <= Int.MAX_VALUE) { "ZIP is too large: $totalSize bytes" }

        val dosDateTime = dosDateTime(modifiedAtEpochMillis)
        val out = ByteWriter(ByteArray(totalSize.toInt()))
        val localOffsets = IntArray(entries.size)
        val crcs = IntArray(entries.size)

        entries.forEachIndexed { index, entry ->
            localOffsets[index] = out.position
            crcs[index] = crc32(entry.data)
            out.int32(LOCAL_HEADER_SIGNATURE)
            out.int16(VERSION_NEEDED)
            out.int16(FLAG_UTF8)
            out.int16(METHOD_STORED)
            out.int32(dosDateTime)
            out.int32(crcs[index])
            out.int32(entry.data.size)
            out.int32(entry.data.size)
            out.int16(entry.name.size)
            out.int16(0)
            out.bytes(entry.name)
            out.bytes(entry.data)
        }

        val centralOffset = out.position
        entries.forEachIndexed { index, entry ->
            out.int32(CENTRAL_HEADER_SIGNATURE)
            out.int16(VERSION_MADE_BY)
            out.int16(VERSION_NEEDED)
            out.int16(FLAG_UTF8)
            out.int16(METHOD_STORED)
            out.int32(dosDateTime)
            out.int32(crcs[index])
            out.int32(entry.data.size)
            out.int32(entry.data.size)
            out.int16(entry.name.size)
            out.int16(0) // extra field length
            out.int16(0) // comment length
            out.int16(0) // disk number
            out.int16(0) // internal attributes
            out.int32(entry.mode shl 16) // external attributes: Unix mode in the high 16 bits
            out.int32(localOffsets[index])
            out.bytes(entry.name)
        }
        val centralSize = out.position - centralOffset

        out.int32(EOCD_SIGNATURE)
        out.int16(0) // this disk
        out.int16(0) // disk with the central directory
        out.int16(entries.size)
        out.int16(entries.size)
        out.int32(centralSize)
        out.int32(centralOffset)
        out.int16(0) // comment length

        check(out.position == out.buffer.size) { "ZIP size mismatch" }
        return out.buffer
    }

    /**
     * Reads a zip into path to content. Folder entries are skipped. Accepts `\` separators
     * (zips made on Windows) and returns `/` paths. Rejects `..` entries, encryption, ZIP64 and
     * any compression method but stored.
     */
    fun unpack(bytes: ByteArray): Map<String, ByteArray> {
        val eocd = findEocd(bytes)
        val entryCount = u16(bytes, eocd + 10)
        val centralOffset = u32(bytes, eocd + 16)
        require(entryCount != MAX_ENTRIES && centralOffset != -1) { "ZIP64 archives are not supported" }

        val result = linkedMapOf<String, ByteArray>()
        var cursor = centralOffset
        repeat(entryCount) {
            require(cursor >= 0 && cursor + CENTRAL_HEADER_SIZE <= bytes.size && u32(bytes, cursor) == CENTRAL_HEADER_SIGNATURE) {
                "Invalid ZIP central directory"
            }
            val flags = u16(bytes, cursor + 8)
            val method = u16(bytes, cursor + 10)
            val compressedSize = u32(bytes, cursor + 20)
            val nameLen = u16(bytes, cursor + 28)
            val extraLen = u16(bytes, cursor + 30)
            val commentLen = u16(bytes, cursor + 32)
            val localOffset = u32(bytes, cursor + 42)
            val name = bytes.decodeToString(cursor + CENTRAL_HEADER_SIZE, cursor + CENTRAL_HEADER_SIZE + nameLen)
                .replace('\\', '/')
            require(".." !in name.split('/')) { "Invalid ZIP entry: $name" }

            if (!name.endsWith("/")) {
                require(flags and FLAG_ENCRYPTED == 0) { "Encrypted ZIP entries are not supported: $name" }
                require(method == METHOD_STORED) {
                    "ZIP compression method $method is not supported ($name). Only stored zips (zip -0) can be read here."
                }
                require(localOffset >= 0 && localOffset + LOCAL_HEADER_SIZE <= bytes.size && u32(bytes, localOffset) == LOCAL_HEADER_SIGNATURE) {
                    "Invalid ZIP local header: $name"
                }
                val dataStart = localOffset + LOCAL_HEADER_SIZE + u16(bytes, localOffset + 26) + u16(bytes, localOffset + 28)
                require(compressedSize >= 0 && dataStart + compressedSize <= bytes.size) { "Truncated ZIP entry: $name" }
                result[name] = bytes.copyOfRange(dataStart, dataStart + compressedSize)
            }
            cursor += CENTRAL_HEADER_SIZE + nameLen + extraLen + commentLen
        }
        return result
    }

    /**
     * Returns [bytes] with Unix permissions written into every central directory entry
     * (`gradlew` and `*.sh` executable, everything else `rw-r--r--`), for zips made by tools that
     * can't set them, like `java.util.zip`. Any compression method is fine; sizes don't change.
     */
    fun withUnixModes(bytes: ByteArray): ByteArray {
        val out = bytes.copyOf()
        forEachCentralEntry(out) { cursor, name ->
            val mode = if (name.endsWith("/")) MODE_DIRECTORY else modeOf(name)
            out[cursor + 5] = 3 // version made by: host byte 3 = Unix
            putInt32(out, cursor + 38, mode shl 16)
        }
        return out
    }

    /**
     * Paths of the entries that should be executable after extraction: marked executable in
     * their Unix permissions, or `gradlew` / `*.sh` when the zip carries no Unix permissions.
     */
    fun executableEntries(bytes: ByteArray): Set<String> {
        val result = linkedSetOf<String>()
        forEachCentralEntry(bytes) { cursor, name ->
            if (name.endsWith("/")) return@forEachCentralEntry
            val unixHost = (bytes[cursor + 5].toInt() and 0xFF) == 3
            val mode = u32(bytes, cursor + 38) ushr 16
            val executable = if (unixHost && mode != 0) mode and 0b001_001_001 != 0 else modeOf(name) == MODE_EXECUTABLE
            if (executable) result += name
        }
        return result
    }

    private inline fun forEachCentralEntry(bytes: ByteArray, action: (cursor: Int, name: String) -> Unit) {
        val eocd = findEocd(bytes)
        val entryCount = u16(bytes, eocd + 10)
        val centralOffset = u32(bytes, eocd + 16)
        require(entryCount != MAX_ENTRIES && centralOffset != -1) { "ZIP64 archives are not supported" }
        var cursor = centralOffset
        repeat(entryCount) {
            require(cursor >= 0 && cursor + CENTRAL_HEADER_SIZE <= bytes.size && u32(bytes, cursor) == CENTRAL_HEADER_SIGNATURE) {
                "Invalid ZIP central directory"
            }
            val nameLen = u16(bytes, cursor + 28)
            val extraLen = u16(bytes, cursor + 30)
            val commentLen = u16(bytes, cursor + 32)
            val name = bytes.decodeToString(cursor + CENTRAL_HEADER_SIZE, cursor + CENTRAL_HEADER_SIZE + nameLen)
                .replace('\\', '/')
            action(cursor, name)
            cursor += CENTRAL_HEADER_SIZE + nameLen + extraLen + commentLen
        }
    }

    private fun putInt32(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = value.toByte()
        bytes[offset + 1] = (value ushr 8).toByte()
        bytes[offset + 2] = (value ushr 16).toByte()
        bytes[offset + 3] = (value ushr 24).toByte()
    }

    /**
     * MS-DOS date (high 16 bits) and time (low 16 bits) for [epochMillis] in UTC. DOS time has a
     * 2-second resolution and starts in 1980, so earlier instants clamp to 1980-01-01 00:00:00.
     */
    internal fun dosDateTime(epochMillis: Long): Int {
        val epochSeconds = floorDiv(epochMillis, 1000)
        val epochDay = floorDiv(epochSeconds, SECONDS_PER_DAY)
        val secondOfDay = (epochSeconds - epochDay * SECONDS_PER_DAY).toInt()

        // Days to civil date (proleptic Gregorian), from Howard Hinnant's date algorithms.
        val shifted = epochDay + 719_468
        val era = floorDiv(shifted, 146_097)
        val dayOfEra = shifted - era * 146_097
        val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val monthIndex = (5 * dayOfYear + 2) / 153
        val day = (dayOfYear - (153 * monthIndex + 2) / 5 + 1).toInt()
        val month = (if (monthIndex < 10) monthIndex + 3 else monthIndex - 9).toInt()
        val year = (yearOfEra + era * 400 + if (month <= 2) 1 else 0).toInt()

        if (year < 1980) return ((1 shl 5) or 1) shl 16 // 1980-01-01 00:00:00
        val clampedYear = minOf(year, 2107)
        val date = ((clampedYear - 1980) shl 9) or (month shl 5) or day
        val time = ((secondOfDay / 3600) shl 11) or (((secondOfDay / 60) % 60) shl 5) or ((secondOfDay % 60) / 2)
        return (date shl 16) or time
    }

    private const val SECONDS_PER_DAY = 86_400L

    private fun floorDiv(value: Long, divisor: Long): Long {
        val quotient = value / divisor
        return if ((value % divisor != 0L) && ((value < 0) != (divisor < 0))) quotient - 1 else quotient
    }

    @OptIn(ExperimentalTime::class)
    private fun currentEpochMillis(): Long = Clock.System.now().toEpochMilliseconds()

    private fun normalizeEntryName(name: String): String = name.replace('\\', '/').trimStart('/')

    private fun modeOf(name: String): Int {
        val fileName = name.substringAfterLast('/')
        return if (fileName == "gradlew" || fileName.endsWith(".sh")) MODE_EXECUTABLE else MODE_FILE
    }

    private fun findEocd(bytes: ByteArray): Int {
        // The EOCD sits at the end, followed by a comment of at most 65535 bytes.
        val lowest = maxOf(0, bytes.size - EOCD_SIZE - 0xFFFF)
        var i = bytes.size - EOCD_SIZE
        while (i >= lowest) {
            if (u32(bytes, i) == EOCD_SIGNATURE) return i
            i--
        }
        error("Invalid ZIP: missing end of central directory")
    }

    private fun crc32(data: ByteArray): Int {
        var crc = -1
        for (b in data) {
            crc = CRC_TABLE[(crc xor b.toInt()) and 0xFF] xor (crc ushr 8)
        }
        return crc.inv()
    }

    private fun u16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun u32(bytes: ByteArray, offset: Int): Int =
        u16(bytes, offset) or (u16(bytes, offset + 2) shl 16)

    private val CRC_TABLE = IntArray(256) { n ->
        var c = n
        repeat(8) {
            c = if (c and 1 != 0) (c ushr 1) xor -0x12477CE0 else c ushr 1
        }
        c
    }

    private class PackedEntry(val name: ByteArray, val data: ByteArray, val mode: Int)

    /** Little-endian writer into a buffer sized up front, so no byte is boxed or copied twice. */
    private class ByteWriter(val buffer: ByteArray) {
        var position = 0
            private set

        fun int16(value: Int) {
            buffer[position++] = value.toByte()
            buffer[position++] = (value ushr 8).toByte()
        }

        fun int32(value: Int) {
            int16(value)
            int16(value ushr 16)
        }

        fun bytes(value: ByteArray) {
            value.copyInto(buffer, destinationOffset = position)
            position += value.size
        }
    }
}
