package ai.friday.assistant.livecontrol

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandObjectiveStatusTest {
    @Test
    fun reportsBoundedObjectivePhaseAndTaskEvidenceWithoutScopeOrPayloads() {
        val ledger = JSONObject()
            .put("schema_version", 1)
            .put("plan_sha256", "a".repeat(64))
            .put("source_revision", "b".repeat(40))
            .put("execution_state", "PLAN_RECONCILED_TASKS_REQUIRE_REAL_EVIDENCE")
            .put("active_task_id", "phase-a-0")
            .put("objectives", JSONArray().put(JSONObject()
                .put("id", "A").put("title", "First Friday").put("status", "IN_PROGRESS")
                .put("content_sha256", "c".repeat(64)).put("scope_markdown", "private long scope")))
            .put("phases", JSONArray().put(JSONObject()
                .put("id", 0).put("title", "Baseline").put("status", "UNASSESSED")
                .put("content_sha256", "d".repeat(64)).put("scope_markdown", "private phase scope")
                .put("evidence_refs", JSONArray().put("run-1"))))
            .put("tasks", JSONArray().put(JSONObject()
                .put("task_id", "phase-a-0").put("objective_id", "A").put("phase_id", 0)
                .put("task_type", "PHASE_EVIDENCE_ASSESSMENT").put("goal", "Assess evidence")
                .put("status", "QUEUED").put("executor", "NOT_ASSIGNED")
                .put("dependency_state", "NOT_EXTRACTED_FROM_CANONICAL_PLAN")
                .put("checkpoint", JSONObject().put("stage", "NOT_STARTED"))
                .put("scope_markdown", "private task scope").put("raw_log", "must not escape")))
        val summary = FridayEngineeringCommandBridge.summarizeObjectiveLedger(ledger)
        assertTrue(summary.getBoolean("available"))
        assertEquals(1, summary.getInt("objective_count"))
        assertEquals(
            "objective_plan_and_decomposition_state_not_proof_of_task_execution",
            summary.getString("execution_state_semantics")
        )
        assertEquals("IN_PROGRESS", summary.getJSONArray("objectives").getJSONObject(0).getString("status"))
        assertEquals(1, summary.getInt("phase_count"))
        assertEquals(1, summary.getJSONArray("phases").getJSONObject(0).getInt("evidence_ref_count"))
        assertEquals("QUEUED", summary.getJSONArray("tasks").getJSONObject(0).getString("status"))
        assertFalse(summary.toString().contains("private long scope"))
        assertFalse(summary.toString().contains("private phase scope"))
        assertFalse(summary.toString().contains("private task scope"))
        assertFalse(summary.toString().contains("must not escape"))
    }

    @Test
    fun missingLedgerIsReportedAsUnavailableRatherThanAnEmptyPlan() {
        val summary = FridayEngineeringCommandBridge.summarizeObjectiveLedger(null)
        assertFalse(summary.getBoolean("available"))
        assertEquals("objective_ledger_not_initialized", summary.getString("reason"))
    }
    @Test
    fun builderCloudExecutionRequiresBothExplicitConsentAndVerifiedConnection() {
        val consentOnly = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = true,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = listOf("SUCCEEDED"),
            periodicWorkStates = listOf("ENQUEUED")
        )
        assertFalse(consentOnly.getBoolean("execution_ready"))
        assertFalse(consentOnly.getBoolean("cloud_execution_authorized"))
        assertFalse(consentOnly.getBoolean("worker_active"))
        assertTrue(consentOnly.getBoolean("worker_scheduled"))
        assertEquals("SCHEDULED_NOT_RUNNING", consentOnly.getString("execution_state"))
        assertEquals(
            "workmanager_schedule_exists_not_proof_of_active_execution",
            consentOnly.getString("worker_scheduled_semantics")
        )
        assertTrue(consentOnly.getJSONArray("blockers").toString().contains("chatgpt_plan_not_connected"))

        val connected = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = true,
            chatGptConnected = true,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = listOf("RUNNING"),
            periodicWorkStates = listOf("ENQUEUED")
        )
        assertTrue(connected.getBoolean("execution_ready"))
        assertTrue(connected.getBoolean("cloud_execution_authorized"))
        assertTrue(connected.getBoolean("candidate_publication_ready"))
        assertTrue(connected.getBoolean("worker_active"))
        assertEquals("RUNNING", connected.getString("execution_state"))
    }

    @Test
    fun localExecutionDoesNotImplyGitHubPublicationAuthorization() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = false,
            residentModelAvailable = true,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList()
        )
        assertTrue(result.getBoolean("execution_ready"))
        assertTrue(result.getBoolean("local_execution_authorized"))
        assertFalse(result.getBoolean("cloud_execution_authorized"))
        assertFalse(result.getBoolean("candidate_publication_ready"))
        assertTrue(result.getJSONArray("blockers").toString().contains("github_repository_credential_missing"))
    }

    @Test
    fun noBuilderExecutionPathIsReportedWhenNoLocalModelOrConsentedCloudPlanExists() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = true,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = listOf("SUCCEEDED"),
            periodicWorkStates = emptyList()
        )
        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("candidate_publication_ready"))
        assertTrue(result.getJSONArray("blockers").toString().contains("no_authorized_execution_model"))
        assertFalse(result.getBoolean("worker_active"))
        assertEquals("BLOCKED", result.getString("execution_state"))
    }

    @Test
    fun capabilityManifestInvocationRequiresExactInstalledDigest() {
        assertTrue(
            FridayEngineeringCommandBridge.isCurrentManifestHash(
                "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5"
            )
        )
        assertFalse(FridayEngineeringCommandBridge.isCurrentManifestHash("0".repeat(64)))
        assertFalse(FridayEngineeringCommandBridge.isCurrentManifestHash("49E9376F265B5397890AE5D4629ACE63E8F3359A576E07F61EB100B9866A06D9"))
        assertFalse(FridayEngineeringCommandBridge.isCurrentManifestHash("missing"))
    }

    @Test
    fun commandIdentityDigestMatchesGoManifestBoundEnvelope() {
        val args = JSONObject()
        assertEquals(
            """{"operation":"builder.status","arguments":{},"manifest_hash":"c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5","source_revision":"0123456789abcdef0123456789abcdef01234567","idempotency_key":"builder-status-manifest-001"}""",
            FridayEngineeringCommandBridge.commandIdentityPayload(
                "builder.status",
                args,
                "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5",
                "0123456789abcdef0123456789abcdef01234567",
                "builder-status-manifest-001"
            )
        )
        assertEquals(
            "cf136edae9e74b08fe68d83cd0590c6c1ae8d434ea9b877f21137d407eeb2778",
            FridayEngineeringCommandBridge.commandIdentitySha256(
                "builder.status",
                args,
                "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5",
                "0123456789abcdef0123456789abcdef01234567",
                "builder-status-manifest-001"
            )
        )
    }


    @Test
    fun eventLedgerChainsCommandsAndPaginatesBySequenceCursor() {
        val file = java.io.File.createTempFile("friday-ledger", ".jsonl")
        file.delete()
        val ledger = FridayEngineeringEventLedger(file)
        val revision = "0123456789abcdef0123456789abcdef01234567"
        val manifest = "a".repeat(64)
        ledger.append("COMMAND_STARTED", "cmd-" + "1".repeat(32), "builder.status",
            "STARTED", null, revision, manifest, 1_800_000_000_000L)
        ledger.append("COMMAND_FINISHED", "cmd-" + "1".repeat(32), "builder.status",
            "completed", null, revision, manifest, 1_800_000_000_001L)
        ledger.append("COMMAND_STARTED", "cmd-" + "2".repeat(32), "events.observe",
            "STARTED", null, revision, manifest, 1_800_000_000_002L)

        val firstPage = ledger.observe(afterSequence = 0, limit = 2)
        assertEquals("VERIFIED", firstPage.getString("integrity"))
        assertEquals(3, firstPage.getInt("head_sequence"))
        assertEquals(2, firstPage.getJSONArray("events").length())
        assertEquals(2, firstPage.getLong("next_cursor"))
        assertTrue(firstPage.getBoolean("has_more"))

        val secondPage = ledger.observe(afterSequence = firstPage.getLong("next_cursor"), limit = 2)
        assertEquals(1, secondPage.getJSONArray("events").length())
        assertEquals(3, secondPage.getLong("next_cursor"))
        assertFalse(secondPage.getBoolean("has_more"))
        assertFalse(firstPage.toString().contains("arguments"))
        file.delete()
    }

    @Test
    fun eventLedgerRejectsTamperedRecordsInsteadOfReturningUnverifiedHistory() {
        val file = java.io.File.createTempFile("friday-ledger-tamper", ".jsonl")
        file.delete()
        val ledger = FridayEngineeringEventLedger(file)
        ledger.append("COMMAND_STARTED", "cmd-" + "3".repeat(32), "builder.status",
            "STARTED", null, "0123456789abcdef0123456789abcdef01234567", "b".repeat(64), 1_800_000_000_000L)
        file.writeText(file.readText().replace("builder.status", "builder.kick"))
        val failure = runCatching { ledger.observe(afterSequence = 0, limit = 10) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("ledger_event_hash_invalid"))
        file.delete()
    }


    @Test
    fun readOnlyOperationalInspectionDoesNotRequireSeparateEngineeringControlGrant() {
        val readOnly = listOf(
            "tasks.list",
            "models.status",
            "runtime.status",
            "diagnostics.status",
            "diagnostics.failures",
            "diagnostics.process_exits",
            "events.observe",
            "objectives.status",
            "builder.status",
            "system.graph"
        )
        readOnly.forEach { operation ->
            assertFalse(
                "$operation should be available through the enabled, signed read-only Live Control scope",
                FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(operation)
            )
        }
    }

    @Test
    fun stateChangingAndSensitiveCommandsStillRequireStandingEngineeringControlGrant() {
        val protectedOperations = listOf(
            "memory.query",
            "memory.history",
            "memory.add_fact",
            "models.set_active_provider",
            "models.load_model",
            "models.unload_model",
            "models.refresh_health",
            "runtime.refresh_inventory",
            "ui.snapshot",
            "ui.act",
            "builder.kick",
            "unknown"
        )
        protectedOperations.forEach { operation ->
            assertTrue(
                "$operation must remain behind the standing engineering-control grant",
                FridayEngineeringCommandBridge.requiresStandingEngineeringAuthorization(operation)
            )
        }
    }
}
