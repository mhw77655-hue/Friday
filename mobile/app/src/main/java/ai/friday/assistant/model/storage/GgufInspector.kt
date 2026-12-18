package ai.friday.assistant.model.storage

import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Conservative resident-memory profile for the pinned AArch64 GGUF loader.
 * Byte-identical Q8_0 matrices can be backed by the worker's read-only
 * whole-file mapping when their GGUF runs are contiguous. Q4_K is kept in the
 * direct-kernel memory class but must be copied/reordered by gg_q4k_rows; equal
 * byte counts do not make its file and kernel layouts interchangeable.
 * Other direct matrices are conservatively charged as anonymous until mapped
 * coverage is proven. Unsupported formats are converted into Q8_0 allocations.
 */
data class GgufRuntimeMemoryProfile(
    val directWeightBytes: Long = 0L,
    val convertedWeightBytes: Long = 0L,
    val auxiliaryBytes: Long = 0L,
    val unknownTensorCount: Int = 0,
    /** Direct matrix bytes the pinned worker can map as one contiguous GGUF range. */
    val fileBackedWeightBytes: Long = 0L,
    /** Native K+V cache bytes allocated per token by the pinned AArch64 engine. */
    val contextBytesPerToken: Long? = null
) {
    val hasCompleteEstimate: Boolean get() = unknownTensorCount == 0 && contextBytesPerToken != null
}

/**
 * Bounded structural GGUF reader. It inspects metadata and tensor descriptors
 * without loading tensor payloads into memory, including the exact chat-template
 * fingerprint needed for adapter preflight. Runtime compatibility is checked
 * separately by the selected backend.
 */
data class GgufInspection(
    val version: Int,
    val architecture: String,
    val name: String?,
    val tensorCount: Long,
    val metadataCount: Long,
    val alignment: Long,
    val fileBytes: Long,
    val tensorTypes: Set<Long>,
    val runtimeMemoryProfile: GgufRuntimeMemoryProfile = GgufRuntimeMemoryProfile(),
    val q4kEmbeddingUnsupported: Boolean = false,
    val chatTemplateFormat: String = "MISSING",
    val chatTemplateFnv1a64: String? = null,
    val chatTemplateBytes: Long? = null
)

object GgufInspector {
    private const val MAX_METADATA = 1_000_000L
    private const val MAX_TENSORS = 2_000_000L
    private const val MAX_STRING_BYTES = 16L * 1024L * 1024L
    private const val MAX_ARRAY_ITEMS = 10_000_000L
    private const val EMBEDDING_EXTRA_ROWS = 64L

    private data class TensorDescriptor(
        val name: String,
        val dimensions: List<Long>,
        val type: Long,
        val offset: Long,
        val storageBytes: Long?
    )

    private data class BlockFormat(val elements: Long, val bytes: Long)

    // GGML tensor block layouts used by the pinned AArch64 worker.
    private val blockFormats = mapOf(
        0L to BlockFormat(1L, 4L),      // F32
        1L to BlockFormat(1L, 2L),      // F16
        8L to BlockFormat(32L, 34L),    // Q8_0
        10L to BlockFormat(256L, 84L),  // Q2_K
        11L to BlockFormat(256L, 110L), // Q3_K
        12L to BlockFormat(256L, 144L), // Q4_K
        13L to BlockFormat(256L, 176L), // Q5_K
        14L to BlockFormat(256L, 210L), // Q6_K
        30L to BlockFormat(1L, 2L)      // BF16
    )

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
            fun readStringBytes(): ByteArray {
                val length = readU64()
                require(length <= MAX_STRING_BYTES && length <= input.length() - input.filePointer) {
                    "GGUF string length is invalid or exceeds the file boundary."
                }
                return ByteArray(length.toInt()).also { input.readFully(it) }
            }
            fun readString(): String = readStringBytes().toString(Charsets.UTF_8)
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
                    8L -> readString()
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
            var chatTemplateFormat = "MISSING"
            var chatTemplateFnv1a64: String? = null
            var chatTemplateBytes: Long? = null
            val contextMetadata = mutableMapOf<String, Long>()
            val contextMetadataKeys = setOf(
                "qwen3.block_count",
                "qwen3.attention.head_count_kv",
                "qwen3.attention.key_length",
                "qwen35.block_count",
                "qwen35.full_attention_interval",
                "qwen35.attention.head_count_kv",
                "qwen35.attention.key_length"
            )
            repeat(metadataCount.toInt()) {
                val key = readString()
                val type = readU32()
                when (key) {
                    in contextMetadataKeys -> {
                        require(type == 4L || type == 5L || type == 10L || type == 11L) {
                            "GGUF $key metadata must be an integer."
                        }
                        contextMetadata[key] = if (type == 4L || type == 5L) readU32() else readU64()
                    }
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
                    "tokenizer.chat_template" -> {
                        if (type == 8L) {
                            val templateBytes = readStringBytes()
                            chatTemplateFormat = "STRING"
                            chatTemplateBytes = templateBytes.size.toLong()
                            chatTemplateFnv1a64 = fnv1a64(templateBytes)
                        } else {
                            chatTemplateFormat = "TYPE_$type"
                            skipValue(type)
                        }
                    }
                    else -> skipValue(type)
                }
            }
            require(!architecture.isNullOrBlank() && architecture!!.matches(Regex("[a-z0-9]+"))) {
                "GGUF is missing a valid general.architecture field."
            }
            require(alignment >= 8 && alignment % 8L == 0L) { "GGUF alignment is invalid." }

