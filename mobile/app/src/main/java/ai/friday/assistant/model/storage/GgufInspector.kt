package ai.friday.assistant.model.storage

import java.io.EOFException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Bounded structural GGUF reader. It inspects metadata and tensor descriptors without
 * loading tensor payloads into memory. It deliberately does not claim that a runtime
 * can execute the discovered architecture or quantization.
 */
data class GgufInspection(
    val version: Int,
    val architecture: String,
    val name: String?,
    val tensorCount: Long,
    val metadataCount: Long,
    val alignment: Long,
    val fileBytes: Long,
    val tensorTypes: Set<Long>
)

object GgufInspector {
    private const val MAX_METADATA = 1_000_000L
    private const val MAX_TENSORS = 2_000_000L
    private const val MAX_STRING_BYTES = 16L * 1024L * 1024L
    private const val MAX_ARRAY_ITEMS = 10_000_000L

    fun inspect(file: java.io.File): GgufInspection {
        require(file.isFile && file.length() >= 24L) { "GGUF file is missing or truncated." }
        RandomAccessFile(file, "r").use { input ->
            var byteOrder = ByteOrder.LITTLE_ENDIAN
            fun readU32(): Long {
                val bytes = ByteArray(4)
                input.readFully(bytes)
                return ByteBuffer.wrap(bytes).order(byteOrder).int.toLong() and 0xffffffffL
            }
            fun readU64(): Long {
                val bytes = ByteArray(8)
                input.readFully(bytes)
                val value = ByteBuffer.wrap(bytes).order(byteOrder).long
                require(value >= 0) { "GGUF contains an unsupported unsigned integer above the signed file limit." }
                return value
            }
            fun readString(): String {
                val length = readU64()
                require(length <= MAX_STRING_BYTES && length <= input.length() - input.filePointer) {
                    "GGUF string length is invalid or exceeds the file boundary."
                }
                val bytes = ByteArray(length.toInt())
                input.readFully(bytes)
                return bytes.toString(Charsets.UTF_8)
            }
            fun skipFully(count: Long) {
                require(count >= 0 && count <= input.length() - input.filePointer) {
                    "GGUF metadata or tensor descriptor extends beyond the file."
                }
                input.seek(input.filePointer + count)
            }
            fun skipValue(type: Long) {
                when (type) {
                    0L, 1L, 7L -> skipFully(1)
                    2L, 3L -> skipFully(2)
                    4L, 5L, 6L -> skipFully(4)
                    8L -> { readString() }
                    9L -> {
                        val elementType = readU32()
                        val count = readU64()
                        require(count <= MAX_ARRAY_ITEMS) { "GGUF metadata array is unreasonably large." }
                        repeat(count.toInt()) { skipValue(elementType) }
                    }
                    10L, 11L, 12L -> skipFully(8)
                    else -> throw IllegalArgumentException("GGUF uses an unknown metadata value type: $type")
                }
            }

            val magic = ByteArray(4)
            input.readFully(magic)
            require(magic.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))) { "Selected file is not GGUF." }
            val versionBytes = ByteArray(4)
            input.readFully(versionBytes)
            val littleVersion = ByteBuffer.wrap(versionBytes).order(ByteOrder.LITTLE_ENDIAN).int
            val bigVersion = ByteBuffer.wrap(versionBytes).order(ByteOrder.BIG_ENDIAN).int
            val version = when {
                littleVersion in 2..3 -> littleVersion.also { byteOrder = ByteOrder.LITTLE_ENDIAN }
                bigVersion in 2..3 -> bigVersion.also { byteOrder = ByteOrder.BIG_ENDIAN }
                else -> throw IllegalArgumentException("GGUF version is unsupported by this inspector.")
            }
            val tensorCount = readU64()
            val metadataCount = readU64()
            require(tensorCount in 1..MAX_TENSORS && metadataCount <= MAX_METADATA) {
                "GGUF header contains unreasonable tensor or metadata counts."
            }

            var architecture: String? = null
            var name: String? = null
            var alignment = 32L
            repeat(metadataCount.toInt()) {
                val key = readString()
                val type = readU32()
                when (key) {
                    "general.architecture", "general.name" -> {
                        require(type == 8L) { "GGUF $key metadata must be a string." }
                        val value = readString()
                        if (key == "general.architecture") architecture = value
                        else name = value
                    }
                    "general.alignment" -> {
                        require(type == 4L || type == 10L) { "GGUF alignment metadata has an invalid type." }
                        alignment = if (type == 4L) readU32() else readU64()
                    }
                    else -> skipValue(type)
                }
            }
            require(!architecture.isNullOrBlank() && architecture!!.matches(Regex("[a-z0-9]+"))) {
                "GGUF is missing a valid general.architecture field."
            }
            require(alignment >= 8 && alignment % 8L == 0L) { "GGUF alignment is invalid." }

            val tensorTypes = linkedSetOf<Long>()
            val offsets = ArrayList<Long>(tensorCount.coerceAtMost(100_000L).toInt())
            repeat(tensorCount.toInt()) {
                val tensorName = readString()
                require(tensorName.isNotBlank() && tensorName.toByteArray(Charsets.UTF_8).size <= 64) {
                    "GGUF contains an invalid tensor name."
                }
                val dimensions = readU32()
                require(dimensions in 1..8) { "GGUF tensor dimensionality is invalid." }
                repeat(dimensions.toInt()) {
                    require(readU64() > 0) { "GGUF tensor has a zero dimension." }
                }
                val tensorType = readU32()
                val offset = readU64()
                require(offset % alignment == 0L) { "GGUF tensor offset is not correctly aligned." }
                tensorTypes += tensorType
                offsets += offset
            }
            val dataStart = ((input.filePointer + alignment - 1L) / alignment) * alignment
            require(dataStart <= input.length()) { "GGUF tensor data section is truncated." }
            val dataBytes = input.length() - dataStart
            require(offsets.all { it < dataBytes }) { "GGUF tensor offset points outside the tensor data section." }
            require(offsets.distinct().size == offsets.size) { "GGUF contains duplicate tensor data offsets." }

            return GgufInspection(
                version, architecture!!, name, tensorCount, metadataCount,
                alignment, input.length(), tensorTypes
            )
        }
    }
}
