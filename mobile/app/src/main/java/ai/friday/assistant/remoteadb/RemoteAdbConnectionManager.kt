package ai.friday.assistant.remoteadb

import android.content.Context
import com.flyfishxu.kadb.AdbPeerCertificateVerifier
import com.flyfishxu.kadb.AdbPairingPeerCertificateVerifier
import com.flyfishxu.kadb.Kadb
import com.flyfishxu.kadb.KadbOptions
import com.flyfishxu.kadb.cert.AndroidKadbPrivateKeyStore
import com.flyfishxu.kadb.cert.KadbCert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.CancellationException

private const val DEVICE_ID = "galaxy-tab-a7"

internal data class RemoteAdbConnectionStatus(
    val connected: Boolean,
    val deviceId: String = DEVICE_ID,
    val certificatePinned: Boolean = false,
    val hostIdentityPaired: Boolean = false,
    val screenWidth: Int? = null,
    val screenHeight: Int? = null
)

/**
 * Owns the one approved Galaxy Tab session. Pairing is a local owner action;
 * Connected chat and local voice clients can only execute typed batches after owner pairing and per-app approval.
 */
internal class RemoteAdbConnectionManager(context: Context) : RemoteTabletBackend {
    private val appContext = context.applicationContext
    private val scopePreferences = appContext.getSharedPreferences("friday_remote_adb_scope", Context.MODE_PRIVATE)
    private val hostIdentityPolicy = RemoteAdbHostIdentityPolicy(AndroidRemoteAdbHostIdentityStore(appContext))
    // Legacy pins are retained only so an explicit owner reset can erase old state.
    private val legacyPinStore = AndroidRemoteAdbCertificatePinStore(appContext)
    private val connectionMutex = Mutex()
    @Volatile private var transport: RemoteAdbKadbTransport? = null
    @Volatile private var batchExecutor: RemoteAdbBatchExecutor? = null
    @Volatile private var activeBatchJob: Job? = null

    suspend fun pairAndConnect(
        host: String,
        pairingPort: Int,
        connectPort: Int,
        pairingCode: String,
        ownerApproved: Boolean
    ): RemoteAdbConnectionStatus = connectionMutex.withLock {
        require(ownerApproved) { "remote_adb_pairing_owner_approval_required" }
        validatePorts(pairingPort, connectPort)
        require(PAIRING_CODE_PATTERN.matches(pairingCode)) { "remote_adb_pairing_code_invalid" }
        val acceptedHosts = resolvePrivateHosts(host)
        disconnectLocked()

        configureHostIdentity()
        val hostIdentityFingerprint = currentHostPublicKeyFingerprint()
        // Six-digit PAKE enrolls Friday's persistent host key on adbd.
        val pairingVerifier = AdbPairingPeerCertificateVerifier { peerHost, peerPort, _ ->
            peerPort == pairingPort && normalizeHost(peerHost) in acceptedHosts
        }
        withContext(Dispatchers.IO) {
            Kadb.pair(
                host, pairingPort, pairingCode, pairingVerifier,
                connectTimeoutMs = CONNECT_TIMEOUT_MS,
                socketTimeoutMs = SOCKET_TIMEOUT_MS
            )
        }
        connectAfterPairingLocked(host, connectPort, acceptedHosts, hostIdentityFingerprint)
    }

    suspend fun pairAndConnectQr(host: String, pairingPort: Int, connectPort: Int, pairingSecret: String, ownerApproved: Boolean): RemoteAdbConnectionStatus = connectionMutex.withLock {
        require(ownerApproved) { "remote_adb_pairing_owner_approval_required" }
        validatePorts(pairingPort, connectPort)
        require(pairingSecret.length in 8..64 && pairingSecret.all { it.code in 0x21..0x7e }) { "remote_adb_qr_secret_invalid" }
        val acceptedHosts = resolvePrivateHosts(host)
        disconnectLocked()
        configureHostIdentity()
        val hostIdentityFingerprint = currentHostPublicKeyFingerprint()
        // QR PAKE enrolls the same persistent Friday host key as manual pairing.
        val verifier = AdbPairingPeerCertificateVerifier { peerHost, peerPort, _ ->
            peerPort == pairingPort && normalizeHost(peerHost) in acceptedHosts
        }
        withContext(Dispatchers.IO) {
            Kadb.pair(
                host, pairingPort, pairingSecret, verifier,
                connectTimeoutMs = CONNECT_TIMEOUT_MS,
                socketTimeoutMs = SOCKET_TIMEOUT_MS
            )
        }
        connectAfterPairingLocked(host, connectPort, acceptedHosts, hostIdentityFingerprint)
    }

