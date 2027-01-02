package ai.friday.assistant.model.storage

import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Conservative resident-memory profile for a selected GGUF backend.
 * Raw GGUF matrix payloads are charged as resident unless the exact pinned
 * ASMBIN artifact proof is present. A separate llama.cpp preflight may use
 * the complete GGUF file length as an upper bound when tensor block types are
 * unknown; that never grants file-backed/RAM credit to mmap pages.
 */
data class GgufRuntimeMemoryProfile(
    val directWeightBytes: Long = 0L,
    val convertedWeightBytes: Long = 0L,
    val auxiliaryBytes: Long = 0L,
    val unknownTensorCount: Int = 0,
    /** True only when directWeightBytes conservatively covers the entire GGUF file. */
    internal val conservativeFullFileAccounting: Boolean = false,
    /** Subset of weight bytes mapped read-only from a verified native artifact. */
    val fileBackedWeightBytes: Long = 0L,
    /** Unforgeable-by-call-site proof returned by OfflineModelLibrary after digest verification. */
    val nativeArtifactProof: VerifiedNativeModelArtifact? = null,
    /** Native K+V cache bytes allocated per token by the pinned AArch64 engine. */
    val contextBytesPerToken: Long? = null
) {
    init {
        Math.addExact(
            Math.addExact(directWeightBytes, convertedWeightBytes),
            auxiliaryBytes
        )
        require(directWeightBytes >= 0L && convertedWeightBytes >= 0L && auxiliaryBytes >= 0L)
        require(fileBackedWeightBytes >= 0L &&
            fileBackedWeightBytes <= directWeightBytes + convertedWeightBytes)
        require(fileBackedWeightBytes == 0L ||
            nativeArtifactProof?.mappedWeightBytes == fileBackedWeightBytes) {
            "File-backed weight credit requires the exact verified native artifact proof."
        }
        require(nativeArtifactProof == null || (
            nativeArtifactProof.file.isFile &&
                nativeArtifactProof.file.length() == nativeArtifactProof.bytes
        )) { "The verified native artifact proof no longer points to the expected file." }
    }

    /**
     * Only the pinned Q8_0 conversion path may call this after the private artifact
     * has been hash-verified and the native loader is guaranteed to mmap its rows.
     * Direct bytes remain in the total so accounting can subtract only the verified
     * file-backed subset; auxiliary vectors and KV cache remain resident.
     */
    internal fun withVerifiedNativeAsmbin(
        artifact: VerifiedNativeModelArtifact
    ): GgufRuntimeMemoryProfile {
        val pinned = OfflineModelCatalog.resident
        require(nativeArtifactProof == null && fileBackedWeightBytes == 0L && !conservativeFullFileAccounting)
        require(artifact.assetId == pinned.id &&
            artifact.sha256.equals(pinned.nativeArtifactSha256, ignoreCase = true) &&
            artifact.bytes == pinned.nativeArtifactBytes &&
            artifact.sourceSha256.equals(pinned.sha256, ignoreCase = true) &&
            artifact.file.isFile && artifact.file.length() == artifact.bytes) {
            "The native artifact token does not match Friday's pinned Qwen3 ASMBIN."
        }
        require(directWeightBytes > 0L && convertedWeightBytes == 0L &&
            artifact.mappedWeightBytes == directWeightBytes) {
            "Only the pinned direct Q8_0 matrix profile is eligible for ASMBIN file-backed accounting."
        }
        return copy(
            fileBackedWeightBytes = artifact.mappedWeightBytes,
            nativeArtifactProof = artifact
        )
    }

    val hasCompleteEstimate: Boolean get() = (unknownTensorCount == 0 || conservativeFullFileAccounting) && contextBytesPerToken != null
}

/**
 * Bounded structural GGUF reader. It inspects metadata and tensor descriptors
 * without loading tensor payloads into memory, including the exact chat-template
 * fingerprint needed for adapter preflight. Runtime compatibility is checked
 * separately by the selected backend.
 */
