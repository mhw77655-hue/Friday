package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceListenTraceTest {
    @Test
    fun firstMissingStageDistinguishesNoFramesFromNoSpeech() {
        assertEquals(
            "capture.no_frames",
            firstMissingListenStage(0, speechDetected = false, utteranceEmitted = false, wavWritten = false, transcriptReceived = false)
        )
        assertEquals(
            "detection.no_speech",
            firstMissingListenStage(160_000, speechDetected = false, utteranceEmitted = false, wavWritten = false, transcriptReceived = false)
        )
    }

    @Test
    fun firstMissingStageFollowsCaptureDetectionWavAndRecognitionOrder() {
        assertEquals(
            "detection.no_completed_utterance",
            firstMissingListenStage(160_000, speechDetected = true, utteranceEmitted = false, wavWritten = false, transcriptReceived = false)
        )
        assertEquals(
            "wav.not_written",
            firstMissingListenStage(160_000, speechDetected = true, utteranceEmitted = true, wavWritten = false, transcriptReceived = false)
        )
        assertEquals(
            "recognition.no_transcript",
            firstMissingListenStage(160_000, speechDetected = true, utteranceEmitted = true, wavWritten = true, transcriptReceived = false)
        )
        assertNull(
            firstMissingListenStage(160_000, speechDetected = true, utteranceEmitted = true, wavWritten = true, transcriptReceived = true)
        )
    }
}
