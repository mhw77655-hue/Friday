package ai.friday.assistant.update

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile

/**
 * Bounded BSDIFF40 reconstruction. Neither the base APK nor patch is modified.
 * The caller must verify the reconstructed APK's digest, package, version and
 * signer against the release metadata before installation.
 */
internal object Bsdiff40Applier {
    private const val HEADER_SIZE = 32
    private const val MAX_OUTPUT_BYTES = 1_500L * 1024L * 1024L
    private const val BUFFER_SIZE = 128 * 1024

    fun apply(oldFile: File, patchFile: File, outputFile: File) {
        require(oldFile.isFile && oldFile.length() > 0L) { "bsdiff_base_missing" }
        require(patchFile.isFile && patchFile.length() >= HEADER_SIZE) { "bsdiff_patch_missing" }
        require(!outputFile.exists()) { "bsdiff_output_already_exists" }

        RandomAccessFile(patchFile, "r").use { patch ->
            val header = ByteArray(HEADER_SIZE)
            patch.readFully(header)
            require(String(header, 0, 8, Charsets.US_ASCII) == "BSDIFF40") { "bsdiff_header_invalid" }
            val controlLength = decodeOffset(header, 8)
            val diffLength = decodeOffset(header, 16)
            val newSize = decodeOffset(header, 24)
            require(controlLength > 0L && diffLength > 0L) { "bsdiff_block_length_invalid" }
            require(newSize in 1..MAX_OUTPUT_BYTES) { "bsdiff_output_size_invalid" }
            val controlStart = HEADER_SIZE.toLong()
            val diffStart = Math.addExact(controlStart, controlLength)
            val extraStart = Math.addExact(diffStart, diffLength)
            require(extraStart < patchFile.length()) { "bsdiff_blocks_out_of_bounds" }

            val control = openBzipBlock(patchFile, controlStart, controlLength)
            val diff = openBzipBlock(patchFile, diffStart, diffLength)
            val extra = openBzipBlock(patchFile, extraStart, patchFile.length() - extraStart)
            try {
                RandomAccessFile(oldFile, "r").use { old ->
                    outputFile.parentFile?.mkdirs()
                    RandomAccessFile(outputFile, "rw").use { output ->
                        output.setLength(0L)
                        val oldLength = old.length()
                        var oldPosition = 0L
                        var newPosition = 0L
                        val diffBuffer = ByteArray(BUFFER_SIZE)
                        val oldBuffer = ByteArray(BUFFER_SIZE)
                        val extraBuffer = ByteArray(BUFFER_SIZE)

                        while (newPosition < newSize) {
                            val addLength = readOffset(control)
                            val copyLength = readOffset(control)
                            val seekAdjustment = readOffset(control)
                            require(addLength >= 0L && copyLength >= 0L) { "bsdiff_control_length_invalid" }
                            require(addLength > 0L || copyLength > 0L) { "bsdiff_control_makes_no_progress" }
                            val remainingOutput = newSize - newPosition
                            require(addLength <= remainingOutput && copyLength <= remainingOutput - addLength) {
                                "bsdiff_control_overflows_output"
                            }

                            var remaining = addLength
                            while (remaining > 0L) {
                                val count = minOf(remaining, diffBuffer.size.toLong()).toInt()
                                readFully(diff, diffBuffer, count)
                                java.util.Arrays.fill(oldBuffer, 0, count, 0.toByte())
                                val oldChunkEnd = Math.addExact(oldPosition, count.toLong())
                                val validStart = maxOf(0L, oldPosition)
                                val validEnd = minOf(oldLength, oldChunkEnd)
                                if (validEnd > validStart) {
                                    val destinationOffset = (validStart - oldPosition).toInt()
                                    val validCount = (validEnd - validStart).toInt()
                                    old.seek(validStart)
                                    old.readFully(oldBuffer, destinationOffset, validCount)
                                }
                                for (index in 0 until count) {
                                    diffBuffer[index] = (diffBuffer[index].toInt() + oldBuffer[index].toInt()).toByte()
                                }
                                output.write(diffBuffer, 0, count)
                                oldPosition = Math.addExact(oldPosition, count.toLong())
                                newPosition += count
                                remaining -= count
                            }

                            remaining = copyLength
                            while (remaining > 0L) {
                                val count = minOf(remaining, extraBuffer.size.toLong()).toInt()
                                readFully(extra, extraBuffer, count)
                                output.write(extraBuffer, 0, count)
                                newPosition += count
                                remaining -= count
                            }
                            oldPosition = Math.addExact(oldPosition, seekAdjustment)
                        }
                        output.fd.sync()
                        require(output.length() == newSize) { "bsdiff_output_length_mismatch" }
                    }
                }
            } catch (failure: Throwable) {
                outputFile.delete()
                throw failure
            } finally {
                runCatching { control.close() }
                runCatching { diff.close() }
                runCatching { extra.close() }
            }
        }
    }

    private fun openBzipBlock(file: File, offset: Long, length: Long): InputStream {
        require(offset >= 0L && length > 0L && offset <= file.length() - length) {
            "bsdiff_compressed_block_invalid"
        }
        val bounded = BoundedFileInputStream(file, offset, length)
        return try {
            BZip2CompressorInputStream(bounded, false)
        } catch (failure: Throwable) {
            bounded.close()
            throw failure
        }
    }

    private fun readFully(input: InputStream, target: ByteArray, length: Int) {
        var offset = 0
        while (offset < length) {
            val count = input.read(target, offset, length - offset)
            if (count < 0) throw IllegalArgumentException("bsdiff_compressed_block_truncated")
            offset += count
        }
    }

    private fun readOffset(input: InputStream): Long {
        val bytes = ByteArray(8)
        readFully(input, bytes, bytes.size)
        return decodeOffset(bytes, 0)
    }

    private fun decodeOffset(bytes: ByteArray, offset: Int): Long {
        var value = (bytes[offset + 7].toInt() and 0x7f).toLong()
        for (index in 6 downTo 0) {
            value = (value shl 8) or (bytes[offset + index].toLong() and 0xffL)
        }
        return if ((bytes[offset + 7].toInt() and 0x80) != 0) -value else value
    }

    private class BoundedFileInputStream(file: File, offset: Long, length: Long) : InputStream() {
        private val input = FileInputStream(file)
        private var remaining = length

        init {
            var skipped = 0L
            while (skipped < offset) {
                val count = input.skip(offset - skipped)
                if (count <= 0L) {
                    if (input.read() < 0) throw IllegalArgumentException("bsdiff_patch_offset_invalid")
                    skipped++
                } else skipped += count
            }
        }

        override fun read(): Int {
            if (remaining <= 0L) return -1
            val value = input.read()
            if (value >= 0) remaining--
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining <= 0L) return -1
            val count = input.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
            if (count > 0) remaining -= count
            return count
        }

        override fun close() = input.close()
    }
}