    /**
     * Reconnect with Friday's persistent host key enrolled by owner-approved PAKE.
     * AOSP adbd authenticates the client certificate; the ADB host accepts the
     * server certificate, so Friday must not pin the tablet's ephemeral TLS key.
     */
    suspend fun connectPaired(
        host: String,
        connectPort: Int,
        ownerApproved: Boolean
    ): RemoteAdbConnectionStatus = connectionMutex.withLock {
        require(ownerApproved) { "remote_adb_connect_owner_approval_required" }
        require(connectPort in 1024..65535 && connectPort != LEGACY_ADB_PORT) {
            "remote_adb_connect_port_invalid"
        }
        val acceptedHosts = resolvePrivateHosts(host)
        disconnectLocked()
        configureHostIdentity()
        val hostIdentityFingerprint = currentHostPublicKeyFingerprint()
        connectPairedLocked(host, connectPort, acceptedHosts, hostIdentityFingerprint)
    }

    /**
     * Complete the first transport connection after PAKE succeeds. adbd verifies
     * Friday's persistent client key during the TLS handshake. Restrict the destination
     * to the PAKE-discovered private host and current connect port.
     */
    private suspend fun connectAfterPairingLocked(
        host: String,
        connectPort: Int,
        acceptedHosts: Set<String>,
        hostIdentityFingerprint: String
    ): RemoteAdbConnectionStatus {
        val verifier = AdbPeerCertificateVerifier { peerHost, peerPort, _ ->
            RemoteAdbTransportEndpointPolicy.accepts(
                peerHost = peerHost,
                peerPort = peerPort,
                expectedPort = connectPort,
                acceptedHosts = acceptedHosts
            )
        }
        val adb = withContext(Dispatchers.IO) {
            Kadb.create(
                host = host,
                port = connectPort,
                connectTimeout = CONNECT_TIMEOUT_MS,
                socketTimeout = SOCKET_TIMEOUT_MS,
                options = KadbOptions(peerCertificateVerifier = verifier)
            )
        }
        try {
            val dimensions = withContext(Dispatchers.IO) {
                val ready = adb.shell("echo friday_adb_ready")
                check(ready.exitCode == 0 && ready.output.trim() == READY_MARKER) {
                    "remote_adb_transport_handshake_failed"
                }
                val sizeOutput = adb.shell("wm size")
                check(sizeOutput.exitCode == 0) { "remote_adb_screen_size_unavailable" }
                parseScreenSize(sizeOutput.allOutput)
            }
            val connected = RemoteAdbKadbTransport(adb, dimensions.first, dimensions.second)
            // Record Friday's enrolled host identity only after transport probes pass.
            hostIdentityPolicy.markPaired(hostIdentityFingerprint, ownerApproved = true)
            transport = connected
            batchExecutor = RemoteAdbBatchExecutor(connected, approvedPackages(), termuxCommandExecutionEnabled())
            return RemoteAdbConnectionStatus(true, hostIdentityPaired = true,
                screenWidth = dimensions.first, screenHeight = dimensions.second)
        } catch (failure: Throwable) {
            withContext(Dispatchers.IO) { adb.close() }
            throw failure
        }
    }

    private suspend fun connectPairedLocked(
        host: String,
        connectPort: Int,
        acceptedHosts: Set<String>,
        hostIdentityFingerprint: String
    ): RemoteAdbConnectionStatus {
        require(hostIdentityPolicy.isPaired(hostIdentityFingerprint)) {
            "remote_adb_host_identity_changed_pair_again"
        }
        val connectionVerifier = AdbPeerCertificateVerifier { peerHost, peerPort, _ ->
            RemoteAdbTransportEndpointPolicy.accepts(
                peerHost = peerHost,
                peerPort = peerPort,
                expectedPort = connectPort,
                acceptedHosts = acceptedHosts
            )
        }
        val adb = withContext(Dispatchers.IO) {
            Kadb.create(
                host = host,
                port = connectPort,
                connectTimeout = CONNECT_TIMEOUT_MS,
                socketTimeout = SOCKET_TIMEOUT_MS,
                options = KadbOptions(peerCertificateVerifier = connectionVerifier)
            )
        }
        try {
            val dimensions = withContext(Dispatchers.IO) {
                val ready = adb.shell("echo friday_adb_ready")
                check(ready.exitCode == 0 && ready.output.trim() == READY_MARKER) {
                    "remote_adb_transport_handshake_failed"
                }
                val sizeOutput = adb.shell("wm size")
                check(sizeOutput.exitCode == 0) { "remote_adb_screen_size_unavailable" }
                parseScreenSize(sizeOutput.allOutput)
            }
            val connected = RemoteAdbKadbTransport(adb, dimensions.first, dimensions.second)
            transport = connected
            batchExecutor = RemoteAdbBatchExecutor(connected, approvedPackages(), termuxCommandExecutionEnabled())
            return RemoteAdbConnectionStatus(true, hostIdentityPaired = true,
                screenWidth = dimensions.first, screenHeight = dimensions.second)
        } catch (failure: Throwable) {
            withContext(Dispatchers.IO) { adb.close() }
            throw failure
        }
    }

