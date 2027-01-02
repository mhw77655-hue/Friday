package ai.friday.assistant.model.storage

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LlamaCppGgufMemoryPreflightTest {
    @Test
    fun standardLlamaArchitectureGetsConservativeKvCacheAndWholeFileAccounting() {
        withFixture("llama", tensorType = 0) { file ->
            val inspected = GgufInspector.inspectForLlamaCpp(file)
            val profile = inspected.runtimeMemoryProfile
            assertEquals("llama", inspected.architecture)
            assertEquals(file.length(), profile.directWeightBytes)
            assertEquals(0L, profile.convertedWeightBytes)
            assertEquals(0L, profile.fileBackedWeightBytes)
            assertEquals(256L, profile.contextBytesPerToken)
            assertTrue(profile.conservativeFullFileAccounting)
            assertTrue(profile.hasCompleteEstimate)
        }
    }

    @Test
    fun unknownTensorStorageTypeCanStillBeAdmittedByFullFileUpperBound() {
        withFixture("mistral", tensorType = 999) { file ->
            val ordinary = GgufInspector.inspect(file).runtimeMemoryProfile
            assertEquals(1, ordinary.unknownTensorCount)
            assertFalse(ordinary.hasCompleteEstimate)

            val llama = GgufInspector.inspectForLlamaCpp(file).runtimeMemoryProfile
            assertEquals(1, llama.unknownTensorCount)
            assertEquals(file.length(), llama.directWeightBytes)
            assertTrue(llama.conservativeFullFileAccounting)
            assertTrue(llama.hasCompleteEstimate)
        }
    }

    @Test
    fun missingKvHeadCountFallsBackToFullAttentionHeadCount() {
        withFixture("gemma2", tensorType = 0, includeKvHeadCount = false) { file ->
            val profile = GgufInspector.inspectForLlamaCpp(file).runtimeMemoryProfile
            assertEquals(512L, profile.contextBytesPerToken)
            assertTrue(profile.hasCompleteEstimate)
        }
    }

    @Test
    fun unsupportedArchitectureDoesNotReceiveAnInventedKvEstimate() {
        withFixture("deepseek2", tensorType = 0) { file ->
            val profile = GgufInspector.inspectForLlamaCpp(file).runtimeMemoryProfile
            assertNotNull(profile)
            assertNull(profile.contextBytesPerToken)
            assertTrue(profile.conservativeFullFileAccounting)
            assertFalse(profile.hasCompleteEstimate)
        }
    }

    private fun withFixture(
        architecture: String,
        tensorType: Int,
        includeKvHeadCount: Boolean = true,
        blockCount: Int = 2,
        headCount: Int = 4,
        kvHeadCount: Int = 2,
        keyLength: Int = 8,
        valueLength: Int = 8,
        block: (File) -> Unit
    ) {
        val file = File.createTempFile("friday-llama-memory-", ".gguf")
        try {
            file.writeBytes(
                fixture(
                    architecture,
                    tensorType,
                    includeKvHeadCount,
                    blockCount,
                    headCount,
                    kvHeadCount,
                    keyLength,
                    valueLength
                )
            )
            block(file)
        } finally {
            file.delete()
        }
    }

    private fun fixture(
        architecture: String,
        tensorType: Int,
        includeKvHeadCount: Boolean,
        blockCount: Int,
        headCount: Int,
        kvHeadCount: Int,
        keyLength: Int,
        valueLength: Int
    ): ByteArray {
        val header = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
        header.put(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        header.putInt(3)
        header.putLong(1L)
        val metadataCount = 6 + if (includeKvHeadCount) 1 else 0
        header.putLong(metadataCount.toLong())

        fun putString(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            header.putLong(bytes.size.toLong())
            header.put(bytes)
        }
        fun putIntMetadata(key: String, value: Int) {
            putString(key)
            header.putInt(4)
            header.putInt(value)
        }
        fun putStringMetadata(key: String, value: String) {
            putString(key)
            header.putInt(8)
            putString(value)
        }

        putStringMetadata("general.architecture", architecture)
        putStringMetadata("general.name", "Friday tiny preflight fixture")
        putIntMetadata("$architecture.block_count", blockCount)
        putIntMetadata("$architecture.attention.head_count", headCount)
        if (includeKvHeadCount) {
            putIntMetadata("$architecture.attention.head_count_kv", kvHeadCount)
        }
        putIntMetadata("$architecture.attention.key_length", keyLength)
        putIntMetadata("$architecture.attention.value_length", valueLength)
        putStringMetadata("tokenizer.chat_template", "{{ messages }}")

        putString("blk.0.attn_q.weight")
        header.putInt(2)
        header.putLong(4L)
        header.putLong(4L)
        header.putInt(tensorType)
        header.putLong(0L)

        val dataStart = ((header.position() + 31) / 32) * 32
        val output = ByteBuffer.allocate(dataStart + 64).order(ByteOrder.LITTLE_ENDIAN)
        header.flip()
        output.put(header)
        while (output.position() < dataStart) output.put(0)
        repeat(16) { output.putFloat(0.0f) }
        return output.array()
    }
}
