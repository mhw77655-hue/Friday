package ai.friday.assistant.livecontrol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * Everything the transport needs from the app, kept free of Android types so
 * the protocol is testable on the JVM against a real WebSocket server.
 */
interface FridayLiveControlHost {
    /** True while the owner's Live Control grant is on. Checked before every connect and every command. */
    fun isAuthorized(): Boolean
    fun serverUrl(): String?
    fun deviceId(): String?
    /** True when the enrolled identity key exists. The transport never creates one. */
    fun hasSigningIdentity(): Boolean
    /** Base64 ECDSA signature by the enrolled device key over [message]. */
    fun sign(message: String): String
    /** The full `capability_manifest` message (type, source_revision, manifest). Throws if unavailable. */
    fun capabilityManifestMessage(): JSONObject
    /** Execute one typed engineering command through the on-device allowlist and authorization checks. */
    suspend fun executeCommand(command: JSONObject): JSONObject
    fun commandResult(commandId: String): JSONObject?
    /** Read-only, allowlisted inspection snapshot. */
    suspend fun snapshot(): JSONObject
    fun onStatus(status: FridayLiveControlStatus, detail: Int = 0)
    fun onRevokedByServer()
}

/**
 * The single outbound, device-authenticated WebSocket to the Live Control
 * service (`/device`). One loop owns at most one socket at a time; every
 * failure is classified into a redacted status code, and the loop reconnects
 * with bounded exponential backoff for as long as the owner's grant holds.
 */
