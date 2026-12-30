package ai.friday.assistant.github.reporting

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaInvestigationSupervisorWorkerTest {
    private fun snapshot(
        status: String,
        workflowKind: String = "android",
        summary: String? = null,
        packetAvailable: Boolean = false
    ) = ReaInvestigationCoordinator.Snapshot(
        investigationId = "rea_test_12345678",
        runId = 123L,
        status = status,
        conclusion = null,
        url = null,
        summary = summary,
        workflowKind = workflowKind,
        packetAvailable = packetAvailable
    )

    @Test fun keepsQueuedAndRunningInvestigationsUnderSupervision() {
        assertTrue(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("queued")))
        assertTrue(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("in_progress")))
        assertTrue(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("dispatched")))
    }

    @Test fun retriesEvidenceRetrievalUntilThePacketOrSummaryIsDurable() {
        assertTrue(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("completed")))
        assertTrue(ReaInvestigationSupervisorWorker.needsReconciliation(
            snapshot("completed", workflowKind = "neomas", packetAvailable = false)
        ))
        assertFalse(ReaInvestigationSupervisorWorker.needsReconciliation(
            snapshot("completed", summary = "verified artifact summary")
        ))
        assertFalse(ReaInvestigationSupervisorWorker.needsReconciliation(
            snapshot("completed", workflowKind = "neomas", packetAvailable = true)
        ))
    }

    @Test fun terminalFailedAndCancelledInvestigationsAreNotPolledForever() {
        assertFalse(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("failed")))
        assertFalse(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("cancelled")))
        assertFalse(ReaInvestigationSupervisorWorker.needsReconciliation(snapshot("blocked")))
    }
}
