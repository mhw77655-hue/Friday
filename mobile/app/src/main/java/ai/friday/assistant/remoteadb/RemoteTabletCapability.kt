package ai.friday.assistant.remoteadb

import ai.friday.assistant.cognitive.capability.Availability
import ai.friday.assistant.cognitive.capability.Capability
import ai.friday.assistant.cognitive.capability.CapabilityDescriptor
import ai.friday.assistant.cognitive.capability.CapabilityResourceProfile
import ai.friday.assistant.cognitive.capability.RiskLevel
import ai.friday.assistant.cognitive.execution.ActionFailure
import ai.friday.assistant.cognitive.execution.ActionRequest
import ai.friday.assistant.cognitive.execution.ExecutionResult
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Narrow seam over the already-paired phone-owned ADB runtime.
 *
 * This does not own pairing, transport, policy or execution. It exposes the same
 * typed executor to Friday's normal CapabilityFabric while retaining the
 * existing owner-approved app scopes and per-step postcondition checks.
 */
internal interface RemoteTabletBackend {
    fun status(): RemoteAdbConnectionStatus
    fun approvedPackages(): Set<String>
    suspend fun listInstalledPackages(): List<String>
    suspend fun executeBatch(steps: List<RemoteAdbStep>): RemoteAdbBatchResult
    /** Must return a fresh snapshot and fail if the foreground package is not owner-approved. */
    suspend fun observeCurrentUi(): RemoteAdbUiSnapshot
}

