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

    private fun inspection(architecture: String) = GgufInspection(
        version = 3,
        architecture = architecture,
        name = "fixture",
        tensorCount = 1,
        metadataCount = 1,
        alignment = 32,
        fileBytes = 64,
        tensorTypes = setOf(8L)
    )
}
