package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTurnLifecycleRecorderTest {
    @Test
    fun `records correlated closed vocabulary lifecycle without content fields`() {
        var now = 100L
        val recorder = VoiceTurnLifecycleRecorder(nowMs = { now++ }, newId = { "turn-opaque-1" })
        val turnId = recorder.newTurnId()

        val created = recorder.record(turnId, VoiceTurnStage.RECOGNIZER_CREATED, "stt", "ar-EG")
        val started = recorder.record(turnId, VoiceTurnStage.SPEECH_SESSION_STARTED, "stt", "ar-EG")
        val final = recorder.record(turnId, VoiceTurnStage.FINAL_TRANSCRIPT_RECEIVED, "stt", "ar-EG")
        val accepted = recorder.record(turnId, VoiceTurnStage.TURN_ACCEPTED, "turn-path")
        val spoken = recorder.record(turnId, VoiceTurnStage.TTS_STARTED, "voice-service", "ar-EG")

        assertEquals(listOf(0L, 1L, 2L, 3L, 4L), listOf(created, started, final, accepted, spoken).map { it.sequence })
        assertEquals(listOf(created, started, final, accepted, spoken), recorder.snapshot(turnId))
        assertEquals(VoiceTurnStage.FINAL_TRANSCRIPT_RECEIVED, final.stage)
        assertEquals("ar-EG", final.localeTag)
        assertTrue(recorder.snapshot().all { it.timestampMs >= 100L })
        // Event schema has no transcript, prompt, response, or audio payload.
        assertFalse(VoiceTurnLifecycleEvent::class.java.declaredFields.any {
            it.name in setOf("transcript", "text", "prompt", "response", "audio", "payload")
        })
    }

    @Test
    fun `bounds retention while preserving global event ordering`() {
        val recorder = VoiceTurnLifecycleRecorder(capacity = 2, nowMs = { 5L })
        recorder.record("a", VoiceTurnStage.RECOGNIZER_CREATED, "stt")
        recorder.record("b", VoiceTurnStage.RECOGNIZER_CREATED, "stt")
        recorder.record("a", VoiceTurnStage.SPEECH_SESSION_STARTED, "stt")

        assertEquals(2, recorder.snapshot().size)
        assertEquals(listOf(1L, 2L), recorder.snapshot().map { it.sequence })
        assertEquals(1, recorder.snapshot("a").size)
        assertEquals(1L, recorder.snapshot("a").single().sequence)
    }

    @Test
    fun `rejects invalid identifiers and component metadata`() {
        val recorder = VoiceTurnLifecycleRecorder()
        assertRejected { recorder.record("", VoiceTurnStage.TURN_ACCEPTED, "turn-path") }
        assertRejected { recorder.record("turn-1", VoiceTurnStage.TURN_ACCEPTED, "") }
        assertRejected { recorder.record("turn-1", VoiceTurnStage.TURN_ACCEPTED, "x".repeat(65)) }
    }

    @Test
    fun `different turns remain isolated and uniquely correlated`() {
        var next = 0
        val recorder = VoiceTurnLifecycleRecorder(newId = { "turn-${next++}" })
        val first = recorder.newTurnId()
        val second = recorder.newTurnId()
        recorder.record(first, VoiceTurnStage.TURN_ACCEPTED, "turn-path")
        recorder.record(second, VoiceTurnStage.TURN_ACCEPTED, "turn-path")

        assertNotEquals(first, second)
        assertEquals(1, recorder.snapshot(first).size)
        assertEquals(1, recorder.snapshot(second).size)
    }

    private fun assertRejected(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected invalid lifecycle metadata to be rejected.")
        } catch (_: IllegalArgumentException) {
            assertTrue(true)
        }
    }
}
