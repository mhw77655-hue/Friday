package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechBridgeFailureCodeTest {
    @Test
    fun `classifies persisted STT failure causes into a closed vocabulary`() {
        assertEquals("ON_DEVICE_UNAVAILABLE", SpeechBridge.failureCode("No on-device speech recognition service is available."))
        assertEquals("PLATFORM_RECOGNIZER_ERROR", SpeechBridge.failureCode("SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS"))
        assertEquals("PLATFORM_RECOGNIZER_ERROR", SpeechBridge.failureCode("Speech recognition error 7: no recognition result matched"))
        assertEquals("PLATFORM_RECOGNIZER_ERROR", SpeechBridge.failureCode("SpeechRecognizer error 7 (no recognition result matched)"))
        assertEquals("STT_TIMEOUT", SpeechBridge.failureCode("On-device speech recognition timed out after 30 seconds."))
        assertEquals("LOCAL_STT_FAILURE", SpeechBridge.failureCode("sherpa-onnx-moonshine-v2: model admission rejected"))
        assertEquals("MIC_CAPTURE_FAILURE", SpeechBridge.failureCode("Friday microphone capture could not start."))
        assertEquals("STT_FAILURE", SpeechBridge.failureCode("Speech recognition returned no transcript."))
    }
}
