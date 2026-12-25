package ai.friday.assistant.model.storage

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Bounded-memory converter for the pinned Qwen3 0.6B Q8_0 artifact.
 *
 * This intentionally accepts only the exact Qwen3 layout that Friday ships:
 * Q8_0 embedding/projection matrices and F32 norm vectors. Other GGUF
 * quantizations, Qwen3.5, untied output heads and big-endian GGUF are rejected.
 * Tensor payloads are read one row at a time; no model-sized byte array is made.
 */
internal object GgufToAsmbinConverter {
    internal data class Result(
        val file: File,
        val bytes: Long,
        val sha256: String,
        val tensorCount: Int
    )

    private const val Q8_0_TYPE = 8L
    private const val F32_TYPE = 0L
    private const val Q8_0_VALUES_BYTES = 32
    private const val Q8_0_SCALE_BYTES = 2
    private const val Q8_0_BLOCK_BYTES = 34
    private const val TOKEN_NORMAL = 1L
    private const val TOKEN_UNUSED = 5L
    private const val HASH_BITS = 19
    private const val HASH_SIZE = 1 shl HASH_BITS
    private const val HASH_MASK = HASH_SIZE - 1
    private const val HASH_ENTRY_BYTES = 16
    private val FIB_MULT = 0x9E3779B97F4A7C15UL.toLong()
    private const val BOS_ID = 151643
    private const val EOS_ID = 151645

    internal fun reorderQ8_0Row(ggufRow: ByteArray, elements: Int): ByteArray {
        require(elements > 0 && elements % 32 == 0) {
            "Q8_0 row elements must be a positive multiple of 32."
        }
        val blockCount = elements / 32
        val expectedBytes = Math.multiplyExact(blockCount, Q8_0_BLOCK_BYTES)
        require(ggufRow.size == expectedBytes) {
            "GGUF Q8_0 row has an invalid block length."
        }
        val nativeRow = ByteArray(expectedBytes)
        repeat(blockCount) { block ->
            val sourceOffset = block * Q8_0_BLOCK_BYTES
            // Native rows are split: K int8 values first, then all K/32 fp16 scales.
            System.arraycopy(
                ggufRow,
                sourceOffset + Q8_0_SCALE_BYTES,
                nativeRow,
                block * 32,
                Q8_0_VALUES_BYTES
            )
            System.arraycopy(
                ggufRow,
                sourceOffset,
                nativeRow,
                elements + block * Q8_0_SCALE_BYTES,
                Q8_0_SCALE_BYTES
            )
        }
        return nativeRow
    }

