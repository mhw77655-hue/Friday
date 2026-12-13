package ai.friday.assistant.diagnostics

import java.nio.file.Files
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnDiagnosticJournalTest {
    @Test
    fun `persists correlated lifecycle stages across journal recreation`() {
        val directory = Files.createTempDirectory("friday-turn-diagnostics").toFile()
        val first = TurnDiagnosticJournal(directory, maxEvents = 10, clock = { 100L })
        first.record(7, TurnDiagnosticJournal.Stage.INPUT_ACCEPTED)
        first.record(7, TurnDiagnosticJournal.Stage.ACK_STARTED, outcome = TurnDiagnosticJournal.Outcome.STARTED)
        first.record(7, TurnDiagnosticJournal.Stage.MODEL_REQUEST_STARTED, TurnDiagnosticJournal.Route.MODEL)
        first.record(42, TurnDiagnosticJournal.Stage.UPA_TRANSITION,
            route = TurnDiagnosticJournal.Route.UNKNOWN,
            outcome = TurnDiagnosticJournal.Outcome.FAILED,
            elapsedMs = 17,
            componentId = "cognition.integrator",
            failureCode = "ILLEGAL_STATE",
            failureClass = "java.net.ConnectException",
            failureStack = "okhttp3.internal.connection.RealCall#execute:66\njava.net.Socket#connect:123")

        val recovered = TurnDiagnosticJournal(directory, maxEvents = 10, clock = { 200L }).snapshot()
        assertEquals(4, recovered.size)
        assertTrue(recovered.take(3).all { it.exchangeId == 7L })
        assertEquals(TurnDiagnosticJournal.Stage.INPUT_ACCEPTED, recovered.first().stage)
        assertEquals(TurnDiagnosticJournal.Stage.MODEL_REQUEST_STARTED, recovered[2].stage)
        assertEquals(TurnDiagnosticJournal.Stage.UPA_TRANSITION, recovered.last().stage)
        assertEquals(42L, recovered.last().exchangeId)
        assertEquals("cognition.integrator", recovered.last().componentId)
        assertEquals(17L, recovered.last().elapsedMs)
        assertEquals("ILLEGAL_STATE", recovered.last().failureCode)
        assertEquals("java.net.ConnectException", recovered.last().failureClass)
        assertTrue(recovered.last().failureStack.orEmpty().contains("RealCall#execute:66"))
    }

    @Test
    fun `journal is bounded and exports only fixed diagnostic vocabulary`() {
        val directory = Files.createTempDirectory("friday-turn-bounded").toFile()
        val journal = TurnDiagnosticJournal(directory, maxEvents = 2, clock = { 300L })
        journal.record(1, TurnDiagnosticJournal.Stage.INPUT_ACCEPTED)
        journal.record(1, TurnDiagnosticJournal.Stage.ACK_STARTED)
        journal.record(1, TurnDiagnosticJournal.Stage.TURN_SETTLED, outcome = TurnDiagnosticJournal.Outcome.SUCCEEDED)

        val exported = journal.exportJson("1.0-test", "abc123", 35)
        val json = JSONObject(exported)
        assertEquals(2, json.getInt("event_count"))
        assertEquals(TurnDiagnosticJournal.Stage.ACK_STARTED.name,
            json.getJSONArray("events").getJSONObject(0).getString("stage"))
        assertFalse(exported.contains("private user phrase"))
        assertFalse(exported.contains("transcript text"))
        assertFalse(json.getJSONObject("privacy").getBoolean("message_bodies_included"))
        assertFalse(json.getJSONObject("privacy").getBoolean("transcripts_included"))
        assertTrue(json.getJSONObject("privacy").getBoolean("exception_classes_included"))
        assertTrue(json.getJSONObject("privacy").getBoolean("exception_stack_frames_included"))
    }

    @Test
    fun `free form exception text is excluded from failure code field`() {
        val directory = Files.createTempDirectory("friday-turn-failure-code").toFile()
        val journal = TurnDiagnosticJournal(directory)
        journal.record(
            exchangeId = 11,
            stage = TurnDiagnosticJournal.Stage.UPA_TRANSITION,
            outcome = TurnDiagnosticJournal.Outcome.FAILED,
            componentId = "cognition.integrator",
            failureCode = "do not persist exception text"
        )
        assertEquals(null, journal.snapshot().single().failureCode)
    }

    @Test
    fun `unknown or free form lifecycle labels cannot enter the event API`() {
        val directory = Files.createTempDirectory("friday-turn-vocabulary").toFile()
        val journal = TurnDiagnosticJournal(directory)
        journal.record(9, TurnDiagnosticJournal.Stage.LOCAL_FALLBACK_SELECTED,
            TurnDiagnosticJournal.Route.MODEL_FREE,
            TurnDiagnosticJournal.Outcome.OBSERVED)
        assertEquals(TurnDiagnosticJournal.Route.MODEL_FREE, journal.snapshot().single().route)
    }
}
