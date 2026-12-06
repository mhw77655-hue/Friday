package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import org.junit.Test

class FridayEngineeringCommandExpiryPolicyTest {
    @Test
    fun onlyPositiveExpiryAtOrBeforeNowIsExpired() {
        val now = 1_800_000_000_000L
        assertTrue(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", now - 1L), now
            )
        )
        assertTrue(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", now), now
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", now + 1L), now
            )
        )
    }

    @Test
    fun missingMalformedAndNonPositiveExpiryFailClosed() {
        val now = 1_800_000_000_000L
        assertFalse(FridayEngineeringCommandBridge.isExpiredEnvelope(null, now))
        assertFalse(FridayEngineeringCommandBridge.isExpiredEnvelope(JSONObject(), now))
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", 0L), now
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", -1L), now
            )
        )
    }

    @Test
    fun onlyPrivateRegularCommandFilesAreEligibleForPendingProcessing() {
        assertTrue(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "cmd-0123456789abcdef0123456789abcdef.json",
                true
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "legacy-command.json",
                true
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "cmd-0123456789abcdef0123456789abcdef.json",
                false
            )
        )
        assertFalse(
            FridayEngineeringCommandBridge.isEligiblePendingEntry(
                "cmd-0123456789abcdef0123456789abcdef.tmp",
                true
            )
        )
    }

    @Test
    fun quarantineFallsBackWhenAtomicMoveIsUnsupported() {
        val root = Files.createTempDirectory("friday-queue-quarantine").toFile()
        val pending = File(root, "pending").apply { mkdirs() }
        val quarantine = File(root, "quarantine").apply { mkdirs() }
        val source = File(pending, "legacy-command.json").apply { writeText("{}") }
        val destination = File(quarantine, "invalid-test.quarantine.json")
        var fallbackUsed = false

        FridayEngineeringCommandBridge.movePendingEntryToQuarantine(
            source,
            destination,
            atomicMove = { _, _ -> throw AtomicMoveNotSupportedException("source", "target", "test") },
            fallbackMove = { from, to ->
                fallbackUsed = true
                Files.move(from, to)
            }
        )

        assertTrue(fallbackUsed)
        assertFalse(source.exists())
        assertTrue(destination.isFile)
        root.deleteRecursively()
    }

    @Test
    fun liveControlStorageDoesNotReadOrImportRetiredTunnelDirectory() {
        val filesDirectory = Files.createTempDirectory("friday-live-control-isolation").toFile()
        val legacy = File(filesDirectory, "friday-tunnel/engineering-commands/pending").apply { mkdirs() }
        File(legacy, "cmd-0123456789abcdef0123456789abcdef.json").writeText("{}")
        File(legacy.parentFile.parentFile, "engineering-ledger.jsonl").writeText("retired-data")

        val current = FridayEngineeringCommandBridge.engineeringStorageRoot(filesDirectory)

        assertEquals("friday-live-control", current.name)
        assertTrue("retired storage remains untouched and isolated", legacy.isDirectory)
        assertFalse(File(current, "engineering-commands/pending/cmd-0123456789abcdef0123456789abcdef.json").exists())
        assertFalse(File(current, "engineering-ledger.jsonl").exists())
        filesDirectory.deleteRecursively()
    }

    @Test
    fun remoteDiagnosticsMarksUnboundedTurnTraceCountUnavailable() {
        val result = FridayEngineeringCommandBridge.diagnosticsStatusProjection(
            recentFailureCount = 50,
            recentFailuresTruncated = true,
            phoneActionTraceEventCount = 12,
            turnTraceEnabled = true,
            crashRecordCount = 2
        )

        assertEquals(50, result.getInt("recent_failure_count"))
        assertTrue(result.getBoolean("recent_failures_truncated"))
        assertTrue(result.getBoolean("turn_trace_enabled"))
        assertTrue(result.isNull("turn_trace_record_count"))
        assertFalse(result.getBoolean("turn_trace_count_available"))
    }

    @Test
    fun invalidClockDoesNotExpireCommands() {
        assertFalse(
            FridayEngineeringCommandBridge.isExpiredEnvelope(
                JSONObject().put("expires_at_epoch_ms", 1L), 0L
            )
        )
    }
}