    /**
     * Write a complete Qwen3 v2 .asmbin into a sibling temporary file, hash
     * the finished bytes, then atomically promote it. The caller must still
     * persist and verify the returned digest before selecting this artifact.
     */
    internal fun convertQwen3Q8_0(
        sourceFile: File,
        source: GgufNativeConversionSource,
        destination: File,
        maxSequenceLength: Int = 4096
    ): Result {
        validateSource(sourceFile, source, destination, maxSequenceLength)
        val parent = destination.absoluteFile.parentFile
            ?: throw IllegalArgumentException("Native model destination has no parent directory.")
        require(parent.isDirectory || parent.mkdirs()) {
            "Friday could not create its private native-model directory."
        }
        val temp = File(parent, destination.name + ".converting")
        require(temp.canonicalFile.parentFile == parent.canonicalFile) {
            "Native conversion temporary escaped the model vault."
        }
        if (temp.exists()) require(temp.delete()) { "Could not clear an abandoned conversion temporary." }

        try {
            RandomAccessFile(sourceFile, "r").use { input ->
                RandomAccessFile(temp, "rw").use { output ->
                    output.setLength(0L)
                    writeZeroes(output, HEADER_BYTES.toLong())
                    val tokenizerOffset = pad64(output)
                    writeTokenizerBlob(output, source.tokens, source.tokenTypes, source.merges)
                    val embeddingOffset = pad64(output)
                    writeQ8Matrix(input, output, source, "token_embd.weight",
                        source.metadataLongs.required("qwen3.embedding_length").toInt(),
                        source.tokens.size)
                    val layersOffset = pad64(output)
                    val dim = source.metadataLongs.required("qwen3.embedding_length").toInt()
                    val hidden = source.metadataLongs.required("qwen3.feed_forward_length").toInt()
                    val layerCount = source.metadataLongs.required("qwen3.block_count").toInt()
                    val heads = source.metadataLongs.required("qwen3.attention.head_count").toInt()
                    val kvHeads = source.metadataLongs.required("qwen3.attention.head_count_kv").toInt()
                    val headDim = source.metadataLongs.required("qwen3.attention.key_length").toInt()
                    val strideStart = output.filePointer
                    var layerStride = 0L
                    repeat(layerCount) { layer ->
                        val layerStart = pad64(output)
                        val prefix = "blk.$layer."
                        writeF32Vector(input, output, source, prefix + "attn_norm.weight", dim)
                        writeF32Vector(input, output, source, prefix + "attn_q_norm.weight", headDim)
                        writeF32Vector(input, output, source, prefix + "attn_k_norm.weight", headDim)
                        writeF32Vector(input, output, source, prefix + "ffn_norm.weight", dim)
                        val matrices = listOf(
                            Triple("attn_q", heads * headDim, dim),
                            Triple("attn_k", kvHeads * headDim, dim),
                            Triple("attn_v", kvHeads * headDim, dim),
                            Triple("attn_output", dim, heads * headDim),
                            Triple("ffn_gate", hidden, dim),
                            Triple("ffn_up", hidden, dim),
                            Triple("ffn_down", dim, hidden)
                        )
                        matrices.forEach { (name, rows, columns) ->
                            pad64(output)
                            writeQ8Matrix(input, output, source, prefix + name + ".weight", columns, rows)
                        }
                        layerStride = pad64(output) - layerStart
                    }
                    check(output.filePointer > strideStart && layerStride > 0L) {
                        "Native layer layout was not emitted."
                    }
                    val normOffset = pad64(output)
                    writeF32Vector(input, output, source, "output_norm.weight", dim)
                    val fileSize = pad64(output)
                    val contextLength = source.metadataLongs.required("qwen3.context_length")
                    val epsilon = source.metadataFloats.required("qwen3.attention.layer_norm_rms_epsilon")
                    val ropeBase = source.metadataFloats.required("qwen3.rope.freq_base")
                    val header = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
                    header.put(byteArrayOf(0x41, 0x53, 0x4d, 0x4c)) // ASML
                    header.putInt(2)
                    header.putInt(dim)
                    header.putInt(hidden)
                    header.putInt(layerCount)
                    header.putInt(heads)
                    header.putInt(kvHeads)
                    header.putInt(headDim)
                    header.putInt(source.tokens.size)
                    header.putInt(minOf(maxSequenceLength.toLong(), contextLength).toInt())
                    header.putFloat(epsilon)
                    header.putFloat(ropeBase)
                    // ASMBIN v2 header order follows the native format: EOS, then BOS.
                    header.putInt(EOS_ID)
                    header.putInt(BOS_ID)
                    header.putInt(HASH_MASK)
                    header.putInt(1 or 2 or 4) // tied embeddings, QK norm, FP16 Q8 scales
                    header.putLong(tokenizerOffset)
                    header.putLong(embeddingOffset)
                    header.putLong(layersOffset)
                    header.putLong(layerStride)
                    header.putLong(normOffset)
                    header.putLong(fileSize)
                    header.putInt(0) // Q4_K layer mask
                    header.put(ByteArray(12))
                    check(header.position() == HEADER_BYTES) { "Native header layout size mismatch." }
                    output.seek(0L)
                    output.write(header.array())
                    output.fd.sync()
                }
            }
            val digest = sha256(temp)
            val size = temp.length()
            check(size >= HEADER_BYTES && size % 64L == 0L) {
                "Native artifact size/alignment verification failed."
            }
            require(!destination.exists()) {
                "Native artifact destination already exists; use a new immutable artifact name."
            }
            check(temp.renameTo(destination)) {
                "Could not atomically promote the verified native artifact."
            }
            return Result(destination, size, digest, source.tensors.size)
        } catch (failure: Throwable) {
            temp.delete()
            throw failure
        }
    }

