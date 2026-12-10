package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Aarch64GgufRuntimeCapabilitiesTest {
    @Test
    fun acceptsArchitecturesImplementedByThePackagedWorker() {
        assertNull(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection("qwen3")))
        assertNull(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection("qwen35")))
    }

    @Test
    fun rejectsOtherArchitecturesWithoutPretendingTheyCanRun() {
        val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(inspection("llama"))
        assertEquals(
            "The packaged AArch64 runtime does not execute GGUF architecture 'llama'. Its declared architecture support is: qwen3, qwen35. The imported file remains stored; no model substitution was attempted.",
            reason
        )
    }

    @Test
    fun acceptsEveryTensorTypeSupportedByThePinnedWorker() {
        val supported = setOf(0L, 1L, 8L, 10L, 11L, 12L, 13L, 14L, 30L)
        assertNull(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection("qwen3").copy(tensorTypes = supported)))
        assertNull(Aarch64GgufRuntimeCapabilities.rejectionReason(inspection("qwen35").copy(tensorTypes = supported)))
    }

    @Test
    fun rejectsUnsupportedQuantizationBeforeLaunchingWorker() {
        val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(
            inspection("qwen35").copy(tensorTypes = setOf(8L, 2L))
        )
        assertEquals(
            "The packaged AArch64 runtime cannot load GGUF tensor type(s): Q4_0. " +
                "Supported tensor types are: BF16, F16, F32, Q2_K, Q3_K, Q4_K, Q5_K, Q6_K, Q8_0. " +
                "The imported file remains stored; no model substitution was attempted.",
            reason
        )
    }

    @Test
    fun rejectsUnknownFutureTensorTypesRatherThanAssumingCompatibility() {
        val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(
            inspection("qwen3").copy(tensorTypes = setOf(8L, 999L))
        )
        assertEquals(
            "The packaged AArch64 runtime cannot load GGUF tensor type(s): unknown GGML type 999. " +
                "Supported tensor types are: BF16, F16, F32, Q2_K, Q3_K, Q4_K, Q5_K, Q6_K, Q8_0. " +
                "The imported file remains stored; no model substitution was attempted.",
            reason
        )
    }

    @Test
    fun preflightFromVerifiedVaultMetadataMatchesFullInspectionRules() {
        assertNull(Aarch64GgufRuntimeCapabilities.rejectionReason("qwen35", setOf(8L, 12L)))
        val reason = Aarch64GgufRuntimeCapabilities.rejectionReason("llama", setOf(8L))
        assertEquals(
            "The packaged AArch64 runtime does not execute GGUF architecture 'llama'. " +
                "Its declared architecture support is: qwen3, qwen35. " +
                "The imported file remains stored; no model substitution was attempted.",
            reason
        )
    }


    @Test
    fun rejectsQ4KTokenEmbeddingsForBothSupportedArchitectures() {
        listOf("qwen3", "qwen35").forEach { architecture ->
            val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(
                inspection(architecture).copy(q4kEmbeddingUnsupported = true)
            )
            assertEquals(
                "This GGUF uses Q4_K embeddings for token_embd.weight, which the packaged worker cannot execute. " +
                    "The imported file remains stored; no model substitution was attempted.",
                reason
            )
        }
    }

    @Test
    fun rejectsQ4KWhenOnlyThePortableArmv8WorkerIsAvailable() {
        val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(
            inspection("qwen35").copy(tensorTypes = setOf(8L, 12L, 13L, 14L)),
            workerSupportsQ4K = false
        )
        assertEquals(
            "The selected portable ARMv8.0 worker cannot execute Q4_K tensors; Q4_K requires the dot-product optimized worker. " +
                "The imported file remains stored; no model substitution was attempted.",
            reason
        )
    }

    @Test
    fun rejectsTheImportedQwen35ArtifactWhoseTemplateThePackagedWorkerCannotParse() {
        val reason = Aarch64GgufRuntimeCapabilities.rejectionReason(
            architecture = "qwen35",
            tensorTypes = setOf(0L, 12L, 13L, 14L),
            chatTemplateFormat = "STRING",
            chatTemplateFnv1a64 = "407bbcdeb62737b7"
        )
        assertEquals(
            "The packaged AArch64 worker does not support this qwen35 chat-template fingerprint (0x407bbcdeb62737b7). " +
                "Supported fingerprints for this adapter: 0xec78de75eacfb478. The imported file remains stored; no model substitution was attempted.",
            reason
        )
    }

    private fun inspection(architecture: String) = GgufInspection(
        version = 3,
        architecture = architecture,
        name = "fixture",
        tensorCount = 1,
        metadataCount = 1,
        alignment = 32,
        fileBytes = 64,
        tensorTypes = setOf(8L),
        chatTemplateFormat = "STRING",
        chatTemplateFnv1a64 = if (architecture == "qwen35") "ec78de75eacfb478" else "25c53352722a3ce6"
    )
}
