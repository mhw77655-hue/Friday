package ai.friday.assistant.diagnostics

import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.tunnel.FridayEngineeringCommandBridge
import ai.friday.assistant.tunnel.FridayTunnelRuntime

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Owner-consented, outbound-only WebSocket relay. The phone sends only the
 * FridayInspectionSnapshot allowlist and accepts only snapshot requests.
 */
class FridayInspectionRelayClient(context: Context) {
    private val app = context.applicationContext
    private val store = FridayInspectionRelayStore(app)
    private val keys = FridayInspectionDeviceKeyStore()
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var connectionJob: Job? = null
    @Volatile private var sessionRenewalJob: Job? = null
    @Volatile private var socket: WebSocket? = null
    @Volatile private var directTunnelAuthorized = false

    suspend fun enroll(serverUrlInput: String, pairingCode: String) = withContext(Dispatchers.IO) {
        val serverUrl = validateServerUrl(serverUrlInput)
        require(pairingCode.isNotBlank() && pairingCode.length <= 128) {
            "Enter the one-time pairing code from the Friday inspection server."
        }
        val deviceId = store.deviceId()
        val body = JSONObject()
            .put("pairingCode", pairingCode.trim())
            .put("deviceId", deviceId)
            .put("publicKeyDerBase64", keys.publicKeyDerBase64())
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(serverUrl + "/device/enroll")
            .post(body)
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    when (response.code) {
                        403 -> "Pairing code is invalid, expired or already used."
                        409 -> "This phone is already paired. Revoke the old session before pairing again."
                        else -> "Friday inspection pairing failed (HTTP " + response.code + ")."
                    }
                )
            }
            val result = JSONObject(response.body?.string().orEmpty())
            require(result.optBoolean("enrolled")) { "Inspection server did not confirm pairing." }
        }
        store.saveEnrollment(serverUrl)
    }

    fun enable() {
        store.setEnabled(true)
        start()
    }

    /** Pause external sharing without deleting the pairing identity. */
    fun disable() {
        store.setEnabled(false)
        stop()
    }

    /**
     * Starts the Live Control channel under the owner's already-enabled
     * direct Friday tunnel authorization. No second pairing or consent toggle
     * is needed, but the device must already be enrolled.
     */
    fun startFromExistingTunnelAuthorization() {
        if (!store.isEnrolled() || !FridayTunnelRuntime.isEnabled(app)) return
        if (store.isEnabled() && store.renewSession()) {
            start()
            return
        }
        directTunnelAuthorized = true
        if (connectionJob?.isActive == true) return
        connectionJob = scope.launch {
            var retryDelayMs = 1_000L
            while (isActive && directTunnelAuthorized && store.isEnrolled() &&
                FridayTunnelRuntime.isEnabled(app)) {
                runCatching { connectUntilClosed() }
                socket = null
                if (isActive && directTunnelAuthorized && store.isEnrolled() &&
                    FridayTunnelRuntime.isEnabled(app)) {
                    store.setStatus("Waiting to reconnect")
                    delay(retryDelayMs)
                    retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                }
            }
        }
    }

    fun stopFromExistingTunnelAuthorization() {
        directTunnelAuthorized = false
        if (store.isEnabled() && store.renewSession()) {
            socket?.close(1000, "direct tunnel authorization stopped; inspection consent remains")
            socket = null
            connectionJob?.cancel()
            connectionJob = null
            start()
        } else {
            stop()
        }
    }

    fun start() {
        if (!store.isEnabled() || !store.isEnrolled()) return

        // Re-establish the short lease only if the prior owner opt-in has not
        // expired. A process restart after expiry still requires a fresh toggle.
        if (sessionRenewalJob?.isActive != true) {
            if (!store.renewSession()) return
            sessionRenewalJob = scope.launch {
                while (isActive && store.isEnabled() && store.isEnrolled()) {
                    delay(SESSION_RENEWAL_INTERVAL_MS)
                    if (!store.renewSession()) {
                        socket?.close(1000, "inspection consent lease expired")
                        socket = null
                        connectionJob?.cancel()
                        return@launch
                    }
                }
            }
        }

        if (connectionJob?.isActive == true) return
        connectionJob = scope.launch {
            var retryDelayMs = 1_000L
            while (isActive && store.isEnabled() && store.isEnrolled()) {
                runCatching { connectUntilClosed() }
                socket = null
                if (isActive && store.isEnabled() && store.isEnrolled()) {
                    store.setStatus("Waiting to reconnect")
                    delay(retryDelayMs)
                    retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                }
            }
        }
    }

    private suspend fun connectUntilClosed() {
        val serverUrl = store.serverUrl() ?: return
        val uri = URI(serverUrl)
        val websocketUrl = "wss://" + uri.host +
            (if (uri.port > 0) ":" + uri.port else "") + "/device"
        val finished = CompletableDeferred<Unit>()
        val request = Request.Builder().url(websocketUrl).build()
        val opened = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                socket = webSocket
                store.setStatus("Connected; authenticating device identity")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val message = JSONObject(text)
                    when (message.optString("type")) {
                        "challenge" -> {
                            val nonce = message.getString("nonce")
                            val timestamp = System.currentTimeMillis()
                            val signed = "friday-inspection-v1\n" + nonce + "\n" +
                                store.deviceId() + "\n" + timestamp
                            webSocket.send(
                                JSONObject()
                                    .put("type", "authenticate")
                                    .put("deviceId", store.deviceId())
                                    .put("timestamp", timestamp)
                                    .put("signature", keys.sign(signed))
                                    .toString()
                            )
                        }
                        "authenticated" -> {
                            store.setStatus("Live inspection connected; publishing source capability manifest")
                            runCatching {
                                val manifestText = app.assets.open("capability_manifest.json")
                                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                                require(manifestText.toByteArray(Charsets.UTF_8).size <= 12 * 1024) {
                                    "Packaged capability manifest exceeds the relay limit."
                                }
                                webSocket.send(
                                    JSONObject()
                                        .put("type", "capability_manifest")
                                        .put("source_revision", BuildConfig.SOURCE_REVISION.lowercase())
                                        .put("manifest", JSONObject(manifestText))
                                        .toString()
                                )
                            }.onFailure {
                                store.setStatus("Connected; source capability manifest unavailable")
                            }
                        }
                        "capability_manifest_ack" ->
                            store.setStatus("Live inspection connected; source capability manifest shared")
                        "capability_manifest_rejected" ->
                            store.setStatus("Connected; server rejected the source capability manifest")
                        "engineering_command" -> {
                            val requestId = message.optString("requestId")
                            val command = message.optJSONObject("command")
                            scope.launch {
                                val response = JSONObject()
                                try {
                                    require(requestId.matches(Regex("^[0-9a-f-]{36}$"))) {
                                        "engineering_command_request_id_invalid"
                                    }
                                    val envelope = requireNotNull(command) {
                                        "engineering_command_missing"
                                    }
                                    val commandId = envelope.optString("command_id")
                                    require(commandId.matches(Regex("^cmd-[0-9a-f]{32}$"))) {
                                        "engineering_command_id_invalid"
                                    }
                                    val result = FridayEngineeringCommandBridge.submitRemoteCommand(app, envelope)
                                    response.put("type", "engineering_command_result")
                                        .put("requestId", requestId)
                                        .put("command_id", commandId)
                                        .put("result", result)
                                } catch (failure: Throwable) {
                                    val rawCode = failure.message.orEmpty()
                                    val errorCode = rawCode.takeIf {
                                        it.matches(Regex("^[a-z0-9_]{1,64}$"))
                                    } ?: "engineering_command_rejected"
                                    response.put("type", "engineering_command_result")
                                        .put("requestId", requestId)
                                        .put("accepted", false)
                                        .put("error_code", errorCode)
                                }
                                webSocket.send(response.toString())
                            }
                        }
                        "engineering_command_status_request" -> {
                            val requestId = message.optString("requestId")
                            val commandId = message.optString("command_id")
                            scope.launch {
                                val response = JSONObject()
                                    .put("type", "engineering_command_status_result")
                                    .put("requestId", requestId)
                                    .put("command_id", commandId)
                                runCatching {
                                    require(requestId.matches(Regex("^[0-9a-f-]{36}$"))) {
                                        "engineering_command_status_request_id_invalid"
                                    }
                                    require(commandId.matches(Regex("^cmd-[0-9a-f]{32}$"))) {
                                        "engineering_command_id_invalid"
                                    }
                                    val result = FridayEngineeringCommandBridge.readRemoteCommandResult(app, commandId)
                                    if (result == null) {
                                        response.put("found", false).put("status", "PENDING")
                                    } else {
                                        response.put("found", true).put("result", result)
                                    }
                                }.onFailure {
                                    response.put("found", false).put("status", "UNAVAILABLE")
                                }
                                webSocket.send(response.toString())
                            }
                        }
                        "task_status_request" -> {
                            val requestId = message.optString("requestId")
                            val taskId = message.optString("task_id")
                            scope.launch {
                                val response = JSONObject()
                                    .put("type", "task_status_result")
                                    .put("requestId", requestId)
                                    .put("task_id", taskId)
                                runCatching {
                                    require(requestId.matches(Regex("^[0-9a-f-]{36}$"))) {
                                        "task_status_request_invalid"
                                    }
                                    require(taskId.matches(Regex("^chatgpt-[0-9a-f]{32}$"))) {
                                        "task_status_id_invalid"
                                    }
                                    val task = FridayEngine.taskInbox?.getTask(taskId)
                                    if (task == null || task.source != "chatgpt-cloud" ||
                                        task.capability != "review_external_agent_proposal") {
                                        response.put("found", false)
                                    } else {
                                        response
                                            .put("found", true)
                                            .put("status", task.status.name)
                                            .put("requires_approval", task.requiresApproval)
                                            .put("created_at_epoch_ms", task.createdAt)
                                            .put("completed_at_epoch_ms", task.completedAt ?: JSONObject.NULL)
                                            .put("decision", task.result?.get("decision") as? String ?: JSONObject.NULL)
                                            .put("executed", task.result?.get("executed") as? Boolean ?: false)
                                    }
                                }.onFailure {
                                    response.put("found", false)
                                }
                                webSocket.send(response.toString())
                            }
                        }
                        "task_proposal" -> {
                            val requestId = message.optString("requestId")
                            val proposalJson = message.optJSONObject("proposal")
                            scope.launch {
                                val acknowledgement = JSONObject()
                                    .put("type", "task_proposal_result")
                                    .put("requestId", requestId)
                                try {
                                    require(requestId.matches(Regex("^[0-9a-f-]{36}$"))) {
                                        "task_proposal_request_id_invalid"
                                    }
                                    check(store.isTaskIntakeEnabled()) {
                                        "task_intake_not_enabled"
                                    }
                                    val proposal = requireNotNull(proposalJson) {
                                        "task_proposal_missing"
                                    }.let {
                                        FridayTaskProposal.parse(
                                            it,
                                            expectedSourceRevision = BuildConfig.SOURCE_REVISION.lowercase()
                                        )
                                    }
                                    val inbox = checkNotNull(FridayEngine.taskInbox) {
                                        "task_inbox_unavailable"
                                    }
                                    val imported = inbox.submitOnce(
                                        id = proposal.taskId,
                                        source = "chatgpt-cloud",
                                        description = proposal.goal,
                                        capability = "review_external_agent_proposal",
                                        arguments = proposal.inboxArguments(),
                                        requiresApproval = true
                                    )
                                    acknowledgement
                                        .put("accepted", true)
                                        .put("task_id", imported.id)
                                        .put("status", imported.status.name)
                                    store.setStatus("A ChatGPT task proposal was saved for your review")
                                } catch (failure: Throwable) {
                                    val messageText = failure.message.orEmpty()
                                    val code = when {
                                        messageText == "task_intake_not_enabled" -> "task_intake_not_enabled"
                                        messageText.contains("source_revision") -> "source_revision_mismatch"
                                        messageText.contains("expired") || messageText.contains("expiry") -> "task_proposal_expired_or_invalid"
                                        messageText.contains("already bound") -> "task_proposal_conflict"
                                        messageText.contains("task_inbox_unavailable") -> "task_inbox_unavailable"
                                        else -> "task_proposal_rejected"
                                    }
                                    acknowledgement
                                        .put("accepted", false)
                                        .put("error_code", code)
                                    store.setStatus("A ChatGPT task proposal was rejected: $code")
                                }
                                webSocket.send(acknowledgement.toString())
                            }
                        }
                        "revoked" -> {
                            sessionRenewalJob?.cancel()
                            sessionRenewalJob = null
                            store.clearEnrollment()
                            keys.revokeLocalKey()
                            finished.complete(Unit)
                        }
                        "snapshot_request" -> {
                            val requestId = message.getString("requestId")
                            // IPC diagnostics are collected off the WebSocket callback.
                            // A disconnected inference service remains UNKNOWN rather
                            // than being inferred from stale UI-process handles.
                            scope.launch {
                                val runtime = runCatching {
                                    FridayEngine.modelManager?.runtimeDiagnosticsSnapshot()
                                }.getOrNull()
                                val snapshot = FridayInspectionSnapshotProvider.capture(app, runtime).toRemoteJson()
                                webSocket.send(
                                    JSONObject()
                                        .put("type", "snapshot")
                                        .put("requestId", requestId)
                                        .put("snapshot", snapshot)
                                        .toString()
                                )
                            }
                        }
                    }
                }.onFailure {
                    store.setStatus("Live inspection data capture failed")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (store.isEnabled()) store.setStatus("Inspection connection unavailable")
                finished.complete(Unit)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (code == 4001) {
                    sessionRenewalJob?.cancel()
                    sessionRenewalJob = null
                    store.clearEnrollment()
                    keys.revokeLocalKey()
                    store.setStatus("Inspection access revoked")
                } else if (store.isEnabled()) {
                    store.setStatus("Inspection disconnected")
                } else {
                    store.setStatus("Inspection paused")
                }
                finished.complete(Unit)
            }
        })
        socket = opened
        try {
            finished.await()
        } finally {
            opened.cancel()
        }
    }

    fun stop() {
        if (directTunnelAuthorized && store.isEnrolled() && FridayTunnelRuntime.isEnabled(app)) return
        directTunnelAuthorized = false
        connectionJob?.cancel()
        connectionJob = null
        sessionRenewalJob?.cancel()
        sessionRenewalJob = null
        socket?.close(1000, "Friday app backgrounded")
        socket = null
    }

    suspend fun revoke() = withContext(Dispatchers.IO) {
        val deviceId = store.deviceId()
        val serverUrl = store.serverUrl()
        if (store.isEnrolled() && !serverUrl.isNullOrBlank()) {
            runCatching {
                val timestamp = System.currentTimeMillis()
                val signed = "friday-inspection-revoke-v1\n" + deviceId + "\n" + timestamp
                val body = JSONObject()
                    .put("deviceId", deviceId)
                    .put("timestamp", timestamp)
                    .put("signature", keys.sign(signed))
                    .toString()
                    .toRequestBody(JSON_MEDIA_TYPE)
                http.newCall(
                    Request.Builder().url(serverUrl + "/device/revoke").post(body).build()
                ).execute().close()
            }
        }
        store.setEnabled(false)
        socket?.close(1000, "owner revoked inspection")
        socket = null
        connectionJob?.cancel()
        connectionJob = null
        sessionRenewalJob?.cancel()
        sessionRenewalJob = null
        keys.revokeLocalKey()
        store.clearEnrollment()
    }

    fun status(): String = store.status()
    fun isEnabled(): Boolean = store.isEnabled()
    fun isEnrolled(): Boolean = store.isEnrolled()
    fun isTaskIntakeEnabled(): Boolean = store.isTaskIntakeEnabled()
    fun setTaskIntakeEnabled(enabled: Boolean) = store.setTaskIntakeEnabled(enabled)

    private fun validateServerUrl(input: String): String {
        val uri = runCatching { URI(input.trim()) }
            .getOrElse { throw IllegalArgumentException("Inspection server URL is invalid.") }
        require(uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() &&
            uri.userInfo == null && (uri.path.isNullOrEmpty() || uri.path == "/") &&
            uri.query == null && uri.fragment == null
        ) { "Inspection server must be a plain HTTPS origin." }
        return "https://" + uri.host + (if (uri.port > 0) ":" + uri.port else "")
    }

    companion object {
        private const val SESSION_RENEWAL_INTERVAL_MS = 5L * 60L * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

/** One process-wide relay instance shared by Settings and app lifecycle. */
object FridayInspectionRelayRuntime {
    @Volatile private var client: FridayInspectionRelayClient? = null

    private fun get(context: Context): FridayInspectionRelayClient =
        client ?: synchronized(this) {
            client ?: FridayInspectionRelayClient(context.applicationContext).also { client = it }
        }

    suspend fun enroll(context: Context, serverUrl: String, pairingCode: String) =
        get(context).enroll(serverUrl, pairingCode)

    fun enable(context: Context) = get(context).enable()
    fun disable(context: Context) = get(context).disable()
    fun start(context: Context) = get(context).start()
    fun startFromExistingTunnelAuthorization(context: Context) =
        get(context).startFromExistingTunnelAuthorization()
    fun stopFromExistingTunnelAuthorization() {
        client?.stopFromExistingTunnelAuthorization()
    }
    fun stop() { client?.stop() }
    suspend fun revoke(context: Context) = get(context).revoke()
    fun status(context: Context): String = get(context).status()
    fun isEnabled(context: Context): Boolean = get(context).isEnabled()
    fun isEnrolled(context: Context): Boolean = get(context).isEnrolled()
    fun isTaskIntakeEnabled(context: Context): Boolean = get(context).isTaskIntakeEnabled()
    fun setTaskIntakeEnabled(context: Context, enabled: Boolean) = get(context).setTaskIntakeEnabled(enabled)
}
