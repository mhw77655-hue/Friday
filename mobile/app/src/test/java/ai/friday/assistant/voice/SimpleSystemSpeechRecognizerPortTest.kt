package ai.friday.assistant.voice

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SimpleSystemSpeechRecognizerPortTest {
    @Test
    fun `all Android recognition errors have plain language descriptions`() {
        val expected = mapOf(
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT to "network connection timed out",
            SpeechRecognizer.ERROR_NETWORK to "network connection failed",
            SpeechRecognizer.ERROR_AUDIO to "audio recording failed",
            SpeechRecognizer.ERROR_SERVER to "recognition server failed",
            SpeechRecognizer.ERROR_CLIENT to "recognizer client error",
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT to "no speech was heard before timeout",
            SpeechRecognizer.ERROR_NO_MATCH to "no recognition result matched; this does not establish whether speech was detected",
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY to "recognizer is already busy",
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to "microphone permission is missing",
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS to "too many recognition requests",
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED to "recognition service disconnected",
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED to "language is not supported",
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE to "language data is unavailable",
            SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT to "language support could not be checked",
            SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS to "language download status could not be monitored"
        )
        expected.forEach { (code, description) ->
            assertEquals(description, SimpleSystemSpeechRecognizerPort.speechErrorDescription(code))
        }
        assertEquals("unrecognized speech service error", SimpleSystemSpeechRecognizerPort.speechErrorDescription(999))
    }

    @Test
    fun `system recognizer allows natural conversational pauses`() {
        assertEquals(5_000, SimpleSystemSpeechRecognizerPort.COMPLETE_SILENCE_LENGTH_MS)
        assertEquals(5_000, SimpleSystemSpeechRecognizerPort.POSSIBLY_COMPLETE_SILENCE_LENGTH_MS)
    }

    @Test
    fun `system speech level meter clamps quiet and loud RMS values`() {
        assertEquals(0f, SimpleSystemSpeechRecognizerPort.speechLevelFromRmsDb(-80f), 0.0001f)
        assertEquals(0f, SimpleSystemSpeechRecognizerPort.speechLevelFromRmsDb(-2f), 0.0001f)
        assertEquals(0.5f, SimpleSystemSpeechRecognizerPort.speechLevelFromRmsDb(5f), 0.0001f)
        assertEquals(1f, SimpleSystemSpeechRecognizerPort.speechLevelFromRmsDb(30f), 0.0001f)
    }

    @Test
    fun `system dialog fallback starts after two consecutive platform failures`() {
        assertFalse(SimpleSystemSpeechRecognizerPort.shouldLaunchSystemDialogFallback(0))
        assertFalse(SimpleSystemSpeechRecognizerPort.shouldLaunchSystemDialogFallback(1))
        assertTrue(SimpleSystemSpeechRecognizerPort.shouldLaunchSystemDialogFallback(2))
        assertTrue(SimpleSystemSpeechRecognizerPort.shouldLaunchSystemDialogFallback(3))
    }

    @Test
    fun `advanced local voice is opt in and selector switches without recreating coordinator`() {
        val simple = FakePort("system")
        val advanced = FakePort("advanced")
        var enabled = false
        val selected = SelectableSpeechRecognizerPort({ enabled }, simple, advanced)
        val results = mutableListOf<String?>()

        selected.recognize(Locale.US, {}, results::add)
        assertEquals("system", results.last())
        assertTrue(simple.wasUsed)
        assertFalse(advanced.wasUsed)

        enabled = true
        selected.recognize(Locale("ar", "EG"), {}, results::add)
        assertEquals("advanced", results.last())
        assertTrue(advanced.wasUsed)
        assertEquals(Locale("ar", "EG"), advanced.lastLocale)
    }

    private class FakePort(private val value: String) : SpeechRecognizerPort {
        var wasUsed = false
        var lastLocale: Locale? = null
        override val requiresExclusiveMicrophone: Boolean = true
        override fun isRecognitionAvailable(): Boolean = true
        override fun recognize(locale: Locale, onPartial: (String?) -> Unit, onResult: (String?) -> Unit) {
            wasUsed = true
            lastLocale = locale
            onPartial(value)
            onResult(value)
        }
        override fun cancel() = Unit
    }
}
