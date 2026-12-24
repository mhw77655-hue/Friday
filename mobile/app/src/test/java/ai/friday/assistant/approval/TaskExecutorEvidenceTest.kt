package ai.friday.assistant.approval

import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.inbox.InboxTaskStatus
import ai.friday.assistant.inbox.LocalTaskInbox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TaskExecutorEvidenceTest {
    private fun tempDir(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "task-evidence-" + System.nanoTime())
        check(dir.mkdirs())
        return dir
    }

    @Test
    fun optedInTaskRequiresIndependentVerifierAndPersistsFailureAssessment() = runBlocking {
        val dir = tempDir()
        val inbox = LocalTaskInbox(FileStorage(dir), CoroutineScope(Dispatchers.Default))
        inbox.awaitReady()
        val task = inbox.submit("test", "Verify a tablet screen", "REMOTE_UI_CHECK", emptyMap())
        val claimed = requireNotNull(inbox.claimNext())

        TaskExecutor.init(dir)
        TaskExecutor.executeCapability = { _, _ ->
            Result.success(
                mapOf(
                    "acceptance_requirements" to listOf(
                        mapOf(
                            "id" to "screen",
                            "description" to "The target screen is visible",
                            "accepted_evidence_kinds" to listOf("screenshot")
                        )
                    ),
                    "evidence" to listOf(
                        mapOf(
                            "requirement_id" to "screen",
                            "kind" to "screenshot",
                            "source" to "test-fixture",
                            "verifier" to "friday.device_observer",
                            "reference" to "artifact://screen/1",
                            "observed_at_epoch_ms" to System.currentTimeMillis(),
                            "verified" to true
                        )
                    )
                )
            )
        }
        TaskExecutor.verifyTaskEvidence = { false }
        try {
            val result = TaskExecutor.runTask(claimed, inbox)
            assertFalse(result.applied)
            assertTrue(result.reason.orEmpty().contains("acceptance requirements"))
            val failed = inbox.getTask(task.id)!!
            assertEquals(InboxTaskStatus.FAILED, failed.status)
            assertNotNull(failed.result)
            val assessment = failed.result!!.get("assessment") as Map<*, *>
            assertEquals(false, assessment["complete"])

            val reopened = LocalTaskInbox(FileStorage(dir), CoroutineScope(Dispatchers.Default))
            reopened.awaitReady()
            val restored = reopened.getTask(task.id)!!
            assertEquals(InboxTaskStatus.FAILED, restored.status)
            val restoredAssessment = restored.result!!.get("assessment") as Map<*, *>
            assertEquals(false, restoredAssessment["complete"])
            val requirement = (restoredAssessment["requirements"] as List<*>).single() as Map<*, *>
            assertEquals("screen", requirement["requirement_id"])
            assertEquals(
                "evidence was untrusted, stale, incomplete or of an unacceptable kind",
                requirement["reason"]
            )
        } finally {
            TaskExecutor.executeCapability = null
            TaskExecutor.verifyTaskEvidence = null
        }
    }
}
