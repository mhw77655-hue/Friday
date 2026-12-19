package ai.friday.assistant.model.storage

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GgufInspectorTest {
    @Test
    fun readsArchitectureAndTensorDirectoryWithoutLoadingWeights() {
        val file = File.createTempFile("friday-gguf-", ".gguf")
        try {
            file.writeBytes(validSingleTensorGguf())
            val result = GgufInspector.inspect(file)
            assertEquals("llama", result.architecture)
            assertEquals("Fixture", result.name)
            assertEquals(1L, result.tensorCount)
            assertEquals(2L, result.metadataCount)
            assertTrue(0L in result.tensorTypes)
            assertEquals(176L, result.fileBytes)
        } finally {
            file.delete()
        }
    }


    @Test
    fun capturesExactFNV1aFingerprintForChatTemplate() {
        val file = File.createTempFile("friday-gguf-template-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen35",
                    tensors = listOf(FixtureTensor("token_embd.weight", 8, 0L, 1088)),
                    chatTemplate = "abc"
                )
            )
            val inspection = GgufInspector.inspect(file)
            assertEquals("STRING", inspection.chatTemplateFormat)
            assertEquals(3L, inspection.chatTemplateBytes)
            assertEquals("e71fa2190541574b", inspection.chatTemplateFnv1a64)
            val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(inspection)
            assertTrue(reason?.contains("0xe71fa2190541574b") == true)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsUnknownTemplateBeforeLaunchingTheWorker() {
        val file = File.createTempFile("friday-gguf-template-unknown-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen35",
                    tensors = listOf(FixtureTensor("token_embd.weight", 8, 0L, 1088)),
                    chatTemplate = "custom qwen template"
                )
            )
            val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(GgufInspector.inspect(file))
            assertTrue(reason?.contains("chat-template fingerprint") == true)
            assertTrue(reason?.contains("0x") == true)
        } finally {
            file.delete()
        }
    }

    @Test
    fun acceptsPinnedQwen35UnslothTemplateFingerprint() {
        val inspection = GgufInspection(
            version = 3,
            architecture = "qwen35",
            name = "known-template",
            tensorCount = 1,
            metadataCount = 1,
            alignment = 32,
            fileBytes = 176,
            tensorTypes = setOf(8L),
            chatTemplateFormat = "STRING",
            chatTemplateFnv1a64 = "ec78de75eacfb478",
            chatTemplateBytes = 7816L
        )
        assertNull(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection))
    }

    @Test
    fun rejectsMissingTemplateMetadataForThePinnedWorker() {
        val inspection = GgufInspection(
            version = 3,
            architecture = "qwen35",
            name = "missing-template",
            tensorCount = 1,
            metadataCount = 1,
            alignment = 32,
            fileBytes = 176,
            tensorTypes = setOf(8L)
        )
        assertTrue(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection)?.contains("MISSING") == true)
    }
    @Test
    fun estimatesQwen35ResidentAndConvertedMatrixMemory() {
        val file = File.createTempFile("friday-gguf-q35-", ".gguf")
        try {
            file.writeBytes(qwen35MixedGguf())
            val profile = GgufInspector.inspect(file).runtimeMemoryProfile
            assertTrue(profile.hasCompleteEstimate)
            // Seven full-attention layers (28 / interval 4), with separate K and V buffers.
            assertEquals(57_344L, profile.contextBytesPerToken)
            assertEquals(1664L, profile.directWeightBytes)
            // Mismatched Q4_K gate + Q5_K up + Q6_K down become three Q8_0 matrices.
            assertEquals(3L * 1088L, profile.convertedWeightBytes)
            // GGUF uses gg_add_mat with ME_XROWS=0; legacy .asmbin embedding
            // tail rows are not resident allocations in this path.
            assertFalse(GgufInspector.inspect(file).q4kEmbeddingUnsupported)
            assertEquals(0L, profile.fileBackedWeightBytes)
            assertTrue(profile.auxiliaryBytes > 0L)
        } finally {
            file.delete()
        }
    }


    @Test
    fun detectsUnsupportedQ4KTokenEmbeddingForQwen35() {
        val file = File.createTempFile("friday-gguf-q35-q4emb-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen35",
                    tensors = listOf(FixtureTensor("token_embd.weight", 12, 0L, 576))
                )
            )
            val inspection = GgufInspector.inspect(file)
            assertTrue(inspection.q4kEmbeddingUnsupported)
            assertTrue(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection)?.contains("Q4_K") == true)
        } finally {
            file.delete()
        }
    }

    @Test
    fun marksUnknownTensorStorageAsIncompleteForConservativeAdmission() {
        val file = File.createTempFile("friday-gguf-unknown-", ".gguf")
        try {
            file.writeBytes(qwen35UnknownTensorGguf())
            val profile = GgufInspector.inspect(file).runtimeMemoryProfile
            assertEquals(1, profile.unknownTensorCount)
            assertTrue(!profile.hasCompleteEstimate)
        } finally {
            file.delete()
        }
    }


    @Test
    fun keepsContiguousQ8Qwen3TensorRunsAnonymousUntilNativeConversionIsVerified() {
        val file = File.createTempFile("friday-gguf-qwen3-map-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen3",
                    tensors = listOf(
                        FixtureTensor("blk.0.attn_q.weight", 8, 0L, 1088),
                        FixtureTensor("blk.0.attn_k.weight", 8, 1088L, 1088),
                        FixtureTensor("blk.0.attn_v.weight", 8, 2176L, 1088),
                        FixtureTensor("blk.0.ffn_gate.weight", 8, 3264L, 1088),
                        FixtureTensor("blk.0.ffn_up.weight", 8, 4352L, 1088),
                        FixtureTensor("blk.0.attn_output.weight", 8, 5440L, 1088),
                        FixtureTensor("blk.0.ffn_down.weight", 8, 6528L, 1088)
                    )
                )
            )
            val profile = GgufInspector.inspect(file).runtimeMemoryProfile
            assertTrue(profile.hasCompleteEstimate)
            assertEquals(229_376L, profile.contextBytesPerToken)
            assertEquals(7L * 1088L, profile.directWeightBytes)
            assertEquals(0L, profile.fileBackedWeightBytes)
            assertFalse(profile.fileBackedLayoutVerified)
        } finally {
            file.delete()
        }
    }

    @Test
    fun keepsQ8TokenEmbeddingAnonymousUntilNativeConversionIsVerified() {
        val file = File.createTempFile("friday-gguf-qwen3-embed-map-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen3",
                    tensors = listOf(
                        FixtureTensor("token_embd.weight", 8, 0L, 1088),
                        FixtureTensor("blk.0.attn_output.weight", 8, 1088L, 1088)
                    )
                )
            )
            val profile = GgufInspector.inspect(file).runtimeMemoryProfile
            assertTrue(profile.hasCompleteEstimate)
            // Both are standalone, byte-identical Q8_0 GGUF runs; the native
            // gg_plan path maps the embedding without the legacy .asmbin tail.
            assertEquals(2L * 1088L, profile.directWeightBytes)
            assertEquals(0L, profile.fileBackedWeightBytes)
            assertFalse(profile.fileBackedLayoutVerified)
        } finally {
            file.delete()
        }
    }

    @Test
    fun doesNotCountNoncontiguousFusedQkvAsFileBacked() {
        val file = File.createTempFile("friday-gguf-qwen3-gap-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen3",
                    tensors = listOf(
                        FixtureTensor("blk.0.attn_q.weight", 8, 0L, 1088),
                        FixtureTensor("blk.0.attn_k.weight", 8, 2176L, 1088),
                        FixtureTensor("blk.0.attn_v.weight", 8, 1088L, 1088),
                        FixtureTensor("blk.0.ffn_gate.weight", 8, 3264L, 1088),
                        FixtureTensor("blk.0.ffn_up.weight", 8, 4352L, 1088),
                        FixtureTensor("blk.0.attn_output.weight", 8, 5440L, 1088),
                        FixtureTensor("blk.0.ffn_down.weight", 8, 6528L, 1088)
                    )
                )
            )
            val profile = GgufInspector.inspect(file).runtimeMemoryProfile
            assertEquals(7L * 1088L, profile.directWeightBytes)
            assertEquals(0L, profile.fileBackedWeightBytes)
        } finally {
            file.delete()
        }
    }

    @Test
    fun neverCountsQ4KAsFileBackedEvenWhenItsRunsAreContiguous() {
        val file = File.createTempFile("friday-gguf-qwen3-q4k-", ".gguf")
        try {
            file.writeBytes(
                tensorFixture(
                    architecture = "qwen3",
                    tensors = listOf(
                        FixtureTensor("blk.0.attn_q.weight", 12, 0L, 576),
                        FixtureTensor("blk.0.attn_k.weight", 12, 576L, 576),
                        FixtureTensor("blk.0.attn_v.weight", 12, 1152L, 576),
                        FixtureTensor("blk.0.ffn_gate.weight", 12, 1728L, 576),
                        FixtureTensor("blk.0.ffn_up.weight", 12, 2304L, 576),
                        FixtureTensor("blk.0.attn_output.weight", 12, 2880L, 576),
                        FixtureTensor("blk.0.ffn_down.weight", 12, 3456L, 576)
                    )
                )
            )
            val profile = GgufInspector.inspect(file).runtimeMemoryProfile
            assertEquals(7L * 576L, profile.directWeightBytes)
            assertEquals(0L, profile.fileBackedWeightBytes)
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFileBackedAccountingWithoutVerifiedNativeLayout() {
        GgufRuntimeMemoryProfile(
            directWeightBytes = 64L,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 0L,
            unknownTensorCount = 0,
            fileBackedWeightBytes = 64L,
            fileBackedLayoutVerified = false,
            contextBytesPerToken = 8L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMagicOnlyFakeFixture() {
        val file = File.createTempFile("friday-gguf-fake-", ".gguf")
        try {
            file.writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46, 0x03, 0x00, 0x00, 0x00))
            GgufInspector.inspect(file)
        } finally {
            file.delete()
        }
    }


    private data class FixtureTensor(
        val name: String,
        val type: Int,
        val offset: Long,
        val storageBytes: Int
    )

    private fun qwen35MixedGguf(): ByteArray = tensorFixture(
        architecture = "qwen35",
        tensors = listOf(
            FixtureTensor("token_embd.weight", 8, 0L, 1088),
            FixtureTensor("blk.0.ffn_gate.weight", 12, 1088L, 576),
            FixtureTensor("blk.0.ffn_up.weight", 13, 1664L, 704),
            FixtureTensor("blk.0.attn_q.weight", 12, 2368L, 576),
            FixtureTensor("blk.0.ffn_down.weight", 14, 2944L, 840)
        )
    )

    private fun qwen35UnknownTensorGguf(): ByteArray = tensorFixture(
        architecture = "qwen35",
        tensors = listOf(FixtureTensor("mystery.weight", 999, 0L, 512))
    )

    private fun tensorFixture(
        architecture: String,
        tensors: List<FixtureTensor>,
        chatTemplate: String? = null
    ): ByteArray {
        val header = ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)
        header.put(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        header.putInt(3)
        header.putLong(tensors.size.toLong())
        val contextMetadataCount = if (architecture == "qwen35") 4L else 3L
        header.putLong(1L + contextMetadataCount + if (chatTemplate == null) 0L else 1L)
        putString(header, "general.architecture")
        header.putInt(8)
        putString(header, architecture)
        val prefix = if (architecture == "qwen35") "qwen35" else "qwen3"
        putString(header, "$prefix.block_count")
        header.putInt(4)
        header.putInt(28)
        if (architecture == "qwen35") {
            putString(header, "qwen35.full_attention_interval")
            header.putInt(4)
            header.putInt(4)
        }
        putString(header, "$prefix.attention.head_count_kv")
        header.putInt(4)
        header.putInt(8)
        putString(header, "$prefix.attention.key_length")
        header.putInt(4)
        header.putInt(128)
        if (chatTemplate != null) {
            putString(header, "tokenizer.chat_template")
            header.putInt(8)
            putString(header, chatTemplate)
        }
        tensors.forEach { tensor ->
            putString(header, tensor.name)
            header.putInt(2)
            header.putLong(256L)
            header.putLong(4L)
            header.putInt(tensor.type)
            header.putLong(tensor.offset)
        }
        val dataStart = ((header.position() + 31) / 32) * 32
        val dataBytes = tensors.maxOf { (it.offset + it.storageBytes).toInt() }
        val output = ByteBuffer.allocate(dataStart + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        header.flip()
        output.put(header)
        while (output.position() < dataStart) output.put(0.toByte())
        return output.array()
    }

    private fun validSingleTensorGguf(): ByteArray {
        val bytes = ByteBuffer.allocate(176).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        bytes.putInt(3)
        bytes.putLong(1L) // tensor count
        bytes.putLong(2L) // metadata count
        putString(bytes, "general.architecture")
        bytes.putInt(8) // string
        putString(bytes, "llama")
        putString(bytes, "general.name")
        bytes.putInt(8)
        putString(bytes, "Fixture")
        putString(bytes, "weight")
        bytes.putInt(1) // dimensions
        bytes.putLong(4L)
        bytes.putInt(0) // F32
        bytes.putLong(0L) // tensor data offset
        while (bytes.position() < 160) bytes.put(0)
        bytes.putFloat(1f)
        bytes.putFloat(2f)
        bytes.putFloat(3f)
        bytes.putFloat(4f)
        return bytes.array()
    }

    private fun putString(buffer: ByteBuffer, value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        buffer.putLong(encoded.size.toLong())
        buffer.put(encoded)
    }
}
