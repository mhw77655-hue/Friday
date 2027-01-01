package ai.friday.assistant.livecontrol

import android.content.Context
import android.util.AtomicFile
import ai.friday.assistant.BuildConfig
import ai.friday.assistant.claude.ClaudeCompanionOperations
import ai.friday.assistant.claude.ClaudeCompanionStore
import ai.friday.assistant.claude.ClaudeGitHubOperations
import ai.friday.assistant.claude.SharedObsidianVaultOperations
import ai.friday.assistant.remoteadb.RemoteTabletOperations
import ai.friday.assistant.diagnostics.ProcessExitDiagnostics
import ai.friday.assistant.bootstrap.plan.BuilderExecutionHeartbeatStore
import ai.friday.assistant.bootstrap.plan.ObjectiveExecutionLedgerStore
import ai.friday.assistant.bootstrap.plan.ObjectiveExecutionWorker
import ai.friday.assistant.bootstrap.plan.ObjectiveCloudDecompositionWorker
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanAuth
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanBackgroundConsentStore
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.ScreenBridge
import ai.friday.assistant.memory.MemoryNode
import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.ModelTier
import ai.friday.assistant.model.ModelBackendRuntimeSnapshot
import ai.friday.assistant.model.WorkerProcessTelemetrySnapshot
import ai.friday.assistant.voice.VoiceTurnLifecycleDiagnostics
import ai.friday.assistant.model.ModelAdmissionRejectedException
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.FinishReason
import ai.friday.assistant.model.storage.UniversalGgufImporter
import ai.friday.assistant.model.storage.ImportedModelVaultPathPolicy
import ai.friday.assistant.model.storage.OfflineModelCatalog
import ai.friday.assistant.model.storage.OfflineModelLibrary
import ai.friday.assistant.model.storage.GgufInspector
import ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
import ai.friday.assistant.symbiosis.ModelAdmission
import ai.friday.assistant.symbiosis.ModelWorkingSetEstimate
import androidx.work.WorkManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.UUID
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.StandardCopyOption

/**
 * Keeps registry entries distinct from private-vault files that are present
 * and size-matched. Size matching is deliberately not called checksum
 * verification; activation performs the full digest/GGUF verification.
 */
internal fun summarizeImportedModelInventoryCounts(
    registeredCount: Int,
    presentSizeMatchedCount: Int,
    installedCatalogCount: Int = 0
): JSONObject {
    val registered = registeredCount.coerceAtLeast(0)
    val present = presentSizeMatchedCount.coerceIn(0, registered)
    val catalog = installedCatalogCount.coerceAtLeast(0)
    val importedSemantics = "private_vault_regular_files_with_matching_size_only_not_checksum_verified"
    return JSONObject()
        .put("registered_count", registered)
        .put("registered_count_semantics", "registry_entries_including_missing_or_size_mismatched_files")
        .put("present_size_matched_count", present)
        .put("present_size_matched_count_semantics", importedSemantics)
        .put("imported_gguf_file_count", present)
        .put("imported_gguf_file_count_semantics", importedSemantics)
        .put("installed_catalog_gguf_count", catalog)
        .put("installed_gguf_count", catalog + present)
        .put("installed_gguf_count_semantics", "catalogue_plus_imported_private_vault_files_verified_by_path_and_size")
}

/**
 * Schema v2: owner-authorized typed command surface for Friday memory, tasks,
 * provider state, registered local GGUF inventory and activation, runtime,
 * diagnostics, architecture, and Builder readiness. Local model activation
 * resolves a registry ID inside Friday's private vault; it never accepts a
 * caller-supplied path. The local inference self-test uses a fixed prompt.
 * Builder kick only schedules Friday's existing constrained worker; this is
 * not a shell or arbitrary execution interface.
 * It never exposes credentials, unrelated Android apps, or generic reflection.
 * The Live Control client enters through submitRemoteCommand and reuses this exact executor.
 */
internal object FridayEngineeringCommandBridge {
    private val commandIdPattern = Regex("^cmd-[0-9a-f]{32}$")
    private val revisionPattern = Regex("^[0-9a-f]{40}$")
    private val processingMutex = Mutex()

    /**
     * Entry point used by the independent Live Control relay. It writes the
     * same typed envelope consumed by the normal command worker, then executes
     * through the existing allowlist, authorization checks, event ledger and
     * idempotent result store.
     */
    internal suspend fun submitRemoteCommand(context: Context, request: JSONObject): JSONObject {
        val app = context.applicationContext
        val root = File(engineeringStorageRoot(app), "engineering-commands")
        val pending = File(root, "pending")
        val completed = File(root, "completed")
        ensureDirectory(root)
        ensureDirectory(pending)
        ensureDirectory(completed)

        val commandId = request.optString("command_id")
        require(commandIdPattern.matches(commandId)) { "command_identity_invalid" }
        val bytes = request.toString().toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_REQUEST_BYTES) { "request_too_large" }

        readRemoteCommandResult(app, commandId)?.let { return it }
        // Drain/expire the existing bounded inbox before admitting another
        // command. This drains unusable entries before admitting a new Live Control command.
        // The executor rejects expired envelopes and revalidates every live one.
        processPending(app, pending, completed)
        val destination = File(pending, "$commandId.json")
        if (destination.exists()) {
            require(isPrivateRegularFile(destination, pending, MAX_REQUEST_BYTES) &&
                destination.readBytes().contentEquals(bytes)) {
                "command_idempotency_conflict"
            }
        } else {
            require(pending.listFiles().orEmpty().count { it.name.endsWith(".json") } < 32) {
                "engineering_command_queue_full"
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
        }

        processPending(app, pending, completed)
        var completedResult: JSONObject? = null
        withTimeoutOrNull(12_000L) {
            while (completedResult == null) {
                completedResult = readRemoteCommandResult(app, commandId)
                if (completedResult == null) delay(100L)
            }
        }
        return completedResult ?: JSONObject()
            .put("schema", RESPONSE_SCHEMA)
            .put("command_id", commandId)
            .put("status", "pending")
            .put("identity_sha256", request.optString("identity_sha256"))
    }

    internal fun readRemoteCommandResult(context: Context, commandId: String): JSONObject? {
        if (!commandIdPattern.matches(commandId)) return null
        val directory = File(engineeringStorageRoot(context), "engineering-commands/completed")
        if (!directory.isDirectory || directory.canonicalFile != directory.absoluteFile) return null
        val file = File(directory, "$commandId.json")
        if (!isPrivateRegularFile(file, directory, MAX_RESPONSE_BYTES.toLong())) return null
        val result = runCatching { JSONObject(String(file.readBytes(), Charsets.UTF_8)) }.getOrNull() ?: return null
        if (result.optString("schema") != RESPONSE_SCHEMA ||
            result.optString("command_id") != commandId ||
            !result.optString("identity_sha256").matches(Regex("^[0-9a-f]{64}$")) ||
            result.optString("status") !in setOf("completed", "failed", "rejected")) return null
        // Screenshots are owner-requested, one-shot observations. Return the
        // image once, then erase its persisted transport envelope immediately.
        if (result.optJSONObject("result")?.optBoolean("ephemeral_image") == true) {
            runCatching { file.delete() }
        }
        return result
    }

    private suspend fun processPending(context: Context, pending: File, completed: File) {
        processingMutex.withLock { processPendingUnlocked(context, pending, completed) }
    }

