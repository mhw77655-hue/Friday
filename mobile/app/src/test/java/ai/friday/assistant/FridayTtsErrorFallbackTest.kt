package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class FridayTtsErrorFallbackTest {
    @Test
    fun retriesPlainTextWhenSsmlUtteranceFails() {
        assertEquals(
            TtsErrorRecovery.RETRY_PLAIN_TEXT,
            classifyTtsError("friday-utterance", "friday-utterance", "friday-utterance-plain")
        )
    }

    @Test
    fun doesNotRetryWhenPlainTextFallbackAlsoFails() {
        assertEquals(
            TtsErrorRecovery.FALLBACK_FAILED,
            classifyTtsError("friday-utterance-plain", "friday-utterance", "friday-utterance-plain")
        )
    }

    @Test
    fun unrelatedUtteranceErrorsDoNotTriggerSpeechFallback() {
        assertEquals(
            TtsErrorRecovery.UNRELATED,
            classifyTtsError("friday-preload-123", "friday-utterance", "friday-utterance-plain")
        )
    }

    @Test
    fun missingUtteranceIdDoesNotTriggerSpeechFallback() {
        assertEquals(
            TtsErrorRecovery.UNRELATED,
            classifyTtsError(null, "friday-utterance", "friday-utterance-plain")
        )
    }
}
