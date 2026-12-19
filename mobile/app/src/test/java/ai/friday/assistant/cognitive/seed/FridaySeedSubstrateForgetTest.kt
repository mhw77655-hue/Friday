package ai.friday.assistant.cognitive.seed

import ai.friday.assistant.memory.provenance.JsonlTombstoneStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FridaySeedSubstrateForgetTest {
    @Test
    fun forgetPurgesExistingAssociationsAndBlocksIncidentalRelearningAcrossRestart() {
        val root = File(System.getProperty("java.io.tmpdir"), "friday-seed-forget-${System.nanoTime()}")
        assertTrue(root.mkdirs())
        val journal = File(root, "experiences.bin")
        val tombstones = JsonlTombstoneStore(File(root, "forget-tombstones.jsonl"))
        try {
            val seed = FridaySeedSubstrate(journal, nowMs = { 1_000L }, tombstoneStore = tombstones)
            assertTrue(seed.rememberFact("locker_code", "4471"))
            assertEquals("4471", seed.recallFact("locker_code"))
            assertTrue(seed.experienceCount() > 0)

            tombstones.tombstone("memory-locker-code", "Sara's locker code is 4471")
            assertTrue(seed.purgeContaining("Sara's locker code is 4471") > 0)
            assertNull("forgotten fact must not remain recallable", seed.recallFact("locker_code"))
            assertFalse("incidental re-learning must be suppressed", seed.rememberFact("locker_code", "4471"))

            val restarted = FridaySeedSubstrate(journal, nowMs = { 1_000L }, tombstoneStore = tombstones)
            assertNull("forget must survive process restart", restarted.recallFact("locker_code"))
            assertEquals(0, restarted.infer(mapOf("fact:locker_code" to 1.0)).size)
        } finally {
            root.deleteRecursively()
        }
    }
}