data class GgufTensorDescriptor(
    val name: String,
    val dimensions: List<Long>,
    val type: Long,
    val offset: Long,
    val storageBytes: Long?
)

data class GgufNativeConversionSource(
    val version: Int,
    val architecture: String,
    val littleEndian: Boolean,
    val alignment: Long,
    val dataStart: Long,
    val fileBytes: Long,
    val metadataLongs: Map<String, Long>,
    val metadataFloats: Map<String, Float>,
    val tokens: List<ByteArray>,
    val tokenTypes: List<Long>,
    val merges: List<ByteArray>,
    val tensors: Map<String, GgufTensorDescriptor>
)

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
    val chatTemplateBytes: Long? = null,
    val nativeConversionSource: GgufNativeConversionSource? = null
)

object GgufInspector {
    private const val MAX_METADATA = 1_000_000L
    private const val MAX_TENSORS = 2_000_000L
    private const val MAX_STRING_BYTES = 16L * 1024L * 1024L
    private const val MAX_ARRAY_ITEMS = 10_000_000L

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

    fun inspect(file: java.io.File): GgufInspection = inspectInternal(file, captureNativeConversionData = false)

    /**
     * llama.cpp supports more GGUF tensor block types than Friday's legacy ASM
     * inspector. For its admission path, charge the complete on-disk GGUF size
     * as potentially resident weights. This is deliberately an upper bound:
     * mmap does not make tensor pages free, and no file-backed credit is given.
     * The estimate is complete only when the architecture's KV-cache geometry
     * is known; unsupported/hybrid architectures fail closed.
     */
    fun inspectForLlamaCpp(file: java.io.File): GgufInspection {
        val inspection = inspectInternal(
            file,
            captureNativeConversionData = false,
            buildLegacyMemoryProfile = false
        )
        val previous = inspection.runtimeMemoryProfile
        return inspection.copy(
            runtimeMemoryProfile = previous.copy(
                directWeightBytes = inspection.fileBytes,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 0L,
                fileBackedWeightBytes = 0L,
                nativeArtifactProof = null,
                conservativeFullFileAccounting = true
            )
        )
    }

    fun inspectForNativeConversion(file: java.io.File): GgufNativeConversionSource {
        val inspection = inspectInternal(file, captureNativeConversionData = true)
        return requireNotNull(inspection.nativeConversionSource) {
            "GGUF native conversion metadata was not captured."
        }
    }

