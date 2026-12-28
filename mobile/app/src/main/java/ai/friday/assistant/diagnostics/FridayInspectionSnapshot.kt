package ai.friday.assistant.diagnostics

import ai.friday.assistant.operations.ManagedOperationSnapshot
import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict public-to-private boundary for remote Friday inspection.
 *
 * This projection deliberately does not forward the full support report.
 * It selects a small set of operational facts and normalises free-form status
 * strings into a closed vocabulary. Failure messages, stack traces, raw event payloads, screen state, memory
 * contents, device identifiers and credentials are never copied into this object.
 * A bounded projection of fixed lifecycle enums and numeric timing/correlation
 * fields is the only event-level evidence that may cross the boundary.
 */
data class FridayInspectionSnapshot(
    val capturedAtEpochMs: Long,
    val deviceCaptureAtEpochMs: Long,
    val sourceRevision: String,
    val appVersionName: String,
    val appVersionCode: Long,
    val androidApi: Int,
    val network: String,
    val battery: String,
    val shizuku: String,
    val microphonePermission: String,
    val speechRecognition: String,
    val voiceRuntime: String,
    val modelRuntime: String,
    val availableMemoryBytes: Long,
    val availableStorageBytes: Long,
    val eventCount: Int,
    val failureCount: Int,
    val turnStageCounts: Map<String, Int> = emptyMap(),
    val turnRouteCounts: Map<String, Int> = emptyMap(),
    val turnOutcomeCounts: Map<String, Int> = emptyMap(),
    val processExitReasonCounts: Map<String, Int> = emptyMap(),
    val recentTurnEvents: List<TurnDiagnosticJournal.Event> = emptyList(),
    val nativeInferenceLibraryPresent: Boolean? = null,
    /** Backward-compatible total of installed catalogue and imported GGUF files. */
    val installedGgufCount: Int? = null,
    val installedCatalogGgufCount: Int? = null,
    val importedGgufFileCount: Int? = null,
    val modelImportPhase: String = "IDLE",
    val modelImportModelId: String? = null,
    val modelImportBytesProcessed: Long = 0L,
    val modelImportExpectedBytes: Long? = null,
    val modelImportActive: Boolean = false,
    val modelImportErrorPresent: Boolean = false,
    val modelImportErrorCode: String? = null,
    val modelImportFailurePhase: String? = null,
    val modelBootstrapState: String = "UNKNOWN",
    val inferenceRuntimeState: String = "UNKNOWN",
    val inferenceBackendId: String? = null,
    val inferenceActiveModelCount: Int = 0,
    val inferenceActiveGenerationCount: Int = 0,
    val inferenceCapabilities: Set<String> = emptySet(),
    val inferenceActivePointEmbeddingCount: Int = 0,
    val voiceHostState: String = "UNKNOWN",
    val voiceState: String = "UNKNOWN",
    val voiceRestartCount: Int = 0,
    val voicePingLatencyMs: Long? = null,
    val liveCapabilityInventory: LiveCapabilityInventory? = null,
    val managedOperation: ManagedOperationSnapshot? = null,
    val engineeringCommandQueue: JSONObject? = null,
    val onDeviceSpeechRecognitionAvailable: Boolean? = null,
    val systemTtsEnginePresent: Boolean? = null,
    val voiceModelInventory: JSONObject? = null,
    val voiceTurnEventCount: Int = 0,
    val voiceTurnStageCounts: Map<String, Int> = emptyMap(),
    val sttFailureCount: Int = 0,
    val sttLastFailureCode: String = "UNKNOWN",
    val speechRecognitionEnUs: String = "UNKNOWN",
    val speechRecognitionArEg: String = "UNKNOWN",
    val storageUsage: JSONObject? = null
) {
    private fun inferenceReadiness(): String = when {
        inferenceActiveGenerationCount > 0 -> "generating"
        inferenceActivePointEmbeddingCount > 0 -> "embedding"
        inferenceActiveModelCount > 0 -> "model_loaded"
        inferenceRuntimeState in setOf("SERVICE_READY", "READY") -> "service_ready_no_model"
        inferenceRuntimeState == "UNKNOWN" -> "unknown"
        else -> "unavailable"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("schema", SCHEMA)
        .put("captured_at_epoch_ms", capturedAtEpochMs)
        .put("device_capture_at_epoch_ms", deviceCaptureAtEpochMs)
        .put("source_revision", sourceRevision)
        .put("app_version_name", appVersionName)
        .put("app_version_code", appVersionCode)
        .put("android_api", androidApi)
        .put("network", network)
        .put("network_semantics", "active_transport_only_not_verified_internet")
        .put("battery", battery)
        .put("shizuku", shizuku)
        .put("microphone_permission", microphonePermission)
        .put("speech_recognition", speechRecognition)
        .put("on_device_speech_recognition_available", onDeviceSpeechRecognitionAvailable ?: JSONObject.NULL)
        .put("speech_recognition_en_us", closedEnum(SPEECH_LANGUAGE_SUPPORT_STATES, speechRecognitionEnUs))
        .put("speech_recognition_ar_eg", closedEnum(SPEECH_LANGUAGE_SUPPORT_STATES, speechRecognitionArEg))
        .put("system_tts_engine_present", systemTtsEnginePresent ?: JSONObject.NULL)
        .put("voice_model_inventory", voiceModelInventory?.let { JSONObject(it.toString()) } ?: JSONObject.NULL)
        .put("voice_turn_event_count", voiceTurnEventCount.coerceAtLeast(0))
        .put("voice_turn_stage_counts", JSONObject().apply {
            voiceTurnStageCounts.filterKeys { it in VOICE_TURN_STAGES }.forEach { (stage, count) -> put(stage, count.coerceAtLeast(0)) }
        })
        .put("stt_failure_count", sttFailureCount.coerceAtLeast(0))
        .put("stt_last_failure_code", closedEnum(STT_FAILURE_CODES, sttLastFailureCode))
        .put("voice_runtime", voiceRuntime)
        .put("voice_runtime_semantics", "voice_host_and_state_only_not_end_to_end_audio_quality")
        .put("model_runtime", modelRuntime)
        .put("model_runtime_semantics", "model_tier_availability_for_activation_not_proof_of_loaded_model")
        .put("inference_runtime_state", closedEnum(INFERENCE_RUNTIME_STATES, inferenceRuntimeState))
        .put("inference_readiness", inferenceReadiness())
        .put("inference_backend_id", inferenceBackendId?.takeIf { it.matches(Regex("[a-z][a-z0-9._-]{0,63}")) } ?: JSONObject.NULL)
        .put("inference_active_model_count", inferenceActiveModelCount.coerceAtLeast(0))
        .put("inference_active_generation_count", inferenceActiveGenerationCount.coerceAtLeast(0))
        .put("inference_active_point_embedding_count", inferenceActivePointEmbeddingCount.coerceAtLeast(0))
        .put("inference_capabilities", JSONArray().apply {
            inferenceCapabilities.filter { it in INFERENCE_CAPABILITIES }.sorted().forEach { put(it) }
        })
        .put("native_inference_library_present", nativeInferenceLibraryPresent ?: JSONObject.NULL)
        .put("installed_gguf_count", installedGgufCount?.coerceAtLeast(0) ?: JSONObject.NULL)
        .put("installed_gguf_count_semantics", "catalogue_plus_imported_private_vault_files_verified_by_path_and_size")
        .put("installed_catalog_gguf_count", installedCatalogGgufCount?.coerceAtLeast(0) ?: JSONObject.NULL)
        .put("imported_gguf_file_count", importedGgufFileCount?.coerceAtLeast(0) ?: JSONObject.NULL)
        .put("model_import", JSONObject()
            .put("phase", closedEnum(MODEL_IMPORT_PHASES, modelImportPhase))
            .put("model_id", modelImportModelId?.takeIf { it.matches(Regex("[a-z0-9._-]{1,64}")) } ?: JSONObject.NULL)
            .put("bytes_processed", modelImportBytesProcessed.coerceAtLeast(0L))
            .put("expected_bytes", modelImportExpectedBytes?.takeIf { it > 0L } ?: JSONObject.NULL)
            .put("active", modelImportActive && modelImportPhase in ACTIVE_MODEL_IMPORT_PHASES)
            .put("error_present", modelImportErrorPresent)
            .put("error_code", modelImportErrorCode?.takeIf { it in MODEL_IMPORT_ERROR_CODES } ?: JSONObject.NULL)
            .put("failure_phase", modelImportFailurePhase?.takeIf { it in MODEL_IMPORT_PHASES } ?: JSONObject.NULL))
        .put("model_bootstrap_state", closedModelBootstrapState(modelBootstrapState))
        .put("voice_host_state", closedEnum(VOICE_HOST_STATES, voiceHostState))
        .put("voice_state", closedEnum(VOICE_STATES, voiceState))
        .put("voice_restart_count", voiceRestartCount.coerceAtLeast(0))
        .put("voice_ping_latency_ms", voicePingLatencyMs?.coerceAtLeast(0L) ?: JSONObject.NULL)
        .put("live_capability_inventory", liveCapabilityInventory?.toJson() ?: JSONObject.NULL)
        .put("engineering_command_queue", engineeringCommandQueue?.let { JSONObject(it.toString()) } ?: JSONObject.NULL)
        .put("managed_operation", managedOperation?.let { operation ->
            JSONObject()
                .put("kind", operation.kind?.takeIf { it.matches(Regex("[a-z][a-z0-9._-]{1,63}")) } ?: JSONObject.NULL)
                .put("operation_id", operation.operationId?.takeIf { it.matches(Regex("[A-Za-z0-9._:-]{1,96}")) } ?: JSONObject.NULL)
                .put("phase", operation.phase.name)
                .put("detail", operation.detail?.takeIf { it.matches(Regex("[A-Z][A-Z0-9_]{0,47}")) } ?: JSONObject.NULL)
                .put("completed_units", operation.completedUnits.coerceAtLeast(0L))
                .put("total_units", operation.totalUnits?.takeIf { it >= operation.completedUnits } ?: JSONObject.NULL)
                .put("error_code", operation.errorCode?.takeIf { it.matches(Regex("[A-Za-z0-9_]{1,64}")) } ?: JSONObject.NULL)
                .put("active", operation.isActive)
        } ?: JSONObject.NULL)
        .put("available_memory_bytes", availableMemoryBytes)
        .put("available_storage_bytes", availableStorageBytes)
        .put("storage_usage", storageUsage?.let { JSONObject(it.toString()) } ?: JSONObject.NULL)
        .put("event_count", eventCount)
        .put("failure_count", failureCount)
        .put("turn_stage_counts", closedCounts(TurnDiagnosticJournal.Stage.values().map { it.name }, turnStageCounts))
        .put("turn_route_counts", closedCounts(TurnDiagnosticJournal.Route.values().map { it.name }, turnRouteCounts))
        .put("turn_outcome_counts", closedCounts(TurnDiagnosticJournal.Outcome.values().map { it.name }, turnOutcomeCounts))
        .put("process_exit_reason_counts", closedCounts(PROCESS_EXIT_REASONS, processExitReasonCounts))
        .put("recent_turn_events", JSONArray().apply {
            recentTurnEvents.takeLast(MAX_REMOTE_TURN_EVENTS).forEach { event ->
                put(JSONObject()
                    .put("at_epoch_ms", event.atEpochMs.coerceAtLeast(0L))
                    .put("exchange_id", event.exchangeId.coerceAtLeast(0L))
                    .put("stage", event.stage.name)
                    .put("route", event.route.name)
                    .put("outcome", event.outcome.name)
                    .put("elapsed_ms", event.elapsedMs?.coerceAtLeast(0L) ?: JSONObject.NULL))
            }
        })
        .put("privacy", JSONObject()
            .put("structured_turn_lifecycle_events_included", true)
            .put("conversation_content_included", false)
            .put("transcripts_or_audio_included", false)
            .put("screen_or_notification_content_included", false)
            .put("personal_files_or_memory_included", false)
            .put("credentials_or_tokens_included", false)
            .put("model_import_error_text_included", false)
            .put("raw_events_or_failure_messages_included", false)
            .put("storage_paths_or_filenames_included", false))

    /**
     * Versioned, privacy-bounded transport projection. The richer v1 local
     * snapshot remains available to the on-device inspector; only these
     * explicitly approved operational fields cross the relay boundary.
     */
    fun toRemoteJson(): JSONObject {
        val local = toJson()
        return JSONObject()
            .put("schema", REMOTE_SCHEMA)
            .put("captured_at_epoch_ms", capturedAtEpochMs)
            .put("device_capture_at_epoch_ms", deviceCaptureAtEpochMs)
            .put("source_revision", sourceRevision)
            .put("app_version_name", appVersionName)
            .put("app_version_code", appVersionCode)
            .put("android_api", androidApi)
            .put("network", network)
            .put("network_semantics", "active_transport_only_not_verified_internet")
            .put("battery", battery)
            .put("shizuku", shizuku)
            .put("microphone_permission", microphonePermission)
            .put("speech_recognition", speechRecognition)
            .put("on_device_speech_recognition_available", onDeviceSpeechRecognitionAvailable ?: JSONObject.NULL)
            .put("speech_recognition_en_us", closedEnum(SPEECH_LANGUAGE_SUPPORT_STATES, speechRecognitionEnUs))
            .put("speech_recognition_ar_eg", closedEnum(SPEECH_LANGUAGE_SUPPORT_STATES, speechRecognitionArEg))
            .put("system_tts_engine_present", systemTtsEnginePresent ?: JSONObject.NULL)
            .put("voice_model_inventory", voiceModelInventory?.let { JSONObject(it.toString()) } ?: JSONObject.NULL)
            .put("voice_turn_event_count", voiceTurnEventCount.coerceAtLeast(0))
            .put("voice_turn_stage_counts", JSONObject().apply {
                voiceTurnStageCounts.filterKeys { it in VOICE_TURN_STAGES }.forEach { (stage, count) -> put(stage, count.coerceAtLeast(0)) }
            })
            .put("stt_failure_count", sttFailureCount.coerceAtLeast(0))
            .put("stt_last_failure_code", closedEnum(STT_FAILURE_CODES, sttLastFailureCode))
            .put("voice_runtime", voiceRuntime)
            .put("voice_runtime_semantics", "voice_host_and_state_only_not_end_to_end_audio_quality")
            .put("model_runtime", modelRuntime)
            .put("model_runtime_semantics", "model_tier_availability_for_activation_not_proof_of_loaded_model")
            .put("inference_runtime_state", closedEnum(INFERENCE_RUNTIME_STATES, inferenceRuntimeState))
            .put("inference_readiness", inferenceReadiness())
            .put("inference_backend_id", inferenceBackendId?.takeIf { it.matches(Regex("[a-z][a-z0-9._-]{0,63}")) } ?: JSONObject.NULL)
            .put("inference_active_model_count", inferenceActiveModelCount.coerceAtLeast(0))
            .put("inference_active_generation_count", inferenceActiveGenerationCount.coerceAtLeast(0))
            .put("inference_active_point_embedding_count", inferenceActivePointEmbeddingCount.coerceAtLeast(0))
            .put("inference_capabilities", JSONArray().apply {
                inferenceCapabilities.filter { it in INFERENCE_CAPABILITIES }.sorted().forEach { put(it) }
            })
            .put("native_inference_library_present", nativeInferenceLibraryPresent ?: JSONObject.NULL)
            .put("installed_gguf_count", installedGgufCount?.coerceAtLeast(0) ?: JSONObject.NULL)
            .put("installed_gguf_count_semantics", "catalogue_plus_imported_private_vault_files_verified_by_path_and_size")
            .put("installed_catalog_gguf_count", installedCatalogGgufCount?.coerceAtLeast(0) ?: JSONObject.NULL)
            .put("imported_gguf_file_count", importedGgufFileCount?.coerceAtLeast(0) ?: JSONObject.NULL)
            .put("model_import", local.getJSONObject("model_import"))
            .put("model_bootstrap_state", closedModelBootstrapState(modelBootstrapState))
            .put("voice_host_state", closedEnum(VOICE_HOST_STATES, voiceHostState))
            .put("voice_state", closedEnum(VOICE_STATES, voiceState))
            .put("voice_restart_count", voiceRestartCount.coerceAtLeast(0))
            .put("voice_ping_latency_ms", voicePingLatencyMs?.coerceAtLeast(0L) ?: JSONObject.NULL)
            .put("available_memory_bytes", availableMemoryBytes)
            .put("available_storage_bytes", availableStorageBytes)
            .put("storage_usage", local.optJSONObject("storage_usage") ?: JSONObject.NULL)
            .put("event_count", eventCount)
            .put("failure_count", failureCount)
            .put("engineering_command_queue", engineeringCommandQueue?.let { JSONObject(it.toString()) } ?: JSONObject.NULL)
            .put("privacy", JSONObject()
                .put("conversation_content_included", false)
                .put("transcripts_or_audio_included", false)
                .put("screen_or_notification_content_included", false)
                .put("personal_files_or_memory_included", false)
                .put("credentials_or_tokens_included", false)
                .put("model_import_error_text_included", false)
                .put("raw_events_or_failure_messages_included", false)
                .put("storage_paths_or_filenames_included", false))
    }

    companion object {
        const val SCHEMA = "friday-live-inspection-v1"
        const val REMOTE_SCHEMA = "friday-live-inspection-v5"
        const val REMOTE_SCHEMA_V2 = "friday-live-inspection-v2"
        const val MAX_REMOTE_TURN_EVENTS = 100
        private val INFERENCE_RUNTIME_STATES = setOf("UNKNOWN", "SERVICE_READY", "SERVICE_DEGRADED")
        private val INFERENCE_CAPABILITIES = setOf(
            "STREAMING", "NATIVE_CANCELLATION", "SESSION_REUSE", "STRUCTURED_REASONING_EVENTS",
            "TOOL_CALL_EVENTS", "MODEL_INTROSPECTION", "MEMORY_BUDGET_CONTROL", "RUNTIME_DIAGNOSTICS",
            "PER_REQUEST_GENERATION_OPTIONS", "POINT_EMBEDDINGS"
        )
        private val VOICE_HOST_STATES = setOf("UNKNOWN", "OFFLINE", "BINDING", "BOUND", "REBINDING", "DISABLED")
        private val VOICE_STATES = setOf("UNKNOWN", "CREATED", "STARTING", "READY", "BUSY", "DEGRADED", "FAILED", "RESTARTING", "STOPPED")
        private val VOICE_TURN_STAGES = setOf("RECOGNIZER_CREATED", "SPEECH_SESSION_STARTED", "FINAL_TRANSCRIPT_RECEIVED", "EMPTY_RECOGNITION_RESULT", "RECOGNIZER_FAILED", "TURN_ACCEPTED", "COGNITION_COMPLETED", "REPLY_DELIVERED", "TTS_STARTED", "TTS_COMPLETED", "TTS_INTERRUPTED", "TURN_CANCELLED")
        private val STT_FAILURE_CODES = setOf("UNKNOWN", "ON_DEVICE_UNAVAILABLE", "PLATFORM_RECOGNIZER_ERROR", "STT_TIMEOUT", "LOCAL_STT_FAILURE", "MIC_CAPTURE_FAILURE", "STT_FAILURE")
        private val SPEECH_LANGUAGE_SUPPORT_STATES = setOf("UNKNOWN", "CHECK_PENDING", "CHECK_ERROR", "SERVICE_UNAVAILABLE", "UNSUPPORTED_API", "INSTALLED_EXACT", "INSTALLED_LANGUAGE_ONLY", "PENDING_DOWNLOAD_EXACT", "PENDING_DOWNLOAD_LANGUAGE_ONLY", "DOWNLOADABLE_EXACT", "DOWNLOADABLE_LANGUAGE_ONLY", "UNSUPPORTED")
        private val MODEL_IMPORT_PHASES = setOf("IDLE", "OPENING_SOURCE", "COPYING", "VERIFYING", "PROMOTING", "COMPLETE", "DUPLICATE", "FAILED", "CANCELLED")
        private val ACTIVE_MODEL_IMPORT_PHASES = setOf("OPENING_SOURCE", "COPYING", "VERIFYING", "PROMOTING")
        private val MODEL_IMPORT_ERROR_CODES = setOf(
            "SOURCE_ACCESS_DENIED", "SOURCE_OPEN_TIMEOUT", "SOURCE_READ_TIMEOUT", "PINNED_DIGEST_NOT_CONFIGURED",
            "SHA256_MISMATCH", "INVALID_GGUF_HEADER", "MODEL_FILE_TOO_SMALL",
            "INSUFFICIENT_PRIVATE_STORAGE", "SOURCE_OPEN_FAILED", "MODEL_PROMOTION_FAILED",
            "MODEL_IO_FAILURE", "MODEL_IMPORT_FAILED", "IMPORT_CANCELLED"
        )
        private val MODEL_BOOTSTRAP_STATES = setOf(
            "UNKNOWN", "ENGINE_INITIALIZATION_FAILED", "WAITING_FOR_ENGINE",
            "ENGINE_COMPOSITION_INCOMPLETE", "WAITING_FOR_HOST_REPORT",
            "WAITING_FOR_NATIVE_RUNTIME", "WAITING_FOR_STORAGE",
            "WAITING_FOR_HOST_CAPACITY", "WAITING_FOR_SAFE_DOWNLOAD_WINDOW",
            "DOWNLOADING", "LOADING", "MODEL_READY", "RETRYABLE_IO_FAILURE", "FAILED"
        )
        private fun closedEnum(allowed: Set<String>, value: String): String =
            value.takeIf { it in allowed } ?: "UNKNOWN"

        internal fun closedModelBootstrapState(value: String?): String =
            value?.takeIf { it in MODEL_BOOTSTRAP_STATES } ?: "UNKNOWN"
        private val PROCESS_EXIT_REASONS = listOf(
            "ANR", "CRASH", "NATIVE_CRASH", "LOW_MEMORY", "EXCESSIVE_RESOURCE",
            "INITIALIZATION_FAILURE", "DEPENDENCY_DIED", "APP_FREEZER", "PERMISSION_CHANGE",
            "PACKAGE_UPDATED", "USER_REQUESTED", "USER_STOPPED", "OS_SIGNAL", "SELF_EXIT", "OTHER"
        )

        /**
         * Converts the existing local support report to a deliberately smaller
         * remote-inspection contract. Missing fields remain unknown; no raw
         * report field is copied as a fallback.
         */
        fun fromDiagnosticReport(
            report: JSONObject,
            capturedAtEpochMs: Long
        ): FridayInspectionSnapshot {
            require(report.optString("report_schema") == "friday-device-report-v2") {
                "Unsupported Friday diagnostic report schema."
            }
            val host = report.optJSONObject("host_adaptation_snapshot") ?: JSONObject()
            val hostApp = host.optJSONObject("app") ?: JSONObject()
            val hostDevice = host.optJSONObject("device") ?: JSONObject()
            val hostResources = host.optJSONObject("resources") ?: JSONObject()
            val reportApp = report.optJSONObject("app") ?: JSONObject()
            val reportResources = report.optJSONObject("resources") ?: JSONObject()
            val subsystems = report.optJSONObject("subsystems") ?: JSONObject()
            val failures = report.optJSONArray("failure_evidence")

            return FridayInspectionSnapshot(
                capturedAtEpochMs = capturedAtEpochMs.coerceAtLeast(0L),
                deviceCaptureAtEpochMs = host.optLong("captured_at_epoch_ms", 0L).coerceAtLeast(0L),
                sourceRevision = safeRevision(hostApp.optString("source_revision")),
                appVersionName = safeVersion(hostApp.optString(
                    "version_name", reportApp.optString("version_name")
                )),
                appVersionCode = hostApp.optLong(
                    "version_code", reportApp.optLong("version_code", -1L)
                ).coerceAtLeast(-1L),
                androidApi = hostDevice.optInt("api_level", report.optJSONObject("device")
                    ?.optInt("sdk_int", -1) ?: -1).coerceAtLeast(-1),
                network = status(subsystems.optString("network")),
                battery = status(subsystems.optString("battery")),
                shizuku = status(subsystems.optString("shizuku")),
                microphonePermission = status(
                    host.optJSONObject("permissions")?.optString("record_audio").orEmpty()
                        .ifBlank { subsystems.optString("microphone") }
                ),
                speechRecognition = status(subsystems.optString("speech_recognition")),
                voiceRuntime = status(subsystems.optString("voice_process")),
                modelRuntime = status(subsystems.optString("model_runtime")),
                availableMemoryBytes = hostResources.optLong(
                    "available_ram_bytes", reportResources.optLong("available_memory_bytes", -1L)
                ).coerceAtLeast(-1L),
                availableStorageBytes = hostResources.optLong(
                    "app_storage_available_bytes", reportResources.optLong("storage_available_bytes", -1L)
                ).coerceAtLeast(-1L),
                eventCount = report.optInt("event_history_count", 0).coerceAtLeast(0),
                failureCount = failures?.length()?.coerceAtLeast(0) ?: 0
            )
        }

        private fun closedCounts(allowed: List<String>, counts: Map<String, Int>): JSONObject =
            JSONObject().apply {
                allowed.forEach { key -> put(key, counts[key]?.coerceAtLeast(0) ?: 0) }
            }

        private fun safeRevision(value: String): String =
            value.takeIf { it.matches(Regex("[0-9a-fA-F]{40}")) }?.lowercase() ?: "unknown"

        private fun safeVersion(value: String): String =
            value.takeIf { it.matches(Regex("[A-Za-z0-9.+_-]{1,40}")) } ?: "unknown"

        /** Closed vocabulary: raw diagnostic strings never cross this boundary. */
        private fun status(raw: String): String {
            val value = raw.trim().lowercase()
            if (value.isBlank()) return "unknown"
            if (value == "true") return "ready"
            if (value == "false") return "permission_required"
            return when {
                value.contains("denied") || value.contains("permission required") -> "permission_required"
                value.contains("unavailable") || value.contains("failed") ||
                    value.contains("failure") || value.contains("error") ||
                    value.contains("unhealthy") || value.contains("offline") -> "unavailable"
                value.contains("degraded") -> "degraded"
                value.contains("loading") || value.contains("initializ") ||
                    value.contains("checking") || value.contains("pending") -> "starting"
                value.contains("idle") -> "idle"
                value.contains("ready") || value.contains("healthy") ||
                    value.contains("connected") || value.contains("granted") ||
                    value.contains("enabled") || value.contains("loaded") ||
                    value.contains("active") || value.contains("pass") ||
                    value.contains("success") -> "ready"
                else -> "unknown"
            }
        }
    }
}
