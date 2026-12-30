package ai.friday.assistant.update

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

/** Deterministic bounded-memory 4 KiB block delta. FAD1 is independently reproducible by CI. */
internal object ApkDeltaCodec {
    private const val MAGIC = 0x46414431 // FAD1
    private const val CHUNK_SIZE = 4096
    private const val COPY = 0
    private const val LITERAL = 1
    private const val MAX_OPERATIONS = 2_000_000
    private const val MAX_TARGET_BYTES = 1_500L * 1024L * 1024L

    data class Result(val patchBytes: Long, val targetBytes: Long, val savedBytes: Long)

    fun create(base: File, target: File, patch: File): Result {
        require(base.isFile && target.isFile) { "apk_delta_input_missing" }
        require(base.length() <= MAX_TARGET_BYTES && target.length() in 1..MAX_TARGET_BYTES) { "apk_delta_input_too_large" }
        val baseDigest = sha256(base)
        val targetDigest = sha256(target)
        val index = HashMap<String, MutableList<Pair<Long, Int>>>()
        FileInputStream(base).buffered().use { input ->
            var offset = 0L
            val buffer = ByteArray(CHUNK_SIZE)
            while (true) {
                val count = readChunk(input, buffer)
                if (count == 0) break
                index.getOrPut(hex(sha256(buffer.copyOf(count)))) { mutableListOf() }.add(offset to count)
                offset += count
            }
        }
        val ops = File(patch.parentFile, patch.name + ".ops")
        val temp = File(patch.parentFile, patch.name + ".tmp")
        temp.parentFile?.mkdirs()
        var operations = 0
        try {
            DataOutputStream(BufferedOutputStream(FileOutputStream(ops))).use { out ->
                FileInputStream(target).buffered().use { input ->
                    val buffer = ByteArray(CHUNK_SIZE)
                    while (true) {
                        val count = readChunk(input, buffer)
                        if (count == 0) break
                        val bytes = buffer.copyOf(count)
                        val match = index[hex(sha256(bytes))].orEmpty().firstOrNull { it.second == count }
                        if (match != null) {
                            out.writeByte(COPY)
                            out.writeLong(match.first)
                            out.writeInt(count)
                        } else {
                            out.writeByte(LITERAL)
                            out.writeInt(count)
                            out.write(bytes)
                        }
                        operations++
                        require(operations <= MAX_OPERATIONS) { "apk_delta_too_many_operations" }
                    }
                }
            }
            DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
                out.writeInt(MAGIC)
                out.write(baseDigest)
                out.write(targetDigest)
                out.writeLong(target.length())
                out.writeInt(operations)
                FileInputStream(ops).use { it.copyTo(out) }
            }
            check(temp.renameTo(patch)) { "apk_delta_atomic_publish_failed" }
            return Result(patch.length(), target.length(), (target.length() - patch.length()).coerceAtLeast(0L))
        } catch (failure: Throwable) {
            temp.delete()
            patch.delete()
            throw failure
        } finally {
            ops.delete()
        }
    }

    fun apply(base: File, patch: File, output: File): Result {
        require(base.isFile && patch.isFile) { "apk_delta_input_missing" }
        val temp = File(output.parentFile, output.name + ".tmp")
        temp.parentFile?.mkdirs()
        try {
            DataInputStream(BufferedInputStream(FileInputStream(patch))).use { input ->
                require(input.readInt() == MAGIC) { "apk_delta_bad_magic" }
                val expectedBase = ByteArray(32).also(input::readFully)
                val expectedTarget = ByteArray(32).also(input::readFully)
                val targetLength = input.readLong()
                require(targetLength in 1..MAX_TARGET_BYTES) { "apk_delta_target_size_invalid" }
                require(MessageDigest.isEqual(expectedBase, sha256(base))) { "apk_delta_wrong_base" }
                val count = input.readInt()
                require(count in 1..MAX_OPERATIONS) { "apk_delta_operation_count_invalid" }
                var written = 0L
                RandomAccessFileInput(base).use { baseInput ->
                    DataOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { out ->
                        repeat(count) {
                            when (input.readUnsignedByte()) {
                                COPY -> {
                                    val offset = input.readLong()
                                    val length = input.readInt()
                                    require(offset >= 0 && length in 1..CHUNK_SIZE && offset + length <= base.length()) { "apk_delta_copy_range_invalid" }
                                    baseInput.copyRange(offset, length, out)
                                    written += length
                                }
                                LITERAL -> {
                                    val length = input.readInt()
                                    require(length in 1..CHUNK_SIZE) { "apk_delta_literal_length_invalid" }
                                    val bytes = ByteArray(length)
                                    input.readFully(bytes)
                                    out.write(bytes)
                                    written += length
                                }
                                else -> error("apk_delta_unknown_operation")
                            }
                            require(written <= targetLength) { "apk_delta_output_overflow" }
                        }
                    }
                }
                require(written == targetLength && input.read() == -1) { "apk_delta_output_length_or_trailing_data_invalid" }
                require(MessageDigest.isEqual(sha256(temp), expectedTarget)) { "apk_delta_target_digest_mismatch" }
            }
            check(temp.renameTo(output)) { "apk_delta_atomic_publish_failed" }
            return Result(patch.length(), output.length(), (output.length() - patch.length()).coerceAtLeast(0L))
        } catch (failure: Throwable) {
            temp.delete()
            output.delete()
            throw failure
        }
    }

    private class RandomAccessFileInput(file: File) : AutoCloseable {
        private val file = java.io.RandomAccessFile(file, "r")
        fun copyRange(offset: Long, length: Int, out: DataOutputStream) {
            file.seek(offset)
            val buffer = ByteArray(minOf(8192, length))
            var remaining = length
            while (remaining > 0) {
                val count = minOf(buffer.size, remaining)
                file.readFully(buffer, 0, count)
                out.write(buffer, 0, count)
                remaining -= count
            }
        }
        override fun close() = file.close()
    }

    private fun readChunk(input: java.io.InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val count = input.read(buffer, total, buffer.size - total)
            if (count < 0) break
            if (count == 0) continue
            total += count
        }
        return total
    }

    private fun sha256(file: File): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest()
    }

    private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
