package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridVoiceSpeechRecognizerPortTest {
    @Test
    fun dispatchesToOnDeviceRecognizerWhenAvailable() {
        var fallbackCalls = 0
        var unavailableCalls = 0

        dispatchOnDeviceFallback(
            isAvailable = true,
            fallback = { fallbackCalls++ },
            onUnavailable = { unavailableCalls++ }
        )

        assertEquals(1, fallbackCalls)
        assertEquals(0, unavailableCalls)
    }

    @Test
    fun doesNotInvokeRecognizerWhenOnDeviceServiceIsUnavailable() {
        var fallbackCalls = 0
        var unavailableCalls = 0

        dispatchOnDeviceFallback(
            isAvailable = false,
            fallback = { fallbackCalls++ },
            onUnavailable = { unavailableCalls++ }
        )

        assertEquals(0, fallbackCalls)
        assertEquals(1, unavailableCalls)
    }

    @Test
    fun fallbackStartupFailureReturnsUnavailableResult() {
        var unavailableCalls = 0

        dispatchOnDeviceFallback(
            isAvailable = true,
            fallback = { throw IllegalStateException("recognizer failed to start") },
            onUnavailable = { unavailableCalls++ }
        )

        assertEquals(1, unavailableCalls)
    }
    @Test
    fun localFailureIsPreservedAsFallbackWarningForEveryFailurePath() {
        var failure: String? = null
        var warning: String? = null

        recordLocalSttFallbackFailure(
            "Friday microphone capture could not start.",
            recordFailure = { failure = it },
            recordFallbackWarning = { warning = it }
        )

        assertEquals("Friday microphone capture could not start.", failure)
        assertEquals(failure, warning)
    }

    @Test
    fun localFallbackEvidenceIsBoundedAndRemovesControlCharacters() {
        var failure: String? = null
        var warning: String? = null

        recordLocalSttFallbackFailure(
            "Local failure\n" + "x".repeat(400),
            recordFailure = { failure = it },
            recordFallbackWarning = { warning = it }
        )

        assertEquals(warning, failure)
        assertEquals(240, failure?.length ?: 0)
        assertFalse(failure.orEmpty().contains('\n'))
    }

}
