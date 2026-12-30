package ai.friday.assistant.update

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile

/**
 * Applies the standard BSDIFF40 format without loading either APK into memory.
 * The reconstructed APK is written to a caller-owned staging file and is never
 * installed until the normal package/version/hash/signer verification succeeds.
 */
internal object BsdiffApkPatcher {
    private const val HEADER_SIZE = 32
    private const val MAX_PATCHED_APK_BYTES = 1_500L * 1024L * 1024L
    private const val IO_BUFFER_SIZE = 64 * 1024

    fun apply(baseApk: File, patch: File, output: File) {
        require(baseApk.isFile && baseApk.length() > 0L) { "bsdiff_base_apk_missing" }
        require(patch.isFile && patch.length() >= HEADER_SIZE) { "bsdiff_patch_missing_or_short" }
        output.parentFile?.mkdirs()
        val temp = File(output.parentFile, output.name + ".reconstructing")
        temp.delete()
        try {
            RandomAccessFile(patch, "r").use { header ->
                val magic = ByteArray(8)
                header.readFully(magic)
                require(String(magic, Charsets.US_ASCII) == "BSDIFF40") { "bsdiff_magic_invalid" }
                val controlLength = readOffset(header)
                val diffLength = readOffset(header)
                val newSize = readOffset(header)
                require(controlLength > 0 && diffLength > 0 && newSize in 1..MAX_PATCHED_APK_BYTES) {
                    "bsdiff_header_bounds_invalid"
                }
                val availableAfterHeader = patch.length() - HEADER_SIZE
                require(controlLength <= availableAfterHeader && diffLength <= availableAfterHeader - controlLength) {
                    "bsdiff_section_bounds_invalid"
                }
                val extraLength = availableAfterHeader - controlLength - diffLength
                require(extraLength > 0) { "bsdiff_section_bounds_invalid" }
                val controlStart = HEADER_SIZE.toLong()
                val diffStart = controlStart + controlLength
                val extraStart = diffStart + diffLength
                RandomAccessFile(baseApk, "r").use { old ->
                    temp.outputStream().buffered(IO_BUFFER_SIZE).use { outputStream ->
                        BZip2CompressorInputStream(LimitedFileInputStream(patch, controlStart, controlLength), true).use { control ->
                            BZip2CompressorInputStream(LimitedFileInputStream(patch, diffStart, diffLength), true).use { diff ->
                                BZip2CompressorInputStream(LimitedFileInputStream(patch, extraStart, extraLength), true).use { extra ->
                                    var oldPosition = 0L
                                    var newPosition = 0L
                                    val diffBuffer = ByteArray(IO_BUFFER_SIZE)
                                    val oldBuffer = ByteArray(IO_BUFFER_SIZE)
                                    val extraBuffer = ByteArray(IO_BUFFER_SIZE)
                                    while (newPosition < newSize) {
                                        val x = readOffset(control)
                                        val y = readOffset(control)
                                        val z = readOffset(control)
                                        require(x >= 0 && y >= 0 && x + y > 0L && z in -MAX_PATCHED_APK_BYTES..MAX_PATCHED_APK_BYTES &&
                                            x <= newSize - newPosition && y <= newSize - newPosition - x) {
                                            "bsdiff_control_bounds_invalid"
                                        }
                                        var remaining = x
                                        while (remaining > 0) {
                                            val count = minOf(remaining, IO_BUFFER_SIZE.toLong()).toInt()
                                            readFully(diff, diffBuffer, count)
                                            java.util.Arrays.fill(oldBuffer, 0, count, 0.toByte())
                                            val oldStart = oldPosition
                                            val oldEnd = oldStart + count
                                            val readableStart = maxOf(0L, oldStart)
                                            val readableEnd = minOf(baseApk.length(), oldEnd)
                                            if (readableEnd > readableStart) {
                                                old.seek(readableStart)
                                                val targetOffset = (readableStart - oldStart).toInt()
                                                readFully(old, oldBuffer, targetOffset, (readableEnd - readableStart).toInt())
                                            }
                                            for (i in 0 until count) {
                                                diffBuffer[i] = (diffBuffer[i].toInt() + oldBuffer[i].toInt()).toByte()
                                            }
                                            outputStream.write(diffBuffer, 0, count)
                                            oldPosition += count
                                            newPosition += count
                                            remaining -= count
                                        }
                                        remaining = y
                                        while (remaining > 0) {
                                            val count = minOf(remaining, IO_BUFFER_SIZE.toLong()).toInt()
                                            readFully(extra, extraBuffer, count)
                                            outputStream.write(extraBuffer, 0, count)
                                            newPosition += count
                                            remaining -= count
                                        }
                                        oldPosition += z
                                    }
                                }
                            }
                        }
                        outputStream.flush()
                    }
                }
            }
            if (!temp.isFile || temp.length() != readTargetSize(patch)) {
                error("bsdiff_reconstructed_size_mismatch")
            }
            if (output.exists() && !output.delete()) error("bsdiff_output_replace_failed")
            if (!temp.renameTo(output)) error("bsdiff_output_commit_failed")
        } catch (failure: Throwable) {
            temp.delete()
            throw failure
        }
    }

    private fun readTargetSize(patch: File): Long = RandomAccessFile(patch, "r").use {
        it.seek(24L)
        readOffset(it)
    }

    private fun readOffset(input: InputStream): Long {
        val bytes = ByteArray(8)
        readFully(input, bytes, 8)
        return decodeOffset(bytes)
    }

    private fun readOffset(input: RandomAccessFile): Long {
        val bytes = ByteArray(8)
        input.readFully(bytes)
        return decodeOffset(bytes)
    }

    private fun decodeOffset(bytes: ByteArray): Long {
        var value = bytes[7].toLong() and 0x7f
        for (index in 6 downTo 0) value = value * 256L + (bytes[index].toLong() and 0xff)
        return if ((bytes[7].toInt() and 0x80) != 0) -value else value
    }

    private fun readFully(input: InputStream, target: ByteArray, length: Int) {
        readFully(input, target, 0, length)
    }

    private fun readFully(input: InputStream, target: ByteArray, offset: Int, length: Int) {
        var done = 0
        while (done < length) {
            val count = input.read(target, offset + done, length - done)
            if (count < 0) throw IOException("bsdiff_stream_truncated")
            done += count
        }
    }

    private fun readFully(input: RandomAccessFile, target: ByteArray, offset: Int, length: Int) {
        input.readFully(target, offset, length)
    }

    private class LimitedFileInputStream(file: File, start: Long, length: Long) : FilterInputStream(FileInputStream(file)) {
        private var remaining = length
        init {
            var skipped = 0L
            while (skipped < start) {
                val count = `in`.skip(start - skipped)
                if (count <= 0) throw IOException("bsdiff_patch_seek_failed")
                skipped += count
            }
        }
        override fun read(): Int {
            if (remaining <= 0) return -1
            val value = super.read()
            if (value >= 0) remaining--
            return value
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining <= 0) return -1
            val count = super.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
            if (count > 0) remaining -= count
            return count
        }
    }
}
