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
        assertEquals(2L, recorder.snapshot("a").single().sequence)
    }

    @Test
    fun `snapshot observer persists events and restored sequence continues`() {
        val original = VoiceTurnLifecycleRecorder(nowMs = { 10L }, newId = { "persistent-turn" })
        var saved: List<VoiceTurnLifecycleEvent> = emptyList()
        original.observeSnapshots { saved = it }
        val turnId = original.newTurnId()
        original.record(turnId, VoiceTurnStage.RECOGNIZER_CREATED, "stt", "en-US")
        original.record(turnId, VoiceTurnStage.EMPTY_RECOGNITION_RESULT, "stt", "en-US")

        assertEquals(2, saved.size)
        val restored = VoiceTurnLifecycleRecorder(nowMs = { 20L })
        restored.restore(saved)
        val next = restored.record(turnId, VoiceTurnStage.RECOGNIZER_FAILED, "stt", "en-US")

        assertEquals(2L, next.sequence)
        assertEquals(listOf(
            VoiceTurnStage.RECOGNIZER_CREATED,
            VoiceTurnStage.EMPTY_RECOGNITION_RESULT,
            VoiceTurnStage.RECOGNIZER_FAILED
        ), restored.snapshot().map { it.stage })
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


    @Test
    fun `diagnostic snapshot exports bounded allowlisted metadata without speech content`() {
        val recorder = VoiceTurnLifecycleRecorder(
            capacity = 4,
            nowMs = { 100L },
            newId = { "opaque-turn-id" }
        )
        val turnId = recorder.newTurnId()
        recorder.record(turnId, VoiceTurnStage.FINAL_TRANSCRIPT_RECEIVED, "stt", "ar-EG")
        recorder.record(turnId, VoiceTurnStage.TURN_ACCEPTED, "turn-path", "ar-EG")
        recorder.record(turnId, VoiceTurnStage.REPLY_DELIVERED, "turn-path", "ar-EG")

        val snapshot = VoiceTurnLifecycleDiagnostics.snapshotJson(recorder, limit = 2)
        val events = snapshot.getJSONArray("events")
        assertEquals(2, events.length())
        assertEquals(3, snapshot.getInt("retained_event_count"))
        assertEquals(2, snapshot.getInt("returned_event_count"))
        assertTrue(snapshot.getBoolean("truncated"))
        val event = events.getJSONObject(0)
        assertEquals("opaque-turn-id", event.getString("turn_id"))
        assertEquals("TURN_ACCEPTED", event.getString("stage"))
        assertEquals("turn-path", event.getString("component"))
        assertEquals("ar-EG", event.getString("locale_tag"))
        val keys = mutableSetOf<String>()
        val iterator = event.keys()
        while (iterator.hasNext()) keys += iterator.next()
        assertEquals(
            setOf("turn_id", "sequence", "stage", "locale_tag", "component", "timestamp_ms"),
            keys
        )
        assertFalse(snapshot.toString().contains("transcript"))
        assertFalse(snapshot.toString().contains("prompt"))
        assertFalse(snapshot.toString().contains("response"))
    }

    @Test
    fun `diagnostic snapshot redacts unrecognized component labels`() {
        val recorder = VoiceTurnLifecycleRecorder(newId = { "opaque-turn-id" })
        val turnId = recorder.newTurnId()
        recorder.record(turnId, VoiceTurnStage.TURN_ACCEPTED, "user-provided-private-label")
        val event = VoiceTurnLifecycleDiagnostics.snapshotJson(recorder)
            .getJSONArray("events").getJSONObject(0)
        assertEquals("other", event.getString("component"))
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