    private suspend fun processPendingUnlocked(context: Context, pending: File, completed: File) {
        val quarantine = File(pending.parentFile, "quarantine")
        ensureDirectory(quarantine)
        val entries = pending.listFiles().orEmpty().filter { it.name.endsWith(".json") }

        // Invalid names, symlinks, directories and out-of-directory files used to
        // occupy capacity forever. They were also included in the first-eight
        // processing window, allowing a poisoned prefix to starve valid commands.
        // Preserve the suspect entry locally in quarantine; never follow or delete it.
        entries.filterNot { file ->
            isEligiblePendingEntry(
                file.name,
                isPrivateRegularFile(file, pending, MAX_REQUEST_BYTES)
            )
        }.forEach { file ->
            quarantinePendingEntry(file, pending, quarantine)
        }

        pending.listFiles().orEmpty().asSequence()
            .filter { file ->
                isEligiblePendingEntry(
                    file.name,
                    isPrivateRegularFile(file, pending, MAX_REQUEST_BYTES)
                )
            }
            .sortedWith(compareBy<File>({ it.lastModified() }, { it.name }))
            .take(MAX_COMMANDS_PER_CYCLE)
            .forEach { requestFile ->
                val commandId = requestFile.name.removeSuffix(".json")
                if (File(completed, "$commandId.json").exists()) {
                    requestFile.delete()
                    return@forEach
                }
                val bytes = runCatching { requestFile.readBytes() }.getOrNull()
                    ?: return@forEach
                val envelope = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull()
                val operation = envelope?.optString("operation")
                    ?.takeIf { it.matches(Regex("^[a-z][a-z0-9_.]{1,63}$")) } ?: "unknown"
                val manifestHash = envelope?.optString("manifest_hash")
                    ?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) } ?: CAPABILITY_MANIFEST_HASH
                val identity = envelope?.optString("identity_sha256")
                    ?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) } ?: sha256Hex(bytes)
                // A process may die after a side effect but before its response is
                // committed. Never replay an uncertain command: recover from the
                // ledger and surface uncertainty instead of duplicating the action.
                val priorState = runCatching { readEngineeringCommandState(context, commandId) }
                    .getOrElse {
                        // A corrupt/unavailable ledger must never cause a possibly executed command
                        // to be replayed. But retaining an expired envelope forever can permanently
                        // fill the bounded inbox. Once its signed TTL has elapsed, quarantine it as
                        // an unknown outcome, publish a terminal failure record, and remove only the
                        // pending envelope. This frees capacity without retrying or discarding a
                        // potentially completed side effect silently.
                        if (isExpiredEnvelope(envelope, System.currentTimeMillis())) {
                            writeResponse(
                                completed, commandId, identity,
                                "failed", "command_outcome_unknown_after_interruption", null
                            )
                            requestFile.delete()
                        }
                        return@forEach
                    }
                if (priorState != null) {
                    val startedEvent = priorState.getJSONObject("started")
                    val finishedEvent = priorState.optJSONObject("finished")
                    val recoveredOutcome = if (finishedEvent == null) {
                        val finishRecorded = runCatching {
                            appendEngineeringEvent(
                                context, "COMMAND_FINISHED", commandId,
                                startedEvent.optString("operation"), "failed",
                                "command_outcome_unknown_after_interruption",
                                startedEvent.optString("source_revision"),
                                startedEvent.optString("manifest_hash")
                            )
                        }.isSuccess
                        if (finishRecorded) Triple("failed", "command_outcome_unknown_after_interruption", null)
                        else Triple("failed", "event_ledger_finish_unavailable", null)
                    } else if (finishedEvent.optString("status") == "completed") {
                        Triple("failed", "command_result_lost_after_restart", null)
                    } else {
                        Triple(
                            "failed",
                            finishedEvent.optString("failure_code").takeIf { it.matches(Regex("^[a-z][a-z0-9_]{1,63}$")) }
                                ?: "previous_attempt_failed",
                            null
                        )
                    }
                    writeResponse(
                        completed, commandId, identity,
                        recoveredOutcome.first, recoveredOutcome.second, recoveredOutcome.third
                    )
                    requestFile.delete()
                    return@forEach
                }
                val started = runCatching {
                    appendEngineeringEvent(context, "COMMAND_STARTED", commandId, operation,
                        "STARTED", null, BuildConfig.SOURCE_REVISION, manifestHash)
                }.isSuccess
                val outcome = if (!started) {
                    Triple("failed", "event_ledger_unavailable", null)
                } else {
                    runCatching { execute(context, commandId, bytes) }.fold(
                        onSuccess = { result ->
                            if (result.has("verified") && !result.optBoolean("verified")) {
                                Triple("failed", "ui_postcondition_failed", result)
                            } else {
                                Triple("completed", null, result)
                            }
                        },
                        onFailure = { failure -> Triple("failed", classifyFailure(failure), null) }
                    )
                }
                val finalOutcome = if (started) {
                    val finishRecorded = runCatching {
                        appendEngineeringEvent(context, "COMMAND_FINISHED", commandId, operation,
                            outcome.first, outcome.second, BuildConfig.SOURCE_REVISION, manifestHash)
                    }.isSuccess
                    if (finishRecorded) outcome else
                        Triple("failed", "event_ledger_finish_unavailable", outcome.third)
                } else outcome
                writeResponse(completed, commandId, identity, finalOutcome.first, finalOutcome.second, finalOutcome.third)
                requestFile.delete()
            }
    }

    /**
     * Read-only operational observability is covered by the owner's enabled
     * Live Control connection and the signed, expiring, manifest-bound command
     * envelope. Mutating or execution-capable commands still require the
     * separate standing engineering-control grant.
     *
     * Keep this allowlist deliberately narrow: no memory contents, UI actions,
     * model changes, task creation, inventory refresh or Builder kick.
     */
    /**
     * Move the existing private command ledger/inbox into the Live Control
     * namespace once. This is a data-directory migration only; it does not
     * retain or invoke the retired network bridge.
     */
    internal fun engineeringStorageRoot(context: Context): File =
        engineeringStorageRoot(context.applicationContext.filesDir.canonicalFile)

    /**
     * Live Control owns a fresh, isolated storage namespace. Never import or
     * inspect the retired tunnel's local inbox or ledger: the old bridge is
     * out of scope and its data is not part of this transport.
     */
    @Synchronized
    internal fun engineeringStorageRoot(filesDirectory: File): File {
        val current = File(filesDirectory.canonicalFile, STORAGE_DIRECTORY)
        ensureDirectory(current)
        return current
    }

    internal fun isExpiredEnvelope(envelope: JSONObject?, nowEpochMs: Long): Boolean {
        if (nowEpochMs <= 0L || envelope == null) return false
        val expiresAt = envelope.optLong("expires_at_epoch_ms", 0L)
        return expiresAt > 0L && expiresAt <= nowEpochMs
    }

    internal fun isActorOperationAllowed(actor: String, operation: String): Boolean =
        when (actor) {
            "CLAUDE" -> operation.startsWith("claude.")
            "CHATGPT" -> !operation.startsWith("claude.")
            "ANTIGRAVITY", "GEMINI" -> operation in setOf(
                "vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update"
            )
            else -> false
        }

    internal fun requiresStandingEngineeringAuthorization(operation: String): Boolean =
        operation !in READ_ONLY_OPERATION_ALLOWLIST

    internal fun requiresRemoteTabletAuthorization(operation: String, args: JSONObject): Boolean =
        operation == "ui.act" && args.optString("action") in
            setOf("remote_tablet_status", "remote_tablet_packages", "remote_tablet_batch")

    private val READ_ONLY_OPERATION_ALLOWLIST = setOf(
        "tasks.list",
        "models.status",
        "runtime.status",
        "diagnostics.status",
        "diagnostics.failures",
        "diagnostics.trace",
        "diagnostics.process_exits",
        "events.observe",
        "objectives.status",
        "builder.status",
        "system.graph",
        "vault.status",
        "vault.list",
        "vault.search",
        "vault.read",
        "claude.obsidian.status",
        "claude.obsidian.list",
        "claude.obsidian.search",
        "claude.obsidian.read",
        "claude.skills.list",
        "claude.skills.read",
        "claude.skills.bundle.list_files",
        "claude.skills.bundle.read_file",
        "claude.skills.bundle.export",
        "claude.business.snapshot",
        "claude.business.site_file.list",
        "claude.business.site_file.read",
        "claude.business.site.preview",
        "claude.business.site.export"
    )

    private suspend fun execute(context: Context, commandId: String, bytes: ByteArray): JSONObject {
        require(bytes.isNotEmpty() && bytes.size <= MAX_REQUEST_BYTES) { "request_too_large" }
        val request = JSONObject(String(bytes, Charsets.UTF_8))
        val requestKeys = request.keys().asSequence().toSet()
        require(requestKeys == EXPECTED_REQUEST_KEYS || requestKeys == EXPECTED_REQUEST_KEYS_WITH_ACTOR) {
            "command_envelope_invalid"
        }
        require(request.optString("schema") == SCHEMA) { "command_schema_invalid" }
        require(request.optString("command_id") == commandId) { "command_identity_invalid" }
        val revision = request.optString("source_revision").lowercase()
        require(revisionPattern.matches(revision) && revision == BuildConfig.SOURCE_REVISION.lowercase()) {
            "command_source_revision_mismatch"
        }
        val now = System.currentTimeMillis()
        val createdAt = request.getLong("created_at_epoch_ms")
        val expiresAt = request.getLong("expires_at_epoch_ms")
        require(createdAt > 0 && createdAt <= now + MAX_CLOCK_SKEW_MS &&
            expiresAt > now && expiresAt <= createdAt + MAX_COMMAND_TTL_MS
        ) { "command_expired_or_invalid" }
        val idempotencyKey = request.optString("idempotency_key")
        val manifestHash = request.optString("manifest_hash")
        val args = request.optJSONObject("arguments") ?: JSONObject()
        val operation = request.optString("operation")
        val actor = request.optString("actor", "CHATGPT")
        require(actor == "CHATGPT" || actor == "CLAUDE" || actor == "ANTIGRAVITY" || actor == "GEMINI") { "command_actor_invalid" }
        require(isActorOperationAllowed(actor, operation)) {
            "command_actor_operation_mismatch"
        }
        require(idempotencyKey.matches(Regex("^[A-Za-z0-9._:-]{8,128}$"))) {
            "command_idempotency_invalid"
        }
        require(isManifestHashAllowedForCommand(manifestHash, operation, args)) {
            "command_capability_manifest_stale"
        }
        // Match Go encoding/json's deterministic object-key ordering and compact
        // representation explicitly. JSONObject.toString() does not promise a
        // cross-runtime canonical key order, which can otherwise make a valid
        // command fail its integrity check on Android.
        val identityPayload = commandIdentityPayload(
            request.optString("operation"), args, manifestHash, revision, idempotencyKey,
            actor.takeIf { it != "CHATGPT" }
        )
        require(sha256Hex(identityPayload.toByteArray(Charsets.UTF_8)) ==
            request.optString("identity_sha256")) { "command_identity_digest_invalid" }
        if (actor == "CLAUDE") {
            require(ClaudeCompanionStore(context).allows(operation, args)) {
                "claude_permission_denied"
            }
            if (operation.startsWith("claude.github.")) {
                return ClaudeGitHubOperations.execute(context, operation, args)
            }
        } else if (requiresRemoteTabletAuthorization(operation, args)) {
            require(FridayLiveControlStore(context).isRemoteTabletControlEnabled()) {
                "remote_tablet_owner_authorization_disabled"
            }
        } else if (requiresStandingEngineeringAuthorization(operation)) {
            require(FridayLiveControlStore(context).isEngineeringControlEnabled()) {
                "owner_engineering_authorization_disabled"
            }
        }
        val dispatchOperation = CLAUDE_FRIDAY_OPERATION_MAP[operation] ?: operation
        return when (dispatchOperation) {
            "memory.query" -> queryMemory(args)
            "memory.history" -> memoryHistory(args)
            "memory.add_fact" -> addMemoryFact(args, commandId)
            "tasks.list" -> listTasks(args)
            "models.status" -> modelsStatus(context, args)
            "models.set_active_provider" -> setActiveProvider(args)
            "models.load_model" -> loadModel(context, args)
            "models.unload_model" -> unloadModel(args)
            "models.refresh_health" -> refreshModelHealth(context, args)
            "runtime.status" -> runtimeStatus(args)
            "diagnostics.status" -> diagnosticsStatus(args, context)
            "diagnostics.failures" -> diagnosticsFailures(args)
            "diagnostics.trace" -> diagnosticsTrace(args, context)
            "events.observe" -> observeEngineeringEvents(context, args)
            "diagnostics.process_exits" -> {
                requireOnlyKeys(args, emptySet())
                FridayProcessExitSummary.fromRecords(
                    ProcessExitDiagnostics.readSummary(context),
                    ProcessExitDiagnostics.lowMemoryKillReportSupport()
                )
            }
            "ui.snapshot" -> FridayEngineeringUiOperator.snapshot(context)
            "ui.act" -> {
                when (args.optString("action")) {
                    "remote_tablet_status" -> RemoteTabletOperations.execute(
                        context, "remote_tablet.status", JSONObject(args.toString()).apply { remove("action") }
                    )
                    "remote_tablet_packages" -> RemoteTabletOperations.execute(
                        context, "remote_tablet.packages", JSONObject(args.toString()).apply { remove("action") }
                    )
                    "remote_tablet_batch" -> RemoteTabletOperations.execute(
                        context, "remote_tablet.batch", JSONObject(args.toString()).apply { remove("action") }
                    )
                    else -> FridayEngineeringUiOperator.act(context, args)
                }
            }
            "device.packages.scan" -> {
                requireOnlyKeys(args, emptySet())
                FridayDevicePackageInventory.scan(context)
            }
            "device.packages.page" -> {
                requireOnlyKeys(args, setOf("offset", "limit"))
                require(args.has("offset") && args.has("limit")) { "package_inventory_paging_arguments_required" }
                val offset = args.optInt("offset", -1)
                val limit = args.optInt("limit", -1)
                FridayDevicePackageInventory.page(context, offset, limit)
            }
            "system.graph" -> systemGraph(args)
            "vault.status", "vault.list", "vault.search", "vault.read", "vault.create", "vault.update" ->
                SharedObsidianVaultOperations.execute(context, actor, dispatchOperation, args)
            "objectives.status" -> objectivesStatus(context, args)
            "builder.status" -> builderStatus(context, args)
            "builder.kick" -> builderKick(context, args)
            "claude.obsidian.status",
            "claude.obsidian.list",
            "claude.obsidian.search",
            "claude.obsidian.read",
            "claude.obsidian.create",
            "claude.obsidian.update",
            "claude.skills.list",
            "claude.skills.read",
            "claude.skills.import",
            "claude.skills.bundle.import",
            "claude.skills.bundle.list_files",
            "claude.skills.bundle.read_file",
            "claude.skills.bundle.export",
            "claude.business.snapshot",
            "claude.business.lead.create",
            "claude.business.site.create_draft",
            "claude.business.site.create",
            "claude.business.message.create_draft",
            "claude.business.followup.schedule",
            "claude.business.payment.record_pending",
            "claude.business.site_content.create_draft",
            "claude.business.site_file.write",
            "claude.business.site_file.list",
            "claude.business.site_file.read",
            "claude.business.site_file.attach_inbox_media",
            "claude.business.site_file.delete",
            "claude.business.site.preview",
            "claude.business.site.export" -> ClaudeCompanionOperations.execute(context, operation, args)
            "runtime.refresh_inventory" -> {
                // Backward-compatible package inventory transport for already
                // connected MCP clients whose published operation enum has not
                // yet refreshed to include device.packages.scan/page.
                // The existing command is already owner-authorized; default
                // empty arguments preserve its original source-index behavior.
                requireOnlyKeys(args, setOf("device_packages_action", "offset", "limit"))
                val packageAction = args.optString("device_packages_action", "")
                val packageResult = when (packageAction) {
                    "" -> {
                        require(!args.has("offset") && !args.has("limit")) {
                            "package_inventory_action_required"
                        }
                        null
                    }
                    "scan" -> {
                        require(!args.has("offset") && !args.has("limit")) {
                            "package_inventory_scan_arguments_invalid"
                        }
                        FridayDevicePackageInventory.scan(context)
                    }
                    "page" -> {
                        require(args.has("offset") && args.has("limit")) {
                            "package_inventory_paging_arguments_required"
                        }
                        FridayDevicePackageInventory.page(
                            context,
                            args.optInt("offset", -1),
                            args.optInt("limit", -1)
                        )
                    }
                    else -> throw IllegalArgumentException("package_inventory_action_invalid")
                }
                val file = FridayEngineeringInventoryStore.refresh(context)
                val inventoryBytes = file.length()
                require(inventoryBytes > 0L && inventoryBytes <= MAX_INVENTORY_RESPONSE_BYTES) {
                    "engineering_inventory_response_too_large"
                }
                val result = JSONObject()
                    .put("refreshed", true)
                    .put("inventory_schema", FridayEngineeringInventoryStore.SCHEMA)
                    .put("inventory_bytes", inventoryBytes)
                    .put("inventory", JSONObject(file.readText(Charsets.UTF_8)))
                if (packageResult != null) result.put("device_packages", packageResult)
                result
            }
            else -> throw IllegalArgumentException("operation_not_allowlisted")
        }
    }

    private fun observeEngineeringEvents(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("after_sequence", "limit"))
        val afterSequence = args.optLong("after_sequence", 0L)
        val limit = args.optInt("limit", 50)
        val root = engineeringStorageRoot(context)
        ensureDirectory(root)
        return FridayEngineeringEventLedger(File(root, "engineering-ledger.jsonl"))
            .observe(afterSequence, limit)
    }

    private fun objectivesStatus(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        return summarizeObjectiveLedger(ObjectiveExecutionLedgerStore(context).snapshot())
    }

    private fun builderStatus(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val initialStates = runCatching {
            WorkManager.getInstance(context).getWorkInfosForUniqueWork(
                ObjectiveExecutionWorker.UNIQUE_INITIAL_WORK
            ).get(5, TimeUnit.SECONDS).map { it.state.name }
        }.getOrNull()
        val periodicStates = runCatching {
            WorkManager.getInstance(context).getWorkInfosForUniqueWork(
                ObjectiveExecutionWorker.UNIQUE_PERIODIC_WORK
            ).get(5, TimeUnit.SECONDS).map { it.state.name }
        }.getOrNull()
        // Cloud decomposition has its own tagged one-time work chain, including
        // bounded retries. Observe it independently of the local/periodic reconciler.
        val cloudDecompositionWork = runCatching {
            WorkManager.getInstance(context).getWorkInfosByTag(
                ObjectiveCloudDecompositionWorker.WORK_TAG_PREFIX
            ).get(5, TimeUnit.SECONDS)
        }.getOrNull()
        val cloudDecompositionStates = cloudDecompositionWork?.map { it.state.name }
        val cloudDecompositionItems = JSONArray().apply {
            cloudDecompositionWork.orEmpty().takeLast(25).forEach { workInfo ->
                val taskId = workInfo.tags.firstOrNull { tag ->
                    tag.startsWith(ObjectiveCloudDecompositionWorker.WORK_TAG_PREFIX) &&
                        tag != ObjectiveCloudDecompositionWorker.WORK_TAG_PREFIX
                }?.removePrefix(ObjectiveCloudDecompositionWorker.WORK_TAG_PREFIX)
                put(
                    BuilderWorkDiagnostics.summarize(
                        state = workInfo.state.name,
                        taskId = taskId,
                        output = workInfo.outputData
                    )
                )
            }
        }
        // Candidate execution and CI/sandbox/review polling use separate
        // one-time follow-up work. Include it or Builder can look idle while
        // its actual development cycle is queued or running.
        val followUpStates = runCatching {
            WorkManager.getInstance(context).getWorkInfosByTag(
                ObjectiveExecutionWorker.UNIQUE_FOLLOWUP_TAG
            ).get(5, TimeUnit.SECONDS).map { it.state.name }
        }.getOrNull()
        val consentEnabled = ChatGPTPlanBackgroundConsentStore(context).isEnabled()
        val chatGptConnected = ChatGPTPlanAuth(context).isConnected()
        val githubConfigured = GitHubCredentialStore(context).isConfigured()
        val localGenerationOptionsAvailable = FridayEngine.modelManager
            ?.supportsPerRequestGenerationOptions() == true
        val residentAvailable = FridayEngine.modelManager
            ?.isTierAvailable(ModelTier.RESIDENT) == true
        val reasoningAvailable = FridayEngine.modelManager
            ?.isTierAvailable(ModelTier.ON_DEMAND_REASONING) == true
        val builderCloudResources = FridayEngine.builderCloudModelRouter?.resourceIds().orEmpty()
        val readiness = summarizeBuilderReadiness(
            chatGptConsentEnabled = consentEnabled,
            chatGptConnected = chatGptConnected,
            githubCredentialConfigured = githubConfigured,
            residentModelAvailable = residentAvailable,
            reasoningModelAvailable = reasoningAvailable,
            localGenerationOptionsAvailable = localGenerationOptionsAvailable,
            initialWorkStates = initialStates.orEmpty(),
            periodicWorkStates = periodicStates.orEmpty(),
            builderCloudResources = builderCloudResources,
            cloudDecompositionWorkStates = cloudDecompositionStates.orEmpty(),
            followUpWorkStates = followUpStates.orEmpty()
        )
        readiness.put("cloud_decomposition_work_items", cloudDecompositionItems)
        val heartbeat = runCatching {
            BuilderExecutionHeartbeatStore(context).snapshot()
        }.getOrNull()
        readiness.put("worker_heartbeat_available", heartbeat != null)
        readiness.put("worker_heartbeat", heartbeat ?: JSONObject.NULL)
        readiness.put(
            "worker_heartbeat_semantics",
            "last ObjectiveExecutionWorker entry/exit evidence; not proof of uninterrupted process uptime or successful task completion"
        )
        readiness.put(
            "work_status_available",
            initialStates != null && periodicStates != null && cloudDecompositionStates != null && followUpStates != null
        )
        readiness.put("objective_ledger", objectivesStatus(context, JSONObject()))
        return readiness
    }

    private fun builderKick(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val before = builderStatus(context, JSONObject())
        // Builder is an independent cloud engineering system. The phone's
        // conversational/local models are repair targets, never prerequisites
        // or fallbacks for Builder planning or public-repository coding.
        if (!before.optBoolean("planning_ready")) {
            return before
                .put("kick_requested", false)
                .put("kick_blocked", "no_cloud_builder_resource_available")
        }
        if (!shouldKickBuilder(
                workStatusAvailable = before.optBoolean("work_status_available"),
                workerActive = before.optBoolean("worker_active")
            )
        ) {
            return before
                .put("kick_requested", false)
                .put(
                    "kick_blocked",
                    if (!before.optBoolean("work_status_available")) {
                        "builder_work_status_unavailable"
                    } else {
                        "builder_worker_already_running"
                    }
                )
        }
        // An explicit owner kick grants one fresh bounded retry budget to
        // previously blocked tasks. Periodic workers never perform this reset.
        val resumedBlockedTasks = ai.friday.assistant.bootstrap.plan.ObjectiveExecutionLedgerStore(context)
            .resumeBlockedTasksForOwnerKick()
        // Replace the stale pending chain with an ordered plan-sync → execute
        // chain. The sync step has no network constraint and can seed from APK.
        ObjectiveExecutionWorker.kick(context)
        return builderStatus(context, JSONObject())
            .put("kick_requested", true)
            .put("kick_mode", if (before.optBoolean("execution_ready")) "FULL_EXECUTION" else "CLOUD_PLANNING_ONLY")
            .put("kick_resumed_blocked_tasks", resumedBlockedTasks)
            .put("kick_replaced_pending_chain", true)
    }

    internal fun shouldKickBuilder(workStatusAvailable: Boolean, workerActive: Boolean): Boolean =
        workStatusAvailable && !workerActive

    internal fun summarizeBuilderReadiness(
        chatGptConsentEnabled: Boolean,
        chatGptConnected: Boolean,
        githubCredentialConfigured: Boolean,
        residentModelAvailable: Boolean,
        initialWorkStates: List<String>,
        periodicWorkStates: List<String>,
        builderCloudResources: List<String> = emptyList(),
        reasoningModelAvailable: Boolean = false,
        localGenerationOptionsAvailable: Boolean = true,
        cloudDecompositionWorkStates: List<String> = emptyList(),
        followUpWorkStates: List<String> = emptyList()
    ): JSONObject {
        // ChatGPT is an optional review resource, not the Builder's identity.
        // Local model signals are diagnostic only. The engineering Builder uses
        // a separate cloud-only planning and coding path so it can repair Friday's
        // conversational/model stack without depending on that stack.
        val localModelLoaded = residentModelAvailable || reasoningModelAvailable
        val localModelAvailable = localModelLoaded && localGenerationOptionsAvailable
        val cloudResourcePoolReady = builderCloudResources.isNotEmpty()
        val planningReady = cloudResourcePoolReady
        val cloudExecutionReady = cloudResourcePoolReady && githubCredentialConfigured
        val sourceSynthesisReady = cloudExecutionReady
        val executionReady = sourceSynthesisReady
        val blockers = JSONArray()
        if (!cloudResourcePoolReady) blockers.put("no_cloud_builder_resource_available")
        if (!githubCredentialConfigured) blockers.put("github_repository_credential_missing")
        val allStates = initialWorkStates + periodicWorkStates + cloudDecompositionWorkStates + followUpWorkStates
        val workerActive = allStates.any { it == "RUNNING" }
        val workerScheduled = allStates.any { it == "ENQUEUED" || it == "BLOCKED" }
        return JSONObject()
            .put("chatgpt_background_consent_enabled", chatGptConsentEnabled)
            .put("chatgpt_plan_connected", chatGptConnected)
            .put("chatgpt_plan_semantics", "optional_provider_not_a_builder_readiness_requirement")
            .put("github_repository_credential_configured", githubCredentialConfigured)
            .put("planning_ready", planningReady)
            .put("planning_mode", if (cloudResourcePoolReady) "CLOUD_ONLY" else "WAITING_FOR_CLOUD_RESOURCE")
            .put("resident_model_available", residentModelAvailable)
            .put("reasoning_model_available", reasoningModelAvailable)
            .put("local_model_available", localModelAvailable)
            .put("local_generation_options_available", localGenerationOptionsAvailable)
            .put("builder_cloud_resources", JSONArray(builderCloudResources))
            .put("builder_cloud_resource_count", builderCloudResources.size)
            .put("builder_cloud_resource_cost_policy", "NO_ADDITIONAL_PAYMENT")
            .put("builder_cloud_resource_semantics", "registered_eligible_resources_not_proof_of_endpoint_reachability_or_task_completion")
            .put("cloud_execution_authorized", cloudExecutionReady)
            .put("cloud_execution_authorized_semantics", "eligible_no_additional_payment_pool_plus_repository_credential_for_public_visibility_check; worker_rechecks_visibility_before_dispatch")
            .put("local_execution_authorized", false)
            .put("local_execution_authorized_semantics", "disabled_for_builder; local models are diagnostic/repair targets and never power cloud engineering")
            .put("local_investigation_available", localModelLoaded)
            .put("local_source_synthesis_enabled", false)
            .put("local_private_source_synthesis_available", localModelAvailable)
            .put("source_synthesis_environment", if (cloudResourcePoolReady) "CLOUD_ONLY" else "WAITING_FOR_CLOUD_RESOURCE")
            .put("source_synthesis_ready", sourceSynthesisReady)
            .put("repository_visibility_verification_required", cloudExecutionReady)
            .put("repository_visibility_state", when {
                cloudExecutionReady -> "CHECKED_AT_DISPATCH_NOT_BY_STATUS"
                githubCredentialConfigured -> "WAITING_FOR_CLOUD_RESOURCE"
                else -> "NOT_CHECKED"
            })
            .put("execution_ready", executionReady)
            .put("execution_ready_semantics", "configured no-additional-payment cloud Builder resource plus repository credential; does not prove endpoint reachability, GitHub write scope or candidate completion")
            .put("candidate_publication_ready", executionReady && githubCredentialConfigured)
            .put("candidate_publication_ready_semantics", "repository credential and synthesis resource preconditions; GitHub write permission is verified by the actual publication attempt")
            .put("worker_active", workerActive)
            .put("worker_scheduled", workerScheduled)
            .put("worker_scheduled_semantics", "workmanager_schedule_exists_not_proof_of_active_execution")
            .put("execution_state", when {
                workerActive -> "RUNNING"
                !executionReady -> "BLOCKED"
                workerScheduled -> "SCHEDULED_NOT_RUNNING"
                else -> "IDLE"
            })
            .put("initial_work_states", JSONArray(initialWorkStates))
            .put("periodic_work_states", JSONArray(periodicWorkStates))
            .put("cloud_decomposition_work_states", JSONArray(cloudDecompositionWorkStates))
            .put("cloud_decomposition_worker_active", cloudDecompositionWorkStates.any { it == "RUNNING" })
            .put("follow_up_work_states", JSONArray(followUpWorkStates))
            .put("follow_up_worker_active", followUpWorkStates.any { it == "RUNNING" })
            .put("blockers", blockers)
    }

    private fun summarizeBuilderTaskQueue(tasks: JSONArray): JSONObject {
        val children = (0 until tasks.length()).mapNotNull { tasks.optJSONObject(it) }
            .filter { it.optString("task_type") == "BOUNDED_DEVELOPMENT_STEP" }
        val queued = children.filter { it.optString("status") == "QUEUED" }
        val eligible = queued.filter { task ->
            task.optBoolean("reversible", false) &&
                task.optString("risk") == "LOW" &&
                !task.optBoolean("requires_owner_approval", true) &&
                ai.friday.assistant.bootstrap.plan.ObjectiveTaskDependencyGate.areSatisfied(task, tasks)
        }
        val parentQueued = (0 until tasks.length()).count { index ->
            val task = tasks.optJSONObject(index) ?: return@count false
            task.optString("status") == "QUEUED" &&
                task.optString("task_type") in setOf("OBJECTIVE_SCOPE_ASSESSMENT", "PHASE_EVIDENCE_ASSESSMENT")
        }
        val statusCounts = JSONObject()
        children.groupingBy { it.optString("status", "UNKNOWN") }.eachCount()
            .forEach { (status, count) -> statusCounts.put(status, count) }
        val reasons = JSONObject()
            .put("not_low_risk", queued.count { it.optString("risk") != "LOW" })
            .put("not_reversible", queued.count { !it.optBoolean("reversible", false) })
            .put("owner_approval_required", queued.count { it.optBoolean("requires_owner_approval", true) })
            .put("dependencies_unsatisfied", queued.count {
                !ai.friday.assistant.bootstrap.plan.ObjectiveTaskDependencyGate.areSatisfied(it, tasks)
            })
        val sample = JSONArray()
        queued.take(12).forEach { task ->
            sample.put(JSONObject()
                .put("task_id", task.optString("task_id").take(160))
                .put("objective_id", task.optString("objective_id"))
                .put("goal", task.optString("goal").take(180))
                .put("risk", task.optString("risk", "UNKNOWN"))
                .put("reversible", task.optBoolean("reversible", false))
                .put("requires_owner_approval", task.optBoolean("requires_owner_approval", true))
                .put("dependency_count", task.optJSONArray("dependencies")?.length() ?: 0)
                .put("dependency_state", task.optString("dependency_state"))
                .put("last_builder_error", task.optString("last_builder_error").take(300))
                .put("last_builder_defer", task.optString("last_builder_defer").take(300))
                .put("checkpoint_stage", task.optJSONObject("checkpoint")?.optString("stage") ?: "UNKNOWN"))
        }
        return JSONObject()
            .put("bounded_child_count", children.size)
            .put("queued_child_count", queued.size)
            .put("eligible_child_count", eligible.size)
            .put("queued_parent_count", parentQueued)
            .put("child_status_counts", statusCounts)
            .put("queued_ineligibility_counts", reasons)
            .put("queued_child_sample", sample)
            .put("eligibility_policy", "LOW_RISK_REVERSIBLE_NO_OWNER_APPROVAL_AND_DEPENDENCIES_SATISFIED")
    }

    internal fun summarizeObjectiveLedger(ledger: JSONObject?): JSONObject {
        if (ledger == null) {
            return JSONObject().put("available", false).put("reason", "objective_ledger_not_initialized")
        }
        val objectives = ledger.optJSONArray("objectives") ?: JSONArray()
        val phases = ledger.optJSONArray("phases") ?: JSONArray()
        val tasks = ledger.optJSONArray("tasks") ?: JSONArray()
        return JSONObject()
            .put("available", true)
            .put("schema_version", ledger.optInt("schema_version", 0))
            .put("plan_sha256", ledger.optString("plan_sha256"))
            .put("source_revision", ledger.optString("source_revision"))
            .put("execution_state", ledger.optString("execution_state"))
            .put("execution_state_semantics", "objective_plan_and_decomposition_state_not_proof_of_task_execution")
            .put("active_task_id", ledger.opt("active_task_id") ?: JSONObject.NULL)
            .put("created_at_epoch_ms", ledger.optLong("created_at_epoch_ms"))
            .put("updated_at_epoch_ms", ledger.optLong("updated_at_epoch_ms"))
            .put("objective_count", objectives.length())
            .put("objectives", JSONArray().apply {
                for (index in 0 until minOf(objectives.length(), 7)) {
                    val item = objectives.optJSONObject(index) ?: continue
                    put(JSONObject()
                        .put("id", item.optString("id"))
                        .put("title", item.optString("title").take(180))
                        .put("status", item.optString("status"))
                        .put("previous_status", item.opt("previous_status") ?: JSONObject.NULL)
                        .put("content_sha256", item.optString("content_sha256")))
                }
            })
            .put("phase_count", phases.length())
            .put("phases", JSONArray().apply {
                for (index in 0 until minOf(phases.length(), 9)) {
                    val item = phases.optJSONObject(index) ?: continue
                    put(JSONObject()
                        .put("id", item.optInt("id", -1))
                        .put("title", item.optString("title").take(180))
                        .put("status", item.optString("status"))
                        .put("previous_status", item.opt("previous_status") ?: JSONObject.NULL)
                        .put("content_sha256", item.optString("content_sha256"))
                        .put("last_verified_at_epoch_ms", item.opt("last_verified_at_epoch_ms") ?: JSONObject.NULL)
                        .put("evidence_ref_count", item.optJSONArray("evidence_refs")?.length() ?: 0))
                }
            })
            .put("task_count", tasks.length())
            .put("builder_task_queue", summarizeBuilderTaskQueue(tasks))
            .put("tasks", JSONArray().apply {
                for (index in 0 until minOf(tasks.length(), 20)) {
                    val item = tasks.optJSONObject(index) ?: continue
                    put(JSONObject()
                        .put("task_id", item.optString("task_id").take(160))
                        .put("objective_id", item.optString("objective_id"))
                        .put("phase_id", item.opt("phase_id") ?: JSONObject.NULL)
                        .put("task_type", item.optString("task_type"))
                        .put("goal", item.optString("goal").take(220))
                        .put("status", item.optString("status"))
                        .put("executor", item.optString("executor"))
                        .put("dependency_state", item.optString("dependency_state"))
                        .put("checkpoint_stage", item.optJSONObject("checkpoint")?.optString("stage") ?: "UNKNOWN")
                        .put("decomposition_attempts", item.optInt("decomposition_attempts", 0))
                        .put("last_decomposition_error", item.optString("last_decomposition_error").take(300))
                        .put("automatic_retry_exhausted", item.optBoolean("automatic_retry_exhausted", false))
                        .put("resume_requires_owner_action", item.optBoolean("resume_requires_owner_action", false))
                        .put("created_at_epoch_ms", item.optLong("created_at_epoch_ms"))
                        .put("updated_at_epoch_ms", item.optLong("updated_at_epoch_ms")))
                }
            })
            .put("tasks_truncated", tasks.length() > 20)
    }
    private fun catalogModelInventory(context: Context): JSONArray {
        val library = OfflineModelLibrary(context)
        return JSONArray().apply {
            OfflineModelCatalog.all.forEach { asset ->
                val file = library.installedFile(asset)
                val filePresent = file.isFile && file.canRead()
                val verified = library.isInstalled(asset)
                val nativeArtifact = library.verifiedNativeArtifact(asset)
                val profile = if (verified) {
                    runCatching {
                        val raw = GgufInspector.inspect(file).runtimeMemoryProfile
                        if (nativeArtifact != null) raw.withVerifiedNativeAsmbin(nativeArtifact) else raw
                    }.getOrNull()
                } else null
                val admission = profile?.let { memory ->
                    FridayEngine.nanoSymbiosis?.admitModel(
                        ModelWorkingSetEstimate(
                            modelFileBytes = file.length(),
                            directWeightBytes = memory.directWeightBytes,
                            convertedWeightBytes = memory.convertedWeightBytes,
                            auxiliaryBytes = memory.auxiliaryBytes,
                            complete = memory.hasCompleteEstimate,
                            fileBackedWeightBytes = memory.fileBackedWeightBytes,
                            nativeArtifactProof = memory.nativeArtifactProof,
                            contextBytesPerToken = memory.contextBytesPerToken
                        ),
                        requestedContextTokens = 512
                    )
                }
                put(JSONObject()
                    .put("id", asset.id)
                    .put("display_name", asset.displayName.take(160))
                    .put("file_name", asset.filename.take(180))
                    .put("expected_minimum_bytes", asset.expectedMinimumBytes)
                    .put("file_present", filePresent)
                    .put("file_bytes", if (filePresent) file.length() else 0L)
                    .put("verified_installed", verified)
                    .put("native_artifact_verified", nativeArtifact != null)
                    .put("native_artifact_bytes", nativeArtifact?.bytes ?: 0L)
                    .put("native_artifact_sha256_prefix", nativeArtifact?.sha256?.take(12) ?: JSONObject.NULL)
                    .put("memory_preflight", profile?.let {
                        modelMemoryPreflightJson(it, admission, requestedContextTokens = 512)
                    } ?: JSONObject().put("status", if (verified) "inspection_failed" else "not_installed"))
                    .put("sha256_prefix", asset.sha256?.take(12) ?: JSONObject.NULL)
                )
            }
        }
    }

    private fun importedModelsInventory(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val records = UniversalGgufImporter(context).installed()
        val root = File(context.filesDir, "models/imported")
        val inventory = records.map { record ->
            val file = runCatching {
                ImportedModelVaultPathPolicy.resolve(
                    vaultRoot = root,
                    candidate = File(root, record.fileName),
                    expectedFileName = record.fileName
                )
            }.getOrNull()
            val filePresent = file != null && file.isFile && file.canRead()
            val sizeMatches = filePresent && file?.length() == record.bytes
            Triple(record, file, filePresent to sizeMatches)
        }
        val installedCatalogCount = OfflineModelCatalog.all.count { asset ->
            OfflineModelLibrary.shared(context.applicationContext).isInstalled(asset)
        }
        val manager = FridayEngine.modelManager
        val counts = summarizeImportedModelInventoryCounts(
            registeredCount = records.size,
            presentSizeMatchedCount = inventory.count { it.third.first && it.third.second },
            installedCatalogCount = installedCatalogCount
        )
        return JSONObject()
            .put("count", counts.getInt("registered_count")) // Backward-compatible registry-entry count.
            .put("count_semantics", counts.getString("registered_count_semantics"))
            .put("registered_count", counts.getInt("registered_count"))
            .put("present_size_matched_count", counts.getInt("present_size_matched_count"))
            .put("present_size_matched_count_semantics", counts.getString("present_size_matched_count_semantics"))
            .put("imported_gguf_file_count", counts.getInt("imported_gguf_file_count"))
            .put("imported_gguf_file_count_semantics", counts.getString("imported_gguf_file_count_semantics"))
            .put("installed_catalog_gguf_count", counts.getInt("installed_catalog_gguf_count"))
            .put("installed_gguf_count", counts.getInt("installed_gguf_count"))
            .put("installed_gguf_count_semantics", counts.getString("installed_gguf_count_semantics"))
            .put("truncated", records.size > MAX_IMPORTED_MODEL_RESULTS)
            .put("reasoning_tier_loaded", manager?.isTierLoaded(ModelTier.ON_DEMAND_REASONING) == true)
            .put("reasoning_tier_available", manager?.isTierAvailable(ModelTier.ON_DEMAND_REASONING) == true)
            .put("models", JSONArray().apply {
                inventory.take(MAX_IMPORTED_MODEL_RESULTS).forEach { (record, file, state) ->
                    val (filePresent, sizeMatches) = state
                    val memoryProfile = if (sizeMatches) {
                        runCatching { GgufInspector.inspect(requireNotNull(file)).runtimeMemoryProfile }.getOrNull()
                    } else null
                    val memoryAdmission = memoryProfile?.let { profile ->
                        FridayEngine.nanoSymbiosis?.admitModel(
                            ModelWorkingSetEstimate(
                                modelFileBytes = record.bytes,
                                directWeightBytes = profile.directWeightBytes,
                                convertedWeightBytes = profile.convertedWeightBytes,
                                auxiliaryBytes = profile.auxiliaryBytes,
                                complete = profile.hasCompleteEstimate,
                                fileBackedWeightBytes = profile.fileBackedWeightBytes,
                                contextBytesPerToken = profile.contextBytesPerToken
                            ),
                            requestedContextTokens = 4096
                        )
                    }
                    put(JSONObject()
                        .put("id", record.id)
                        .put("display_name", record.displayName.take(160))
                        .put("architecture", record.architecture.take(80))
                        .put("bytes", record.bytes)
                        .put("tensor_count", record.tensorCount)
                        .put("sha256_prefix", record.sha256.take(12))
                        .put("file_present", filePresent)
                        .put("size_matches", sizeMatches)
                        .put("artifact_state", when {
                            !filePresent -> "REGISTERED_FILE_MISSING"
                            !sizeMatches -> "PRESENT_SIZE_MISMATCH"
                            else -> "PRESENT_SIZE_MATCHED_NOT_CHECKSUM_VERIFIED"
                        })
                        .put("quantization_types", JSONArray(record.quantizationTypes))
                        .put("memory_preflight", memoryProfile?.let { profile ->
                            modelMemoryPreflightJson(profile, memoryAdmission)
                        } ?: JSONObject().put(
                            "status",
                            when {
                                !filePresent -> "file_unavailable"
                                !sizeMatches -> "file_integrity_mismatch"
                                else -> "inspection_failed"
                            }
                        ))
                    )
                }
            })
    }
    internal fun modelMemoryPreflightJson(
        profile: GgufRuntimeMemoryProfile,
        admission: ModelAdmission?,
        requestedContextTokens: Int = 4096
    ): JSONObject {
        fun mib(bytes: Long): Long =
            bytes / (1024L * 1024L) + if (bytes % (1024L * 1024L) == 0L) 0L else 1L

        val totalWeightBytes = runCatching {
            Math.addExact(
                Math.addExact(profile.directWeightBytes, profile.convertedWeightBytes),
                profile.auxiliaryBytes
            )
        }.getOrDefault(Long.MAX_VALUE)
        val residentBytes = runCatching {
            Math.subtractExact(totalWeightBytes, profile.fileBackedWeightBytes)
        }.getOrDefault(Long.MAX_VALUE)
        val status = when {
            !profile.hasCompleteEstimate -> "incomplete_profile"
            admission == null -> "controller_unavailable"
            admission.allowed -> "admitted"
            else -> "blocked"
        }
        return JSONObject()
            .put("status", status)
            .put("complete", profile.hasCompleteEstimate)
            .put("unknown_tensor_count", profile.unknownTensorCount)
            .put("direct_weight_mb", mib(profile.directWeightBytes))
            .put("file_backed_weight_mb", mib(profile.fileBackedWeightBytes))
            .put("file_backed_layout_verified", profile.nativeArtifactProof != null)
            .put("native_artifact_sha256_prefix", profile.nativeArtifactProof?.sha256?.take(12) ?: JSONObject.NULL)
            .put("file_backed_accounting_semantics", if (profile.nativeArtifactProof != null) {
                "pinned_native_asmbin_digest_verified_and_selected_by_production_loader"
            } else {
                "no_verified_native_layout_proof_all_weight_bytes_remain_anonymous"
            })
            .put("anonymous_resident_mb", mib(residentBytes))
            .put("converted_q8_weight_mb", mib(profile.convertedWeightBytes))
            .put("auxiliary_mb", mib(profile.auxiliaryBytes))
            .put("estimated_resident_mb", mib(residentBytes))
            .put("total_weight_working_set_mb", mib(totalWeightBytes))
            .put(
                "estimated_weight_working_set_mb",
                admission?.estimatedWeightWorkingSetMb?.takeIf { it > 0L } ?: mib(totalWeightBytes)
            )
            .put("context_bytes_per_token", profile.contextBytesPerToken ?: JSONObject.NULL)
            .put("estimated_context_memory_mb", admission?.estimatedContextMemoryMb ?: JSONObject.NULL)
            .put("resident_weights_already_loaded", admission?.residentWeightsAlreadyLoaded ?: false)
            .put("should_unload_resident_model", admission?.shouldUnloadResidentModel ?: false)
            .put("required_memory_semantics", when {
                admission?.residentWeightsAlreadyLoaded == true ->
                    "incremental_inference_memory_excluding_already_resident_weights"
                else -> "full_anonymous_model_load_working_set_context_worker_and_android_reserve"
            })
            .put("requested_context_tokens", requestedContextTokens)
            .put("allowed", admission?.allowed ?: false)
            .put("required_memory_mb", admission?.requiredMemoryMb ?: JSONObject.NULL)
            .put("admitted_context_tokens", admission?.contextTokens ?: JSONObject.NULL)
            .put("mode", admission?.plan?.mode?.name ?: JSONObject.NULL)
            .put("reason", admission?.reason?.take(512) ?: JSONObject.NULL)
    }

    private suspend fun modelsStatus(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        val resource = manager.currentResourceSnapshot()
        val inferenceRuntime = try {
            manager.runtimeDiagnosticsSnapshot()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val systemAvailableMemoryMb = runCatching {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            android.app.ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
                .availMem / (1024L * 1024L)
        }.getOrNull()
        val activeProviderType = manager.activeProvider.value.providerType
        return JSONObject()
            .put("active_provider", activeProviderType.name)
            .put("active_provider_is_heuristic_fallback", activeProviderType == ModelProviderType.HEURISTIC)
            .put("active_provider_semantics", if (activeProviderType == ModelProviderType.HEURISTIC) {
                "deterministic_heuristic_fallback_not_neural_model_generation"
            } else {
                "provider_identity_only_model_health_and_load_state_reported_separately"
            })
            .put("available_providers", JSONArray(manager.availableProviders.value.map { it.providerType.name }))
            .put("is_loading", manager.isLoading.value)
            .put("active_health", providerHealthJson(manager.providerHealth.value))
            .put("provider_health", JSONObject().apply {
                manager.providerHealths.value.toSortedMap(compareBy { it.name }).forEach { (type, health) ->
                    put(type.name, providerHealthJson(health))
                }
            })
            .put("in_app_tiers", summarizeInAppModelTiers(
                residentLoaded = manager.isTierAvailable(ModelTier.RESIDENT),
                reasoningLoaded = manager.isTierAvailable(ModelTier.ON_DEMAND_REASONING),
                voiceLoaded = manager.isTierAvailable(ModelTier.VOICE),
                visionLoaded = manager.isTierAvailable(ModelTier.VISION),
                residentHandleCached = manager.isTierLoaded(ModelTier.RESIDENT),
                reasoningHandleCached = manager.isTierLoaded(ModelTier.ON_DEMAND_REASONING),
                voiceHandleCached = manager.isTierLoaded(ModelTier.VOICE),
                visionHandleCached = manager.isTierLoaded(ModelTier.VISION)
            ))
            .put("catalog_models", catalogModelInventory(context))
            .put("imported_models", importedModelsInventory(context, JSONObject()))
            .put("inference_runtime", inferenceRuntime?.let(::runtimeDiagnosticsJson) ?: JSONObject.NULL)
            .put("resource_admission", resourceAdmissionJson(resource, systemAvailableMemoryMb))
    }

    /**
     * Keep raw host measurements separate from adaptive admission headroom.
     * CPU comes from aggregate /proc/stat, not Friday's process accounting.
     */
    private fun runtimeDiagnosticsJson(snapshot: ModelBackendRuntimeSnapshot): JSONObject {
        val worker = snapshot.workerTelemetry
        return JSONObject()
            .put("backend_id", snapshot.backendId)
            .put("process_epoch", snapshot.processEpoch)
            .put("state", snapshot.state.name)
            .put("active_model_count", snapshot.activeModelCount)
            .put("active_generation_count", snapshot.activeGenerationCount)
            .put("active_point_embedding_count", snapshot.activePointEmbeddingCount)
            .put("captured_at_epoch_ms", snapshot.capturedAtEpochMs)
            .put("unavailable_reason", snapshot.unavailableReason ?: JSONObject.NULL)
            .put("worker_telemetry", worker?.let(::workerTelemetryJson) ?: JSONObject.NULL)
    }

    private fun workerTelemetryJson(snapshot: WorkerProcessTelemetrySnapshot): JSONObject =
        JSONObject()
            .put("model_id", snapshot.modelId)
            .put("worker_active", snapshot.workerActive)
            .put("sampled_at_elapsed_realtime_ms", snapshot.sampledAtElapsedRealtimeMs)
            .put("load_duration_ms", snapshot.loadDurationMs)
            .put("vm_rss_kb", snapshot.vmRssKb ?: JSONObject.NULL)
            .put("vm_hwm_kb", snapshot.vmHwmKb ?: JSONObject.NULL)
            .put("rss_anon_kb", snapshot.rssAnonKb ?: JSONObject.NULL)
            .put("rss_file_kb", snapshot.rssFileKb ?: JSONObject.NULL)
            .put("pss_kb", snapshot.pssKb ?: JSONObject.NULL)
            .put("minor_faults", snapshot.minorFaults ?: JSONObject.NULL)
            .put("major_faults", snapshot.majorFaults ?: JSONObject.NULL)
            .put("minor_fault_delta_last_generation", snapshot.minorFaultDeltaLastGeneration ?: JSONObject.NULL)
            .put("major_fault_delta_last_generation", snapshot.majorFaultDeltaLastGeneration ?: JSONObject.NULL)
            .put("first_token_latency_ms", snapshot.firstTokenLatencyMs ?: JSONObject.NULL)
            .put("last_generation_duration_ms", snapshot.lastGenerationDurationMs ?: JSONObject.NULL)
            .put("last_generated_tokens", snapshot.lastGeneratedTokens ?: JSONObject.NULL)
            .put("generation_count", snapshot.generationCount)
            .put("procfs_status", snapshot.procfsStatus)
            .put("measurement_scope", "isolated_native_worker_process_not_android_app_process")

    internal fun resourceAdmissionJson(
        resource: ai.friday.assistant.model.ResourceSnapshot,
        systemAvailableMemoryMb: Long?
    ): JSONObject = JSONObject()
        .put("available_memory_mb", resource.availableMemoryMb)
        .put("available_memory_mb_semantics", "effective_admission_headroom_after_nano_and_learned_reserves")
        .put("system_available_memory_mb", systemAvailableMemoryMb ?: JSONObject.NULL)
        .put("system_available_memory_mb_semantics", "android_activity_manager_avail_mem_before_friday_adaptive_reserves")
        .put("total_memory_mb", resource.totalMemoryMb)
        .put("memory_threshold_mb", resource.memoryThresholdMb)
        .put("is_low_memory", resource.isLowMemory)
        // Never serialize an admission fallback as if it were a measured CPU
        // percentage. The governor may still use its conservative internal
        // value, but diagnostics/UI receive null plus explicit provenance.
        .put("cpu_load_percent", if (resource.cpuLoadStatus == "available") {
            resource.cpuLoadPercent
        } else {
            JSONObject.NULL
        })
        .put("cpu_load_fallback_policy", when {
            resource.cpuLoadStatus == "available" -> "none"
            resource.cpuLoadStatus == "awaiting_second_sample" -> "neutral_initial_sample"
            resource.cpuLoadPercent >= 100.0 -> "conservative_high"
            else -> "unknown_admission_substitute"
        })
        .put("cpu_load_fallback_semantics", "admission_policy_only_not_measured_device_utilization")
        .put("cpu_load_scope", "whole_device_aggregate_not_friday_process_cpu")
        .put("cpu_load_semantics", "aggregate_proc_stat_busy_delta_over_total_delta")
        .put("cpu_load_status", resource.cpuLoadStatus)
        .put("cpu_load_is_measured", resource.cpuLoadStatus == "available")
        .put("thermal_level", resource.thermalLevel)
        .put("thermal_status", resource.thermalStatus)
        .put("thermal_is_measured", resource.thermalStatus == "available")
        .put("battery_percent", resource.batteryPercent)
        .put("is_charging", resource.isCharging)
        .put("recent_oom_kills_15m", resource.recentOomKills)
        .put("shizuku_memory_pressure_level", resource.shizukuMemoryPressureLevel ?: 0)
        .put("psi_available", resource.psiSomeAvg10 != null || resource.psiFullAvg10 != null)
        .put("psi_some_avg10", resource.psiSomeAvg10 ?: JSONObject.NULL)
        .put("psi_full_avg10", resource.psiFullAvg10 ?: JSONObject.NULL)

    internal fun summarizeInAppModelTiers(
        residentLoaded: Boolean,
        reasoningLoaded: Boolean,
        voiceLoaded: Boolean,
        visionLoaded: Boolean,
        residentHandleCached: Boolean = residentLoaded,
        reasoningHandleCached: Boolean = reasoningLoaded,
        voiceHandleCached: Boolean = voiceLoaded,
        visionHandleCached: Boolean = visionLoaded
    ): JSONObject = JSONObject()
        // "loaded" means the isolated backend confirms a live, usable model.
        // A cached ModelHandle can survive a failed backend load and is not proof
        // that the resident neural model can generate.
        .put("loaded_semantics", "backend_handle_loaded_and_available")
        .put("resident_loaded", residentLoaded)
        .put("reasoning_loaded", reasoningLoaded)
        .put("voice_loaded", voiceLoaded)
        .put("vision_loaded", visionLoaded)
        .put("resident_handle_cached", residentHandleCached)
        .put("reasoning_handle_cached", reasoningHandleCached)
        .put("voice_handle_cached", voiceHandleCached)
        .put("vision_handle_cached", visionHandleCached)

    internal fun modelLoadResult(
        type: ModelProviderType,
        modelId: String,
        tier: ModelTier,
        tierLoaded: Boolean
    ): JSONObject {
        val modelArtifactRequired = type != ModelProviderType.HEURISTIC && type != ModelProviderType.NONE
        val loaded = !modelArtifactRequired || tierLoaded
        return JSONObject()
            .put("provider_type", type.name)
            .put("model_id", modelId)
            .put("tier", tier.name)
            .put("model_artifact_required", modelArtifactRequired)
            .put("loaded", loaded)
            .put("error_code", if (loaded) JSONObject.NULL else "model_backend_unavailable")
    }

    private fun providerHealthJson(health: ai.friday.assistant.model.ProviderHealth): JSONObject =
        JSONObject().put("healthy", health.isHealthy)
            .put("latency_ms", health.latencyMs)
            .put("model_loaded", health.modelLoaded)
            .put("current_model", health.currentModel ?: JSONObject.NULL)
            .put("checked_at_epoch_ms", health.checkedAt)
            .put("error_present", !health.error.isNullOrBlank())

    private suspend fun setActiveProvider(args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("provider_type"))
        val type = providerType(args)
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        manager.setActiveProvider(type).getOrThrow()
        return JSONObject().put("active_provider", manager.activeProvider.value.providerType.name)
            .put("changed", true)
    }

    private suspend fun loadLocalGgufModel(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("provider_type", "model_id"))
        require(requiredBoundedString(args, "provider_type", 40) == "LOCAL_GGUF") {
            "provider_type_invalid"
        }
        val modelId = requiredBoundedString(args, "model_id", 120)
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        val catalogAsset = OfflineModelCatalog.all.firstOrNull { it.id == modelId }
        var displayName = modelId
        var architecture = "unknown"
        var bytes = 0L
        // A catalog asset's declared role is authoritative: the pinned resident
        // model must occupy the RESIDENT tier, not the on-demand reasoning slot.
        // Imported user models remain reasoning-tier by default unless a future
        // explicit bundle-role contract says otherwise.
        var requestedTier = ModelTier.ON_DEMAND_REASONING
        var servedTier = requestedTier
        val handle = try {
            if (catalogAsset != null) {
                val file = OfflineModelLibrary(context).installedFile(catalogAsset)
                displayName = catalogAsset.displayName.take(160)
                architecture = if (catalogAsset.id.contains("qwen3.5")) "qwen35" else "qwen3"
                bytes = if (file.isFile) file.length() else 0L
                val requestedRole = if (catalogAsset.resident) OrganRole.RESIDENT else OrganRole.REASONING
                requestedTier = requestedRole.tier
                servedTier = requestedTier
                val wake = manager.wake(
                    role = requestedRole,
                    task = "loadLocalCatalogModel",
                    modelId = catalogAsset.id,
                    allowTierFallback = false
                )
                servedTier = wake.servedTier
                wake.handle
            } else {
                require(runCatching { UUID.fromString(modelId) }.isSuccess) {
                    "imported_model_id_invalid"
                }
                val importer = UniversalGgufImporter(context)
                val record = importer.installed().firstOrNull { it.id == modelId }
                    ?: throw IllegalArgumentException("imported_model_not_registered")
                require(record.fileName == "$modelId.gguf") { "imported_model_record_invalid" }
                val root = File(context.filesDir, "models/imported").canonicalFile
                val file = File(root, record.fileName).canonicalFile
                require(file.parentFile?.canonicalFile == root && file.isFile && file.canRead() &&
                    file.length() == record.bytes
                ) { "imported_model_file_unavailable" }
                // Registry metadata and file size are not proof that the bytes
                // still match the imported artifact. Re-hash and re-inspect the
                // exact private-vault file immediately before activation.
                val verifiedRecord = importer.verifyRegistered(modelId, file)
                    ?: throw IllegalStateException("imported_model_integrity_verification_failed")
                displayName = verifiedRecord.displayName.take(160)
                architecture = verifiedRecord.architecture.take(80)
                bytes = verifiedRecord.bytes
                manager.loadImportedModel(
                    modelId,
                    file.absolutePath,
                    allowTierFallback = false
                )
            }
        } catch (rejected: ModelAdmissionRejectedException) {
            val reason = rejected.reason
                .replace(Regex("""(?i)/(?:data|storage)/[^\s]+"""), "<private-path>")
                .take(240)
            return JSONObject()
                .put("provider_type", "LOCAL_GGUF")
                .put("model_id", modelId)
                .put("display_name", displayName.take(160))
                .put("architecture", architecture.take(80))
                .put("bytes", bytes)
                .put("loaded", false)
                .put("requested_tier", requestedTier.name)
                .put("served_tier", JSONObject.NULL)
                .put("degraded", false)
                .put("resident_tier_loaded", manager.isTierLoaded(ModelTier.RESIDENT))
                .put("resident_tier_available", manager.isTierAvailable(ModelTier.RESIDENT))
                .put("reasoning_tier_loaded", manager.isTierLoaded(ModelTier.ON_DEMAND_REASONING))
                .put("reasoning_tier_available", manager.isTierAvailable(ModelTier.ON_DEMAND_REASONING))
                .put("unavailable_reason_code", "resource_governor_denied")
                .put("unavailable_reason", reason)
        }
        val loaded = manager.isHandleAvailable(handle)
        val unavailableReason = manager.unavailableReason(handle)
        val safeUnavailableReason = unavailableReason
            ?.replace(Regex("""(?i)/(?:data|storage)/[^\s]+"""), "<private-path>")
            ?.take(240)
        val unavailableReasonCode = when {
            unavailableReason.isNullOrBlank() -> null
            unavailableReason.contains("cpu", ignoreCase = true) -> "cpu_pressure"
            unavailableReason.contains("thermal", ignoreCase = true) -> "thermal_pressure"
            unavailableReason.contains("memory", ignoreCase = true) ||
                unavailableReason.contains("ram", ignoreCase = true) -> "memory_pressure"
            unavailableReason.contains("storage", ignoreCase = true) -> "storage_pressure"
            unavailableReason.contains("gguf", ignoreCase = true) ||
                unavailableReason.contains("sha", ignoreCase = true) -> "model_validation_failed"
            else -> "model_unavailable"
        }
        return JSONObject()
            .put("provider_type", "LOCAL_GGUF")
            .put("model_id", modelId)
            .put("display_name", displayName)
            .put("architecture", architecture)
            .put("bytes", bytes)
            .put("loaded", loaded)
            .put("requested_tier", requestedTier.name)
            .put("served_tier", servedTier.name)
            .put("degraded", servedTier != requestedTier)
            .put("resident_tier_loaded", manager.isTierLoaded(ModelTier.RESIDENT))
            .put("resident_tier_available", manager.isTierAvailable(ModelTier.RESIDENT))
            .put("reasoning_tier_loaded", manager.isTierLoaded(ModelTier.ON_DEMAND_REASONING))
            .put("reasoning_tier_available", manager.isTierAvailable(ModelTier.ON_DEMAND_REASONING))
            .put("unavailable_reason_code", unavailableReasonCode ?: JSONObject.NULL)
            .put("unavailable_reason", safeUnavailableReason ?: JSONObject.NULL)
    }

    private suspend fun loadModel(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("provider_type", "model_id"))
        if (requiredBoundedString(args, "provider_type", 40) == "LOCAL_GGUF") {
            return loadLocalGgufModel(context, args)
        }
        val type = providerType(args)
        val modelId = requiredBoundedString(args, "model_id", 240)
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        manager.loadModel(type, modelId).getOrThrow()
        val tier = when (type) {
            ModelProviderType.HEURISTIC, ModelProviderType.NONE -> ModelTier.RESIDENT
            else -> ModelTier.ON_DEMAND_REASONING
        }
        return modelLoadResult(
            type = type,
            modelId = modelId,
            tier = tier,
            tierLoaded = manager.isTierLoaded(tier)
        )
    }

    private suspend fun unloadModel(args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("provider_type"))
        val type = providerType(args)
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        manager.unloadModel(type).getOrThrow()
        return JSONObject().put("provider_type", type.name).put("unload_requested", true)
    }

    private suspend fun refreshModelHealth(context: Context, args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("self_test"))
        if (args.has("self_test")) require(args.opt("self_test") is Boolean) {
            "self_test_flag_invalid"
        }
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        manager.refreshHealth()
        val response = JSONObject().put("refresh_requested", true)
        if (args.optBoolean("self_test", false)) {
            response.put("self_test", selfTestResidentModel(context))
        }
        return response
    }

    /**
     * Verify the model Friday actually uses for offline conversation. The
     * previous self-test only targeted the optional reasoning tier, which is
     * often intentionally unloaded on phones. Preflight the pinned resident
     * GGUF first so a diagnostic request never starts generation when Nano
     * already knows the current host cannot admit its working set.
     */
    private suspend fun selfTestResidentModel(context: Context): JSONObject {
        val manager = checkNotNull(FridayEngine.modelManager) { "model_manager_unavailable" }
        val asset = OfflineModelCatalog.resident
        val library = OfflineModelLibrary.shared(context)
        val file = library.installedFile(asset)
        if (!library.isVerifiedInstalled(asset) || !file.isFile || !file.canRead()) {
            return JSONObject()
                .put("completed", false)
                .put("skipped", true)
                .put("tier", ModelTier.RESIDENT.name)
                .put("error_code", "resident_model_artifact_unavailable")
        }
        val nativeArtifact = library.verifiedNativeArtifact(asset)
            ?: return JSONObject()
                .put("completed", false)
                .put("skipped", true)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("error_code", "resident_native_artifact_unverified")
        val profile = runCatching {
            GgufInspector.inspect(file).runtimeMemoryProfile.withVerifiedNativeAsmbin(nativeArtifact)
        }.getOrElse {
            return JSONObject()
                .put("completed", false)
                .put("skipped", true)
                .put("tier", ModelTier.RESIDENT.name)
                .put("error_code", "resident_model_profile_invalid")
        }
        // Report actual backend availability before resource preflight. A
        // cached failed handle is not a loaded neural model, and a low current
        // admission budget must not hide that distinction in diagnostics.
        if (!manager.isTierAvailable(ModelTier.RESIDENT)) {
            return JSONObject()
                .put("completed", false)
                .put("skipped", true)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("resident_handle_cached", manager.isTierLoaded(ModelTier.RESIDENT))
                .put("error_code", "resident_model_not_available")
        }
        if (manager.loadedModelId(ModelTier.RESIDENT) != asset.id) {
            return JSONObject()
                .put("completed", false)
                .put("skipped", true)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("resident_handle_cached", manager.isTierLoaded(ModelTier.RESIDENT))
                .put("error_code", "resident_model_identity_mismatch")
        }
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = file.length(),
            directWeightBytes = profile.directWeightBytes,
            convertedWeightBytes = profile.convertedWeightBytes,
            auxiliaryBytes = profile.auxiliaryBytes,
            complete = profile.hasCompleteEstimate,
            fileBackedWeightBytes = profile.fileBackedWeightBytes,
            nativeArtifactProof = profile.nativeArtifactProof
        )
        val admission = FridayEngine.nanoSymbiosis?.admitLoadedModelTurn(
            workingSet,
            requestedContextTokens = 512
        )
        val preflight = modelMemoryPreflightJson(
            profile = profile,
            admission = admission,
            requestedContextTokens = 512
        )
        if (admission?.allowed != true) {
            return JSONObject()
                .put("completed", false)
                .put("skipped", true)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("error_code", "resident_model_resource_admission_blocked")
                .put("preflight", preflight)
        }
        val startedAt = System.currentTimeMillis()
        return try {
            val result = withTimeoutOrNull(60_000L) {
                manager.generateOnTier(ModelTier.RESIDENT, "Reply with exactly READY.")
            } ?: return JSONObject()
                .put("completed", false)
                .put("skipped", false)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("latency_ms", (System.currentTimeMillis() - startedAt).coerceAtLeast(0L))
                .put("error_code", "resident_model_generation_timeout")
                .put("preflight", preflight)
            val completed = result.finishReason != FinishReason.ERROR && result.content.isNotBlank()
            JSONObject()
                .put("completed", completed)
                .put("skipped", false)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("latency_ms", (System.currentTimeMillis() - startedAt).coerceAtLeast(0L))
                .put("finish_reason", result.finishReason.name)
                .put("output_matches_ready", result.content.trim().equals("READY", ignoreCase = true))
                .put("output_characters", result.content.length.coerceAtMost(4096))
                .put("error_code", if (completed) JSONObject.NULL else "resident_model_generation_failed")
                .put("preflight", preflight)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val safeFailureReason = error.message
                ?.replace(Regex("""(?i)/(?:data|storage)/[^\s]+"""), "<private-path>")
                ?.take(240) ?: "unknown"
            JSONObject()
                .put("completed", false)
                .put("skipped", false)
                .put("tier", ModelTier.RESIDENT.name)
                .put("model_id", asset.id)
                .put("latency_ms", (System.currentTimeMillis() - startedAt).coerceAtLeast(0L))
                .put("error_code", "resident_model_generation_failed")
                .put("failure_reason", safeFailureReason)
                .put("preflight", preflight)
        }
    }

    private fun providerType(args: JSONObject): ModelProviderType {
        val value = requiredBoundedString(args, "provider_type", 40)
        return runCatching { ModelProviderType.valueOf(value) }
            .getOrElse { throw IllegalArgumentException("provider_type_invalid") }
    }

    private fun runtimeStatus(args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val binder = checkNotNull(FridayEngine.runtimeBinder) { "runtime_binder_unavailable" }
        val active = binder.activeConnection.value
        return JSONObject()
            .put("scope", "provider_runtime_connections_only")
            .put("does_not_describe_in_app_inference_backend", true)
            .put("active_connection", active?.let { connection ->
                val health = when (val state = connection.health) {
                    ai.friday.assistant.runtime.RuntimeHealth.HEALTHY -> "healthy"
                    is ai.friday.assistant.runtime.RuntimeHealth.DEGRADED -> "degraded"
                    is ai.friday.assistant.runtime.RuntimeHealth.UNHEALTHY -> "unhealthy"
                    ai.friday.assistant.runtime.RuntimeHealth.UNKNOWN -> "unknown"
                }
                JSONObject()
                    .put("connection_type", connection.connectionType.name)
                    .put("endpoint", safeEndpoint(connection.endpoint))
                    .put("connected", connection.isConnected)
                    .put("health", health)
                    .put("capabilities", JSONArray(connection.capabilities.sorted()))
            } ?: JSONObject.NULL)
            .put("available_runtimes", JSONArray().apply {
                binder.availableRuntimes.value.take(MAX_RUNTIME_RESULTS).forEach { runtime ->
                    put(JSONObject()
                        .put("id", runtime.id.take(120))
                        .put("name", runtime.name.take(120))
                        .put("endpoint", safeEndpoint(runtime.endpoint))
                        .put("model", runtime.model.take(120))
                        .put("capabilities", JSONArray(runtime.capabilities.take(16).map { it.take(80) }))
                        .put("last_seen_epoch_ms", runtime.lastSeen)
                        .put("is_local", runtime.isLocal)
                        .put("provider_type", runtime.providerType.name))
                }
            })
            .put("available_runtimes_truncated", binder.availableRuntimes.value.size > MAX_RUNTIME_RESULTS)
    }

    private fun safeEndpoint(value: String): String {
        val parsed = android.net.Uri.parse(value)
        val scheme = parsed.scheme?.takeIf { it.matches(Regex("^[A-Za-z][A-Za-z0-9+.-]{0,15}$")) }
            ?: return "configured"
        val host = parsed.host?.takeIf { it.length <= 253 && it.isNotBlank() }
            ?: return "configured"
        val port = parsed.port.takeIf { it in 1..65535 }?.let { ":$it" }.orEmpty()
        // Never return user-info, paths, query strings or fragments from a configured endpoint.
        return "$scheme://$host$port"
    }

    private fun diagnosticsStatus(args: JSONObject, context: Context): JSONObject {
        requireOnlyKeys(args, emptySet())
        // Remote diagnostics must stay bounded and non-blocking. The persisted
        // failure and turn-trace stores are append-only; loadRecent() and
        // TurnTraceStore.count() scan their complete files and can hold the
        // single command executor for an unbounded period.
        val recentFailures = checkNotNull(FridayEngine.getFailureSurface()) { "failure_surface_unavailable" }
            .recentFailures.value
        val boundedFailures = recentFailures.take(MAX_FAILURE_RESULTS)
        val turnTrace = FridayEngine.turnTraceStore
        val projection = diagnosticsStatusProjection(
            recentFailureCount = boundedFailures.size,
            recentFailuresTruncated = recentFailures.size > boundedFailures.size,
            phoneActionTraceEventCount = ai.friday.assistant.diagnostics.PhoneActionDiagnostics.eventCount(),
            turnTraceEnabled = turnTrace?.enabled == true,
            crashRecordCount = ai.friday.assistant.diagnostics.CrashJournal.readAll(
                context.applicationContext as android.app.Application
            ).length()
        )
        val kernel = ai.friday.assistant.model.ShizukuMemoryTelemetry.current()
        val fridayHost = FridayEngine.nanoSymbiosis?.resourceDiagnostics()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val androidMemory = android.app.ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val processPssMb = android.os.Debug.getPss().toLong().coerceAtLeast(0L) / 1024L
        val identity = ai.friday.assistant.ScreenBridge.currentIdentity()
        val helperDiagnostics = shizukuHelperDiagnosticsProjection(identity)
        return projection
            .put("voice_turn_lifecycle", VoiceTurnLifecycleDiagnostics.snapshotJson())
            .put("update_channel", ai.friday.assistant.update.FridayUpdateStateStore(context).inspectionSnapshot())
            .put("shizuku_telemetry_available", kernel != null)
            .put("shizuku_telemetry_age_ms", kernel?.ageMs ?: JSONObject.NULL)
            .put("shizuku_available_memory_mb", kernel?.availableMemoryMb ?: JSONObject.NULL)
            .put("shizuku_total_memory_mb", kernel?.totalMemoryMb ?: JSONObject.NULL)
            .put("shizuku_cpu_load_percent", kernel?.cpuLoadPercent ?: JSONObject.NULL)
            .put("shizuku_cpu_load_status", kernel?.cpuLoadStatus ?: "unavailable")
            .put("android_available_memory_mb", androidMemory.availMem / (1024L * 1024L))
            .put("android_total_memory_mb", androidMemory.totalMem / (1024L * 1024L))
            .put("android_memory_threshold_mb", androidMemory.threshold / (1024L * 1024L))
            .put("android_low_memory", androidMemory.lowMemory)
            .put("friday_process_pss_mb", processPssMb)
            .put("friday_resource_cpu_load_percent", fridayHost?.cpuLoadPercent ?: JSONObject.NULL)
            .put("friday_resource_cpu_load_status", fridayHost?.cpuLoadStatus ?: "unavailable")
            .put("friday_resource_available_memory_mb", fridayHost?.availableMemoryMb ?: JSONObject.NULL)
            .put("friday_resource_android_available_memory_mb", fridayHost?.androidAvailableMemoryMb ?: JSONObject.NULL)
            .put("friday_resource_kernel_available_memory_mb", fridayHost?.kernelAvailableMemoryMb ?: JSONObject.NULL)
            .put("friday_resource_memory_reading_status", fridayHost?.memoryReadingStatus ?: "unavailable")
            .put("shizuku_pressure_level", kernel?.pressureLevel ?: JSONObject.NULL)
            .put("shizuku_psi_some_avg10", kernel?.psiSomeAvg10 ?: JSONObject.NULL)
            .put("shizuku_psi_full_avg10", kernel?.psiFullAvg10 ?: JSONObject.NULL)
            .put("shizuku_recent_oom_kills", kernel?.recentOomKills ?: JSONObject.NULL)
            .put("shizuku_helper_scan", helperDiagnostics.get("shizuku_helper_scan"))
            .put("shizuku_helper_process_count", helperDiagnostics.get("shizuku_helper_process_count"))
            .put("shizuku_helper_init_parented_candidate_count", helperDiagnostics.get("shizuku_helper_init_parented_candidate_count"))
            .put("shizuku_helper_init_parented_candidate_rss_mb", helperDiagnostics.get("shizuku_helper_init_parented_candidate_rss_mb"))
            .put("shizuku_helper_init_parented_candidate_pids", helperDiagnostics.get("shizuku_helper_init_parented_candidate_pids"))
            .put("shizuku_helper_termination_requested_pids", helperDiagnostics.get("shizuku_helper_termination_requested_pids"))
            .put("shizuku_helper_termination_verified_pids", helperDiagnostics.get("shizuku_helper_termination_verified_pids"))
    }

    internal fun shizukuHelperDiagnosticsProjection(identity: String?): JSONObject {
        val fields = identity.orEmpty().split(';').mapNotNull { field ->
            val separator = field.indexOf('=')
            if (separator <= 0) null else field.substring(0, separator) to field.substring(separator + 1)
        }.toMap()
        return JSONObject()
            .put("shizuku_helper_scan", fields["helper_scan"] ?: "unavailable")
            .put("shizuku_helper_process_count", fields["helper_process_count"]?.toIntOrNull() ?: JSONObject.NULL)
            .put("shizuku_helper_init_parented_candidate_count", fields["helper_init_parented_candidate_count"]?.toIntOrNull() ?: JSONObject.NULL)
            .put("shizuku_helper_init_parented_candidate_rss_mb", fields["helper_init_parented_candidate_rss_mb"]?.toLongOrNull() ?: JSONObject.NULL)
            .put("shizuku_helper_init_parented_candidate_pids", fields["helper_init_parented_candidate_pids"] ?: JSONObject.NULL)
            .put("shizuku_helper_termination_requested_pids", fields["helper_termination_requested_pids"] ?: JSONObject.NULL)
            .put("shizuku_helper_termination_verified_pids", fields["helper_termination_verified_pids"] ?: JSONObject.NULL)
    }

    internal fun diagnosticsStatusProjection(
        recentFailureCount: Int,
        recentFailuresTruncated: Boolean,
        phoneActionTraceEventCount: Int,
        turnTraceEnabled: Boolean,
        crashRecordCount: Int
    ): JSONObject = JSONObject()
        .put("recent_failure_count", recentFailureCount.coerceAtLeast(0))
        .put("recent_failures_truncated", recentFailuresTruncated)
        .put("phone_action_trace_event_count", phoneActionTraceEventCount.coerceAtLeast(0))
        .put("turn_trace_enabled", turnTraceEnabled)
        // Exact count is intentionally unavailable remotely: the backing
        // append-only file has no bounded index and must not be scanned inline.
        .put("turn_trace_record_count", JSONObject.NULL)
        .put("turn_trace_count_available", false)
        .put("crash_record_count", crashRecordCount.coerceAtLeast(0))

    private fun diagnosticsTrace(args: JSONObject, context: Context): JSONObject {
        requireOnlyKeys(args, setOf("limit", "process"))
        val limit = if (args.has("limit")) args.getInt("limit") else ai.friday.assistant.diagnostics.RuntimeTraceJournal.MAX_EXPORT_EVENTS
        val process = args.optString("process", "all")
        require(limit in 1..ai.friday.assistant.diagnostics.RuntimeTraceJournal.MAX_EXPORT_EVENTS) {
            "diagnostics_trace_limit_invalid"
        }
        require(process in setOf("all", "main", "voice", "inference", "other")) {
            "diagnostics_trace_process_invalid"
        }
        return ai.friday.assistant.diagnostics.FridayRuntimeTrace.export(
            context.applicationContext.filesDir, process, limit
        )
            .put("app_version_name", BuildConfig.VERSION_NAME)
            .put("app_version_code", BuildConfig.VERSION_CODE)
            .put("source_revision", BuildConfig.SOURCE_REVISION)
    }
    private fun diagnosticsFailures(args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("limit"))
        val limit = if (args.has("limit")) args.getInt("limit") else 20
        require(limit in 1..MAX_FAILURE_RESULTS) { "diagnostics_failure_limit_invalid" }
        // Use the FailureSurface's in-memory bounded ring. Do not scan the
        // unbounded persisted failures.jsonl file on the command executor.
        val failures = checkNotNull(FridayEngine.getFailureSurface()) { "failure_surface_unavailable" }
            .recentFailures.value.take(limit)
        return JSONObject()
            .put("count", failures.size)
            .put("events", JSONArray().apply {
                failures.forEach { event ->
                    put(diagnosticFailureEventJson(event))
                }
            })
    }

    /**
     * Remote diagnostics expose only bounded operational metadata and closed
     * classifications. Free-form FailureEvent text is intentionally local-only:
     * it may contain prompts, model output, owner data, provider payloads or paths.
     */
    internal fun diagnosticFailureEventJson(event: ai.friday.assistant.failure.FailureEvent): JSONObject =
        JSONObject()
            .put("id", event.id.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{1,80}$")) } ?: JSONObject.NULL)
            .put("timestamp_epoch_ms", event.timestamp.coerceAtLeast(0L))
            .put("source", safeDiagnosticLabel(event.source))
            .put("subsystem", safeDiagnosticLabel(event.subsystem))
            .put("operation", safeDiagnosticLabel(event.operation))
            .put("severity", event.severity.name)
            .put("category", event.category.name)
            .put("dependency", event.dependency?.takeIf { it.matches(Regex("^[A-Za-z0-9_.:-]{1,80}$")) } ?: JSONObject.NULL)
            .put("failure_cause", event.failureCause?.name ?: JSONObject.NULL)
            .put("failure_cause_classified", event.failureCause != null)
            .put("recoverability", event.recoverability.name)
            .put("attempt", event.attempt.coerceIn(1, 1_000))
            .put("recovery_action", event.recoveryAction.name)

    private fun safeDiagnosticLabel(value: String): String =
        value.replace(Regex("[^A-Za-z0-9_.:/-]"), "_").take(80)

    private fun systemGraph(args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val graph = checkNotNull(FridayEngine.systemGraph) { "system_graph_unavailable" }
        val nodes = graph.allNodes().take(MAX_SYSTEM_NODES)
        val edges = nodes.flatMap { graph.edgesFrom(it.id) }.distinct().take(MAX_SYSTEM_EDGES)
        return JSONObject()
            .put("evidence_type", "architecture_registration")
            .put("runtime_availability_verified", false)
            .put("node_count", graph.nodeCount())
            .put("edge_count", graph.edgeCount())
            .put("nodes_truncated", graph.nodeCount() > MAX_SYSTEM_NODES)
            .put("edges_truncated", graph.edgeCount() > MAX_SYSTEM_EDGES)
            .put("fixed_invariants", JSONArray(graph.fixedInvariants().map { it.id }.take(MAX_SYSTEM_NODES)))
            .put("nodes", JSONArray().apply {
                nodes.forEach { node ->
                    put(JSONObject().put("id", node.id.take(120)).put("name", node.name.take(120))
                        .put("organ_type", node.organType.name)
                        .put("qualified_class_name", node.qualifiedClassName?.take(160) ?: JSONObject.NULL)
                        .put("fixed_invariant", node.isFixedInvariant)
                        .put("registration_state", "DECLARED_IN_SYSTEM_GRAPH")
                        .put("runtime_availability", "NOT_MEASURED")
                        .put("description", node.description.take(240)))
                }
            })
            .put("edges", JSONArray().apply {
                edges.forEach { edge ->
                    put(JSONObject().put("from", edge.fromId).put("to", edge.toId).put("kind", edge.kind.name))
                }
            })
    }

    private fun listTasks(args: JSONObject): JSONObject {
        requireOnlyKeys(args, emptySet())
        val tasks = FridayEngine.taskInbox?.tasks?.value.orEmpty().takeLast(MAX_TASK_RESULTS)
        return JSONObject()
            .put("scope", "local_task_inbox_entries_only")
            .put("completion_semantics", "inbox_lifecycle_completion_not_proof_of_code_build_test_release_or_deployment")
            .put("count", tasks.size)
            .put("tasks", JSONArray().apply {
                tasks.forEach { task ->
                    put(JSONObject()
                        .put("id", task.id)
                        .put("source", task.source)
                        .put("description_available", task.description.isNotBlank())
                        .put("capability", task.capability.take(80))
                        .put("status", task.status.name)
                        .put("requires_approval", task.requiresApproval)
                        .put("created_at_epoch_ms", task.createdAt)
                        .put("started_at_epoch_ms", task.startedAt ?: JSONObject.NULL)
                        .put("completed_at_epoch_ms", task.completedAt ?: JSONObject.NULL))
                }
            })
    }

    private fun queryMemory(args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("subject", "predicate"))
        val subject = optionalBoundedString(args, "subject", 240)
        val predicate = optionalBoundedString(args, "predicate", 160)
        require(subject != null || predicate != null) { "memory_query_requires_filter" }
        val store = checkNotNull(FridayEngine.graphStore) { "memory_graph_unavailable" }
        val nodes = store.query(subject = subject, predicate = predicate).take(MAX_MEMORY_RESULTS)
        return JSONObject().put("count", nodes.size).put("truncated", nodes.size == MAX_MEMORY_RESULTS)
            .put("nodes", JSONArray().apply { nodes.forEach { put(nodeJson(it)) } })
    }

    private fun memoryHistory(args: JSONObject): JSONObject {
        requireOnlyKeys(args, setOf("subject", "predicate"))
        val subject = requiredBoundedString(args, "subject", 240)
        val predicate = requiredBoundedString(args, "predicate", 160)
        val store = checkNotNull(FridayEngine.graphStore) { "memory_graph_unavailable" }
        val nodes = store.getHistory(subject, predicate).take(MAX_MEMORY_RESULTS)
        return JSONObject().put("count", nodes.size).put("truncated", nodes.size == MAX_MEMORY_RESULTS)
            .put("nodes", JSONArray().apply { nodes.forEach { put(nodeJson(it)) } })
    }

    private fun addMemoryFact(args: JSONObject, commandId: String): JSONObject {
        requireOnlyKeys(args, setOf("subject", "predicate", "object"))
        val subject = requiredBoundedString(args, "subject", 240)
        val predicate = requiredBoundedString(args, "predicate", 160)
        val value = requiredBoundedString(args, "object", 2_000)
        val store = checkNotNull(FridayEngine.graphStore) { "memory_graph_unavailable" }
        val source = "chatgpt-engineering:$commandId"
        // If Android stops after the graph transaction commits but before the
        // response file is written, replay finds the original source marker and
        // returns the existing node instead of inserting a duplicate fact.
        val existing = store.allNodes().firstOrNull { it.source == source }
        val id = existing?.id ?: store.addFact(subject, predicate, value, source)
        return JSONObject().put("node_id", id).put("subject", subject)
            .put("predicate", predicate).put("stored", true).put("replayed", existing != null)
    }

    private fun nodeJson(node: MemoryNode): JSONObject {
        val objectValue = node.`object`
        return JSONObject()
        .put("id", node.id.take(120))
        .put("subject", node.subject.take(240))
        .put("predicate", node.predicate.take(160))
        .put("object", objectValue.take(MAX_MEMORY_OBJECT_CHARS))
        .put("object_truncated", objectValue.length > MAX_MEMORY_OBJECT_CHARS)
        .put("source", node.source.take(160))
        .put("valid_from_epoch_ms", node.validFrom)
        .put("valid_until_epoch_ms", node.validUntil ?: JSONObject.NULL)
        .put("superseded_by", node.supersededBy ?: JSONObject.NULL)
        .put("salience", node.salience.toDouble())
        .put("access_count", node.accessCount)
        .put("accessibility", node.accessibility?.toDouble() ?: JSONObject.NULL)
        .put("relevance", node.relevance?.toDouble() ?: JSONObject.NULL)
        .put("importance", node.importance?.toDouble() ?: JSONObject.NULL)
        .put("uncertainty", node.uncertainty?.toDouble() ?: JSONObject.NULL)
        .put("novelty", node.novelty?.toDouble() ?: JSONObject.NULL)
        .put("consent", node.consent?.toDouble() ?: JSONObject.NULL)
        .put("cost", node.cost?.toDouble() ?: JSONObject.NULL)
    }

    private fun requiredBoundedString(args: JSONObject, key: String, max: Int): String =
        args.optString(key, "").trim().also {
            require(it.isNotEmpty() && it.length <= max) { "command_argument_invalid" }
        }

    private fun optionalBoundedString(args: JSONObject, key: String, max: Int): String? =
        if (!args.has(key) || args.isNull(key)) null else requiredBoundedString(args, key, max)

    private fun requireOnlyKeys(args: JSONObject, allowed: Set<String>) {
        require(args.keys().asSequence().all { it in allowed }) { "command_arguments_invalid" }
    }

    private fun writeResponse(
        completed: File, commandId: String, identitySha256: String, status: String, failureCode: String?, result: JSONObject?
    ) {
        if (!commandIdPattern.matches(commandId)) return
        val payload = JSONObject().put("schema", RESPONSE_SCHEMA).put("command_id", commandId)
            .put("status", status).put("identity_sha256", identitySha256).put("completed_at_epoch_ms", System.currentTimeMillis())
        failureCode?.let { payload.put("failure_code", it) }
        result?.let { payload.put("result", it) }
        var bytes = payload.toString().toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_RESPONSE_BYTES) {
            payload.remove("result")
            payload.put("status", "failed")
            payload.put("failure_code", "response_too_large")
            bytes = payload.toString().toByteArray(Charsets.UTF_8)
            if (bytes.size > MAX_RESPONSE_BYTES) return
        }
        val destination = File(completed, "$commandId.json")
        if (destination.canonicalFile.parentFile != completed.canonicalFile) return
        val atomic = AtomicFile(destination)
        val output = atomic.startWrite()
        try { output.write(bytes); atomic.finishWrite(output) }
        catch (failure: Throwable) { atomic.failWrite(output); throw failure }
    }

    private fun readEngineeringCommandState(context: Context, commandId: String): JSONObject? {
        val root = engineeringStorageRoot(context)
        ensureDirectory(root)
        return FridayEngineeringEventLedger(File(root, "engineering-ledger.jsonl"))
            .commandState(commandId)
    }

    private fun appendEngineeringEvent(
        context: Context,
        eventType: String,
        commandId: String,
        operation: String,
        status: String,
        failureCode: String?,
        sourceRevision: String,
        manifestHash: String
    ) {
        val root = engineeringStorageRoot(context)
        ensureDirectory(root)
        FridayEngineeringEventLedger(File(root, "engineering-ledger.jsonl")).append(
            eventType = eventType,
            commandId = commandId,
            operation = operation,
            status = status,
            failureCode = failureCode,
            sourceRevision = sourceRevision,
            manifestHash = manifestHash
        )
    }

    internal fun commandIdentityPayload(
        operation: String,
        arguments: JSONObject,
        manifestHash: String,
        sourceRevision: String,
        idempotencyKey: String,
        actor: String? = null
    ): String {
        val actorField = actor?.takeIf { it != "CHATGPT" }?.let { "\"actor\":" + JSONObject.quote(it) + "," } ?: ""
        return """{"operation":${JSONObject.quote(operation)},${actorField}"arguments":${canonicalJson(arguments)},"manifest_hash":${JSONObject.quote(manifestHash)},"source_revision":${JSONObject.quote(sourceRevision.lowercase())},"idempotency_key":${JSONObject.quote(idempotencyKey)}}"""
    }

    internal fun commandIdentitySha256(
        operation: String,
        arguments: JSONObject,
        manifestHash: String,
        sourceRevision: String,
        idempotencyKey: String,
        actor: String? = null
    ): String = sha256Hex(
        commandIdentityPayload(operation, arguments, manifestHash, sourceRevision, idempotencyKey, actor)
            .toByteArray(Charsets.UTF_8)
    )

    internal fun canonicalJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(
            prefix = "{", postfix = "}", separator = ","
        ) { key ->
            require(key.all { it.code <= 0x7f }) { "command_object_keys_must_be_ascii" }
            "${quoteGoJsonString(key)}:${canonicalJson(value.get(key))}"
        }
        is JSONArray -> (0 until value.length()).joinToString(
            prefix = "[", postfix = "]", separator = ","
        ) { index -> canonicalJson(value.get(index)) }
        is String -> quoteGoJsonString(value)
        is Boolean -> value.toString()
        is Number -> {
            val number = value.toString()
            require(number.matches(Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))) {
                "command_argument_number_invalid"
            }
            val integer = java.math.BigDecimal(number).stripTrailingZeros()
            require(integer.scale() <= 0 && integer.abs() <= java.math.BigDecimal("9007199254740991")) {
                "command_argument_number_invalid"
            }
            if (integer.compareTo(java.math.BigDecimal.ZERO) == 0) "0" else integer.toPlainString()
        }
        else -> throw IllegalArgumentException("command_argument_type_invalid")
    }

    // Mirrors Go encoding/json with SetEscapeHTML(false).
    private fun quoteGoJsonString(value: String): String = buildString {
        append('"')
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> when {
                    ch.code < 0x20 || ch == '\u2028' || ch == '\u2029' -> append("\\u%04x".format(ch.code))
                    ch.isHighSurrogate() -> {
                        require(index + 1 < value.length && value[index + 1].isLowSurrogate()) { "command_string_unicode_invalid" }
                        append(ch); index++; append(value[index])
                    }
                    ch.isLowSurrogate() -> throw IllegalArgumentException("command_string_unicode_invalid")
                    else -> append(ch)
                }
            }
            index++
        }
        append('"')
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun classifyFailure(failure: Throwable): String {
        val message = failure.message.orEmpty()
        return when {
            message.matches(Regex("^[a-z0-9_]{1,80}$")) -> message
            failure is IllegalArgumentException -> "command_rejected"
            else -> "command_failed"
        }
    }

    internal fun isEligiblePendingEntry(fileName: String, isPrivateRegularFile: Boolean): Boolean =
        fileName.endsWith(".json") &&
            commandIdPattern.matches(fileName.removeSuffix(".json")) &&
            isPrivateRegularFile

    private fun quarantinePendingEntry(file: File, pending: File, quarantine: File) {
        require(file.absoluteFile.parentFile == pending.absoluteFile) { "engineering_queue_entry_path_invalid" }
        require(quarantine.canonicalFile == quarantine.absoluteFile) { "engineering_queue_quarantine_path_invalid" }
        val destination = File(quarantine, "invalid-${UUID.randomUUID()}.quarantine.json")
        runCatching { movePendingEntryToQuarantine(file, destination) }.getOrElse {
            throw IllegalStateException("engineering_queue_quarantine_failed", it)
        }
    }

    /**
     * Atomic rename is preferred, but some Android filesystems/providers do not
     * support ATOMIC_MOVE. Fall back to a same-volume move rather than silently
     * leaving poisoned entries in the active inbox forever.
     */
    internal fun movePendingEntryToQuarantine(
        source: File,
        destination: File,
        atomicMove: (Path, Path) -> Unit = { from, to ->
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE)
        },
        fallbackMove: (Path, Path) -> Unit = { from, to ->
            Files.move(from, to)
        }
    ) {
        try {
            atomicMove(source.toPath(), destination.toPath())
        } catch (_: AtomicMoveNotSupportedException) {
            fallbackMove(source.toPath(), destination.toPath())
        } catch (_: UnsupportedOperationException) {
            fallbackMove(source.toPath(), destination.toPath())
        }
    }

    private fun isPrivateRegularFile(file: File, parent: File, maxBytes: Long): Boolean = runCatching {
        val canonical = file.canonicalFile
        canonical.parentFile == parent.canonicalFile && file.absoluteFile == canonical &&
            file.isFile && !java.nio.file.Files.isSymbolicLink(file.toPath()) &&
            file.length() in 1..maxBytes
    }.getOrDefault(false)

    private fun ensureDirectory(directory: File) {
        require(directory.mkdirs() || directory.isDirectory)
        require(directory.canonicalFile == directory.absoluteFile)
    }

    private const val STORAGE_DIRECTORY = "friday-live-control"
    private const val SCHEMA = "friday-engineering-command-v2"
    private const val RESPONSE_SCHEMA = "friday-engineering-command-result-v1"
    private const val CAPABILITY_MANIFEST_HASH = "8bb997a28b818558eba5a9dda2c47c04452a731a29092443914b28048ad27725"
    private const val LEGACY_CAPABILITY_MANIFEST_HASH = "c3932dd281c52cf1fd39d18dfb5f54fc486adada830c56f3a4d8ecbb310504f5"
    private const val ENGINEERING_MANIFEST_V3_HASH = "391a33664e45e65ba6112412c8df60a2ccd513ce72c51b03ab0d87b2aee9322d"
    internal const val CLAUDE_COMPANION_MANIFEST_V4_HASH = "938f2651a48bd70032783108f31581aac83b62e732a87a138766d47143906c57"
    internal const val CLAUDE_COMPANION_MANIFEST_V4_LEGACY_HASH = "663441ad0c7635523dadcc41ec64404e8ee0c9fc3e73c3ea21f19e5c3ecef1c0"
    internal const val CLAUDE_COMPANION_MANIFEST_V5_HASH = "99e95374fb50e5721a3a25b1abef0d42ac319bb000720e4abc8f30abcb814d26"
    internal const val CLAUDE_COMPANION_MANIFEST_V5_LEGACY_HASH = "4c7bd8de653abb1f0cd41cb6c0cb8b154b69caed4330db926fc79da43c06cce0"
    internal const val CLAUDE_COMPANION_MANIFEST_V6_HASH = "5d24f0097ae34cf8ac68e9d9ae5cf4d6feb55bf0e8694a343accd3235c1abe25"
    private const val MAX_COMMANDS_PER_CYCLE = 8
    private const val MAX_REQUEST_BYTES = 48 * 1024L
    private const val MAX_RESPONSE_BYTES = 64 * 1024
    private const val MAX_MEMORY_RESULTS = 20
    private const val MAX_MEMORY_OBJECT_CHARS = 1_200
    private const val MAX_TASK_RESULTS = 20
    private const val MAX_RUNTIME_RESULTS = 20
    private const val MAX_FAILURE_RESULTS = 50
    private const val MAX_INVENTORY_RESPONSE_BYTES = 48L * 1024L
    private const val MAX_IMPORTED_MODEL_RESULTS = 16
    private const val MAX_SYSTEM_NODES = 50
    private const val MAX_SYSTEM_EDGES = 150
    private const val MAX_COMMAND_TTL_MS = 2 * 60 * 1000L
    private const val MAX_CLOCK_SKEW_MS = 30_000L
    internal fun isCurrentManifestHash(value: String): Boolean =
        value.matches(Regex("^[0-9a-f]{64}$")) &&
            (java.security.MessageDigest.isEqual(
                value.toByteArray(Charsets.US_ASCII),
                CAPABILITY_MANIFEST_HASH.toByteArray(Charsets.US_ASCII)
            ) || java.security.MessageDigest.isEqual(
                value.toByteArray(Charsets.US_ASCII),
                LEGACY_CAPABILITY_MANIFEST_HASH.toByteArray(Charsets.US_ASCII)
            ))

    /**
     * Manifest v3 is deliberately scoped to the two command variants introduced
     * by that contract. Older commands continue to use the v2/legacy hashes.
     */
    internal fun isManifestHashAllowedForCommand(
        value: String,
        operation: String,
        args: JSONObject
    ): Boolean {
        if (value == CLAUDE_COMPANION_MANIFEST_V6_HASH) {
            return operation in CLAUDE_MCP_MANIFEST_V6_OPERATIONS
        }
        if (value == CLAUDE_COMPANION_MANIFEST_V5_HASH ||
            value == CLAUDE_COMPANION_MANIFEST_V5_LEGACY_HASH) {
            return operation in CLAUDE_MCP_MANIFEST_V5_OPERATIONS
        }
        if (value == CLAUDE_COMPANION_MANIFEST_V4_HASH) {
            return operation in setOf(
                "claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
                "claude.obsidian.read", "claude.obsidian.create", "claude.obsidian.update",
                "claude.skills.list", "claude.skills.read", "claude.skills.import",
                "claude.skills.bundle.import", "claude.skills.bundle.list_files",
                "claude.skills.bundle.read_file", "claude.skills.bundle.export",
                "claude.business.snapshot", "claude.business.lead.create", "claude.business.site.create",
                "claude.business.message.create_draft", "claude.business.followup.schedule",
                "claude.business.payment.record_pending", "claude.business.site_content.create_draft"
            )
        }
        if (value == CLAUDE_COMPANION_MANIFEST_V4_LEGACY_HASH) {
            return operation in setOf(
                "claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
                "claude.obsidian.read", "claude.obsidian.create", "claude.obsidian.update",
                "claude.skills.list", "claude.skills.read", "claude.skills.import",
                "claude.skills.bundle.import", "claude.skills.bundle.list_files",
                "claude.skills.bundle.read_file", "claude.skills.bundle.export"
            )
        }
        if (value == ENGINEERING_MANIFEST_V3_HASH) {
            return when (operation) {
                "models.load_model" -> args.optString("provider_type") == "LOCAL_GGUF"
                "models.refresh_health" -> args.optBoolean("self_test", false)
                else -> false
            }
        }
        return isCurrentManifestHash(value)
    }

    private val EXPECTED_REQUEST_KEYS = setOf(
        "schema", "command_id", "operation", "arguments", "manifest_hash", "source_revision",
        "idempotency_key", "identity_sha256", "created_at_epoch_ms", "expires_at_epoch_ms"
    )
    private val EXPECTED_REQUEST_KEYS_WITH_ACTOR = EXPECTED_REQUEST_KEYS + "actor"

    private val CLAUDE_FRIDAY_OPERATION_MAP = mapOf(
        "claude.friday.tasks.list" to "tasks.list",
        "claude.friday.models.status" to "models.status",
        "claude.friday.models.set_active_provider" to "models.set_active_provider",
        "claude.friday.models.load_model" to "models.load_model",
        "claude.friday.models.unload_model" to "models.unload_model",
        "claude.friday.models.refresh_health" to "models.refresh_health",
        "claude.friday.runtime.status" to "runtime.status",
        "claude.friday.diagnostics.status" to "diagnostics.status",
        "claude.friday.diagnostics.failures" to "diagnostics.failures",
        "claude.friday.diagnostics.process_exits" to "diagnostics.process_exits",
        "claude.friday.events.observe" to "events.observe",
        "claude.friday.memory.query" to "memory.query",
        "claude.friday.memory.history" to "memory.history",
        "claude.friday.memory.add_fact" to "memory.add_fact",
        "claude.friday.ui.snapshot" to "ui.snapshot",
        "claude.friday.ui.act" to "ui.act",
        "claude.friday.device.packages.scan" to "device.packages.scan",
        "claude.friday.device.packages.page" to "device.packages.page",
        "claude.friday.system.graph" to "system.graph",
        "claude.friday.objectives.status" to "objectives.status",
        "claude.friday.builder.status" to "builder.status",
        "claude.friday.builder.kick" to "builder.kick",
        "claude.friday.runtime.refresh_inventory" to "runtime.refresh_inventory"
    )

    private val CLAUDE_MCP_MANIFEST_V5_OPERATIONS = setOf(
        "claude.obsidian.status", "claude.obsidian.list", "claude.obsidian.search",
        "claude.obsidian.read", "claude.obsidian.create", "claude.obsidian.update",
        "claude.skills.list", "claude.skills.read", "claude.skills.import",
        "claude.skills.bundle.import", "claude.skills.bundle.list_files",
        "claude.skills.bundle.read_file", "claude.skills.bundle.export",
        "claude.business.snapshot", "claude.business.lead.create", "claude.business.site.create",
        "claude.business.message.create_draft", "claude.business.followup.schedule",
        "claude.business.payment.record_pending", "claude.business.site_content.create_draft",
        "claude.business.site_file.write", "claude.business.site_file.list",
        "claude.business.site_file.read", "claude.business.site_file.attach_inbox_media",
        "claude.business.site_file.delete", "claude.business.site.preview", "claude.business.site.export",
        "claude.friday.tasks.list", "claude.friday.models.status",
        "claude.friday.models.set_active_provider", "claude.friday.models.load_model",
        "claude.friday.models.unload_model", "claude.friday.models.refresh_health",
        "claude.friday.runtime.status", "claude.friday.diagnostics.status",
        "claude.friday.diagnostics.failures", 
        "claude.friday.diagnostics.process_exits", "claude.friday.events.observe",
        "claude.friday.memory.query", "claude.friday.memory.history",
        "claude.friday.memory.add_fact", "claude.friday.ui.snapshot", "claude.friday.ui.act",
        "claude.friday.device.packages.scan", "claude.friday.device.packages.page",
        "claude.friday.system.graph", "claude.friday.objectives.status",
        "claude.friday.builder.status", "claude.friday.builder.kick",
        "claude.friday.runtime.refresh_inventory",
        "claude.github.status", "claude.github.tree", "claude.github.read_file",
        "claude.github.read_commit", "claude.github.inventory", "claude.github.api",
        "claude.github.issues.list", "claude.github.issues.read",
        "claude.github.pulls.list", "claude.github.pulls.read", "claude.github.actions.runs",
        "claude.github.actions.jobs", "claude.github.actions.logs",
        "claude.github.actions.rerun", "claude.github.actions.dispatch_build",
        "claude.github.branches.create", "claude.github.branches.delete",
        "claude.github.issues.create", "claude.github.issues.comment",
        "claude.github.pulls.create", "claude.github.pulls.comment",
        "claude.github.pulls.close", "claude.github.pulls.merge.request",
        "claude.github.candidate.copy_file", "claude.github.candidate.save_url",
        "claude.github.share.list", "claude.github.share.commit",
        "claude.github.candidate.create"
    )
    private val CLAUDE_MCP_MANIFEST_V6_OPERATIONS =
        CLAUDE_MCP_MANIFEST_V5_OPERATIONS + "claude.business.site.create_draft"
}
