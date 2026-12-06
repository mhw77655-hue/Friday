package ai.friday.assistant.model.asm

import org.junit.Assert.assertEquals
import org.junit.Test

class NanoAwareAarch64AsmTextTest {
    @Test
    fun `inference outcome key retains the selected model identity`() {
        assertEquals("model_inference:qwen35-2b", modelInferenceOutcomeKey("qwen35-2b"))
    }

    @Test
    fun `resource pause messages include the measured admission reason`() {
        assertEquals(
            "Paused to protect your phone. available RAM below safe reserve",
            modelAdmissionPauseDetail("available RAM below safe reserve")
        )
        assertEquals(
            "I paused local inference to protect your phone. available RAM below safe reserve",
            modelAdmissionPauseMessage("available RAM below safe reserve")
        )
    }
}