    private fun validateSource(
        sourceFile: File,
        source: GgufNativeConversionSource,
        destination: File,
        maxSequenceLength: Int
    ) {
        require(sourceFile.isFile && sourceFile.canRead()) { "GGUF source is missing or unreadable." }
        require(sourceFile.canonicalFile != destination.canonicalFile) { "Source and native destination must differ." }
        require(source.architecture == "qwen3" && source.version == 3 && source.littleEndian) {
            "Only little-endian GGUF v3 Qwen3 is supported by this converter."
        }
        require(maxSequenceLength in 128..4096) { "Native context limit must be in 128..4096." }
        require(source.fileBytes == sourceFile.length() && source.dataStart in 1..source.fileBytes) {
            "GGUF source changed after inspection."
        }
        val dim = source.metadataLongs.required("qwen3.embedding_length").toIntExact()
        val hidden = source.metadataLongs.required("qwen3.feed_forward_length").toIntExact()
        val layers = source.metadataLongs.required("qwen3.block_count").toIntExact()
        val heads = source.metadataLongs.required("qwen3.attention.head_count").toIntExact()
        val kvHeads = source.metadataLongs.required("qwen3.attention.head_count_kv").toIntExact()
        val headDim = source.metadataLongs.required("qwen3.attention.key_length").toIntExact()
        require(dim > 0 && hidden > 0 && layers > 0 && heads > 0 && kvHeads > 0 && headDim > 0)
        require(source.tokens.isNotEmpty() && source.tokens.size == source.tokenTypes.size) {
            "GGUF tokenizer token and token-type tables are missing or inconsistent."
        }
        require(source.metadataLongs.required("qwen3.context_length") > 0L)
        require(source.metadataLongs.required("tokenizer.ggml.bos_token_id") == BOS_ID.toLong())
        require(source.metadataLongs.required("tokenizer.ggml.eos_token_id") == EOS_ID.toLong())
        require(source.tokens[BOS_ID].contentEquals("<|endoftext|>".toByteArray(Charsets.UTF_8)))
        require(source.tokens[EOS_ID].contentEquals("<|im_end|>".toByteArray(Charsets.UTF_8)))
        require(source.merges.size < HASH_SIZE) { "Tokenizer merge table exceeds the native hash-table capacity." }
        require(source.tensors.keys.none { it == "output.weight" }) {
            "Untied Qwen3 output heads are not supported by the pinned native format."
        }
        val expected = mutableListOf<Pair<String, Pair<Int, Int>>>()
        expected += "token_embd.weight" to (dim to source.tokens.size)
        repeat(layers) { layer ->
            val p = "blk.$layer."
            expected += p + "attn_q.weight" to (dim to heads * headDim)
            expected += p + "attn_k.weight" to (dim to kvHeads * headDim)
            expected += p + "attn_v.weight" to (dim to kvHeads * headDim)
            expected += p + "attn_output.weight" to (heads * headDim to dim)
            expected += p + "ffn_gate.weight" to (dim to hidden)
            expected += p + "ffn_up.weight" to (dim to hidden)
            expected += p + "ffn_down.weight" to (hidden to dim)
        }
        expected.forEach { (name, shape) ->
            val tensor = source.tensors[name] ?: throw IllegalArgumentException("Required Qwen3 tensor is missing: $name")
            require(tensor.type == Q8_0_TYPE && tensor.dimensions == listOf(shape.first.toLong(), shape.second.toLong())) {
                "Tensor $name is not in the supported Q8_0 [K,M] layout."
            }
            require(tensor.storageBytes == q8StorageBytes(shape.first, shape.second)) {
                "Tensor $name has an inconsistent Q8_0 storage length."
            }
        }
        val normNames = buildList {
            add("output_norm.weight" to dim)
            repeat(layers) { layer ->
                val p = "blk.$layer."
                add(p + "attn_norm.weight" to dim)
                add(p + "attn_q_norm.weight" to headDim)
                add(p + "attn_k_norm.weight" to headDim)
                add(p + "ffn_norm.weight" to dim)
            }
        }
        normNames.forEach { (name, length) ->
            val tensor = source.tensors[name] ?: throw IllegalArgumentException("Required Qwen3 norm is missing: $name")
            require(tensor.type == F32_TYPE && tensor.dimensions == listOf(length.toLong()) &&
                tensor.storageBytes == Math.multiplyExact(length.toLong(), 4L)) {
                "Tensor $name is not a supported F32 norm vector."
            }
        }
        require(source.tensors.size == expected.size + normNames.size) {
            "The GGUF tensor set contains tensors outside the pinned Qwen3 native layout."
        }
    }

