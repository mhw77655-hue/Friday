package ai.friday.assistant.livecontrol

import ai.friday.assistant.BuildConfig
import ai.friday.assistant.FridayEngine
import ai.friday.assistant.diagnostics.FridayInspectionSnapshotProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/** Android implementation of the transport's host: store, Keystore identity, packaged manifest, executor. */
internal class AndroidFridayLiveControlHost(context: Context) : FridayLiveControlHost {
    private val app = context.applicationContext
    private val store = FridayLiveControlStore(app)
    private val keys = FridayLiveControlDeviceKeyStore()

    override fun isAuthorized(): Boolean = store.isEnabled()
    override fun serverUrl(): String? = store.serverUrl()
    override fun deviceId(): String? = store.deviceId()
    override fun hasSigningIdentity(): Boolean = keys.hasKey()
    override fun sign(message: String): String = keys.sign(message)

    override fun capabilityManifestMessage(): JSONObject {
        val manifestText = app.assets.open("capability_manifest.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        require(manifestText.toByteArray(Charsets.UTF_8).size <= 12 * 1024) { "manifest_too_large" }
        return JSONObject()
            .put("type", "capability_manifest")
            .put("source_revision", BuildConfig.SOURCE_REVISION.lowercase())
            .put("manifest", JSONObject(manifestText))
    }

    override suspend fun executeCommand(command: JSONObject): JSONObject =
        FridayEngineeringCommandBridge.submitRemoteCommand(app, command)

    override fun commandResult(commandId: String): JSONObject? =
        FridayEngineeringCommandBridge.readRemoteCommandResult(app, commandId)

    override suspend fun snapshot(): JSONObject {
        // A disconnected inference service stays UNKNOWN rather than being
        // inferred from stale UI-process handles.
        val runtime = runCatching { FridayEngine.modelManager?.runtimeDiagnosticsSnapshot() }.getOrNull()
        return FridayInspectionSnapshotProvider.capture(app, runtime).toRemoteJson()
    }

    override fun onStatus(status: FridayLiveControlStatus, detail: Int) = store.setStatus(status, detail)

    override fun onRevokedByServer() {
        // Stop and detach the transport before publishing the terminal state.
        // A just-started runLoop can otherwise observe the revoked grant and
        // race in a later DISABLED status over the more useful REVOKED status.
        FridayLiveControlRuntime.resetAfterServerRevocation()
        store.markRevokedByServer()
    }
}

/**
 * Process-wide entry point for Live Control. It is started from every place
 * that can host the process: the foreground service, Application start,
 * visible-app start, boot and package replacement (through the service), and
 * the Settings switch. It never relies on an activity-scoped coroutine.
 */
object FridayLiveControlRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var client: FridayLiveControlClient? = null
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun http(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        // Heartbeat: a missed pong fails the socket, which the client classifies and reconnects.
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private fun client(context: Context): FridayLiveControlClient =
        client ?: synchronized(this) {
            client ?: FridayLiveControlClient(
                AndroidFridayLiveControlHost(context.applicationContext), http(), scope
            ).also { client = it }
        }

    fun isEnabled(context: Context): Boolean = FridayLiveControlStore(context).isEnabled()
    fun serverUrl(context: Context): String = FridayLiveControlStore(context).serverUrl().orEmpty()

    fun isEnrolled(context: Context): Boolean = FridayLiveControlStore(context).isEnrolled()
    fun isEngineeringControlEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isEngineeringControlEnabled()
    fun isRemoteTabletControlEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isRemoteTabletControlEnabled()
    fun isVoiceRemoteTabletControlEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isVoiceRemoteTabletControlEnabled()
    fun status(context: Context): String = FridayLiveControlStore(context).statusLine()
    fun statusCode(context: Context): String = FridayLiveControlStore(context).status().code
    fun isRunning(context: Context): Boolean = client?.isRunning == true
    internal fun hasClientInstance(): Boolean = client != null

    /** Start the transport if, and only if, the owner's grant is on. Safe to call repeatedly. */
    fun start(context: Context): Boolean {
        val store = FridayLiveControlStore(context)
        if (!store.isEnabled()) {
            if (client?.isRunning == true) stop(context)
            store.setStatus(FridayLiveControlStatus.DISABLED)
            return false
        }
        if (client?.isRunning != true) store.setStatus(FridayLiveControlStatus.NOT_STARTED)
        client(context).start()
        return true
    }

    /** Detach before stopping so a later start can never reuse a stale transport. */
    private fun detachClient(): FridayLiveControlClient? = synchronized(this) {
        client.also { client = null }
    }

    /** A server revocation is terminal for this transport and must clear its cached owner. */
    internal fun resetAfterServerRevocation() {
        detachClient()?.stop()
    }

    /** Close the socket. The owner's grant is unchanged, so the next host start reconnects. */
    fun stop(context: Context) {
        detachClient()?.stop()
        val store = FridayLiveControlStore(context)
        store.setStatus(if (store.isEnabled()) FridayLiveControlStatus.NOT_STARTED else FridayLiveControlStatus.DISABLED)
    }

    fun recordForegroundServiceBlocked(context: Context) =
        FridayLiveControlStore(context).setStatus(FridayLiveControlStatus.FOREGROUND_SERVICE_BLOCKED)

    /** Owner switch. Returns the resulting grant state. */
    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        val store = FridayLiveControlStore(context)
        val allowed = store.setEnabled(enabled)
        if (allowed) start(context) else stop(context)
        return allowed
    }

