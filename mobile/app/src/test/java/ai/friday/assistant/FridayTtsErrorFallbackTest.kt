package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class FridayTtsErrorFallbackTest {
    @Test
    fun asynchronousSsmlFailureSubmitsPlainTextExactlyOnce() {
        val submitted = mutableListOf<Pair<String, String>>()
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance-1",
            activeUtteranceId = "friday-utterance-1",
            activeIsFallback = false,
            text = "Hello from Friday.",
            successResult = 0
        ) { text, id ->
            submitted += text to id
            0
        }

        assertEquals(TtsErrorRecovery.RETRY_PLAIN_TEXT, result)
        assertEquals(listOf("Hello from Friday." to "friday-utterance-1-plain"), submitted)
    }

    @Test
    fun failedPlainTextFallbackIsTerminalAndNeverLoops() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance-1-plain",
            activeUtteranceId = "friday-utterance-1-plain",
            activeIsFallback = true,
            text = "Hello from Friday.",
            successResult = 0
        ) { _, _ ->
            submissions++
            0
        }

        assertEquals(TtsErrorRecovery.FALLBACK_FAILED, result)
        assertEquals(0, submissions)
    }

    @Test
    fun rejectedPlainTextSubmissionIsReportedAsFailure() {
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance-2",
            activeUtteranceId = "friday-utterance-2",
            activeIsFallback = false,
            text = "Hello from Friday.",
            successResult = 0
        ) { _, _ -> -1 }

        assertEquals(TtsErrorRecovery.FALLBACK_FAILED, result)
    }

    @Test
    fun missingSpeechTextDoesNotSubmitFallback() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance-3",
            activeUtteranceId = "friday-utterance-3",
            activeIsFallback = false,
            text = null,
            successResult = 0
        ) { _, _ ->
            submissions++
            0
        }

        assertEquals(TtsErrorRecovery.FALLBACK_FAILED, result)
        assertEquals(0, submissions)
    }

    @Test
    fun staleUtteranceFailureCannotInterruptNewSpeech() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance-old",
            activeUtteranceId = "friday-utterance-new",
            activeIsFallback = false,
            text = "New response.",
            successResult = 0
        ) { _, _ ->
            submissions++
            0
        }

        assertEquals(TtsErrorRecovery.UNRELATED, result)
        assertEquals(0, submissions)
    }

    @Test
    fun unrelatedPreloadErrorDoesNotSubmitSpeechFallback() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-preload-123",
            activeUtteranceId = "friday-utterance-4",
            activeIsFallback = false,
            text = "Hello from Friday.",
            successResult = 0
        ) { _, _ ->
            submissions++
            0
        }

        assertEquals(TtsErrorRecovery.UNRELATED, result)
        assertEquals(0, submissions)
    }

    @Test
    fun missingUtteranceIdDoesNotSubmitSpeechFallback() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = null,
            activeUtteranceId = "friday-utterance-5",
            activeIsFallback = false,
            text = "Hello from Friday.",
            successResult = 0
        ) { _, _ ->
            submissions++
            0
        }

        assertEquals(TtsErrorRecovery.UNRELATED, result)
        assertEquals(0, submissions)
    }
}
