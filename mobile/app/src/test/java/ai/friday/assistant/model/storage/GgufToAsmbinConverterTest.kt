package ai.friday.assistant.model.storage

import ai.friday.assistant.symbiosis.ModelWorkingSetEstimate

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GgufToAsmbinConverterTest {
    @Test
    fun tokenizerMergeSeparatorScanRejectsAdditionalSpaces() {
        val space = ' '.code.toByte()
        assertFalse(GgufToAsmbinConverter.containsByteFrom("a b".toByteArray(), space, 2))
        assertTrue(GgufToAsmbinConverter.containsByteFrom("a b c".toByteArray(), space, 2))
        assertFalse(GgufToAsmbinConverter.containsByteFrom(byteArrayOf(), space, 0))
    }

    @Test
    fun q8_0RowsStoreAllQuantizedValuesBeforeAllBlockScales() {
        val gguf = ByteArray(68)
        gguf[0] = 0x34
        gguf[1] = 0x12
        for (i in 0 until 32) gguf[2 + i] = (i + 1).toByte()
        gguf[34] = 0x78
        gguf[35] = 0x56
        for (i in 0 until 32) gguf[36 + i] = (i + 33).toByte()

        // Native gg_q8_rows layout is [K int8 values][K/32 fp16 scales].
        val expected = ByteArray(68)
        for (i in 0 until 32) expected[i] = (i + 1).toByte()
        for (i in 0 until 32) expected[32 + i] = (i + 33).toByte()
        expected[64] = 0x34
        expected[65] = 0x12
        expected[66] = 0x78
        expected[67] = 0x56

        assertTrue(expected.contentEquals(GgufToAsmbinConverter.reorderQ8_0Row(gguf, elements = 64)))
    }

    @Test
    fun q8_0RowRejectsPartialBlocks() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            GgufToAsmbinConverter.reorderQ8_0Row(ByteArray(33), elements = 32)
        }
    }

    @Test
    fun convertsCompleteSyntheticQwen3IntoAlignedNativeArtifact() {
        val directory = Files.createTempDirectory("friday-asmbin-test").toFile()
        try {
            val sourceFile = File(directory, "source.gguf")
            val outputFile = File(directory, "native.asmbin")
            val vocab = 151_646
            val dim = 32
            val hidden = 32
            val layers = 1
            val headDim = 32
            val tokens = MutableList(vocab) { ByteArray(0) }
            val tokenTypes = MutableList(vocab) { 5L }
            val byteMap = byteToUnicodeForTest()
            byteMap.forEach { (byteValue, codePoint) ->
                tokens[byteValue] = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8)
                tokenTypes[byteValue] = 1L
            }
            tokens[151_643] = "<|endoftext|>".toByteArray()
            tokenTypes[151_643] = 3L
            tokens[151_645] = "<|im_end|>".toByteArray()
            tokenTypes[151_645] = 3L
            tokens[256] = "ab".toByteArray()
            tokenTypes[256] = 1L

            val tensorSpecs = linkedMapOf<String, Pair<List<Long>, Long>>()
            fun q8(name: String, columns: Int, rows: Int) {
                tensorSpecs[name] = listOf(columns.toLong(), rows.toLong()) to
                    (rows.toLong() * (columns.toLong() / 32L) * 34L)
            }
            fun f32(name: String, count: Int) {
                tensorSpecs[name] = listOf(count.toLong()) to count.toLong() * 4L
            }
            q8("token_embd.weight", dim, vocab)
            val prefix = "blk.0."
            f32(prefix + "attn_norm.weight", dim)
            f32(prefix + "attn_q_norm.weight", headDim)
            f32(prefix + "attn_k_norm.weight", headDim)
            f32(prefix + "ffn_norm.weight", dim)
            q8(prefix + "attn_q.weight", dim, 32)
            q8(prefix + "attn_k.weight", dim, 32)
            q8(prefix + "attn_v.weight", dim, 32)
            q8(prefix + "attn_output.weight", 32, dim)
            q8(prefix + "ffn_gate.weight", dim, hidden)
            q8(prefix + "ffn_up.weight", dim, hidden)
            q8(prefix + "ffn_down.weight", hidden, dim)
            f32("output_norm.weight", dim)

            val descriptors = linkedMapOf<String, GgufTensorDescriptor>()
            var nextOffset = 0L
            tensorSpecs.forEach { (name, spec) ->
                nextOffset = (nextOffset + 31L) and -32L
                descriptors[name] = GgufTensorDescriptor(
                    name = name,
                    dimensions = spec.first,
                    type = if (spec.first.size == 1) 0L else 8L,
                    offset = nextOffset,
                    storageBytes = spec.second
                )
                nextOffset += spec.second
            }
            val dataStart = 64L
            RandomAccessFile(sourceFile, "rw").use { file ->
                file.setLength(dataStart + nextOffset)
                descriptors.values.forEach { tensor ->
                    file.seek(dataStart + tensor.offset)
                    val bytes = tensor.storageBytes!!.toInt()
                    if (tensor.type == 8L) {
                        file.write(ByteArray(bytes) { (it * 17).toByte() })
                    } else {
                        val vector = ByteBuffer.allocate(bytes).order(ByteOrder.LITTLE_ENDIAN)
                        repeat(bytes / 4) { vector.putFloat(1.0f) }
                        file.write(vector.array())
                    }
                }
                file.fd.sync()
            }

            val source = GgufNativeConversionSource(
                version = 3,
                architecture = "qwen3",
                littleEndian = true,
                alignment = 32L,
                dataStart = dataStart,
                fileBytes = sourceFile.length(),
                metadataLongs = mapOf(
                    "qwen3.embedding_length" to dim.toLong(),
                    "qwen3.feed_forward_length" to hidden.toLong(),
                    "qwen3.block_count" to layers.toLong(),
                    "qwen3.attention.head_count" to 1L,
                    "qwen3.attention.head_count_kv" to 1L,
                    "qwen3.attention.key_length" to headDim.toLong(),
                    "qwen3.context_length" to 4096L,
                    "tokenizer.ggml.bos_token_id" to 151_643L,
                    "tokenizer.ggml.eos_token_id" to 151_645L
                ),
                metadataFloats = mapOf(
                    "qwen3.attention.layer_norm_rms_epsilon" to 1.0e-6f,
                    "qwen3.rope.freq_base" to 100000.0f
                ),
                tokens = tokens,
                tokenTypes = tokenTypes,
                merges = listOf("a b".toByteArray()),
                tensors = descriptors
            )

            val result = GgufToAsmbinConverter.convertQwen3Q8_0(sourceFile, source, outputFile)
            val header = ByteArray(128)
            RandomAccessFile(outputFile, "r").use { it.readFully(header) }
            val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            assertTrue(header.copyOfRange(0, 4).contentEquals(byteArrayOf(0x41, 0x53, 0x4d, 0x4c)))
            assertEquals(2, fields.getInt(4))
            assertEquals(dim, fields.getInt(8))
            assertEquals(vocab, fields.getInt(32))
            // Native ASMBIN v2 header stores EOS before BOS, matching the pinned format oracle.
            assertEquals(151_645, fields.getInt(48))
            assertEquals(151_643, fields.getInt(52))
            val tokenizerOffset = fields.getLong(64)
            assertEquals(128L, tokenizerOffset)
            val tokenizerHeader = ByteArray(32)
            RandomAccessFile(outputFile, "r").use { file ->
                file.seek(tokenizerOffset)
                file.readFully(tokenizerHeader)
            }
            val tokenizerFields = ByteBuffer.wrap(tokenizerHeader).order(ByteOrder.LITTLE_ENDIAN)
            val hashOffset = tokenizerFields.getLong(24)
            val mergeKey = (97L shl 32) or 98L
            val slot = ((mergeKey * -7046029254386353131L) ushr 45).toInt() and ((1 shl 19) - 1)
            RandomAccessFile(outputFile, "r").use { file ->
                file.seek(tokenizerOffset + hashOffset + slot.toLong() * 16L)
                assertEquals(mergeKey, java.lang.Long.reverseBytes(file.readLong()))
                assertEquals(256, Integer.reverseBytes(file.readInt()))
                assertEquals(0, Integer.reverseBytes(file.readInt()))
            }
            assertEquals(outputFile.length(), fields.getLong(104))
            assertEquals(outputFile.length(), result.bytes)
            assertEquals(13, result.tensorCount)
            assertEquals(64, result.sha256.length)
            assertEquals(0L, outputFile.length() % 64L)
            assertTrue(outputFile.isFile)
            assertTrue(sourceFile.isFile)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun byteToUnicodeForTest(): Map<Int, Int> {
        val bytes = mutableListOf<Int>()
        bytes.addAll(33..126)
        bytes.addAll(161..172)
        bytes.addAll(174..255)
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
    @Test
    fun rawGgufAndUnprovenWorkingSetsCannotClaimFileBackedBytes() {
        assertTrue(runCatching {
            GgufRuntimeMemoryProfile(
                directWeightBytes = 1_000L,
                auxiliaryBytes = 100L,
                fileBackedWeightBytes = 1_000L
            )
        }.isFailure)
        assertTrue(runCatching {
            ModelWorkingSetEstimate(
                modelFileBytes = 1_100L,
                directWeightBytes = 1_000L,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 100L,
                complete = true,
                fileBackedWeightBytes = 1_000L
            )
        }.isFailure)
    }

}