            val tensorTypes = linkedSetOf<Long>()
            val tensors = ArrayList<TensorDescriptor>(tensorCount.coerceAtMost(100_000L).toInt())
            repeat(tensorCount.toInt()) {
                val tensorName = readString()
                require(tensorName.isNotBlank()) { "GGUF contains an empty tensor name." }
                val dimensionCount = readU32()
                require(dimensionCount in 1..8) { "GGUF tensor dimensionality is invalid." }
                val dimensions = List(dimensionCount.toInt()) {
                    readU64().also { dimension -> require(dimension > 0) { "GGUF tensor has a zero dimension." } }
                }
                val tensorType = readU32()
                val offset = readU64()
                require(offset % alignment == 0L) { "GGUF tensor offset is not correctly aligned." }
                tensorTypes += tensorType
                tensors += TensorDescriptor(
                    name = tensorName,
                    dimensions = dimensions,
                    type = tensorType,
                    offset = offset,
                    storageBytes = tensorStorageBytes(tensorType, dimensions)
                )
            }

            val dataStart = ((input.filePointer + alignment - 1L) / alignment) * alignment
            require(dataStart <= input.length()) { "GGUF tensor data section is truncated." }
            val dataBytes = input.length() - dataStart
            require(tensors.all { it.offset < dataBytes }) {
                "GGUF tensor offset points outside the tensor data section."
            }
            tensors.forEach { tensor ->
                tensor.storageBytes?.let { bytes ->
                    require(bytes <= dataBytes - tensor.offset) {
                        "GGUF tensor '${tensor.name}' extends beyond the tensor data section."
                    }
                }
            }

