package ai.friday.assistant.bootstrap.plan

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BuilderExecutionHeartbeatStoreTest {
    @Test
    fun recordsWorkerStartAndFinishTimes() {
        val file = File(Files.createTempDirectory("builder-heartbeat").toFile(), "heartbeat.json")
        var now = 1_000L
        val store = BuilderExecutionHeartbeatStore(file) { now }

        store.recordStarted(runAttemptCount = 2)
        val running = store.snapshot()
        assertNotNull(running)
        assertEquals("RUNNING", running?.optString("state"))
        assertEquals(1_000L, running?.optLong("last_started_at_epoch_ms"))
        assertEquals(2, running?.optInt("last_run_attempt"))

        now = 1_650L
        store.recordFinished()
        val finished = store.snapshot()
        assertNotNull(finished)
        assertEquals("FINISHED", finished?.optString("state"))
        assertEquals(1_650L, finished?.optLong("last_finished_at_epoch_ms"))
        assertEquals(650L, finished?.optLong("last_duration_ms"))
        assertEquals(0, finished?.optInt("interrupted_run_count"))
    }

    @Test
    fun nextStartCountsPriorRunningWorkerAsInterrupted() {
        val file = File(Files.createTempDirectory("builder-heartbeat-recovery").toFile(), "heartbeat.json")
        var now = 2_000L
        val store = BuilderExecutionHeartbeatStore(file) { now }

        store.recordStarted(runAttemptCount = 0)
        now = 9_000L
        store.recordStarted(runAttemptCount = 1)

        val snapshot = store.snapshot()
        assertEquals("RUNNING", snapshot?.optString("state"))
        assertEquals(1, snapshot?.optInt("interrupted_run_count"))
        assertEquals(2_000L, snapshot?.optLong("last_interrupted_start_at_epoch_ms"))
        assertEquals(9_000L, snapshot?.optLong("last_started_at_epoch_ms"))
        assertEquals(0L, snapshot?.optLong("last_finished_at_epoch_ms"))
    }

    @Test
    fun missingOrCorruptHeartbeatDoesNotInventExecutionEvidence() {
        val directory = Files.createTempDirectory("builder-heartbeat-invalid").toFile()
        val file = File(directory, "heartbeat.json")
        val store = BuilderExecutionHeartbeatStore(file)

        assertNull(store.snapshot())
        file.writeText("not-json")
        assertNull(store.snapshot())
    }
}