    /** Default scope is Chrome; every other foreground app needs explicit owner approval. */
    override fun approvedPackages(): Set<String> =
        scopePreferences.getStringSet(APPROVED_PACKAGES_KEY, setOf(RemoteAdbAppScopePolicy.DEFAULT_PACKAGE))
            ?.toSet()
            .orEmpty()

    override fun termuxCommandExecutionEnabled(): Boolean =
        scopePreferences.getBoolean(TERMUX_COMMAND_EXECUTION_KEY, false) &&
            RemoteAdbAppScopePolicy.TERMUX_PACKAGE in approvedPackages()

    /** Separate high-risk owner grant; approving Termux as a UI scope alone is insufficient. */
    suspend fun setTermuxCommandExecutionEnabled(enabled: Boolean, ownerApproved: Boolean) =
        connectionMutex.withLock {
            require(ownerApproved) { "remote_adb_termux_command_owner_approval_required" }
            if (enabled) {
                require(RemoteAdbAppScopePolicy.TERMUX_PACKAGE in approvedPackages()) {
                    "remote_adb_termux_app_scope_required"
                }
            }
            check(scopePreferences.edit().putBoolean(TERMUX_COMMAND_EXECUTION_KEY, enabled).commit()) {
                "remote_adb_termux_command_grant_persist_failed"
            }
            transport?.let {
                batchExecutor = RemoteAdbBatchExecutor(it, approvedPackages(), termuxCommandExecutionEnabled())
            }
            Unit
        }

    suspend fun approvePackage(packageName: String, ownerApproved: Boolean) = connectionMutex.withLock {
        require(ownerApproved) { "remote_adb_app_scope_owner_approval_required" }
        val validated = RemoteAdbAppScopePolicy.validate(packageName)
        val updated = approvedPackages() + validated
        scopePreferences.edit().putStringSet(APPROVED_PACKAGES_KEY, updated).apply()
        transport?.let { batchExecutor = RemoteAdbBatchExecutor(it, updated, termuxCommandExecutionEnabled()) }
        Unit
    }

    suspend fun revokePackage(packageName: String, ownerApproved: Boolean) = connectionMutex.withLock {
        require(ownerApproved) { "remote_adb_app_scope_owner_approval_required" }
        val validated = RemoteAdbAppScopePolicy.validate(packageName)
        val updated = approvedPackages() - validated
        scopePreferences.edit().putStringSet(APPROVED_PACKAGES_KEY, updated).apply()
        if (validated == RemoteAdbAppScopePolicy.TERMUX_PACKAGE) {
            check(scopePreferences.edit().putBoolean(TERMUX_COMMAND_EXECUTION_KEY, false).commit()) {
                "remote_adb_termux_command_grant_revoke_failed"
            }
        }
        transport?.let { batchExecutor = RemoteAdbBatchExecutor(it, updated, termuxCommandExecutionEnabled()) }
        Unit
    }

    suspend fun inspectCurrentPackage(): String = connectionMutex.withLock {
        val current = transport ?: throw IllegalStateException("remote_adb_device_not_connected")
        val snapshot = withContext(Dispatchers.IO) { current.snapshot() }
        snapshot.packageName.also { RemoteAdbAppScopePolicy.validate(it) }
    }

    /**
     * Fresh, bounded observation for the local capability postcondition.
     * Unlike the external inspection bridge, this never returns screenshots or raw UI text.
     */
    override suspend fun observeCurrentUi(): RemoteAdbUiSnapshot = connectionMutex.withLock {
        val current = transport ?: throw IllegalStateException("remote_adb_device_not_connected")
        val snapshot = withContext(Dispatchers.IO) { current.snapshot() }
        require(RemoteAdbAppScopePolicy.isAllowed(snapshot.packageName, approvedPackages())) {
            "remote_adb_app_not_owner_approved"
        }
        snapshot
    }

    override suspend fun listInstalledPackages(): List<String> = connectionMutex.withLock {
        val current = transport ?: throw IllegalStateException("remote_adb_device_not_connected")
        withContext(Dispatchers.IO) { current.listInstalledPackages() }
    }

    override suspend fun executeBatch(steps: List<RemoteAdbStep>): RemoteAdbBatchResult = connectionMutex.withLock {
        val executor = batchExecutor ?: throw IllegalStateException("remote_adb_device_not_connected")
        coroutineScope {
            val parentJob = currentCoroutineContext()[Job]
            val batch = async { executor.execute(steps) }
            activeBatchJob = batch
            try {
                batch.await()
            } catch (cancelled: CancellationException) {
                if (batch.isCancelled && parentJob?.isActive == true) {
                    throw IllegalStateException("remote_adb_batch_cancelled", cancelled)
                }
                throw cancelled
            } finally {
                if (activeBatchJob === batch) activeBatchJob = null
            }
        }
    }

