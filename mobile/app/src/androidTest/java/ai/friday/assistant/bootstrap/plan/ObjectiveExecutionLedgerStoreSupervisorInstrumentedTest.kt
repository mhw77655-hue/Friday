package ai.friday.assistant.bootstrap.plan

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ObjectiveExecutionLedgerStoreSupervisorInstrumentedTest {
    private val base = ApplicationProvider.getApplicationContext<Context>()
    private val filesRoot = File(base.cacheDir, "supervisor-ledger-${UUID.randomUUID()}")

    @After
    fun cleanUp() {
        filesRoot.deleteRecursively()
    }

    private fun storeWith(task: JSONObject): ObjectiveExecutionLedgerStore {
        val context = object : ContextWrapper(base) {
            override fun getFilesDir(): File = filesRoot
        }
        val directory = File(filesRoot, "friday-development/plan")
        check(directory.mkdirs() || directory.isDirectory)
        File(directory, "execution-ledger.json").writeText(
            JSONObject().put("tasks", JSONArray().put(task)).toString(), Charsets.UTF_8
        )
        return ObjectiveExecutionLedgerStore(context)
    }

    private fun failedCandidateTask() = JSONObject()
        .put("task_id", "candidate-task-123")
        .put("objective_id", "F")
        .put("task_type", "BOUNDED_DEVELOPMENT_STEP")
        .put("status", "CI_FAILED_AWAITING_SANDBOX_TRIAGE")
        .put("risk", "LOW")
        .put("reversible", true)
        .put("requires_owner_approval", false)
        .put("ci", JSONObject().put("state", "FAILURE").put("failed", 1))
        .put("goal", "Fix the verified candidate failure.")
        .put("acceptance_criteria", JSONArray().put("Add a regression test."))
        .put("evidence_needed", JSONArray().put("Exact candidate test evidence."))
        .put("candidate", JSONObject()
            .put("commit_sha", "a".repeat(40))
            .put("number", 42)
            .put("url", "https://github.com/mhw77655-hue/Friday/pull/42")
            .put("branch", "friday/candidate/42"))

    // recordCandidateSandboxResult accepts the sandbox result itself. The
    // ledger method adds the outer trigger/CI/sandbox envelope before invoking
    // CandidateRepairPlanner; passing that envelope here nested it twice and
    // correctly prevented a repair from being created.
    private fun confirmedFailureEvidence() = JSONObject()
        .put("status", "FAIL")
        .put("reason", "One exact-candidate regression test failed.")
        .put("summary", JSONObject()
                .put("expected_commit_sha", "a".repeat(40))
                .put("checked_out_commit_sha", "a".repeat(40))
                .put("test_profile", "android-debug")
                .put("failure_classification", "ACTIONABLE_DEFECT")
                .put("failure_evidence_kind", "TEST")
                .put("test_failure_count", 1)
                .put("apk_sha256", "b".repeat(64))
                .put("test_failures", JSONArray().put(JSONObject()
                    .put("test", "CandidateRegressionTest")
                    .put("kind", "ASSERTION")
                    .put("detail", "Expected state to persist."))))

    private fun response(diagnosis: String = "The candidate does not verify its postcondition.") = JSONObject()
        .put("diagnosis", diagnosis)
        .put("recommended_fix", "Add an independent postcondition assertion and preserve the original behavior.")
        .put("hypotheses", JSONArray().put("The success flag is not tied to the resulting state."))
        .put("regression_tests", JSONArray().put("Assert the persisted state after process recreation."))
        .put("risk_notes", "Keep the change limited to the failed candidate.")
        .put("evidence_requests", JSONArray().put("Inspect the exact failing assertion and candidate diff."))
        .put("confidence", 84)

    @Test
    fun confirmedFailureCreatesDurableRequestAndBlocksRepairUntilResponse() {
        val store = storeWith(failedCandidateTask())
        store.recordCandidateSandboxResult("candidate-task-123", confirmedFailureEvidence())
        val repair = store.snapshot()!!.getJSONArray("tasks").getJSONObject(1)
        assertEquals("QUEUED", repair.getString("status"))
        assertEquals("REQUESTED", repair.getJSONObject("supervisor_consultation").getString("state"))
        assertNull(store.nextQueuedChildTask())

        val request = store.nextSupervisorConsultation()!!
        assertEquals("candidate-task-123-repair-1", request.getString("task_id"))
        assertFalse(request.getBoolean("private_phone_data_included"))
        assertFalse(request.getBoolean("conversation_history_included"))
        val consultation = request.getJSONObject("request")
        assertTrue(consultation.getString("failure_summary").contains("ACTIONABLE_DEFECT"))
        assertFalse(consultation.getString("failure_summary").contains("One exact-candidate regression test failed."))
        assertTrue(store.recordSupervisorResponse(
            request.getString("task_id"), consultation.getString("request_id"), "a".repeat(40),
            "chatgpt-response-0001", "CHATGPT", response()
        ))
        assertEquals(1, store.snapshot()!!.getJSONArray("tasks").getJSONObject(1)
            .getJSONObject("supervisor_consultation").getJSONArray("responses").length())
        assertNotNull(store.nextQueuedChildTask())
    }

    @Test
    fun responseIsIdempotentAndAllowsOneResponsePerProvider() {
        val store = storeWith(failedCandidateTask())
        store.recordCandidateSandboxResult("candidate-task-123", confirmedFailureEvidence())
        val request = store.nextSupervisorConsultation()!!
        val consultation = request.getJSONObject("request")
        val taskId = request.getString("task_id")
        val requestId = consultation.getString("request_id")
        val sha = "a".repeat(40)
        assertTrue(store.recordSupervisorResponse(taskId, requestId, sha, "chatgpt-response-0001", "CHATGPT", response()))
        assertTrue(store.recordSupervisorResponse(taskId, requestId, sha, "chatgpt-response-0001", "CHATGPT", response()))
        assertTrue(store.recordSupervisorResponse(taskId, requestId, sha, "claude-response-0001", "CLAUDE",
            response("A missing lifecycle guard caused the failure.")))
        assertEquals(2, store.snapshot()!!.getJSONArray("tasks").getJSONObject(1)
            .getJSONObject("supervisor_consultation").getJSONArray("responses").length())
        assertTrue(runCatching {
            store.recordSupervisorResponse(taskId, requestId, sha, "chatgpt-response-0002", "CHATGPT", response())
        }.isFailure)
    }

    @Test
    fun staleCandidateAndExpiredConsultationResponsesAreRejected() {
        val store = storeWith(failedCandidateTask())
        store.recordCandidateSandboxResult("candidate-task-123", confirmedFailureEvidence())
        val request = store.nextSupervisorConsultation()!!
        val consultation = request.getJSONObject("request")
        val taskId = request.getString("task_id")
        val requestId = consultation.getString("request_id")
        assertTrue(runCatching {
            store.recordSupervisorResponse(taskId, requestId, "c".repeat(40), "chatgpt-response-0001", "CHATGPT", response())
        }.isFailure)
        val expiry = consultation.getLong("expires_at_epoch_ms") + 1
        store.expireStaleSupervisorConsultations(expiry)
        assertNull(store.nextSupervisorConsultation(expiry))
        assertTrue(runCatching {
            store.recordSupervisorResponse(taskId, requestId, "a".repeat(40), "chatgpt-response-0001", "CHATGPT", response(), expiry)
        }.isFailure)
        assertEquals("EXPIRED", store.snapshot()!!.getJSONArray("tasks").getJSONObject(1)
            .getJSONObject("supervisor_consultation").getString("state"))
    }

    @Test
    fun supervisorResponsesRejectCredentialLikeContent() {
        val store = storeWith(failedCandidateTask())
        store.recordCandidateSandboxResult("candidate-task-123", confirmedFailureEvidence())
        val request = store.nextSupervisorConsultation()!!
        val consultation = request.getJSONObject("request")
        assertTrue(runCatching {
            store.recordSupervisorResponse(
                request.getString("task_id"), consultation.getString("request_id"), "a".repeat(40),
                "chatgpt-response-0001", "CHATGPT",
                response("Authorization: Bearer abcdefghijklmnopqrstuvwxyz123456")
            )
        }.isFailure)
    }
}
