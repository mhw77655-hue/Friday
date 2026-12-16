package ai.friday.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayMicEndpointingTest {
    @Test
    fun rmsEndpointingRemainsActiveWhenVadIsUnavailable() {
        assertTrue(shouldUseRmsEndpointing(
            vadAvailable = false,
            vadDetectedSpeech = false,
            completedSegmentsPending = false
        ))
    }

    @Test
    fun rmsEndpointingRemainsActiveWhenLoadedVadHasNotDetectedSpeech() {
        assertTrue(shouldUseRmsEndpointing(
            vadAvailable = true,
            vadDetectedSpeech = false,
            completedSegmentsPending = false
        ))
    }

    @Test
    fun vadOwnsFramesAfterItDetectsSpeech() {
        assertFalse(shouldUseRmsEndpointing(
            vadAvailable = true,
            vadDetectedSpeech = true,
            completedSegmentsPending = false
        ))
    }

    @Test
    fun vadOwnsFramesWhileACompletedSegmentAwaitsConsumption() {
        assertFalse(shouldUseRmsEndpointing(
            vadAvailable = true,
            vadDetectedSpeech = false,
            completedSegmentsPending = true
        ))
    }
}