class FridayLiveControlClient(
    private val host: FridayLiveControlHost,
    private val http: OkHttpClient,
    private val scope: CoroutineScope,
    private val backoff: FridayLiveControlBackoff = FridayLiveControlBackoff(),
    private val authenticationTimeoutMs: Long = 20_000L
) {
    private val lock = Any()
    private var loop: Job? = null
    @Volatile private var activeSocket: WebSocket? = null
    private val sessionCounter = AtomicLong()
    @Volatile private var currentSession = 0L
    private val commandMutex = Mutex()
    private val inFlight = HashMap<String, Deferred<JSONObject>>()

    val isRunning: Boolean get() = synchronized(lock) { loop?.isActive == true }
    val hasOpenSocket: Boolean get() = activeSocket != null

    /** Idempotent: a running loop is never duplicated. */
    fun start() {
        synchronized(lock) {
            if (loop?.isActive == true) return
            loop = scope.launch { runLoop() }
        }
    }

    /** Close the socket and end the loop. The owner's grant is not changed. */
    fun stop() {
        synchronized(lock) {
            loop?.cancel()
            loop = null
            currentSession = 0L
            activeSocket?.cancel()
            activeSocket = null
        }
    }

    private suspend fun runLoop() {
        var attempt = 0
        while (scope.isActive) {
            if (!host.isAuthorized()) {
                host.onStatus(FridayLiveControlStatus.DISABLED)
                return
            }
            val serverUrl = host.serverUrl()
            val deviceId = host.deviceId()
            when {
                serverUrl.isNullOrBlank() -> return host.onStatus(FridayLiveControlStatus.MISSING_SERVER_URL)
                deviceId.isNullOrBlank() -> return host.onStatus(FridayLiveControlStatus.MISSING_ENROLLMENT)
                !host.hasSigningIdentity() -> return host.onStatus(FridayLiveControlStatus.MISSING_DEVICE_KEY)
            }
            host.onStatus(FridayLiveControlStatus.CONNECTING)
            val outcome = connectOnce(serverUrl!!, deviceId!!)
            if (outcome.terminal) return
            attempt = if (outcome.authenticated) 0 else attempt + 1
            host.onStatus(outcome.status, outcome.detail)
            val wait = maxOf(backoff.delayMs(attempt), outcome.minDelayMs)
            delay(wait)
        }
    }

    private class Outcome(
        val status: FridayLiveControlStatus,
        val detail: Int = 0,
        val authenticated: Boolean = false,
        val terminal: Boolean = false,
        val minDelayMs: Long = 0L
    )

    private class Session(val id: Long) {
        @Volatile var challengeAnswered = false
        @Volatile var authenticated = false
        @Volatile var closed = false
    }

    private suspend fun connectOnce(serverUrl: String, deviceId: String): Outcome {
        val session = Session(sessionCounter.incrementAndGet())
        val done = CompletableDeferred<Outcome>()
        val request = Request.Builder().url(serverUrl.trimEnd('/') + "/device").build()
        // Enforce a single device socket: any previous one is torn down first.
        synchronized(lock) {
            activeSocket?.cancel()
            currentSession = session.id
        }
        val socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (session.closed || session.id != currentSession) return
                val message = runCatching { JSONObject(text) }.getOrNull() ?: return
                handleMessage(webSocket, session, deviceId, message, done)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val status = FridayLiveControlStatus.fromCloseCode(code)
                done.complete(closeOutcome(status, code, session))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                val status = FridayLiveControlStatus.fromCloseCode(code)
                done.complete(closeOutcome(status, code, session))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                done.complete(
                    if (response != null) {
                        Outcome(
                            FridayLiveControlStatus.HANDSHAKE_REJECTED,
                            detail = response.code,
                            minDelayMs = if (response.code == 429) 30_000L else 0L
                        )
                    } else {
                        Outcome(FridayLiveControlStatus.classify(t), authenticated = session.authenticated)
                    }
                )
            }
        })
        synchronized(lock) { if (currentSession == session.id) activeSocket = socket else socket.cancel() }
        val watchdog = scope.launch {
            delay(authenticationTimeoutMs)
            if (!session.authenticated) done.complete(Outcome(FridayLiveControlStatus.TIMEOUT))
        }
        try {
            return done.await()
        } finally {
            session.closed = true
            watchdog.cancel()
            socket.cancel()
            synchronized(lock) { if (activeSocket === socket) activeSocket = null }
        }
    }

    private fun closeOutcome(status: FridayLiveControlStatus, code: Int, session: Session): Outcome = when (status) {
        FridayLiveControlStatus.REVOKED -> {
            host.onStatus(FridayLiveControlStatus.REVOKED, code)
            host.onRevokedByServer()
            Outcome(status, code, terminal = true)
        }
        // A rejected proof will not heal by hammering the server.
        FridayLiveControlStatus.AUTH_REJECTED -> Outcome(status, code, minDelayMs = 30_000L)
        FridayLiveControlStatus.REPLACED -> Outcome(status, code, minDelayMs = 5_000L)
        else -> Outcome(status, code.takeIf { it in 1..999 } ?: 0, authenticated = session.authenticated)
    }

    private fun handleMessage(
        ws: WebSocket,
        session: Session,
        deviceId: String,
        message: JSONObject,
        done: CompletableDeferred<Outcome>
    ) {
        when (message.optString("type")) {
            "challenge" -> {
                if (session.challengeAnswered) return
                val nonce = message.optString("nonce")
                if (nonce.isEmpty() || nonce.length > 256) {
                    done.complete(Outcome(FridayLiveControlStatus.AUTH_REJECTED))
                    return
                }
                session.challengeAnswered = true
                val timestamp = message.optLong("serverTime", 0L).takeIf { it > 0L } ?: System.currentTimeMillis()
                val signature = runCatching { host.sign(signedChallenge(nonce, deviceId, timestamp)) }.getOrNull()
                if (signature == null) {
                    done.complete(Outcome(FridayLiveControlStatus.MISSING_DEVICE_KEY, terminal = true).also {
                        host.onStatus(FridayLiveControlStatus.MISSING_DEVICE_KEY)
                    })
                    return
                }
                ws.send(
                    JSONObject().put("type", "authenticate").put("deviceId", deviceId)
                        .put("timestamp", timestamp).put("signature", signature).toString()
                )
            }
            "authenticated" -> {
                if (!session.challengeAnswered || message.optString("deviceId") != deviceId) return
                session.authenticated = true
                host.onStatus(FridayLiveControlStatus.AUTHENTICATED)
                runCatching { host.capabilityManifestMessage() }
                    .onSuccess { ws.send(it.toString()) }
                    .onFailure { host.onStatus(FridayLiveControlStatus.MANIFEST_UNAVAILABLE) }
            }
            "capability_manifest_ack" -> if (session.authenticated) host.onStatus(FridayLiveControlStatus.CONNECTED)
            "capability_manifest_rejected" -> if (session.authenticated) host.onStatus(FridayLiveControlStatus.MANIFEST_REJECTED)
            "revoked" -> {
                host.onStatus(FridayLiveControlStatus.REVOKED)
                host.onRevokedByServer()
                done.complete(Outcome(FridayLiveControlStatus.REVOKED, terminal = true))
            }
            "engineering_command" -> if (session.authenticated) handleCommand(ws, message)
            "engineering_command_status_request" -> if (session.authenticated) handleCommandStatus(ws, message)
            "snapshot_request" -> if (session.authenticated) handleSnapshot(ws, message)
            // The Task Inbox proposal path is retired; answer explicitly so the server does not wait.
            "task_proposal" -> if (session.authenticated) ws.send(
                JSONObject().put("type", "task_proposal_result").put("requestId", message.optString("requestId"))
                    .put("accepted", false).put("error_code", "task_intake_retired").toString()
            )
            "task_status_request" -> if (session.authenticated) ws.send(
                JSONObject().put("type", "task_status_result").put("requestId", message.optString("requestId"))
                    .put("task_id", message.optString("task_id")).put("found", false).toString()
            )
        }
    }

    private fun handleCommand(ws: WebSocket, message: JSONObject) {
        val requestId = message.optString("requestId")
        scope.launch {
            val response = JSONObject().put("type", "engineering_command_result").put("requestId", requestId)
            try {
                require(REQUEST_ID.matches(requestId)) { "engineering_command_request_id_invalid" }
                check(host.isAuthorized()) { "live_control_not_authorized" }
                val envelope = requireNotNull(message.optJSONObject("command")) { "engineering_command_missing" }
                val commandId = envelope.optString("command_id")
                require(COMMAND_ID.matches(commandId)) { "engineering_command_id_invalid" }
                // One command at a time, in arrival order; a duplicate delivery of
                // a command already running shares that execution (idempotent).
                val execution = synchronized(inFlight) {
                    inFlight[commandId] ?: scope.async(start = CoroutineStart.LAZY) {
                        commandMutex.withLock { host.executeCommand(envelope) }
                    }.also { created ->
                        inFlight[commandId] = created
                        created.invokeOnCompletion { synchronized(inFlight) { inFlight.remove(commandId) } }
                        created.start()
                    }
                }
                response.put("command_id", commandId).put("result", execution.await())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                response.put("accepted", false).put("error_code", safeErrorCode(failure))
            }
            ws.send(response.toString())
        }
    }

    private fun handleCommandStatus(ws: WebSocket, message: JSONObject) {
        val requestId = message.optString("requestId")
        val commandId = message.optString("command_id")
        scope.launch {
            val response = JSONObject().put("type", "engineering_command_status_result")
                .put("requestId", requestId).put("command_id", commandId)
            runCatching {
                require(REQUEST_ID.matches(requestId) && COMMAND_ID.matches(commandId)) { "invalid" }
                check(host.isAuthorized()) { "live_control_not_authorized" }
                val result = host.commandResult(commandId)
                if (result == null) response.put("found", false).put("status", "PENDING")
                else response.put("found", true).put("result", result)
            }.onFailure {
                response.put("found", false).put("status", "UNAVAILABLE")
            }
            ws.send(response.toString())
        }
    }

    private fun handleSnapshot(ws: WebSocket, message: JSONObject) {
        val requestId = message.optString("requestId")
        scope.launch {
            if (!REQUEST_ID.matches(requestId)) return@launch
            if (!host.isAuthorized()) {
                ws.send(
                    JSONObject().put("type", "snapshot_error").put("requestId", requestId)
                        .put("error_code", "live_control_not_authorized").toString()
                )
                return@launch
            }
            val snapshot = try {
                host.snapshot()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                val errorCode = failure.message.orEmpty().takeIf(ERROR_CODE::matches)
                    ?: "snapshot_capture_failed"
                ws.send(
                    JSONObject().put("type", "snapshot_error").put("requestId", requestId)
                        .put("error_code", errorCode).toString()
                )
                return@launch
            }
            ws.send(
                JSONObject().put("type", "snapshot").put("requestId", requestId).put("snapshot", snapshot).toString()
            )
        }
    }

    companion object {
        private val REQUEST_ID = Regex("^[0-9a-f-]{36}$")
        private val COMMAND_ID = Regex("^cmd-[0-9a-f]{32}$")
        private val ERROR_CODE = Regex("^[a-z0-9_]{1,64}$")

        /** The exact byte string the server verifies against the enrolled public key. */
        fun signedChallenge(nonce: String, deviceId: String, timestamp: Long): String =
            "friday-inspection-v1\n$nonce\n$deviceId\n$timestamp"

        internal fun safeErrorCode(failure: Throwable): String =
            failure.message.orEmpty().takeIf { ERROR_CODE.matches(it) } ?: "engineering_command_rejected"
    }
}