    private fun writeQ8Matrix(
        input: RandomAccessFile,
        output: RandomAccessFile,
        source: GgufNativeConversionSource,
        name: String,
        columns: Int,
        rows: Int
    ) {
        require(columns > 0 && columns % 32 == 0 && rows > 0)
        val tensor = requireNotNull(source.tensors[name])
        val rowBytes = Math.multiplyExact(columns / 32, Q8_0_BLOCK_BYTES)
        val sourceOffset = Math.addExact(source.dataStart, tensor.offset)
        val end = Math.addExact(sourceOffset, Math.multiplyExact(rowBytes.toLong(), rows.toLong()))
        require(sourceOffset >= source.dataStart && end <= source.fileBytes) {
            "Tensor $name extends beyond the GGUF source."
        }
        val row = ByteArray(rowBytes)
        input.seek(sourceOffset)
        repeat(rows) {
            input.readFully(row)
            output.write(reorderQ8_0Row(row, columns))
        }
    }

    private fun writeF32Vector(
        input: RandomAccessFile,
        output: RandomAccessFile,
        source: GgufNativeConversionSource,
        name: String,
        elements: Int
    ) {
        val tensor = requireNotNull(source.tensors[name])
        val bytes = Math.multiplyExact(elements.toLong(), 4L)
        val start = Math.addExact(source.dataStart, tensor.offset)
        require(tensor.type == F32_TYPE && tensor.dimensions == listOf(elements.toLong()) &&
            tensor.storageBytes == bytes && start >= source.dataStart && start + bytes <= source.fileBytes) {
            "Tensor $name is not a bounded F32 vector."
        }
        input.seek(start)
        copyExactly(input, output, bytes)
    }

