package ai.friday.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayTtsErrorFallbackTest {
    @Test
    fun asynchronousSsmlFailureSubmitsPlainTextExactlyOnce() {
        val submitted = mutableListOf<Pair<String, String>>()
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance",
            speechUtteranceId = "friday-utterance",
            plainTextUtteranceId = "friday-utterance-plain",
            text = "Hello from Friday.",
            successResult = 0
        ) { text, id ->
            submitted += text to id
            0
        }

        assertEquals(TtsErrorRecovery.RETRY_PLAIN_TEXT, result)
        assertEquals(listOf("Hello from Friday." to "friday-utterance-plain"), submitted)
    }

    @Test
    fun failedPlainTextFallbackIsTerminalAndNeverLoops() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance-plain",
            speechUtteranceId = "friday-utterance",
            plainTextUtteranceId = "friday-utterance-plain",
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
            utteranceId = "friday-utterance",
            speechUtteranceId = "friday-utterance",
            plainTextUtteranceId = "friday-utterance-plain",
            text = "Hello from Friday.",
            successResult = 0
        ) { _, _ -> -1 }

        assertEquals(TtsErrorRecovery.FALLBACK_FAILED, result)
    }

    @Test
    fun missingSpeechTextDoesNotSubmitFallback() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-utterance",
            speechUtteranceId = "friday-utterance",
            plainTextUtteranceId = "friday-utterance-plain",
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
    fun unrelatedPreloadErrorDoesNotSubmitSpeechFallback() {
        var submissions = 0
        val result = dispatchTtsErrorFallback(
            utteranceId = "friday-preload-123",
            speechUtteranceId = "friday-utterance",
            plainTextUtteranceId = "friday-utterance-plain",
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
            speechUtteranceId = "friday-utterance",
            plainTextUtteranceId = "friday-utterance-plain",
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