internal class RemoteTabletCapability(
    private val backendProvider: () -> RemoteTabletBackend
) : Capability {
    override val descriptor = CapabilityDescriptor(
        id = "android.remote_tablet",
        name = "Remote tablet control",
        description = "Inspect and control an owner-paired Android tablet using bounded typed actions.",
        category = "device.remote",
        riskLevel = RiskLevel.HIGH,
        resourceProfile = CapabilityResourceProfile(
            cpuCost = 0.12,
            memoryCostMb = 24,
            latencyClass = Availability.HIGH_LATENCY,
            optional = true
        ),
        supportedOperations = OPERATIONS,
        requiredPermissions = emptySet()
    )

    override suspend fun invoke(request: ActionRequest): ExecutionResult {
        val started = System.nanoTime()
        val backend = backendProvider()
        return try {
            when (request.action) {
                OP_STATUS -> status(backend, started)
                OP_PACKAGES -> packages(backend, started)
                OP_BATCH -> batch(backend, request, started)
                else -> ExecutionResult.fail(
                    ActionFailure.Error(
                        code = "REMOTE_TABLET_OPERATION_UNSUPPORTED",
                        message = "The requested tablet operation is not supported.",
                        recoverable = false
                    )
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            failed(
                code = "REMOTE_TABLET_EXECUTION_FAILED",
                message = "The tablet operation failed. Check pairing and the approved foreground app.",
                started = started,
                evidence = mapOf("exception_class" to failure.javaClass.simpleName.take(96))
            )
        }
    }

    override suspend fun verifyPostcondition(
        request: ActionRequest,
        result: ExecutionResult
    ): Boolean {
        if (!result.success) return false
        val backend = backendProvider()
        return try {
            when (request.action) {
                OP_STATUS -> {
                    val current = backend.status()
                    current.connected.toString() == result.output["connected"] &&
                        current.hostIdentityPaired.toString() == result.output["host_identity_paired"] &&
                        current.deviceId == result.output["device_id"] &&
                        current.screenWidth.toString() == result.output["screen_width"] &&
                        current.screenHeight.toString() == result.output["screen_height"]
                }
                OP_PACKAGES -> {
                    val current = backend.status()
                    if (!current.connected || !current.hostIdentityPaired) return false
                    digestPackages(backend.listInstalledPackages()) == result.evidence["packages_sha256"]
                }
                OP_BATCH -> {
                    if (result.output["status"] != "completed") return false
                    val expectedTree = result.output["last_tree_sha256"] ?: return false
                    val expectedPackage = result.output["last_package_name"] ?: return false
                    val current = backend.observeCurrentUi()
                    current.treeSha256 == expectedTree &&
                        current.packageName == expectedPackage &&
                        RemoteAdbAppScopePolicy.isAllowed(current.packageName, backend.approvedPackages())
                }
                else -> false
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private fun status(backend: RemoteTabletBackend, started: Long): ExecutionResult {
        val current = backend.status()
        val output = mapOf(
            "connected" to current.connected.toString(),
            "host_identity_paired" to current.hostIdentityPaired.toString(),
            "device_id" to current.deviceId,
            "screen_width" to current.screenWidth.toString(),
            "screen_height" to current.screenHeight.toString()
        )
        return ExecutionResult.ok(
            output = output,
            evidence = mapOf("status_source" to "phone_owned_remote_adb_runtime"),
            durationMs = elapsedMs(started)
        )
    }

    private suspend fun packages(
        backend: RemoteTabletBackend,
        started: Long
    ): ExecutionResult {
        val current = backend.status()
        if (!current.connected || !current.hostIdentityPaired) {
            return failed(
                code = "REMOTE_TABLET_NOT_CONNECTED",
                message = "Pair the tablet and reconnect before listing its applications.",
                started = started,
                evidence = mapOf("connected" to current.connected.toString())
            )
        }
        val packages = backend.listInstalledPackages().distinct().sorted()
        if (packages.size > MAX_PACKAGES) {
            return failed(
                code = "REMOTE_TABLET_PACKAGE_LIMIT",
                message = "The tablet package inventory exceeded the safe response limit.",
                started = started
            )
        }
        return ExecutionResult.ok(
            output = mapOf(
                "device_id" to current.deviceId,
                "package_count" to packages.size.toString(),
                "packages_json" to JSONArray(packages).toString()
            ),
            evidence = mapOf("packages_sha256" to digestPackages(packages)),
            durationMs = elapsedMs(started)
        )
    }

    private suspend fun batch(
        backend: RemoteTabletBackend,
        request: ActionRequest,
        started: Long
    ): ExecutionResult {
        val current = backend.status()
        if (!current.connected || !current.hostIdentityPaired) {
            return failed(
                code = "REMOTE_TABLET_NOT_CONNECTED",
                message = "Pair the tablet and reconnect before executing actions.",
                started = started,
                evidence = mapOf("connected" to current.connected.toString())
            )
        }
        val rawSteps = request.context["arg:steps"]
            ?: return failed(
                code = "REMOTE_TABLET_STEPS_REQUIRED",
                message = "A bounded typed tablet step list is required.",
                started = started
            )
        if (rawSteps.length > MAX_BATCH_JSON_CHARS) {
            return failed(
                code = "REMOTE_TABLET_BATCH_TOO_LARGE",
                message = "The tablet action request exceeded the safe input limit.",
                started = started
            )
        }
        val steps = parseSteps(rawSteps) ?: return failed(
            code = "REMOTE_TABLET_STEPS_INVALID",
            message = "The tablet action list is malformed, unsupported or exceeds its step limit.",
            started = started
        )
        if (steps.any { it == RemoteAdbStep.Screenshot }) {
            return failed(
                code = "REMOTE_TABLET_SCREENSHOT_NOT_AVAILABLE",
                message = "Use a bounded UI snapshot; screenshot image transfer is not enabled in the local capability.",
                started = started
            )
        }

        val batch = backend.executeBatch(steps)
        val receiptsJson = compactReceipts(batch)
        if (batch.status != "completed" || batch.completedSteps != steps.size) {
            return ExecutionResult(
                success = false,
                output = mapOf(
                    "status" to batch.status,
                    "completed_steps" to batch.completedSteps.toString(),
                    "receipts_json" to receiptsJson
                ),
                evidence = mapOf(
                    "failed_step_index" to (batch.failedStepIndex?.toString() ?: ""),
                    "batch_step_count" to steps.size.toString()
                ),
                failure = ActionFailure.Error(
                    code = "REMOTE_TABLET_BATCH_FAILED",
                    message = "The tablet action batch did not complete. Review the bounded receipts before retrying.",
                    recoverable = false
                ),
                durationMs = elapsedMs(started)
            )
        }
        val last = batch.receipts.lastOrNull()
            ?: return failed(
                code = "REMOTE_TABLET_RECEIPT_MISSING",
                message = "The tablet executor returned no verifiable action receipt.",
                started = started
            )
        val treeSha = last.treeSha256 ?: return failed(
            code = "REMOTE_TABLET_POSTCONDITION_MISSING",
            message = "The tablet executor did not return a final UI-tree receipt.",
            started = started
        )
        val packageName = last.packageName ?: return failed(
            code = "REMOTE_TABLET_PACKAGE_RECEIPT_MISSING",
            message = "The tablet executor did not identify the final foreground application.",
            started = started
        )
        return ExecutionResult.ok(
            output = mapOf(
                "status" to "completed",
                "completed_steps" to batch.completedSteps.toString(),
                "receipts_json" to receiptsJson,
                "last_tree_sha256" to treeSha,
                "last_package_name" to packageName
            ),
            evidence = mapOf(
                "batch_step_count" to steps.size.toString(),
                "final_tree_sha256" to treeSha,
                "final_package_name" to packageName
            ),
            durationMs = elapsedMs(started)
        )
    }

    private fun parseSteps(raw: String): List<RemoteAdbStep>? = runCatching {
        val array = JSONArray(raw)
        require(array.length() in 1..RemoteAdbBatchExecutor.MAX_STEPS)
        (0 until array.length()).map { index ->
            RemoteAdbClaudeOperations.parseStep(array.getJSONObject(index))
        }
    }.getOrNull()

    private fun compactReceipts(batch: RemoteAdbBatchResult): String =
        JSONArray().apply {
            batch.receipts.forEach { receipt ->
                val item = JSONObject()
                    .put("index", receipt.index)
                    .put("action", receipt.action)
                    .put("status", receipt.status)
                    .put("package_name", receipt.packageName ?: JSONObject.NULL)
                    .put("tree_sha256", receipt.treeSha256 ?: JSONObject.NULL)
                    .put("failure_code", receipt.failureCode ?: JSONObject.NULL)
                    .put("elapsed_ms", receipt.elapsedMs)
                receipt.uiTree?.let { nodes ->
                    val projected = RemoteAdbUiProjection.project(
                        RemoteAdbUiSnapshot(
                            packageName = receipt.packageName.orEmpty(),
                            treeSha256 = receipt.treeSha256.orEmpty(),
                            visibleText = emptySet(),
                            nodes = nodes
                        )
                    )
                    item.put("ui_tree_mode", projected.mode)
                        .put("ui_node_count", projected.sourceNodeCount)
                        .put("ui_omitted_control_count", projected.omittedControlCount)
                        .put(
                            "ui_controls",
                            JSONArray().apply {
                                projected.controls.forEach { control ->
                                    put(
                                        JSONObject()
                                            .put("index", control.index)
                                            .put("label", control.label ?: JSONObject.NULL)
                                            .put("resource_id", control.resourceId ?: JSONObject.NULL)
                                            .put("class", control.className)
                                            .put("bounds", JSONArray(control.bounds))
                                            .put("clickable", control.clickable)
                                            .put("editable", control.editable)
                                            .put("scrollable", control.scrollable)
                                            .put("enabled", control.enabled)
                                            .put("focused", control.focused)
                                    )
                                }
                            }
                        )
                }
                put(item)
            }
        }.toString()

    private fun failed(
        code: String,
        message: String,
        started: Long,
        evidence: Map<String, String> = emptyMap()
    ) = ExecutionResult(
        success = false,
        output = emptyMap(),
        evidence = evidence,
        failure = ActionFailure.Error(code = code, message = message, recoverable = false),
        durationMs = elapsedMs(started)
    )

    private fun elapsedMs(started: Long): Long =
        ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0L)

    private fun digestPackages(packages: List<String>): String {
        val bytes = packages.distinct().sorted().joinToString("\n").toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val OP_STATUS = "remote_tablet.status"
        const val OP_PACKAGES = "remote_tablet.packages"
        const val OP_BATCH = "remote_tablet.batch"
        const val MAX_BATCH_JSON_CHARS = 32_000
        const val MAX_PACKAGES = 2_000
        val OPERATIONS = setOf(OP_STATUS, OP_PACKAGES, OP_BATCH)
    }
}
