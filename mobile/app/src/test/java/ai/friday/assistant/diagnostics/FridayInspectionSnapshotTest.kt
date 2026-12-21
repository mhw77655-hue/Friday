package ai.friday.assistant.diagnostics

import ai.friday.assistant.operations.ManagedOperationPhase
import ai.friday.assistant.operations.ManagedOperationSnapshot
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayInspectionSnapshotTest {
    @Test
    fun projectsOnlyAllowlistedFactsAndClosedVocabularyStatuses() {
        val report = JSONObject()
            .put("report_schema", "friday-device-report-v2")
            .put("host_adaptation_snapshot", JSONObject()
                .put("captured_at_epoch_ms", 1_700_000_000_000L)
                .put("app", JSONObject()
                    .put("source_revision", "a".repeat(40))
                    .put("version_name", "1.2.3")
                    .put("version_code", 123L))
                .put("device", JSONObject().put("api_level", 35))
                .put("resources", JSONObject()
                    .put("available_ram_bytes", 1024L)
                    .put("app_storage_available_bytes", 2048L))
                .put("permissions", JSONObject().put("record_audio", true)))
            .put("subsystems", JSONObject()
                .put("network", "Net: connected to private wifi SSID")
                .put("battery", "Battery: 80% charging")
                .put("shizuku", "Shizuku: binder connected; uid=12345")
                .put("microphone", "Mic: permission granted")
                .put("speech_recognition", "recognition result received; transcript omitted")
                .put("voice_process", "voice process bound; private detail")
                .put("model_runtime", "loaded: private-model-name"))
            .put("event_history_count", 17)
            .put("failure_evidence", JSONArray().put(
                JSONObject().put("message", "Bearer secret-token private stack trace")
            ))
            .put("private_memory", "never expose this")
            .put("conversation", "private transcript")

        val snapshot = FridayInspectionSnapshot.fromDiagnosticReport(report, 1_700_000_000_100L)
        val json = snapshot.toJson()
        val encoded = json.toString()

        assertEquals("a".repeat(40), snapshot.sourceRevision)
        assertEquals(35, snapshot.androidApi)
        assertEquals("ready", snapshot.network)
        assertEquals("ready", snapshot.shizuku)
        assertEquals("ready", snapshot.microphonePermission)
        assertEquals("unknown", snapshot.speechRecognition)
        assertEquals(17, snapshot.eventCount)
        assertEquals(1, snapshot.failureCount)
        assertFalse(encoded.contains("secret-token"))
        assertFalse(encoded.contains("private stack trace"))
        assertFalse(encoded.contains("private transcript"))
        assertFalse(encoded.contains("private_memory"))
        assertFalse(encoded.contains("private-model-name"))
        assertFalse(encoded.contains("private wifi SSID"))
        assertTrue(json.getJSONObject("privacy").getBoolean("credentials_or_tokens_included").not())

        val lifecycle = snapshot.copy(
            turnStageCounts = mapOf("MODEL_REQUEST_STARTED" to 2, "PRIVATE_PROMPT" to 99),
            turnRouteCounts = mapOf("MODEL" to 2),
            turnOutcomeCounts = mapOf("FAILED" to 1),
            processExitReasonCounts = mapOf("ANR" to 2, "PRIVATE_REASON_TEXT" to 8),
            recentTurnEvents = listOf(
                TurnDiagnosticJournal.Event(
                    atEpochMs = 1_700_000_000_000L,
                    exchangeId = 42L,
                    stage = TurnDiagnosticJournal.Stage.MODEL_REQUEST_STARTED,
                    route = TurnDiagnosticJournal.Route.MODEL,
                    outcome = TurnDiagnosticJournal.Outcome.STARTED,
                    elapsedMs = null
                )
            )
        ).toJson()
        assertEquals(2, lifecycle.getJSONObject("turn_stage_counts").getInt("MODEL_REQUEST_STARTED"))
        assertFalse(lifecycle.getJSONObject("turn_stage_counts").has("PRIVATE_PROMPT"))
        assertEquals(2, lifecycle.getJSONObject("turn_route_counts").getInt("MODEL"))
        assertEquals(1, lifecycle.getJSONObject("turn_outcome_counts").getInt("FAILED"))
        assertEquals(2, lifecycle.getJSONObject("process_exit_reason_counts").getInt("ANR"))
        assertFalse(lifecycle.getJSONObject("process_exit_reason_counts").has("PRIVATE_REASON_TEXT"))
        val events = lifecycle.getJSONArray("recent_turn_events")
        assertEquals(1, events.length())
        assertEquals("MODEL_REQUEST_STARTED", events.getJSONObject(0).getString("stage"))
        assertEquals(42L, events.getJSONObject(0).getLong("exchange_id"))
        assertFalse(events.getJSONObject(0).has("message"))
        assertTrue(lifecycle.getJSONObject("privacy").getBoolean("structured_turn_lifecycle_events_included"))
    }

    @Test
    fun remoteV2ProjectionMatchesVersionedAllowlistAndExcludesLocalOnlyInventory() {
        val snapshot = FridayInspectionSnapshot(
            capturedAtEpochMs = 1_700_000_000_000L,
            deviceCaptureAtEpochMs = 1_700_000_000_000L,
            sourceRevision = "a".repeat(40),
            appVersionName = "1.0.982",
            appVersionCode = 1982L,
            androidApi = 34,
            network = "ready",
            battery = "ready",
            shizuku = "ready",
            microphonePermission = "ready",
            speechRecognition = "ready",
            voiceRuntime = "ready",
            modelRuntime = "degraded",
            availableMemoryBytes = 1024L,
            availableStorageBytes = 2048L,
            eventCount = 0,
            failureCount = 0,
            installedGgufCount = 3,
            installedCatalogGgufCount = 1,
            importedGgufFileCount = 2,
            modelImportPhase = "COMPLETE",
            modelImportModelId = "qwen3.5-2b",
            modelImportBytesProcessed = 1200L,
            modelImportExpectedBytes = 1200L,
            inferenceRuntimeState = "SERVICE_READY",
            inferenceBackendId = "aarch64.asm.nano",
            inferenceActiveModelCount = 1,
            inferenceActiveGenerationCount = 2,
            inferenceCapabilities = setOf("STREAMING", "RUNTIME_DIAGNOSTICS"),
            onDeviceSpeechRecognitionAvailable = true,
            systemTtsEnginePresent = true,
            voiceModelInventory = JSONObject().put("models", JSONArray().put(JSONObject().put("id", "moonshine-en").put("present", false))),
            voiceTurnEventCount = 3,
            voiceTurnStageCounts = mapOf("FINAL_TRANSCRIPT_RECEIVED" to 1, "TTS_COMPLETED" to 1),
            sttFailureCount = 2,
            sttLastFailureCode = "PLATFORM_RECOGNIZER_ERROR",
            storageUsage = JSONObject()
                .put("model_vault_bytes", 2_000_000_000L)
                .put("imported_model_bytes", 400_000_000L)
                .put("totals_are_overlapping_not_additive", true)
                .put("semantics", "aggregate_bytes_only_no_paths_or_filenames")
        )
        val remote = snapshot.toRemoteJson()
        assertEquals(FridayInspectionSnapshot.REMOTE_SCHEMA, remote.getString("schema"))
        assertEquals("SERVICE_READY", remote.getString("inference_runtime_state"))
        assertEquals("generating", remote.getString("inference_readiness"))
        assertEquals("active_transport_only_not_verified_internet", remote.getString("network_semantics"))
        assertEquals("voice_host_and_state_only_not_end_to_end_audio_quality", remote.getString("voice_runtime_semantics"))
        assertEquals("model_tier_availability_for_activation_not_proof_of_loaded_model", remote.getString("model_runtime_semantics"))
        assertEquals("aarch64.asm.nano", remote.getString("inference_backend_id"))
        assertTrue(remote.getBoolean("on_device_speech_recognition_available"))
        assertTrue(remote.getBoolean("system_tts_engine_present"))
        assertEquals("moonshine-en", remote.getJSONObject("voice_model_inventory").getJSONArray("models").getJSONObject(0).getString("id"))
        assertEquals(3, remote.getInt("voice_turn_event_count"))
        assertEquals(1, remote.getJSONObject("voice_turn_stage_counts").getInt("FINAL_TRANSCRIPT_RECEIVED"))
        assertEquals(1, remote.getJSONObject("voice_turn_stage_counts").getInt("TTS_COMPLETED"))
        assertEquals(2, remote.getInt("stt_failure_count"))
        assertEquals(2_000_000_000L, remote.getJSONObject("storage_usage").getLong("model_vault_bytes"))
        assertEquals("aggregate_bytes_only_no_paths_or_filenames", remote.getJSONObject("storage_usage").getString("semantics"))
        assertTrue(remote.getJSONObject("storage_usage").getBoolean("totals_are_overlapping_not_additive"))
        assertFalse(remote.getJSONObject("privacy").getBoolean("storage_paths_or_filenames_included"))
        assertEquals("PLATFORM_RECOGNIZER_ERROR", remote.getString("stt_last_failure_code"))
        assertEquals(1, remote.getInt("inference_active_model_count"))
        assertEquals(2, remote.getInt("inference_active_generation_count"))
        assertEquals(2, remote.getJSONArray("inference_capabilities").length())
        val embedding = snapshot.copy(
            inferenceActiveGenerationCount = 0,
            inferenceActivePointEmbeddingCount = 1,
            inferenceCapabilities = setOf("POINT_EMBEDDINGS")
        ).toRemoteJson()
        assertEquals("embedding", embedding.getString("inference_readiness"))
        assertEquals(1, embedding.getInt("inference_active_point_embedding_count"))
        assertEquals(
            "POINT_EMBEDDINGS",
            embedding.getJSONArray("inference_capabilities").getString(0)
        )
        assertEquals(3, remote.getInt("installed_gguf_count"))
        assertEquals(1, remote.getInt("installed_catalog_gguf_count"))
        assertEquals(2, remote.getInt("imported_gguf_file_count"))
        assertEquals("COMPLETE", remote.getJSONObject("model_import").getString("phase"))
        assertFalse(remote.has("live_capability_inventory"))
        assertFalse(remote.has("managed_operation"))
        assertFalse(remote.has("recent_turn_events"))
        val privacy = remote.getJSONObject("privacy")
        assertEquals(8, privacy.length())
        privacy.keys().forEach { key -> assertFalse(privacy.getBoolean(key)) }
    }

    @Test
    fun speechLanguageSupportProbeDistinguishesUnsupportedChecksFromLanguageFailures() {
        assertEquals(
            "CHECK_UNSUPPORTED",
            speechLanguageSupportProbeErrorStatus(android.speech.SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT)
        )
        assertEquals(
            "UNSUPPORTED",
            speechLanguageSupportProbeErrorStatus(android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)
        )
        assertEquals(
            "PENDING_DOWNLOAD_EXACT",
            speechLanguageSupportProbeErrorStatus(android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
        )
        assertEquals(
            "CHECK_ERROR",
            speechLanguageSupportProbeErrorStatus(android.speech.SpeechRecognizer.ERROR_CLIENT)
        )
    }

    @Test
    fun rejectsUnsupportedReportSchema() {
        val error = runCatching {
            FridayInspectionSnapshot.fromDiagnosticReport(
                JSONObject().put("report_schema", "unknown"), 1L
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun doesNotAcceptUntrustedRevisionOrVersionStrings() {
        val report = JSONObject()
            .put("report_schema", "friday-device-report-v2")
            .put("host_adaptation_snapshot", JSONObject()
                .put("app", JSONObject()
                    .put("source_revision", "main\nBearer secret")
                    .put("version_name", "1.0\nprivate")))
        val snapshot = FridayInspectionSnapshot.fromDiagnosticReport(report, 1L)
        assertEquals("unknown", snapshot.sourceRevision)
        assertEquals("unknown", snapshot.appVersionName)
    }
    @Test
    fun liveInspectionExportsOnlyNonNegativeAggregateDiagnosticCounts() {
        val counts = FridayInspectionSnapshotProvider.aggregateDiagnosticCounts(
            turnEvents = 23,
            crashRecords = 2,
            processExitRecords = 4
        )
        assertEquals(23, counts.first)
        assertEquals(6, counts.second)

        val empty = FridayInspectionSnapshotProvider.aggregateDiagnosticCounts(
            turnEvents = -1,
            crashRecords = -3,
            processExitRecords = 0
        )
        assertEquals(0, empty.first)
        assertEquals(0, empty.second)
    }

    @Test
    fun modelRuntimeStatusUsesAvailabilityAcrossConversationalLocalTiers() {
        // The local reasoning model is a valid conversational runtime even
        // when the resident tier is empty and the legacy provider is HEURISTIC.
        assertEquals("ready", FridayInspectionSnapshotProvider.modelRuntimeStatus(true, true))
        assertEquals("starting", FridayInspectionSnapshotProvider.modelRuntimeStatus(true, false, "LOADING"))
        assertEquals("degraded", FridayInspectionSnapshotProvider.modelRuntimeStatus(true, false, "WAITING_FOR_NATIVE_RUNTIME"))
        assertEquals("unavailable", FridayInspectionSnapshotProvider.modelRuntimeStatus(false, false, "ENGINE_INITIALIZATION_FAILED"))
        assertEquals("unavailable", FridayInspectionSnapshotProvider.modelRuntimeStatus(true, false))
        assertEquals("unknown", FridayInspectionSnapshotProvider.modelRuntimeStatus(false, false))
    }

    @Test
    fun modelBootstrapEvidenceIsClosedAndPrivacySafe() {
        assertEquals(
            "WAITING_FOR_NATIVE_RUNTIME",
            FridayInspectionSnapshot.closedModelBootstrapState("WAITING_FOR_NATIVE_RUNTIME")
        )
        assertEquals(
            "UNKNOWN",
            FridayInspectionSnapshot.closedModelBootstrapState("Bearer secret")
        )

        val json = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L, deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40), appVersionName = "1.0",
            appVersionCode = 1L, androidApi = 34, network = "ready",
            battery = "ready", shizuku = "ready", microphonePermission = "ready",
            speechRecognition = "unknown", voiceRuntime = "unknown",
            modelRuntime = "degraded", availableMemoryBytes = 1L,
            availableStorageBytes = 1L, eventCount = 0, failureCount = 0,
            nativeInferenceLibraryPresent = false,
            installedGgufCount = -3,
            modelBootstrapState = "private reason text"
        ).toJson()

        assertEquals(false, json.getBoolean("native_inference_library_present"))
        assertEquals(0, json.getInt("installed_gguf_count"))
        assertEquals("UNKNOWN", json.getString("model_bootstrap_state"))
        assertFalse(json.toString().contains("private reason text"))
    }

    @Test
    fun modelImportInspectionIsLiveStateButNeverLeaksFailureTextOrUnsafeIdentifiers() {
        val json = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L, deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40), appVersionName = "1.0",
            appVersionCode = 1L, androidApi = 34, network = "ready",
            battery = "ready", shizuku = "ready", microphonePermission = "ready",
            speechRecognition = "ready", voiceRuntime = "ready", modelRuntime = "degraded",
            availableMemoryBytes = 1L, availableStorageBytes = 1L,
            eventCount = 0, failureCount = 0,
            modelImportPhase = "VERIFYING",
            modelImportModelId = "qwen3.5-2b-uncensored",
            modelImportBytesProcessed = 900_000_000L,
            modelImportExpectedBytes = 1_200_000_000L,
            modelImportActive = true,
            modelImportErrorPresent = false
        ).toJson()
        val importing = json.getJSONObject("model_import")
        assertEquals("VERIFYING", importing.getString("phase"))
        assertEquals("qwen3.5-2b-uncensored", importing.getString("model_id"))
        assertEquals(900_000_000L, importing.getLong("bytes_processed"))
        assertEquals(1_200_000_000L, importing.getLong("expected_bytes"))
        assertTrue(importing.getBoolean("active"))
        assertFalse(importing.getBoolean("error_present"))

        val opening = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L, deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40), appVersionName = "1.0",
            appVersionCode = 1L, androidApi = 34, network = "ready",
            battery = "ready", shizuku = "ready", microphonePermission = "ready",
            speechRecognition = "ready", voiceRuntime = "ready", modelRuntime = "degraded",
            availableMemoryBytes = 1L, availableStorageBytes = 1L,
            eventCount = 0, failureCount = 0,
            modelImportPhase = "OPENING_SOURCE", modelImportActive = true
        ).toJson().getJSONObject("model_import")
        assertEquals("OPENING_SOURCE", opening.getString("phase"))
        assertTrue(opening.getBoolean("active"))

        val terminal = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L, deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40), appVersionName = "1.0",
            appVersionCode = 1L, androidApi = 34, network = "ready",
            battery = "ready", shizuku = "ready", microphonePermission = "ready",
            speechRecognition = "ready", voiceRuntime = "ready", modelRuntime = "degraded",
            availableMemoryBytes = 1L, availableStorageBytes = 1L,
            eventCount = 0, failureCount = 0,
            modelImportPhase = "FAILED",
            modelImportModelId = "../../private/path",
            modelImportBytesProcessed = -4L,
            modelImportExpectedBytes = -1L,
            modelImportActive = true,
            modelImportErrorPresent = true,
            modelImportErrorCode = "SOURCE_OPEN_TIMEOUT",
            modelImportFailurePhase = "OPENING_SOURCE"
        ).toJson().getJSONObject("model_import")
        assertEquals("FAILED", terminal.getString("phase"))
        assertEquals(JSONObject.NULL, terminal.get("model_id"))
        assertEquals(0L, terminal.getLong("bytes_processed"))
        assertEquals(JSONObject.NULL, terminal.get("expected_bytes"))
        assertFalse(terminal.getBoolean("active"))
        assertTrue(terminal.getBoolean("error_present"))
        assertEquals("SOURCE_OPEN_TIMEOUT", terminal.getString("error_code"))
        assertEquals("OPENING_SOURCE", terminal.getString("failure_phase"))
        assertFalse(terminal.toString().contains("private"))
    }

    @Test
    fun mapsActualVoiceSupervisorStatesToClosedStatuses() {
        assertEquals("ready", FridayInspectionSnapshotProvider.voiceRuntimeStatus("BOUND", "READY"))
        assertEquals("ready", FridayInspectionSnapshotProvider.voiceRuntimeStatus("BOUND", "BUSY"))
        assertEquals("starting", FridayInspectionSnapshotProvider.voiceRuntimeStatus("BINDING", "STARTING"))
        assertEquals("starting", FridayInspectionSnapshotProvider.voiceRuntimeStatus("REBINDING", "RESTARTING"))
        assertEquals("degraded", FridayInspectionSnapshotProvider.voiceRuntimeStatus("BOUND", "DEGRADED"))
        assertEquals("unavailable", FridayInspectionSnapshotProvider.voiceRuntimeStatus("DISABLED", "FAILED"))
        assertEquals("idle", FridayInspectionSnapshotProvider.voiceRuntimeStatus("OFFLINE", "CREATED"))
        assertEquals("unknown", FridayInspectionSnapshotProvider.voiceRuntimeStatus(null, null))
    }

    @Test
    fun mapsSpeechRecognizerAvailabilityWithoutExportingRawPlatformDetails() {
        assertEquals("ready", FridayInspectionSnapshotProvider.speechRecognitionStatus(true))
        assertEquals("unavailable", FridayInspectionSnapshotProvider.speechRecognitionStatus(false))
        assertEquals("unknown", FridayInspectionSnapshotProvider.speechRecognitionStatus(null))
    }

    @Test
    fun voiceLifecycleProjectionIsClosedAndClampsOperationalCounters() {
        val json = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L, deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40), appVersionName = "1.0",
            appVersionCode = 1L, androidApi = 34, network = "ready",
            battery = "ready", shizuku = "ready", microphonePermission = "ready",
            speechRecognition = "ready", voiceRuntime = "ready", modelRuntime = "unavailable",
            availableMemoryBytes = 1L, availableStorageBytes = 1L,
            eventCount = 0, failureCount = 0,
            voiceHostState = "BOUND", voiceState = "READY",
            voiceRestartCount = -4, voicePingLatencyMs = -20L
        ).toJson()
        assertEquals("BOUND", json.getString("voice_host_state"))
        assertEquals("READY", json.getString("voice_state"))
        assertEquals(0, json.getInt("voice_restart_count"))
        assertEquals(0L, json.getLong("voice_ping_latency_ms"))

        val untrusted = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L, deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40), appVersionName = "1.0",
            appVersionCode = 1L, androidApi = 34, network = "ready",
            battery = "ready", shizuku = "ready", microphonePermission = "ready",
            speechRecognition = "unknown", voiceRuntime = "unknown", modelRuntime = "unknown",
            availableMemoryBytes = 1L, availableStorageBytes = 1L,
            eventCount = 0, failureCount = 0,
            voiceHostState = "Bearer secret", voiceState = "private transcript",
            voiceRestartCount = 0
        ).toJson()
        assertEquals("UNKNOWN", untrusted.getString("voice_host_state"))
        assertEquals("UNKNOWN", untrusted.getString("voice_state"))
        assertFalse(untrusted.toString().contains("Bearer secret"))
        assertFalse(untrusted.toString().contains("private transcript"))
    }


    @Test
    fun managedOperationIsVisibleWithoutExportingRawFailureText() {
        val snapshot = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L,
            deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40),
            appVersionName = "1.0",
            appVersionCode = 1L,
            androidApi = 34,
            network = "unknown",
            battery = "unknown",
            shizuku = "unknown",
            microphonePermission = "unknown",
            speechRecognition = "unknown",
            voiceRuntime = "unknown",
            modelRuntime = "starting",
            availableMemoryBytes = 1L,
            availableStorageBytes = 1L,
            eventCount = 0,
            failureCount = 0,
            managedOperation = ManagedOperationSnapshot(
                kind = "model.import",
                operationId = "qwen3.5-2b",
                phase = ManagedOperationPhase.FAILED,
                detail = "FAILED",
                completedUnits = 100L,
                totalUnits = 200L,
                errorCode = "IOException"
            )
        ).toJson()

        val operation = snapshot.getJSONObject("managed_operation")
        assertEquals("model.import", operation.getString("kind"))
        assertEquals("FAILED", operation.getString("phase"))
        assertEquals("IOException", operation.getString("error_code"))
        assertFalse(operation.getBoolean("active"))
        assertFalse(snapshot.toString().contains("private provider path"))
    }

    @Test
    fun classifiesInstalledPendingAndDownloadableOnDeviceSpeechLanguagesSeparately() {
        assertEquals(
            "INSTALLED_EXACT",
            speechLanguageSupportStatus("en-US", listOf("en-US"), emptyList(), emptyList())
        )
        assertEquals(
            "INSTALLED_LANGUAGE_ONLY",
            speechLanguageSupportStatus("en-US", listOf("en"), emptyList(), emptyList())
        )
        assertEquals(
            "PENDING_DOWNLOAD_EXACT",
            speechLanguageSupportStatus("ar-EG", emptyList(), listOf("ar-EG"), emptyList())
        )
        assertEquals(
            "DOWNLOADABLE_EXACT",
            speechLanguageSupportStatus("ar-EG", emptyList(), emptyList(), listOf("ar-EG"))
        )
        assertEquals(
            "UNSUPPORTED",
            speechLanguageSupportStatus("ar-EG", listOf("en-US"), emptyList(), emptyList())
        )
    }

    @Test
    fun remoteSnapshotKeepsEnglishAndEgyptianArabicSupportIndependent() {
        val json = FridayInspectionSnapshot(
            capturedAtEpochMs = 1L,
            deviceCaptureAtEpochMs = 1L,
            sourceRevision = "a".repeat(40),
            appVersionName = "1.0",
            appVersionCode = 1L,
            androidApi = 34,
            network = "ready",
            battery = "ready",
            shizuku = "ready",
            microphonePermission = "ready",
            speechRecognition = "ready",
            voiceRuntime = "ready",
            modelRuntime = "degraded",
            availableMemoryBytes = 1L,
            availableStorageBytes = 1L,
            eventCount = 0,
            failureCount = 0,
            onDeviceSpeechRecognitionAvailable = true,
            speechRecognitionEnUs = "INSTALLED_EXACT",
            speechRecognitionArEg = "UNSUPPORTED"
        ).toRemoteJson()

        assertEquals("INSTALLED_EXACT", json.getString("speech_recognition_en_us"))
        assertEquals("UNSUPPORTED", json.getString("speech_recognition_ar_eg"))
        assertFalse(json.toString().contains("language_support_unverified"))
    }

}