    private fun writeTokenizerBlob(
        output: RandomAccessFile,
        tokens: List<ByteArray>,
        tokenTypes: List<Long>,
        merges: List<ByteArray>
    ) {
        val blobStart = output.filePointer
        val ids = HashMap<String, Int>(tokens.size * 2)
        tokens.forEachIndexed { index, token -> ids.putIfAbsent(token.asLatin1Key(), index) }
        val byteToUnicode = byteToUnicode()
        val unicodeToByte = byteToUnicode.entries.associate { (byteValue, codePoint) -> codePoint to byteValue }
        val rawTokens = ArrayList<ByteArray>(tokens.size)
        var tokenByteCount = 0L
        tokens.forEachIndexed { index, token ->
            val raw = when (tokenTypes[index]) {
                TOKEN_NORMAL -> {
                    val text = token.toString(Charsets.UTF_8)
                    val bytes = ByteArray(text.codePointCount(0, text.length))
                    var at = 0
                    var offset = 0
                    while (offset < text.length) {
                        val cp = text.codePointAt(offset)
                        bytes[at++] = (unicodeToByte[cp]
                            ?: throw IllegalArgumentException("Tokenizer token contains an unknown byte-unicode code point.")).toByte()
                        offset += Character.charCount(cp)
                    }
                    bytes
                }
                TOKEN_UNUSED -> ByteArray(0)
                else -> token.copyOf()
            }
            tokenByteCount = Math.addExact(tokenByteCount, raw.size.toLong())
            require(tokenByteCount <= 0xffffffffL) { "Tokenizer byte table exceeds the native 32-bit offset limit." }
            rawTokens += raw
        }

        val byteToToken = IntArray(256)
        repeat(256) { byte ->
            val tokenText = String(Character.toChars(byteToUnicode.getValue(byte)))
            byteToToken[byte] = ids[tokenText.toByteArray(Charsets.UTF_8).asLatin1Key()]
                ?: throw IllegalArgumentException("Tokenizer vocabulary is missing a required byte token.")
        }

        val vocab = tokens.size
        val offsetsBytes = Math.multiplyExact(vocab + 1, 4)
        val offByteToToken = 64L
        val offOffsets = align64(offByteToToken + 1024L)
        val offTokenBytes = align64(offOffsets + offsetsBytes)
        val offHash = align64(offTokenBytes + tokenByteCount)
        val blobSize = align64(offHash + HASH_SIZE.toLong() * HASH_ENTRY_BYTES)
        writeLongLe(output, offByteToToken)
        writeLongLe(output, offOffsets)
        writeLongLe(output, offTokenBytes)
        writeLongLe(output, offHash)
        writeZeroes(output, (offByteToToken - 32L))
        byteToToken.forEach { writeIntLe(output, it) }
        writeZeroes(output, offOffsets - (offByteToToken + 1024L))
        val offsets = ByteBuffer.allocate(offsetsBytes).order(ByteOrder.LITTLE_ENDIAN)
        var cumulative = 0L
        offsets.putInt(0)
        rawTokens.forEach { raw ->
            cumulative += raw.size
            offsets.putInt(cumulative.toInt())
        }
        output.write(offsets.array())
        writeZeroes(output, offTokenBytes - (offOffsets + offsetsBytes))
        rawTokens.forEach { output.write(it) }
        writeZeroes(output, offHash - (offTokenBytes + tokenByteCount))

        // The hash table is initialized on disk, not in an 8 MiB heap array.
        val empty = ByteArray(64 * 1024)
        for (i in 0 until empty.size step HASH_ENTRY_BYTES) {
            empty[i + 12] = 0xff.toByte()
            empty[i + 13] = 0xff.toByte()
            empty[i + 14] = 0xff.toByte()
            empty[i + 15] = 0xff.toByte()
        }
        var remaining = HASH_SIZE.toLong() * HASH_ENTRY_BYTES
        while (remaining > 0L) {
            val n = minOf(remaining, empty.size.toLong()).toInt()
            output.write(empty, 0, n)
            remaining -= n
        }
        val hashEnd = output.filePointer
        val entry = ByteBuffer.allocate(HASH_ENTRY_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        merges.forEachIndexed { rank, merge ->
            val separator = merge.indexOf(' '.code.toByte())
            require(separator > 0 && separator < merge.lastIndex &&
                !containsByteFrom(merge, ' '.code.toByte(), separator + 1)) {
                "Tokenizer merge entry has an invalid byte-pair encoding."
            }
            val left = ids[merge.copyOfRange(0, separator).asLatin1Key()]
                ?: throw IllegalArgumentException("Tokenizer merge references a missing left token.")
            val right = ids[merge.copyOfRange(separator + 1, merge.size).asLatin1Key()]
                ?: throw IllegalArgumentException("Tokenizer merge references a missing right token.")
            val merged = ids[(merge.copyOfRange(0, separator) + merge.copyOfRange(separator + 1, merge.size)).asLatin1Key()]
                ?: throw IllegalArgumentException("Tokenizer merge references a missing merged token.")
            val key = (left.toLong() shl 32) or (right.toLong() and 0xffffffffL)
            var slot = ((key * FIB_MULT) ushr (64 - HASH_BITS)).toInt() and HASH_MASK
            while (true) {
                val rankOffset = blobStart + offHash + slot.toLong() * HASH_ENTRY_BYTES + 12L
                output.seek(rankOffset)
                val existingRank = readIntLe(output)
                if (existingRank == -1) {
                    entry.clear()
                    entry.putLong(key).putInt(merged).putInt(rank)
                    output.seek(blobStart + offHash + slot.toLong() * HASH_ENTRY_BYTES)
                    output.write(entry.array())
                    break
                }
                slot = (slot + 1) and HASH_MASK
            }
        }
        output.seek(hashEnd)
        writeZeroes(output, blobStart + blobSize - hashEnd)
    }

    internal fun containsByteFrom(bytes: ByteArray, value: Byte, startIndex: Int): Boolean =
        (startIndex.coerceAtLeast(0) until bytes.size).any { bytes[it] == value }

    private fun byteToUnicode(): Map<Int, Int> {
        val bytes = ArrayList<Int>()
        (33..126).forEach(bytes::add)
        (161..172).forEach(bytes::add)
        (174..255).forEach(bytes::add)
        val codePoints = bytes.toMutableList()
        var extra = 0
        repeat(256) { value ->
            if (value !in bytes) {
                bytes += value
                codePoints += 256 + extra
                extra++
            }
        }
        return bytes.indices.associate { bytes[it] to codePoints[it] }
    }

    private fun q8StorageBytes(columns: Int, rows: Int): Long =
        Math.multiplyExact(Math.multiplyExact(columns.toLong() / 32L, Q8_0_BLOCK_BYTES.toLong()), rows.toLong())

    private fun Map<String, Long>.required(key: String): Long =
        this[key] ?: throw IllegalArgumentException("GGUF is missing required metadata: $key")

    private fun Map<String, Float>.required(key: String): Float =
        this[key]?.takeIf { it.isFinite() && it > 0f }
            ?: throw IllegalArgumentException("GGUF is missing valid metadata: $key")

    private fun Long.toIntExact(): Int {
        require(this in 1..Int.MAX_VALUE.toLong()) { "GGUF dimension exceeds the supported integer range." }
        return toInt()
    }

    private fun ByteArray.asLatin1Key(): String = String(this, Charsets.ISO_8859_1)

    private fun align64(value: Long): Long = Math.addExact(value, 63L) and -64L

    private fun pad64(file: RandomAccessFile): Long {
        val target = align64(file.filePointer)
        writeZeroes(file, target - file.filePointer)
        return target
    }

    private fun writeZeroes(file: RandomAccessFile, count: Long) {
        require(count >= 0L)
        val zeroes = ByteArray(8192)
        var left = count
        while (left > 0L) {
            val n = minOf(left, zeroes.size.toLong()).toInt()
            file.write(zeroes, 0, n)
            left -= n
        }
    }

    private fun copyExactly(input: RandomAccessFile, output: RandomAccessFile, count: Long) {
        val buffer = ByteArray(64 * 1024)
        var remaining = count
        while (remaining > 0L) {
            val n = minOf(remaining, buffer.size.toLong()).toInt()
            input.readFully(buffer, 0, n)
            output.write(buffer, 0, n)
            remaining -= n
        }
    }

    private fun writeIntLe(file: RandomAccessFile, value: Int) {
        file.write(value and 0xff)
        file.write((value ushr 8) and 0xff)
        file.write((value ushr 16) and 0xff)
        file.write((value ushr 24) and 0xff)
    }

    private fun writeLongLe(file: RandomAccessFile, value: Long) {
        repeat(8) { shift -> file.write(((value ushr (shift * 8)) and 0xffL).toInt()) }
    }

    private fun readIntLe(file: RandomAccessFile): Int {
        val a = file.read()
        val b = file.read()
        val c = file.read()
        val d = file.read()
        require(a >= 0 && b >= 0 && c >= 0 && d >= 0) { "Native tokenizer hash table is truncated." }
        return a or (b shl 8) or (c shl 16) or (d shl 24)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private const val HEADER_BYTES = 128
}
