package ai.friday.assistant.livecontrol

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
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
    fun migratesPrivateEngineeringDataOutOfTheRetiredTunnelDirectory() {
        val filesDirectory = Files.createTempDirectory("friday-live-control-storage").toFile()
        val legacy = File(filesDirectory, "friday-tunnel")
        val pending = File(legacy, "engineering-commands/pending").apply { mkdirs() }
        val command = File(pending, "cmd-0123456789abcdef0123456789abcdef.json").apply { writeText("{}") }
        val ledger = File(legacy, "engineering-ledger.jsonl").apply { writeText("preserve-ledger") }

        val current = FridayEngineeringCommandBridge.engineeringStorageRoot(filesDirectory)

        assertEquals("friday-live-control", current.name)
        assertFalse(legacy.exists())
        assertTrue(File(current, "engineering-commands/pending/${command.name}").isFile)
        assertEquals("preserve-ledger", File(current, "engineering-ledger.jsonl").readText())
        filesDirectory.deleteRecursively()
    }

    @Test
    fun migratesStrayLegacyLedgerIntoAnExistingLiveControlDirectory() {
        val filesDirectory = Files.createTempDirectory("friday-live-control-ledger-migration").toFile()
        val current = File(filesDirectory, "friday-live-control").apply { mkdirs() }
        File(current, "engineering-commands/pending").apply { mkdirs() }
        val legacy = File(filesDirectory, "friday-tunnel").apply { mkdirs() }
        File(legacy, "engineering-ledger.jsonl").writeText("preserve-ledger")

        val migrated = FridayEngineeringCommandBridge.engineeringStorageRoot(filesDirectory)

        assertEquals("friday-live-control", migrated.name)
        assertTrue(File(migrated, "engineering-commands/pending").isDirectory)
        assertEquals("preserve-ledger", File(migrated, "engineering-ledger.jsonl").readText())
        assertFalse(legacy.exists())
        filesDirectory.deleteRecursively()
    }

    @Test
    fun refusesToOverwriteDifferentLiveControlLedgerDuringMigration() {
        val filesDirectory = Files.createTempDirectory("friday-live-control-ledger-conflict").toFile()
        val current = File(filesDirectory, "friday-live-control").apply { mkdirs() }
        File(current, "engineering-ledger.jsonl").writeText("current-ledger")
        val legacy = File(filesDirectory, "friday-tunnel").apply { mkdirs() }
        File(legacy, "engineering-ledger.jsonl").writeText("legacy-ledger")

        assertThrows(IllegalArgumentException::class.java) {
            FridayEngineeringCommandBridge.engineeringStorageRoot(filesDirectory)
        }
        assertEquals("current-ledger", File(current, "engineering-ledger.jsonl").readText())
        assertEquals("legacy-ledger", File(legacy, "engineering-ledger.jsonl").readText())
        filesDirectory.deleteRecursively()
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