    private fun inspectInternal(
        file: java.io.File,
        captureNativeConversionData: Boolean,
        buildLegacyMemoryProfile: Boolean = true
    ): GgufInspection {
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
            fun readF32(): Float {
                val bytes = ByteArray(4)
                input.readFully(bytes)
                return ByteBuffer.wrap(bytes).order(byteOrder).float
            }
            fun readF64(): Double {
                val bytes = ByteArray(8)
                input.readFully(bytes)
                return ByteBuffer.wrap(bytes).order(byteOrder).double
            }
            fun readStringArray(): List<ByteArray> {
                val elementType = readU32()
                val count = readU64()
                require(elementType == 8L && count <= MAX_ARRAY_ITEMS) {
                    "GGUF tokenizer string array has an unsupported element type or size."
                }
                return List(count.toInt()) { readStringBytes() }
            }
            fun readIntegerArray(): List<Long> {
                val elementType = readU32()
                val count = readU64()
                require((elementType == 4L || elementType == 5L) && count <= MAX_ARRAY_ITEMS) {
                    "GGUF tokenizer integer array has an unsupported element type or size."
                }
                return List(count.toInt()) { readU32() }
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
            val nativeLongMetadata = mutableMapOf<String, Long>()
            val nativeFloatMetadata = mutableMapOf<String, Float>()
            var tokenizerTokens: List<ByteArray> = emptyList()
            var tokenizerTokenTypes: List<Long> = emptyList()
            var tokenizerMerges: List<ByteArray> = emptyList()
            val nativeLongMetadataKeys = setOf(
                "qwen3.embedding_length",
                "qwen3.feed_forward_length",
                "qwen3.block_count",
                "qwen3.attention.head_count",
                "qwen3.attention.head_count_kv",
                "qwen3.attention.key_length",
                "qwen3.context_length",
                "tokenizer.ggml.bos_token_id",
                "tokenizer.ggml.eos_token_id"
            )
            val nativeFloatMetadataKeys = setOf(
                "qwen3.attention.layer_norm_rms_epsilon",
                "qwen3.rope.freq_base"
            )
            fun isContextGeometryKey(key: String): Boolean =
                key.endsWith(".block_count") ||
                    key.endsWith(".attention.head_count") ||
                    key.endsWith(".attention.head_count_kv") ||
                    key.endsWith(".attention.key_length") ||
                    key.endsWith(".attention.value_length") ||
                    key.endsWith(".embedding_length") ||
                    key.endsWith(".full_attention_interval")
            repeat(metadataCount.toInt()) {
                val key = readString()
                val type = readU32()
                when {
                    key in nativeLongMetadataKeys -> {
                        require(type == 4L || type == 5L || type == 10L || type == 11L) {
                            "GGUF $key metadata must be an integer."
                        }
                        val value = if (type == 4L || type == 5L) readU32() else readU64()
                        nativeLongMetadata[key] = value
                        if (isContextGeometryKey(key)) contextMetadata[key] = value
                    }
                    isContextGeometryKey(key) -> {
                        require(type == 4L || type == 5L || type == 10L || type == 11L) {
                            "GGUF $key metadata must be an integer."
                        }
                        contextMetadata[key] = if (type == 4L || type == 5L) readU32() else readU64()
                    }
                    key in nativeFloatMetadataKeys -> {
                        require(type == 6L || type == 12L) {
                            "GGUF $key metadata must be a floating-point value."
                        }
                        nativeFloatMetadata[key] = if (type == 6L) readF32() else readF64().toFloat()
                    }
                    key == "tokenizer.ggml.tokens" -> {
                        if (captureNativeConversionData) {
                            require(type == 9L) { "GGUF tokenizer tokens must be an array." }
                            tokenizerTokens = readStringArray()
                        } else skipValue(type)
                    }
                    key == "tokenizer.ggml.token_type" -> {
                        if (captureNativeConversionData) {
                            require(type == 9L) { "GGUF tokenizer token types must be an array." }
                            tokenizerTokenTypes = readIntegerArray()
                        } else skipValue(type)
                    }
                    key == "tokenizer.ggml.merges" -> {
                        if (captureNativeConversionData) {
                            require(type == 9L) { "GGUF tokenizer merges must be an array." }
                            tokenizerMerges = readStringArray()
                        } else skipValue(type)
                    }
                    key == "general.architecture" || key == "general.name" -> {
                        require(type == 8L) { "GGUF $key metadata must be a string." }
                        val value = readString()
                        if (key == "general.architecture") architecture = value
                        else name = value
                    }
                    key == "general.alignment" -> {
                        require(type == 4L || type == 10L) { "GGUF alignment metadata has an invalid type." }
                        alignment = if (type == 4L) readU32() else readU64()
                    }
                    key == "tokenizer.chat_template" -> {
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
            val tensors = ArrayList<GgufTensorDescriptor>(tensorCount.coerceAtMost(100_000L).toInt())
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
                tensors += GgufTensorDescriptor(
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

            val contextBytesPerToken = contextBytesPerToken(architecture!!, contextMetadata)
            val memoryProfile = if (buildLegacyMemoryProfile) {
                buildRuntimeMemoryProfile(
                    architecture = architecture!!,
                    tensors = tensors,
                    headerAndTokenizerBytes = dataStart,
                    contextBytesPerToken = contextBytesPerToken
                )
            } else {
                // The llama.cpp path does not use the ASM Q8_0 row-conversion
                // assumptions. Its caller replaces this with full-file
                // conservative weight accounting after structural inspection.
                GgufRuntimeMemoryProfile(
                    unknownTensorCount = tensors.count { it.storageBytes == null },
                    contextBytesPerToken = contextBytesPerToken
                )
            }
            val nativeConversionSource = if (captureNativeConversionData) {
                GgufNativeConversionSource(
                    version = version,
                    architecture = architecture!!,
                    littleEndian = byteOrder == ByteOrder.LITTLE_ENDIAN,
                    alignment = alignment,
                    dataStart = dataStart,
                    fileBytes = input.length(),
                    metadataLongs = contextMetadata + nativeLongMetadata,
                    metadataFloats = nativeFloatMetadata.toMap(),
                    tokens = tokenizerTokens,
                    tokenTypes = tokenizerTokenTypes,
                    merges = tokenizerMerges,
                    tensors = tensors.associateBy { it.name }
                )
            } else null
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
                chatTemplateBytes = chatTemplateBytes,
                nativeConversionSource = nativeConversionSource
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

    private fun buildRuntimeMemoryProfile(
        architecture: String,
        tensors: List<GgufTensorDescriptor>,
        headerAndTokenizerBytes: Long,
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
            }
        }

        // Raw GGUF tensors are never counted as file-backed. Q8_0's block
        // serialization differs from gg_q8_rows; other formats likewise need
        // an explicit verifier-backed native artifact before mmap accounting.
        val fileBackedBytes = 0L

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
     * Conservative upper bound for the default F16 K/V cache: count each
     * stored scalar as four bytes, i.e. twice the default cache precision.
     * Sliding-window architectures are charged as full attention in every
     * layer unless their known format requires the Qwen3.5 interval rule.
     * Architectures with MLA/recurrent/hybrid state geometry are not guessed.
     */
    private fun contextBytesPerToken(
        architecture: String,
        metadata: Map<String, Long>
    ): Long? {
        val prefix = architecture
        val layers = metadata["$prefix.block_count"] ?: return null
        if (layers <= 0L) return null

        if (architecture == "qwen3") {
            val kvHeads = metadata["$prefix.attention.head_count_kv"] ?: return null
            val headDim = metadata["$prefix.attention.key_length"] ?: return null
            if (kvHeads <= 0L || headDim <= 0L) return null
            return Math.multiplyExact(Math.multiplyExact(layers, kvHeads), Math.multiplyExact(headDim, 8L))
        }

        if (architecture == "qwen35") {
            val kvHeads = metadata["$prefix.attention.head_count_kv"] ?: return null
            val headDim = metadata["$prefix.attention.key_length"] ?: return null
            val interval = metadata["$prefix.full_attention_interval"] ?: return null
            if (kvHeads <= 0L || headDim <= 0L || interval <= 0L) return null
            val fullAttentionLayers = Math.addExact(layers, interval - 1L) / interval
            return Math.multiplyExact(
                Math.multiplyExact(Math.multiplyExact(fullAttentionLayers, kvHeads), headDim),
                8L
            )
        }

        val standardAttentionArchitectures = setOf(
            "llama", "mistral", "qwen2", "qwen3",
            "gemma", "gemma2", "gemma3", "phi3", "phi4",
            "mixtral", "starcoder2", "stablelm"
        )
        if (architecture !in standardAttentionArchitectures) return null

        val queryHeads = metadata["$prefix.attention.head_count"] ?: return null
        val kvHeads = metadata["$prefix.attention.head_count_kv"] ?: queryHeads
        val embeddingLength = metadata["$prefix.embedding_length"]
        val keyLength = metadata["$prefix.attention.key_length"]
            ?: embeddingLength?.takeIf { queryHeads > 0L && it % queryHeads == 0L }
                ?.div(queryHeads)
            ?: return null
        val valueLength = metadata["$prefix.attention.value_length"] ?: keyLength
        if (queryHeads <= 0L || kvHeads <= 0L || keyLength <= 0L || valueLength <= 0L) return null

        return Math.multiplyExact(
            Math.multiplyExact(layers, kvHeads),
            Math.multiplyExact(Math.addExact(keyLength, valueLength), 4L)
        )
    }
}