    /** Out-of-band local voice cancellation; it never waits for the tablet command mutex. */
    fun cancelActiveBatch(): Boolean {
        val active = activeBatchJob ?: return false
        if (!active.isActive) {
            activeBatchJob = null
            return false
        }
        active.cancel(CancellationException("remote_adb_batch_cancelled"))
        return true
    }

    suspend fun disconnect() = connectionMutex.withLock {
        disconnectLocked()
        Unit
    }

    override fun status(): RemoteAdbConnectionStatus {
        val current = transport
        return RemoteAdbConnectionStatus(
            connected = current != null,
            hostIdentityPaired = hostIdentityPolicy.isPaired(),
            screenWidth = current?.screenWidth,
            screenHeight = current?.screenHeight
        )
    }

    suspend fun forgetPairedHostIdentity(ownerApproved: Boolean) = connectionMutex.withLock {
        disconnectLocked()
        require(ownerApproved) { "remote_adb_pairing_owner_approval_required" }
        legacyPinStore.removeFingerprint(DEVICE_ID)
        hostIdentityPolicy.forget(ownerApproved)
        check(scopePreferences.edit().putBoolean(TERMUX_COMMAND_EXECUTION_KEY, false).commit()) {
            "remote_adb_termux_command_grant_revoke_failed"
        }
        Unit
    }

    private suspend fun disconnectLocked() {
        val old = transport
        transport = null
        batchExecutor = null
        if (old != null) withContext(Dispatchers.IO) { old.close() }
    }

    private suspend fun configureHostIdentity() = withContext(Dispatchers.IO) {
        RemoteAdbIdentityBootstrap.configure(appContext)
        KadbCert.ensureReady()
        Unit
    }

    private fun currentHostPublicKeyFingerprint(): String {
        val identity = KadbCert.ensureReady()
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(identity.certificatePem)) as X509Certificate
        return MessageDigest.getInstance("SHA-256")
            .digest(certificate.publicKey.encoded)
            .joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }
    }

    private suspend fun resolvePrivateHosts(host: String): Set<String> = withContext(Dispatchers.IO) {
        RemoteAdbHostPolicy.resolvePrivateHosts(host)
    }

    private fun validatePorts(pairingPort: Int, connectPort: Int) {
        require(pairingPort in 1024..65535 && connectPort in 1024..65535 &&
            pairingPort != connectPort && pairingPort != LEGACY_ADB_PORT && connectPort != LEGACY_ADB_PORT) {
            "remote_adb_wireless_debugging_ports_invalid"
        }
    }

    private fun parseScreenSize(output: String): Pair<Int, Int> {
        val match = SCREEN_SIZE_PATTERN.findAll(output).lastOrNull()
            ?: throw IllegalStateException("remote_adb_screen_size_unavailable")
        val width = match.groupValues[1].toIntOrNull()
            ?: throw IllegalStateException("remote_adb_screen_size_invalid")
        val height = match.groupValues[2].toIntOrNull()
            ?: throw IllegalStateException("remote_adb_screen_size_invalid")
        require(width in 1..8192 && height in 1..8192) { "remote_adb_screen_size_invalid" }
        return width to height
    }

    private fun normalizeHost(host: String): String = host.trim().lowercase(Locale.ROOT)

    private companion object {
        const val DEVICE_ID = "galaxy-tab-a7"
        const val READY_MARKER = "friday_adb_ready"
        const val LEGACY_ADB_PORT = 5555
        const val CONNECT_TIMEOUT_MS = 10_000
        const val SOCKET_TIMEOUT_MS = 15_000
        val PAIRING_CODE_PATTERN = Regex("^\\d{6}$")
        val SCREEN_SIZE_PATTERN = Regex("(?:Physical|Override) size: (\\d+)x(\\d+)")
        const val APPROVED_PACKAGES_KEY = "approved_packages"
        const val TERMUX_COMMAND_EXECUTION_KEY = "termux_command_execution_enabled"
    }
}

private object RemoteAdbIdentityBootstrap {
    private val lock = Any()
    @Volatile private var configured = false

    fun configure(context: Context) = synchronized(lock) {
        if (!configured) {
            KadbCert.configure(AndroidKadbPrivateKeyStore(context.applicationContext))
            configured = true
        }
    }
}

internal object RemoteAdbRuntime {
    @Volatile private var manager: RemoteAdbConnectionManager? = null

    fun get(context: Context): RemoteAdbConnectionManager {
        manager?.let { return it }
        return synchronized(this) {
            manager ?: RemoteAdbConnectionManager(context.applicationContext).also { manager = it }
        }
    }
}
