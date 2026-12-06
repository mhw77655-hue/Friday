package ai.friday.assistant.livecontrol

import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FridayLiveControlClientTest {
    private val deviceId = "22222222-2222-4222-8222-222222222222"
    private val keyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    private lateinit var server: MockWebServer
    private lateinit var scope: CoroutineScope
    private val statuses = CopyOnWriteArrayList<Pair<FridayLiveControlStatus, Int>>()
    private val revoked = AtomicInteger()
    private val authorized = java.util.concurrent.atomic.AtomicBoolean(true)
    private val executing = AtomicInteger()
    private val maxConcurrent = AtomicInteger()
    private val executed = ConcurrentLinkedQueue<String>()
    private val snapshotFailure = AtomicReference<String?>(null)

    private val host = object : FridayLiveControlHost {
        override fun isAuthorized() = authorized.get()
        override fun serverUrl(): String? = server.url("/").toString().trimEnd('/')
        override fun deviceId(): String? = deviceId
        override fun hasSigningIdentity() = true
        override fun sign(message: String): String = Base64.getEncoder().encodeToString(
            Signature.getInstance("SHA256withECDSA").run { initSign(keyPair.private); update(message.toByteArray()); sign() }
        )
        override fun capabilityManifestMessage() = JSONObject().put("type", "capability_manifest")
            .put("source_revision", "a".repeat(40)).put("manifest", JSONObject().put("schema_version", 2))
        override suspend fun executeCommand(command: JSONObject): JSONObject {
            val id = command.getString("command_id")
            maxConcurrent.accumulateAndGet(executing.incrementAndGet()) { a, b -> maxOf(a, b) }
            executed += id
            delay(150)
            executing.decrementAndGet()
            return JSONObject().put("command_id", id).put("status", "completed")
        }
        override fun commandResult(commandId: String): JSONObject? = null
        override suspend fun snapshot(): JSONObject {
            snapshotFailure.get()?.let { throw IllegalStateException(it) }
            return JSONObject().put("ok", true)
        }
        override fun onStatus(status: FridayLiveControlStatus, detail: Int) { statuses += status to detail }
        override fun onRevokedByServer() { revoked.incrementAndGet() }
    }

    @Before fun setUp() { server = MockWebServer().also { it.start() }; scope = CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    @After fun tearDown() { scope.cancel(); server.shutdown() }

    private fun client(authTimeout: Long = 5_000L) = FridayLiveControlClient(
        host, OkHttpClient.Builder().pingInterval(1, TimeUnit.SECONDS).build(), scope,
        FridayLiveControlBackoff(initialMs = 50, maxMs = 200), authTimeout
    )

    private class Script(val onAuth: (WebSocket, JSONObject) -> Unit = { _, _ -> }) {
        val received = CopyOnWriteArrayList<JSONObject>()
        val opened = AtomicInteger()
        @Volatile var socket: WebSocket? = null
        val nonce = "nonce-abc"
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened.incrementAndGet(); socket = webSocket
                webSocket.send(JSONObject().put("type", "challenge").put("nonce", nonce).put("serverTime", System.currentTimeMillis()).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                val m = JSONObject(text); received += m
                when (m.getString("type")) {
                    "authenticate" -> { webSocket.send(JSONObject().put("type", "authenticated").put("deviceId", m.getString("deviceId")).toString()); onAuth(webSocket, m) }
                    "capability_manifest" -> webSocket.send(JSONObject().put("type", "capability_manifest_ack").put("schema_version", 2).toString())
                }
            }
        }
    }

    private fun waitFor(timeoutMs: Long = 8_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end && !cond()) Thread.sleep(25)
        assertTrue("condition not met; statuses=$statuses", cond())
    }

    private fun command(n: Int) = JSONObject().put("type", "engineering_command")
        .put("requestId", java.util.UUID.randomUUID().toString())
        .put("command", JSONObject().put("command_id", "cmd-" + n.toString(16).padStart(32, '0')))

    @Test
    fun signsServerChallengeAndPublishesManifest() {
        val script = Script(); server.enqueue(MockResponse().withWebSocketUpgrade(script.listener))
        client().start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.CONNECTED } }
        val auth = script.received.first { it.getString("type") == "authenticate" }
        assertEquals(deviceId, auth.getString("deviceId"))
        val signed = "friday-inspection-v1\n${script.nonce}\n$deviceId\n${auth.getLong("timestamp")}"
        val verifier = Signature.getInstance("SHA256withECDSA").apply { initVerify(keyPair.public); update(signed.toByteArray()) }
        assertTrue("server-side verification of the signed challenge", verifier.verify(Base64.getDecoder().decode(auth.getString("signature"))))
        assertTrue(script.received.any { it.getString("type") == "capability_manifest" && it.getString("source_revision") == "a".repeat(40) })
    }

    @Test
    fun reportsSanitizedSnapshotCaptureFailuresInsteadOfSilentlyTimingOut() {
        snapshotFailure.set("snapshot_storage_unavailable")
        val script = Script(); server.enqueue(MockResponse().withWebSocketUpgrade(script.listener))
        client().start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.CONNECTED } }
        val requestId = java.util.UUID.randomUUID().toString()
        script.socket!!.send(JSONObject().put("type", "snapshot_request").put("requestId", requestId).toString())
        waitFor { script.received.any { it.optString("type") == "snapshot_error" && it.optString("requestId") == requestId } }
        val result = script.received.first { it.optString("type") == "snapshot_error" && it.optString("requestId") == requestId }
        assertEquals("snapshot_storage_unavailable", result.getString("error_code"))
        assertFalse("raw exception detail must never cross the device boundary", result.has("detail"))
    }

    @Test
    fun commandsAreSerializedAndDuplicateDeliveryIsIdempotent() {
        val script = Script(); server.enqueue(MockResponse().withWebSocketUpgrade(script.listener))
        client().start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.CONNECTED } }
        val first = command(1)
        script.socket!!.send(first.toString()); script.socket!!.send(first.toString())
        script.socket!!.send(command(2).toString()); script.socket!!.send(command(3).toString())
        waitFor { script.received.count { it.getString("type") == "engineering_command_result" } >= 4 }
        assertEquals("commands never overlap", 1, maxConcurrent.get())
        assertEquals("duplicate command id executes once", 3, executed.toSet().size)
        assertEquals(3, executed.size)
        assertTrue(script.received.filter { it.getString("type") == "engineering_command_result" }.all { it.has("result") })
    }

    @Test
    fun commandRejectedWhenGrantRevokedMidSession() {
        val script = Script(); server.enqueue(MockResponse().withWebSocketUpgrade(script.listener))
        client().start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.CONNECTED } }
        authorized.set(false)
        script.socket!!.send(command(9).toString())
        waitFor { script.received.any { it.getString("type") == "engineering_command_result" } }
        val result = script.received.first { it.getString("type") == "engineering_command_result" }
        assertFalse(result.getBoolean("accepted"))
        assertEquals("live_control_not_authorized", result.getString("error_code"))
        assertTrue(executed.isEmpty())
    }

    @Test
    fun reconnectsAfterDropWithOnlyOneSocketAtATime() {
        val first = Script(); val second = Script()
        server.enqueue(MockResponse().withWebSocketUpgrade(first.listener))
        server.enqueue(MockResponse().withWebSocketUpgrade(second.listener))
        val c = client(); c.start(); c.start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.CONNECTED } }
        first.socket!!.close(1001, "going away")
        waitFor { second.opened.get() == 1 && second.received.any { it.getString("type") == "authenticate" } }
        assertEquals("a duplicate start() must not open a second socket", 2, server.requestCount)
        assertTrue(c.isRunning)
    }

    @Test
    fun classifiesHandshakeHttpRejection() {
        server.enqueue(MockResponse().setResponseCode(403))
        client().start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.HANDSHAKE_REJECTED && it.second == 403 } }
    }

    @Test
    fun authRejectionCloseIsClassified() {
        val script = Script(onAuth = { _, _ -> })
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { webSocket.close(4003, "device_proof_invalid") }
        }))
        client().start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.AUTH_REJECTED && it.second == 4003 } }
        assertEquals(0, script.opened.get())
    }

    @Test
    fun serverRevocationStopsReconnectingAndNotifiesHost() {
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { webSocket.close(4001, "revoked") }
        }))
        val c = client(); c.start()
        waitFor { revoked.get() >= 1 }
        waitFor { !c.isRunning }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun stopsWithoutOwnerGrant() {
        authorized.set(false)
        val c = client(); c.start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.DISABLED } }
        assertEquals("no connection attempt without the owner grant", 0, server.requestCount)
    }

    @Test
    fun unauthenticatedSessionTimesOut() {
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {}))
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {}))
        client(authTimeout = 300).start()
        waitFor { statuses.any { it.first == FridayLiveControlStatus.TIMEOUT } }
    }
}
