package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FridaySpeechRecognizerTest {

    @Test
    fun `speech recognizer emits privacy safe lifecycle evidence for a completed turn`() {
        val recorder = VoiceTurnLifecycleRecorder(newId = { "turn-test-1" })
        val port = FakeRecognizerPort(transcript = "افتح الإعدادات")
        val createdTurnIds = mutableListOf<String>()
        val recognizer = FridaySpeechRecognizer(
            port,
            lifecycleRecorder = recorder,
            onTurnIdCreated = createdTurnIds::add
        )

        recognizer.recognize(Locale("ar", "EG")) { }

        val events = recorder.snapshot()
        assertEquals(
            listOf(
                VoiceTurnStage.RECOGNIZER_CREATED,
                VoiceTurnStage.SPEECH_SESSION_STARTED,
                VoiceTurnStage.FINAL_TRANSCRIPT_RECEIVED
            ),
            events.map { it.stage }
        )
        assertTrue(events.all { it.localeTag == "ar-EG" })
        assertTrue(events.all { it.component == "stt" })
        assertTrue(events.all { it.turnId.isNotBlank() })
        assertEquals(listOf(events.first().turnId), createdTurnIds)
    }

    @Test
    fun `unavailable recognizer records a failed stage without transcript content`() {
        val recorder = VoiceTurnLifecycleRecorder()
        val recognizer = FridaySpeechRecognizer(
            FakeRecognizerPort(available = false),
            lifecycleRecorder = recorder
        )

        recognizer.recognize(Locale.US) { }

        assertEquals(
            listOf(VoiceTurnStage.RECOGNIZER_CREATED, VoiceTurnStage.RECOGNIZER_FAILED),
            recorder.snapshot().map { it.stage }
        )
        assertTrue(recorder.snapshot().none { it.component.contains("open") })
    }

    @Test
    fun `cancellation is correlated and late platform callbacks remain excluded`() {
        val recorder = VoiceTurnLifecycleRecorder()
        val port = FakeRecognizerPort(transcript = null, completeImmediately = false)
        val recognizer = FridaySpeechRecognizer(port, lifecycleRecorder = recorder)

        recognizer.recognize(Locale.US) { }
        recognizer.cancel()
        port.resultCallback?.invoke("must not be captured")

        assertEquals(
            listOf(
                VoiceTurnStage.RECOGNIZER_CREATED,
                VoiceTurnStage.SPEECH_SESSION_STARTED,
                VoiceTurnStage.TURN_CANCELLED
            ),
            recorder.snapshot().map { it.stage }
        )
        assertTrue(recorder.snapshot().none { it.component.contains("must not be captured") })
    }

    private class FakeRecognizerPort(
        var available: Boolean = true,
        var transcript: String? = "open the door",
        var cancelled: Boolean = false,
        var completeImmediately: Boolean = true,
        private val availabilityMessage: String? = null,
        private val failureMessage: String? = null
    ) : SpeechRecognizerPort {
        var lastLocale: Locale? = null
        var partialCallback: ((String?) -> Unit)? = null
        var resultCallback: ((String?) -> Unit)? = null

        override fun isRecognitionAvailable(): Boolean = available

        override fun availabilityMessage(): String? = availabilityMessage
        override fun lastFailureMessage(): String? = failureMessage

        override fun recognize(
            locale: Locale,
            onPartial: (String?) -> Unit,
            onResult: (String?) -> Unit
        ) {
            lastLocale = locale
            partialCallback = onPartial
            resultCallback = onResult
            if (completeImmediately) onResult(transcript)
        }

        override fun cancel() {
            cancelled = true
        }
    }

    @Test
    fun `unavailable platform recognizer delivers null and reports unavailable`() {
        val port = FakeRecognizerPort(available = false)
        val recognizer = FridaySpeechRecognizer(port)
        var delivered: String? = "sentinel"
        recognizer.recognize(Locale.US) { delivered = it }
        assertNull(delivered)
        assertEquals("unavailable", recognizer.status)
    }

    @Test
    fun `local recognizer unavailability is surfaced without invoking any recognizer`() {
        val reason = "No on-device speech recognition service is available. Network recognition is disabled for Friday."
        val port = FakeRecognizerPort(available = false, availabilityMessage = reason)
        val recognizer = FridaySpeechRecognizer(port)
        var delivered: String? = "sentinel"

        recognizer.recognize(Locale.US) { delivered = it }

        assertNull(delivered)
        assertEquals(reason, recognizer.status)
        assertNull(port.lastLocale)
    }

    @Test
    fun `recognition round trip delivers the platform transcript and requested locale`() {
        val port = FakeRecognizerPort(transcript = "what time is it")
        val recognizer = FridaySpeechRecognizer(port)
        var delivered: String? = null
        recognizer.recognize(Locale.US) { delivered = it }
        assertEquals("what time is it", delivered)
        assertEquals(Locale.US, port.lastLocale)
        assertEquals("heard: what time is it", recognizer.status)
    }

    @Test
    fun `partial hypotheses are surfaced but never submitted as the final transcript`() {
        val port = FakeRecognizerPort(transcript = null, completeImmediately = false)
        val recognizer = FridaySpeechRecognizer(port)
        val partials = mutableListOf<String?>()
        var final: String? = "not-finished"

        recognizer.recognize(
            locale = Locale("ar", "EG"),
            onPartial = { partials += it },
            onResult = { final = it }
        )
        port.partialCallback?.invoke("افتح الإعدادات")
        assertEquals(listOf("افتح الإعدادات"), partials)
        assertEquals("not-finished", final)
        assertEquals(Locale("ar", "EG"), port.lastLocale)

        port.resultCallback?.invoke("افتح الإعدادات")
        assertEquals(listOf("افتح الإعدادات", null), partials)
        assertEquals("افتح الإعدادات", final)
        assertEquals("heard: افتح الإعدادات", recognizer.status)
    }

    @Test
    fun `late partial and final callbacks after cancellation are ignored`() {
        val port = FakeRecognizerPort(transcript = null, completeImmediately = false)
        val recognizer = FridaySpeechRecognizer(port)
        val partials = mutableListOf<String?>()
        var final: String? = null

        recognizer.recognize(Locale.US, onPartial = { partials += it }) { final = it }
        recognizer.cancel()
        port.partialCallback?.invoke("stale words")
        port.resultCallback?.invoke("stale words")

        assertTrue(port.cancelled)
        assertEquals(listOf(null), partials)
        assertNull(final)
        assertEquals("idle", recognizer.status)
    }

    @Test
    fun `blank transcript is treated as no result never fabricated`() {
        val port = FakeRecognizerPort(transcript = "   ")
        val recognizer = FridaySpeechRecognizer(port)
        var delivered: String? = "sentinel"
        recognizer.recognize(Locale.US) { delivered = it }
        assertNull(delivered)
        assertEquals("no result: Speech recognition returned no transcript.", recognizer.status)
    }

    @Test
    fun `recognition failure cause remains visible in status`() {
        val port = FakeRecognizerPort(transcript = null, failureMessage = "SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS")
        val recognizer = FridaySpeechRecognizer(port)
        var delivered: String? = "sentinel"

        recognizer.recognize(Locale.US) { delivered = it }

        assertNull(delivered)
        assertEquals("SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS", recognizer.failureMessage)
        assertTrue(recognizer.status.contains("ERROR_INSUFFICIENT_PERMISSIONS"))
    }

    @Test
    fun `cancel releases the session and reports idle`() {
        val port = FakeRecognizerPort()
        val recognizer = FridaySpeechRecognizer(port)
        recognizer.cancel()
        assertTrue(port.cancelled)
        assertEquals("idle", recognizer.status)
    }
}
