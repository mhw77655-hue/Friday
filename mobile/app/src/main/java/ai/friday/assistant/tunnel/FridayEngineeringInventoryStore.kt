package ai.friday.assistant.tunnel

import android.content.Context
import android.util.AtomicFile
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.EngineReadinessState
import ai.friday.assistant.inbox.InboxTaskStatus
import org.json.JSONObject
import java.io.File

/**
 * A bounded engineering inventory of Friday-owned runtime state.
 *
 * This is deliberately not a dump of Android preferences, files, conversations,
 * credentials, or memory contents. It exposes subsystem presence/readiness and
 * aggregate memory/task counts so an external engineering assistant can locate
 * failures before requesting a narrower, separately-authorized inspection.
 */
object FridayEngineeringInventoryStore {
    fun file(context: Context): File =
        File(context.applicationContext.filesDir, "friday-tunnel/engineering-inventory.json")

    fun refresh(context: Context): File {
        val app = context.applicationContext
        val destination = file(app)
        check(destination.parentFile?.mkdirs() == true || destination.parentFile?.isDirectory == true) {
            "Could not create Friday's private engineering inventory directory."
        }

        val readiness = when (FridayEngine.currentReadiness) {
            EngineReadinessState.NotStarted -> "not_started"
            EngineReadinessState.Waking -> "waking"
            EngineReadinessState.Ready -> "ready"
            is EngineReadinessState.FailedToWake -> "failed"
        }
        val capabilities = JSONObject().apply {
            FridayEngine.capabilities?.capabilities?.toSortedMap()?.forEach { (key, enabled) ->
                if (key.matches(Regex("^[a-zA-Z0-9_.-]{1,80}$"))) put(key, enabled)
            }
        }
        val organs = linkedMapOf(
            "environment_manager" to (FridayEngine.environmentManager != null),
            "model_manager" to (FridayEngine.modelManager != null),
            "nano_symbiosis" to (FridayEngine.nanoSymbiosis != null),
            "strata_model_backend" to (FridayEngine.strataModelBackend != null),
            "model_backend" to (FridayEngine.modelBackend != null),
            "runtime_binder" to (FridayEngine.runtimeBinder != null),
            "session_manager" to (FridayEngine.sessionManager != null),
            "task_inbox" to (FridayEngine.taskInbox != null),
            "approval_queue" to (FridayEngine.approvalQueue != null),
            "cognitive_engine" to (FridayEngine.cognitiveEngine != null),
            "friday_individual" to (FridayEngine.fridayIndividual != null),
            "continuity_law" to (FridayEngine.continuityLaw != null),
            "anchor_engine" to (FridayEngine.anchorEngine != null),
            "graph_store" to (FridayEngine.graphStore != null),
            "blended_memory_retriever" to (FridayEngine.blendedRetriever != null),
            "identity_context" to (FridayEngine.identityContext != null),
            "continuity_gate" to (FridayEngine.continuityGate != null),
            "turn_trace_store" to (FridayEngine.turnTraceStore != null),
            "thread_tracker" to (FridayEngine.threadTracker != null),
            "provenance_ledger" to (FridayEngine.provenanceLedger != null),
            "adapter_manifest" to (FridayEngine.adapterManifest != null),
            "memory_consolidation_loop" to (FridayEngine.memoryConsolidationLoop != null),
            "capability_fabric" to (FridayEngine.capabilityFabric != null),
            "universal_research_engine" to (FridayEngine.universalResearchEngine != null),
            "android_device_control_router" to (FridayEngine.androidDeviceControlRouter != null),
            "system_graph" to (FridayEngine.systemGraph != null),
            "application_self_study" to (FridayEngine.applicationSelfStudy != null)
        )
        val taskCounts = JSONObject().apply {
            val tasks = FridayEngine.taskInbox?.tasks?.value.orEmpty()
            put("total", tasks.size)
            put("waiting_approval", tasks.count { it.status == InboxTaskStatus.WAITING_APPROVAL })
            put("pending", tasks.count { it.status == InboxTaskStatus.PENDING })
            put("running", tasks.count { it.status == InboxTaskStatus.RUNNING })
            put("completed", tasks.count { it.status == InboxTaskStatus.COMPLETED })
            put("failed", tasks.count { it.status == InboxTaskStatus.FAILED })
            put("cancelled", tasks.count { it.status == InboxTaskStatus.CANCELLED })
        }
        val memoryCount = runCatching { FridayEngine.graphStore?.nodeCount() ?: -1L }.getOrDefault(-1L)
        val payload = JSONObject()
            .put("schema", SCHEMA)
            .put("captured_at_epoch_ms", System.currentTimeMillis())
            .put("source_revision", BuildConfig.SOURCE_REVISION.lowercase())
            .put("app_version_name", BuildConfig.VERSION_NAME)
            .put("app_version_code", BuildConfig.VERSION_CODE)
            .put("engine_readiness", readiness)
            .put("capability_stage", FridayEngine.capabilities?.stage ?: -1)
            .put("capabilities", capabilities)
            .put("organs", JSONObject().apply { organs.forEach { (key, value) -> put(key, value) } })
            .put("memory", JSONObject()
                .put("graph_node_count", memoryCount)
                .put("memory_content_exported", false))
            .put("tasks", taskCounts)
            .put("tunnel", JSONObject()
                .put("enabled", FridayTunnelCredentialStore(app).isEnabled())
                .put("status", FridayTunnelRuntime.status(app)))
            .put("engineering_control", JSONObject()
                .put("enabled", FridayTunnelCredentialStore(app).isEngineeringControlEnabled())
                .put("authorization_required", true))
            .put("runtime_service", JSONObject()
                .put("keep_alive_enabled", ai.friday.assistant.runtime.FridayRuntimeController.isEnabled(app))
                .put("running", ai.friday.assistant.runtime.FridayRuntimeController.isServiceRunning(app))
                .put("last_start_failure_present", ai.friday.assistant.runtime.FridayRuntimeController.lastStartFailure(app).isNotBlank()))
            .put("privacy", JSONObject()
                .put("conversation_content_exported", false)
                .put("transcripts_or_audio_exported", false)
                .put("personal_files_exported", false)
                .put("memory_content_exported", false)
                .put("credentials_or_tokens_exported", false)
                .put("raw_failure_text_exported", false))

        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_INVENTORY_BYTES) {
            "Friday engineering inventory exceeds its private tunnel size limit."
        }
        val atomic = AtomicFile(destination)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
        return destination
    }

    const val SCHEMA = "friday-engineering-inventory-v2"
    private const val MAX_INVENTORY_BYTES = 64 * 1024
}