            val memoryProfile = buildRuntimeMemoryProfile(
                architecture = architecture!!,
                tensors = tensors,
                headerAndTokenizerBytes = dataStart,
                dataBytes = dataBytes,
                contextBytesPerToken = contextBytesPerToken(architecture!!, contextMetadata)
            )
            return GgufInspection(
                version = version,
                architecture = architecture!!,
                name = name,
                tensorCount = tensorCount,
                metadataCount = metadataCount,
                alignment = alignment,
                fileBytes = input.length(),
                tensorTypes = tensorTypes,
                runtimeMemoryProfile = memoryProfile,
                q4kEmbeddingUnsupported = architecture in setOf("qwen3", "qwen35") &&
                    tensors.any { it.name == "token_embd.weight" && it.type == 12L },
                chatTemplateFormat = chatTemplateFormat,
                chatTemplateFnv1a64 = chatTemplateFnv1a64,
                chatTemplateBytes = chatTemplateBytes
            )
        }
    }

    /** Exact FNV-1a 64-bit fingerprint used by the pinned llm.asm GGUF loader. */
    private fun fnv1a64(bytes: ByteArray): String {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        bytes.forEach { byte ->
            hash = (hash xor (byte.toLong() and 0xffL)) * 1099511628211L
        }
        return java.lang.Long.toHexString(hash).padStart(16, '0')
    }

    private fun tensorStorageBytes(type: Long, dimensions: List<Long>): Long? {
        val format = blockFormats[type] ?: return null
        val rowWidth = dimensions.first()
        require(rowWidth % format.elements == 0L) {
            "GGUF tensor row width is not aligned to the block size for tensor type $type."
        }
        val rows = dimensions.drop(1).fold(1L) { acc, value -> Math.multiplyExact(acc, value) }
        return Math.multiplyExact(Math.multiplyExact(rows, rowWidth / format.elements), format.bytes)
    }

    private fun mappedDirectWeightBytes(
        architecture: String,
        tensors: List<TensorDescriptor>,
        directTensors: List<TensorDescriptor>
    ): Long {
        if (architecture != "qwen3") return 0L
        // The native patch maps Q8_0 only. Q4_K uses gg_q4k_rows to permute
        // packed codes and scale metadata into the kernel's row layout.
        val directByName = directTensors.filter { it.type == 8L }.associateBy { it.name }
        val fusedNames = linkedSetOf<String>()
        val mappedNames = linkedSetOf<String>()

        fun addContiguousGroup(names: List<String>) {
            fusedNames += names
            val group = names.map { directByName[it] ?: return }
            if (group.map { it.type }.distinct().size != 1) return
            val rowBytes = group.map { descriptor ->
                val rows = descriptor.dimensions.getOrNull(1) ?: return
                val bytes = descriptor.storageBytes ?: return
                if (rows <= 0L || bytes % rows != 0L) return
                bytes / rows
            }
            if (rowBytes.distinct().size != 1) return
            for (index in 0 until group.lastIndex) {
                val current = group[index]
                val next = group[index + 1]
                val currentBytes = current.storageBytes ?: return
                if (Math.addExact(current.offset, currentBytes) != next.offset) return
            }
            group.forEach { mappedNames += it.name }
        }

        if (architecture == "qwen3") {
            val layerNumbers = tensors.mapNotNull { descriptor ->
                Regex("^blk\\.(\\d+)\\.attn_[qkv]\\.weight$")
                    .matchEntire(descriptor.name)?.groupValues?.get(1)
            }.toSet()
            layerNumbers.forEach { layer ->
                addContiguousGroup(listOf(
                    "blk.$layer.attn_q.weight",
                    "blk.$layer.attn_k.weight",
                    "blk.$layer.attn_v.weight"
                ))
                addContiguousGroup(listOf(
                    "blk.$layer.ffn_gate.weight",
                    "blk.$layer.ffn_up.weight"
                ))
            }
        }

        // All remaining Qwen3 direct matrices are single-run entries in the
        // pinned GGUF planner. The tied embedding is excluded because the
        // loader may extend its resident rows beyond the tensor descriptor.
        directTensors.forEach { descriptor ->
            if (descriptor.type == 8L && descriptor.name !in fusedNames && descriptor.name != "token_embd.weight") {
                mappedNames += descriptor.name
            }
        }
        return mappedNames.sumOf { name ->
            directByName[name]?.storageBytes ?: 0L
        }
    }

    private fun buildRuntimeMemoryProfile(
        architecture: String,
        tensors: List<TensorDescriptor>,
        headerAndTokenizerBytes: Long,
        dataBytes: Long,
        contextBytesPerToken: Long?
    ): GgufRuntimeMemoryProfile {
        val byName = tensors.associateBy { it.name }
        val q4kToConvert = linkedSetOf<String>()
        if (architecture == "qwen35") {
            val layerNumbers = tensors.mapNotNull { descriptor ->
                Regex("^blk\\.(\\d+)\\.ffn_(?:gate|up)\\.weight$")
                    .matchEntire(descriptor.name)?.groupValues?.get(1)
            }.toSet()
            layerNumbers.forEach { layer ->
                val gate = byName["blk.$layer.ffn_gate.weight"]
                val up = byName["blk.$layer.ffn_up.weight"]
                if (gate != null && up != null && gate.type != up.type) {
                    if (gate.type == 12L) q4kToConvert += gate.name
                    if (up.type == 12L) q4kToConvert += up.name
                }
            }
        }

        var directBytes = 0L
        var convertedBytes = 0L
        var auxiliaryBytes = headerAndTokenizerBytes.coerceAtLeast(0L)
        var unknown = 0
        val directTensors = mutableListOf<TensorDescriptor>()

        tensors.forEach { tensor ->
            val storageBytes = tensor.storageBytes
            if (storageBytes == null) {
                unknown++
                return@forEach
            }
            val elements = tensor.dimensions.fold(1L) { acc, value -> Math.multiplyExact(acc, value) }
            val isFloatItem = tensor.name.endsWith(".ssm_beta") ||
                tensor.name.endsWith(".ssm_alpha") ||
                tensor.name.endsWith(".ssm_conv1d.weight")
            if (isFloatItem) {
                // Qwen3.5 PLAN_FMAT/PLAN_CITEM tensors are decoded as FP32
                // items, not Q8_0 matrix weights, even when their GGUF shape
                // has two dimensions.
                auxiliaryBytes = Math.addExact(auxiliaryBytes, Math.multiplyExact(elements, 4L))
                return@forEach
            }
            if (tensor.dimensions.size != 2) {
                // Vectors and architecture-specific small tensors are retained
                // as decoded values; FP32 is the conservative representation.
                auxiliaryBytes = Math.addExact(
                    auxiliaryBytes,
                    maxOf(storageBytes, Math.multiplyExact(elements, 4L))
                )
                return@forEach
            }

            val convertsToQ8 = tensor.type in setOf(0L, 1L, 10L, 11L, 13L, 14L, 30L) ||
                (tensor.type == 12L && tensor.name in q4kToConvert)
            if (convertsToQ8) {
                val rowWidth = tensor.dimensions.first()
                require(rowWidth % 32L == 0L) {
                    "GGUF tensor row width cannot be represented by the AArch64 Q8_0 conversion path."
                }
                val q8Bytes = Math.multiplyExact(
                    Math.multiplyExact(tensor.dimensions[1], rowWidth / 32L),
                    34L
                )
                convertedBytes = Math.addExact(convertedBytes, q8Bytes)
            } else {
                directBytes = Math.addExact(directBytes, storageBytes)
                directTensors += tensor
            }
        }

        // The native planner fuses Q/K/V and gate/up into multi-run matrices.
        // The worker can map such a matrix only when every run is contiguous
        // in file order and has the same row layout. Charge uncertain groups
        // as anonymous rather than assuming the whole direct class is mapped.
        val fileBackedBytes = mappedDirectWeightBytes(architecture, tensors, directTensors)

        // The pinned loader reserves up to LD_EMB_EXTRA (64) rows beyond
        // the vocabulary in the tied embedding matrix. Those rows overlap the
        // following file bytes but are copied into a separate resident matrix
        // allocation, so they must be counted a second time.
        val embedding = byName["token_embd.weight"]
        if (embedding != null && embedding.storageBytes != null && embedding.dimensions.size == 2) {
            val fileRowBytes = embedding.storageBytes / embedding.dimensions[1]
            if (fileRowBytes > 0L) {
                val rowsAvailableAfterOffset = (dataBytes - embedding.offset).coerceAtLeast(0L) / fileRowBytes
                val extraRows = (rowsAvailableAfterOffset - embedding.dimensions[1])
                    .coerceIn(0L, EMBEDDING_EXTRA_ROWS)
                if (extraRows > 0L) {
                    val rowWidth = embedding.dimensions.first()
                    val convertsEmbeddingToQ8 = embedding.type in setOf(0L, 1L, 10L, 11L, 13L, 14L, 30L) ||
                        (embedding.type == 12L && embedding.name in q4kToConvert)
                    val extraBytes = if (convertsEmbeddingToQ8) {
                        require(rowWidth % 32L == 0L) {
                            "GGUF embedding row width cannot be represented by the AArch64 Q8_0 conversion path."
                        }
                        Math.multiplyExact(extraRows, Math.multiplyExact(rowWidth / 32L, 34L))
                    } else {
                        Math.multiplyExact(extraRows, fileRowBytes)
                    }
                    if (convertsEmbeddingToQ8) convertedBytes = Math.addExact(convertedBytes, extraBytes)
                    else directBytes = Math.addExact(directBytes, extraBytes)
                }
            }
        }

        return GgufRuntimeMemoryProfile(
            directWeightBytes = directBytes,
            convertedWeightBytes = convertedBytes,
            auxiliaryBytes = auxiliaryBytes,
            unknownTensorCount = unknown,
            fileBackedWeightBytes = fileBackedBytes,
            contextBytesPerToken = contextBytesPerToken
        )
    }

    /**
     * The pinned worker allocates separate K and V caches, each as
     * n_full_layers * context * kv_heads * head_dim * 4 bytes. Count all
     * Qwen3.5 layers as full attention for a safe upper bound; Qwen3 uses
     * every layer. Missing dimensions make the estimate incomplete.
     */
    private fun contextBytesPerToken(
        architecture: String,
        metadata: Map<String, Long>
    ): Long? {
        val prefix = when (architecture) {
            "qwen3" -> "qwen3"
            "qwen35" -> "qwen35"
            else -> return null
        }
        val layers = metadata["$prefix.block_count"] ?: return null
        val kvHeads = metadata["$prefix.attention.head_count_kv"] ?: return null
        val headDim = metadata["$prefix.attention.key_length"] ?: return null
        if (layers <= 0L || kvHeads <= 0L || headDim <= 0L) return null
        val fullAttentionLayers = if (architecture == "qwen3") {
            layers
        } else {
            val interval = metadata["qwen35.full_attention_interval"] ?: return null
            if (interval <= 0L) return null
            Math.addExact(layers, interval - 1L) / interval
        }
        return Math.multiplyExact(
            Math.multiplyExact(Math.multiplyExact(fullAttentionLayers, kvHeads), headDim),
            8L
        )
    }
}
