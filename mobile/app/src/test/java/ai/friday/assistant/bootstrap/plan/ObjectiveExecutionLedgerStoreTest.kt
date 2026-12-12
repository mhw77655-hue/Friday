package ai.friday.assistant.bootstrap.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectiveExecutionLedgerStoreTest {
    @Test
    fun publicCloudDecompositionNeverLabelsChildrenAsLocalBuilder() {
        assertEquals("CLOUD_OMNIROUTE", ObjectiveExecutionLedgerStore.PUBLIC_CLOUD_BUILDER_EXECUTOR)
    }

    @Test
    fun objectiveScopeIsRegisteredOnlyOnceAcrossLedgerPasses() {
        val activeHashes = mutableSetOf<String>()

        assertTrue(registerObjectiveAssessmentScope("F", "canonical-hash", activeHashes))
        assertEquals(1, activeHashes.size)

        // A later ensurePhaseAssessmentPackets pass sees the same canonical
        // objective scope and must not append a duplicate parent assessment.
        assertFalse(registerObjectiveAssessmentScope("F", "canonical-hash", activeHashes))
        assertEquals(1, activeHashes.size)
    }
}
