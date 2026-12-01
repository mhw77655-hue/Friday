package ai.friday.assistant.tunnel

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FridayEngineeringEventLedgerRecoveryTest {
    private val commandId = "cmd-" + "a".repeat(32)
    private val revision = "0123456789abcdef0123456789abcdef01234567"
    private val manifestHash = "b".repeat(64)

    @Test
    fun reportsStartedCommandAsInterruptedUntilTerminalEventExists() {
        val ledger = FridayEngineeringEventLedger(File.createTempFile("friday-ledger", ".jsonl"))
        assertNull(ledger.commandState(commandId))
        ledger.append("COMMAND_STARTED", commandId, "ui.act", "STARTED", null, revision, manifestHash, 1L)

        val state = ledger.commandState(commandId)
        assertNotNull(state)
        assertEquals("STARTED", state!!.getJSONObject("started").getString("status"))
        assertEquals(true, state.isNull("finished"))
    }

    @Test
    fun reportsTerminalCommandAndRejectsDuplicateLifecycleEvents() {
        val file = File.createTempFile("friday-ledger", ".jsonl")
        val ledger = FridayEngineeringEventLedger(file)
        ledger.append("COMMAND_STARTED", commandId, "ui.act", "STARTED", null, revision, manifestHash, 1L)
        ledger.append("COMMAND_FINISHED", commandId, "ui.act", "completed", null, revision, manifestHash, 2L)

        val state = ledger.commandState(commandId)
        assertNotNull(state)
        assertEquals("completed", state!!.getJSONObject("finished").getString("status"))
        assertThrows(IllegalArgumentException::class.java) {
            ledger.append("COMMAND_STARTED", commandId, "ui.act", "STARTED", null, revision, manifestHash, 3L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ledger.append("COMMAND_FINISHED", commandId, "ui.act", "completed", null, revision, manifestHash, 4L)
        }
    }

    @Test
    fun observerVerifiesTheEntireHashChainAndRejectsTampering() {
        val file = File.createTempFile("friday-ledger", ".jsonl")
        val ledger = FridayEngineeringEventLedger(file)
        ledger.append("COMMAND_STARTED", commandId, "ui.act", "STARTED", null, revision, manifestHash, 1L)
        ledger.append("COMMAND_FINISHED", commandId, "ui.act", "completed", null, revision, manifestHash, 2L)

        val page = ledger.observe(0L, 10)
        assertEquals("VERIFIED", page.getString("integrity"))
        assertEquals(2, page.getInt("head_sequence"))
        assertEquals(2, page.getJSONArray("events").length())

        file.writeText(file.readText().replace("\\"ui.act\\"", "\\"ui.axx\\""))
        assertThrows(IllegalArgumentException::class.java) {
            ledger.observe(0L, 10)
        }
    }

    @Test
    fun rejectsFinishWithoutPriorStart() {
        val ledger = FridayEngineeringEventLedger(File.createTempFile("friday-ledger", ".jsonl"))
        assertThrows(IllegalArgumentException::class.java) {
            ledger.append("COMMAND_FINISHED", commandId, "ui.act", "completed", null, revision, manifestHash, 1L)
        }
    }
}