    fun setEngineeringControlEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setEngineeringControlEnabled(enabled)

    fun setRemoteTabletControlEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setRemoteTabletControlEnabled(enabled)

    fun setVoiceRemoteTabletControlEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setVoiceRemoteTabletControlEnabled(enabled)

    fun isSharedVaultReadEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isSharedVaultReadEnabled()
    fun isSharedVaultWriteEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isSharedVaultWriteEnabled()
    fun setSharedVaultReadEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setSharedVaultReadEnabled(enabled)
    fun setSharedVaultWriteEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setSharedVaultWriteEnabled(enabled)

    fun isAntigravityVaultReadEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isAntigravityVaultReadEnabled()
    fun isAntigravityVaultWriteEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isAntigravityVaultWriteEnabled()
    fun setAntigravityVaultReadEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setAntigravityVaultReadEnabled(enabled)
    fun setAntigravityVaultWriteEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setAntigravityVaultWriteEnabled(enabled)

    fun isGeminiVaultReadEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isGeminiVaultReadEnabled()
    fun isGeminiVaultWriteEnabled(context: Context): Boolean =
        FridayLiveControlStore(context).isGeminiVaultWriteEnabled()
    fun setGeminiVaultReadEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setGeminiVaultReadEnabled(enabled)
    fun setGeminiVaultWriteEnabled(context: Context, enabled: Boolean): Boolean =
        FridayLiveControlStore(context).setGeminiVaultWriteEnabled(enabled)

    /** First-time pairing only. Reuses an existing device ID and Keystore key if present. */
    suspend fun enroll(context: Context, serverUrlInput: String, pairingCode: String) = withContext(Dispatchers.IO) {
        val store = FridayLiveControlStore(context)
        val keys = FridayLiveControlDeviceKeyStore()
        val serverUrl = validateServerUrl(serverUrlInput)
        require(pairingCode.isNotBlank() && pairingCode.length <= 128) {
            "Enter the one-time pairing code from the Friday Live Control server."
        }
        val deviceId = store.deviceIdForEnrollment()
        val body = JSONObject()
            .put("pairingCode", pairingCode.trim())
            .put("deviceId", deviceId)
            .put("publicKeyDerBase64", keys.publicKeyDerBase64())
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        http().newCall(Request.Builder().url(serverUrl + "/device/enroll").post(body).build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    when (response.code) {
                        403 -> "Pairing code is invalid, expired or already used."
                        409 -> "This phone is already paired. Revoke the old session before pairing again."
                        else -> "Live Control pairing failed (HTTP " + response.code + ")."
                    }
                )
            }
            require(JSONObject(response.body?.string().orEmpty()).optBoolean("enrolled")) {
                "Live Control server did not confirm pairing."
            }
        }
        store.saveEnrollment(serverUrl, deviceId)
    }

    /** Explicit owner revocation: tell the server, drop the grant and the identity key. */
    suspend fun revoke(context: Context) = withContext(Dispatchers.IO) {
        val store = FridayLiveControlStore(context)
        val keys = FridayLiveControlDeviceKeyStore()
        val deviceId = store.deviceId()
        val serverUrl = store.serverUrl()
        if (store.isEnrolled() && deviceId != null && serverUrl != null && keys.hasKey()) {
            runCatching {
                val timestamp = System.currentTimeMillis()
                val body = JSONObject()
                    .put("deviceId", deviceId)
                    .put("timestamp", timestamp)
                    .put("signature", keys.sign("friday-inspection-revoke-v1\n$deviceId\n$timestamp"))
                    .toString()
                    .toRequestBody(JSON_MEDIA_TYPE)
                http().newCall(Request.Builder().url("$serverUrl/device/revoke").post(body).build()).execute().close()
            }
        }
        // Explicit revocation also drops the cached client so a later enrollment
        // cannot accidentally reuse a transport bound to the previous identity.
        resetAfterServerRevocation()
        keys.revokeLocalKey()
        store.clearEnrollment()
    }

    internal fun validateServerUrl(input: String): String {
        val uri = runCatching { URI(input.trim()) }
            .getOrElse { throw IllegalArgumentException("Live Control server URL is invalid.") }
        require(
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() &&
                uri.userInfo == null && (uri.path.isNullOrEmpty() || uri.path == "/") &&
                uri.query == null && uri.fragment == null
        ) { "Live Control server must be a plain HTTPS origin." }
        return "https://" + uri.host + (if (uri.port > 0) ":" + uri.port else "")
    }
}
