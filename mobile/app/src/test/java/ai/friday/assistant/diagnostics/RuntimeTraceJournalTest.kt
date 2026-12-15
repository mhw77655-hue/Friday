package ai.friday.assistant.diagnostics

import java.nio.file.Files
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeTraceJournalTest {
    @Test
    fun `persists bounded spans with exact source locations and resource samples`() {
        val directory = Files.createTempDirectory("friday-runtime-trace").toFile()
        val file = java.io.File(directory, "runtime-trace-main.json")
        val journal = RuntimeTraceJournal(file, "main", maxEvents = 4)
        val traceId = UUID.randomUUID().toString()

        journal.recordStart(
            traceId = traceId,
            parentTraceId = null,
            operation = "model.load",
            component = "model_manager",
            sourceLocation = "ai.friday.assistant.model.ModelManager.loadOnce(ModelManager.kt:941)",
            threadName = "FridayEngine",
            threadId = 7L,
            atElapsedRealtimeMs = 100L,
            memory = RuntimeTraceJournal.MemorySample(10_000L, 100_000L, 4_000L, 32L)
        )
        journal.recordFinish(
            traceId = traceId,
            parentTraceId = null,
            operation = "model.load",
            component = "model_manager",
            outcome = "FAILED",
            durationMs = 25L,
            sourceLocation = "ai.friday.assistant.model.ModelManager.loadOnce(ModelManager.kt:962)",
            failure = IllegalStateException("private prompt must never be persisted"),
            failureStack = listOf(
                "ai.friday.assistant.model.ModelManager.loadOnce(ModelManager.kt:962)",
                "user.private.message"
            ),
            threadName = "FridayEngine",
            threadId = 7L,
            atElapsedRealtimeMs = 125L,
            memory = RuntimeTraceJournal.MemorySample(12_000L, 100_000L, 5_000L, 38L)
        )

        val exported = journal.exportJson()
        val events = exported.getJSONArray("events")
        assertEquals(2, events.length())
        val failure = events.getJSONObject(1)
        assertEquals("FAILED", failure.getString("outcome"))
        assertEquals(25L, failure.getLong("duration_ms"))
        assertEquals("IllegalStateException", failure.getString("error_class"))
        assertEquals(
            "ai.friday.assistant.model.ModelManager.loadOnce(ModelManager.kt:962)",
            failure.getString("source_location")
        )
        assertEquals(12_000L, failure.getLong("heap_used_bytes"))
        assertEquals(38L, failure.getLong("pss_kb"))
        assertEquals(1, failure.getJSONArray("failure_stack").length())
        assertFalse(exported.toString().contains("private prompt"))
        assertFalse(exported.toString().contains("user.private.message"))
        assertFalse(exported.getJSONObject("privacy").getBoolean("prompts_included"))
    }

    @Test
    fun `retains only the newest events and reloads them after process restart`() {
        val directory = Files.createTempDirectory("friday-runtime-trace-bounded").toFile()
        val file = java.io.File(directory, "runtime-trace-inference.json")
        val journal = RuntimeTraceJournal(file, "inference", maxEvents = 2)

        repeat(3) { index ->
            journal.recordStart(
                traceId = UUID.randomUUID().toString(),
                parentTraceId = null,
                operation = "inference.worker",
                component = "aarch64_asm_backend",
                sourceLocation = null,
                threadName = "InferenceService",
                threadId = 11L,
                atElapsedRealtimeMs = index.toLong(),
                memory = null
            )
        }
        journal.flush()

        val recovered = RuntimeTraceJournal(file, "inference", maxEvents = 2).exportJson()
        assertEquals(2, recovered.getInt("event_count"))
        assertEquals(1L, recovered.getJSONArray("events").getJSONObject(0).getLong("at_elapsed_realtime_ms"))
        assertEquals(2L, recovered.getJSONArray("events").getJSONObject(1).getLong("at_elapsed_realtime_ms"))
    }

    @Test
    fun `cross process export reads only known Friday process journals`() {
        val directory = Files.createTempDirectory("friday-runtime-trace-export").toFile()
        val file = java.io.File(directory, "runtime-trace-voice.json")
        val journal = RuntimeTraceJournal(file, "voice")
        journal.recordStart(
            UUID.randomUUID().toString(), null, "voice.start", "voice_runtime",
            null, "FridayVoice", 12L, 55L, null
        )
        journal.flush()

        val exported = RuntimeTraceJournal.exportFromFiles(directory, "voice", 10)
        assertEquals(1, exported.getInt("event_count"))
        assertEquals("voice", exported.getJSONArray("events").getJSONObject(0).getString("process"))
        assertTrue(exported.getJSONObject("privacy").getBoolean("source_locations_included"))
    }

    @Test
    fun `sanitizes persisted records before exposing them to the bridge`() {
        val directory = Files.createTempDirectory("friday-runtime-trace-tamper").toFile()
        val file = java.io.File(directory, "runtime-trace-main.json")
        val malicious = JSONObject()
            .put("sequence", 1)
            .put("trace_id", UUID.randomUUID().toString())
            .put("operation", "model.load")
            .put("component", "model_manager")
            .put("outcome", "FAILED")
            .put("process", "main")
            .put("thread_name", "FridayEngine")
            .put("thread_id", 1)
            .put("at_elapsed_realtime_ms", 1)
            .put("source_location", "owner.private.prompt")
            .put("error_class", "IllegalStateException")
            .put("failure_stack", org.json.JSONArray().put("owner.private.prompt"))
        file.writeText(
            JSONObject()
                .put("schema", RuntimeTraceJournal.SCHEMA)
                .put("process", "main")
                .put("events", org.json.JSONArray().put(malicious))
                .toString(),
            Charsets.UTF_8
        )

        val exported = RuntimeTraceJournal.exportFromFiles(directory, "main", 10)
        val event = exported.getJSONArray("events").getJSONObject(0)
        assertTrue(event.isNull("source_location"))
        assertEquals(0, event.getJSONArray("failure_stack").length())
        assertFalse(exported.toString().contains("owner.private.prompt"))
    }

    @Test
    fun `rejects arbitrary operation text before it enters the journal`() {
        val directory = Files.createTempDirectory("friday-runtime-trace-vocabulary").toFile()
        val journal = RuntimeTraceJournal(java.io.File(directory, "runtime.json"), "main")

        val rejected = runCatching {
            journal.recordStart(
                UUID.randomUUID().toString(), null, "user typed a prompt", "model_manager",
                null, "main", 1L, 1L, null
            )
        }

        assertTrue(rejected.isFailure)
        assertEquals(0, journal.eventCount())
    }
}
