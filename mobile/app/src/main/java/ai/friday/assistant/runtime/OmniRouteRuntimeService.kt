package ai.friday.assistant.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/**
 * Friday-owned OmniRoute runtime. Android launches this service in :omniroute,
 * an isolated process containing one embedded Node instance and no companion app.
 */
class OmniRouteRuntimeService : Service() {
    private val nodeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FridayOmniRouteNode").apply { isDaemon = false }
    }
    private val healthExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FridayOmniRouteHealth").apply { isDaemon = true }
    }
    private val started = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            writeState("stopping", "OmniRoute is stopping.")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            // This Android process contains only the embedded Node runtime.
            android.os.Handler(mainLooper).postDelayed({ Process.killProcess(Process.myPid()) }, 150)
            return START_NOT_STICKY
        }

        promoteToForeground()
        if (!started.compareAndSet(false, true)) return START_STICKY

        writeState("preparing", "Preparing Friday's embedded OmniRoute runtime.")
        nodeExecutor.execute {
            try {
                val runtimeDirectory = installRuntimeAssets()
                val dataDirectory = File(noBackupFilesDir, "omniroute-data").apply { mkdirs() }
                val homeDirectory = File(noBackupFilesDir, "omniroute-home").apply { mkdirs() }
                val tempDirectory = File(cacheDir, "omniroute-tmp").apply { mkdirs() }
                val compileCache = File(cacheDir, "omniroute-v8-cache").apply { mkdirs() }

                val environment = OmniRouteRuntimeSecrets.environment(this).toMutableMap().apply {
                    put("HOME", homeDirectory.absolutePath)
                    put("TMPDIR", tempDirectory.absolutePath)
                    put("TEMP", tempDirectory.absolutePath)
                    put("TMP", tempDirectory.absolutePath)
                    put("DATA_DIR", dataDirectory.absolutePath)
                    put("OMNIROUTE_DATA_DIR", dataDirectory.absolutePath)
                    put("PORT", PORT.toString())
                    put("API_PORT", PORT.toString())
                    put("DASHBOARD_PORT", PORT.toString())
                    put("HOSTNAME", LOOPBACK)
                    put("APP_BIND_HOST", LOOPBACK)
                    put("API_HOST", LOOPBACK)
                    put("EMBED_WS_PROXY_HOST", LOOPBACK)
                    put("LIVE_WS_HOST", LOOPBACK)
                    put("LIVE_WS_PORT", "20132")
                    // Loopback is reachable by other apps on the same device.
                    // Require a provisioned bearer key for every inference API call.
                    put("REQUIRE_API_KEY", "true")
                    put("NODE_ENV", "production")
                    put("NODE_OPTIONS", "--max-old-space-size=512")
                    put("NODE_COMPILE_CACHE", compileCache.absolutePath)
                    put("UV_THREADPOOL_SIZE", "2")
                    put("NEXT_TELEMETRY_DISABLED", "1")
                    put("OMNIROUTE_SQLITE_OPTIMIZE_ENABLED", "false")
                    put("OMNIROUTE_BROWSER_POOL", "off")
                    put("FRIDAY_ANDROID_EMBEDDED", "1")
                    put("OMNIROUTE_ANDROID_EMBEDDED", "1")
                    put("OMNIROUTE_BUILD_PROFILE", "minimal")
                }

                writeState("starting", "Starting embedded OmniRoute on the private loopback interface.")
                healthExecutor.execute { awaitHttpReady() }

                val serverEntry = File(runtimeDirectory, "server.js")
                check(serverEntry.isFile) { "Embedded OmniRoute server bundle is missing." }
                val exitCode = OmniRouteNodeRuntime.startNode(
                    arguments = arrayOf("node", serverEntry.absolutePath),
                    environmentKeys = environment.keys.toTypedArray(),
                    environmentValues = environment.values.toTypedArray(),
                    workingDirectory = runtimeDirectory.absolutePath
                )
                writeState(
                    if (exitCode == 0) "stopped" else "error",
                    if (exitCode == 0) "Embedded OmniRoute stopped." else "Embedded OmniRoute exited with code $exitCode."
                )
            } catch (failure: Throwable) {
                Log.e(TAG, "Embedded OmniRoute startup failed", failure)
                writeState("error", failure.message ?: failure.javaClass.simpleName)
            } finally {
                started.set(false)
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        // Preserve the actual startup/exit failure for Settings and instrumentation
        // diagnostics instead of overwriting it with a generic stopped state.
        if (readState() != "error") {
            writeState("stopped", "Embedded OmniRoute service stopped.")
        }
        nodeExecutor.shutdownNow()
        healthExecutor.shutdownNow()
        super.onDestroy()
        // node::Start owns a blocking event loop; the dedicated Android process is
        // the safe shutdown boundary. Friday's main process is never terminated.
        Process.killProcess(Process.myPid())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun promoteToForeground() {
        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, OmniRouteRuntimeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("Friday · OmniRoute")
            .setContentText("Embedded external intelligence is running inside Friday.")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stopIntent).build())
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Friday embedded intelligence",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Status of Friday's embedded OmniRoute runtime." }
        )
    }

    private fun installRuntimeAssets(): File {
        val target = File(noBackupFilesDir, "omniroute-runtime")
        val marker = File(target, ".friday-runtime-version")
        if (marker.isFile && marker.readText() == RUNTIME_VERSION &&
            File(target, "server.js").isFile && runtimeNodeForDevice(target).isFile) {
            installTerminalNodeCli(target)
            return target
        }

        val staging = File(noBackupFilesDir, "omniroute-runtime-staging").apply {
            deleteRecursively()
            mkdirs()
        }
        assets.open(RUNTIME_ASSET).use { source ->
            ZipInputStream(source.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val destination = File(staging, entry.name)
                    val root = staging.canonicalFile
                    val canonical = destination.canonicalFile
                    check(canonical.path == root.path || canonical.path.startsWith(root.path + File.separator)) {
                        "OmniRoute runtime archive contains an invalid path."
                    }
                    if (entry.isDirectory) {
                        destination.mkdirs()
                    } else {
                        destination.parentFile?.mkdirs()
                        destination.outputStream().buffered().use { output -> zip.copyTo(output) }
                    }
                    zip.closeEntry()
                }
            }
        }
        check(File(staging, "server.js").isFile) { "OmniRoute runtime archive has no standalone server entry." }
        val stagedNode = runtimeNodeForDevice(staging)
        check(stagedNode.isFile && stagedNode.length() > 0L) {
            "Friday's standalone Android Node executable is missing from the runtime archive."
        }
        check(stagedNode.setExecutable(true, true) && stagedNode.canExecute()) {
            "Friday could not mark its private Node executable as runnable."
        }
        File(staging, ".friday-runtime-version").writeText(RUNTIME_VERSION)
        target.deleteRecursively()
        check(staging.renameTo(target)) { "Could not install OmniRoute into Friday's private storage." }
        installTerminalNodeCli(target)
        return target
    }

    private fun runtimeNodeForDevice(runtimeDirectory: File): File {
        val abi = Build.SUPPORTED_ABIS.firstOrNull { it == "arm64-v8a" || it == "x86_64" }
            ?: error("Friday's standalone Node runtime does not support this device ABI.")
        return File(runtimeDirectory, "usr/bin/$abi/node")
    }

    private fun installTerminalNodeCli(runtimeDirectory: File) {
        val source = runtimeNodeForDevice(runtimeDirectory)
        check(source.isFile && source.setExecutable(true, true) && source.canExecute()) {
            "Friday's standalone Node executable is unavailable."
        }
        val terminalBin = File(noBackupFilesDir, "friday-terminal/usr/bin").apply { mkdirs() }
        val destination = File(terminalBin, "node")
        val checksumFile = File(terminalBin, ".node-cli.sha256")
        val sourceDigest = sha256(source)
        if (!destination.isFile || checksumFile.readTextOrNull() != sourceDigest) {
            val temporary = File(terminalBin, "node.tmp")
            source.copyTo(temporary, overwrite = true)
            check(temporary.setExecutable(true, true) && temporary.canExecute()) {
                "Friday could not prepare its private terminal Node executable."
            }
            if (destination.exists()) {
                check(destination.delete()) { "Friday could not replace its previous terminal Node executable." }
            }
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }
            check(destination.setExecutable(true, true) && destination.canExecute()) {
                "Friday's installed terminal Node executable is not runnable."
            }
            checksumFile.writeText(sourceDigest)
        }
        check(destination.canExecute()) { "Friday's terminal Node executable is not executable." }
    }

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun File.readTextOrNull(): String? = runCatching { readText() }.getOrNull()

    private fun awaitHttpReady() {
        val deadline = SystemClock.elapsedRealtime() + STARTUP_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline && !isInterrupted()) {
            try {
                val connection = URL("http://$LOOPBACK:$PORT/api/health/ping").openConnection() as HttpURLConnection
                connection.connectTimeout = 1_500
                connection.readTimeout = 1_500
                connection.instanceFollowRedirects = false
                connection.requestMethod = "GET"
                val status = connection.responseCode
                connection.disconnect()
                if (status in 200..399) {
                    writeState("running", "Embedded OmniRoute is healthy on Friday's private loopback interface.")
                    return
                }
            } catch (_: Exception) {
                // The first boot may need to create the database and run migrations.
            }
            Thread.sleep(500)
        }
        if (readState() != "running") {
            writeState("error", "Embedded OmniRoute did not become healthy within the startup window.")
        }
    }

    private fun isInterrupted(): Boolean = Thread.currentThread().isInterrupted

    private fun writeState(state: String, message: String) {
        runCatching {
            val file = stateFile()
            file.parentFile?.mkdirs()
            val temporary = File(file.parentFile, file.name + ".tmp")
            temporary.writeText(JSONObject().put("state", state).put("message", message.take(500)).put("updated_at", System.currentTimeMillis()).toString())
            if (!temporary.renameTo(file)) {
                file.writeText(temporary.readText())
                temporary.delete()
            }
        }
    }

    private fun readState(): String = runCatching {
        JSONObject(stateFile().readText()).optString("state")
    }.getOrDefault("unknown")

    private fun stateFile() = File(noBackupFilesDir, "omniroute-runtime-state.json")

    companion object {
        /**
         * Persist startup failures before Android has necessarily created the service instance.
         * This companion-level path is used by start(), which can fail before onCreate().
         */
        private fun writeState(context: Context, state: String, message: String) {
            runCatching {
                val file = File(context.noBackupFilesDir, "omniroute-runtime-state.json")
                file.parentFile?.mkdirs()
                val temporary = File(file.parentFile, file.name + ".tmp")
                temporary.writeText(
                    JSONObject()
                        .put("state", state)
                        .put("message", message.take(500))
                        .put("updated_at", System.currentTimeMillis())
                        .toString()
                )
                if (!temporary.renameTo(file)) {
                    file.writeText(temporary.readText())
                    temporary.delete()
                }
            }
        }

        private const val TAG = "FridayOmniRoute"
        private const val CHANNEL_ID = "friday_embedded_omniroute"
        private const val NOTIFICATION_ID = 20128
        private const val PORT = 20128
        private const val LOOPBACK = "127.0.0.1"
        private const val STARTUP_TIMEOUT_MS = 180_000L
        private const val SERVICE_START_GRACE_MS = 10_000L
        private const val RUNTIME_ASSET = "omniroute-runtime.zip"
        private const val RUNTIME_VERSION = "omniroute-3.8.56-1644dcc-node-24.22.1-0-mobile-5-node-cli-multiabi"
        private const val ACTION_STOP = "ai.friday.assistant.runtime.action.STOP_OMNIROUTE"

        fun start(context: Context): Boolean {
            return try {
                OmniRouteRuntimeSecrets.environment(context.applicationContext)
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context.applicationContext, OmniRouteRuntimeService::class.java)
                )
                true
            } catch (failure: Exception) {
                Log.e(TAG, "Could not start embedded OmniRoute", failure)
                writeState(
                    context.applicationContext,
                    "error",
                    failure.message ?: failure.javaClass.simpleName
                )
                false
            }
        }

        fun awaitReady(context: Context, timeoutMs: Long = STARTUP_TIMEOUT_MS): Boolean {
            val app = context.applicationContext
            val stateFile = File(app.noBackupFilesDir, "omniroute-runtime-state.json")
            val startedAt = SystemClock.elapsedRealtime()
            val deadline = startedAt + timeoutMs
            while (SystemClock.elapsedRealtime() < deadline) {
                val state = runCatching { JSONObject(stateFile.readText()).optString("state") }
                    .getOrDefault("unknown")
                // A persisted "running" marker can outlive a killed :omniroute
                // process. Require a live loopback health response before
                // allowing Settings or a model request to trust the runtime.
                if (state == "running" && isOmniRouteReadyState(state, isReady(app))) return true
                if (state == "error") return false
                // startForegroundService is asynchronous. Ignore a stale stopped
                // marker briefly while Android creates the isolated service process.
                if (state == "stopped" &&
                    SystemClock.elapsedRealtime() - startedAt >= SERVICE_START_GRACE_MS
                ) return false
                SystemClock.sleep(500)
            }
            return false
        }

        fun lastError(context: Context): String? = runCatching {
            val stateFile = File(
                context.applicationContext.noBackupFilesDir,
                "omniroute-runtime-state.json"
            )
            val state = JSONObject(stateFile.readText())
            if (state.optString("state") != "error") null
            else state.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()

        fun isReady(context: Context): Boolean {
            val file = File(context.applicationContext.noBackupFilesDir, "omniroute-runtime-state.json")
            val stateIsRunning = runCatching {
                JSONObject(file.readText()).optString("state") == "running"
            }.getOrDefault(false)
            if (!stateIsRunning) return false
            return runCatching {
                val connection = URL("http://127.0.0.1:20128/api/health/ping").openConnection() as HttpURLConnection
                connection.connectTimeout = 1_000
                connection.readTimeout = 1_000
                connection.instanceFollowRedirects = false
                try {
                    connection.responseCode in 200..399
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(false)
        }

        fun ensureStarted(context: Context, timeoutMs: Long = STARTUP_TIMEOUT_MS): Boolean {
            if (isReady(context)) return true
            return start(context) && awaitReady(context, timeoutMs)
        }

        fun managementPassword(context: Context): String =
            OmniRouteRuntimeSecrets.environment(context.applicationContext).getValue("INITIAL_PASSWORD")


        fun stop(context: Context) {
            runCatching {
                context.applicationContext.startService(
                    Intent(context.applicationContext, OmniRouteRuntimeService::class.java)
                        .setAction(ACTION_STOP)
                )
            }
        }
    }
}

/** A persisted service marker is trusted only alongside a live health probe. */
internal fun isOmniRouteReadyState(state: String, endpointHealthy: Boolean): Boolean =
    state == "running" && endpointHealthy

/** Keystore-encrypted, stable first-run secrets shared by Friday's two app processes. */
private object OmniRouteRuntimeSecrets {
    private const val PREFS = "friday_embedded_omniroute_secrets"
    private const val KEY_ALIAS = "friday.embedded.omniroute.runtime.v1"
    private const val CIPHER = "AES/GCM/NoPadding"

    @Synchronized
    fun environment(context: Context): Map<String, String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = decrypt(prefs.getString("ciphertext", null), prefs.getString("iv", null))
        if (existing != null) return existing

        val values = mapOf(
            "JWT_SECRET" to randomBase64(48),
            "API_KEY_SECRET" to randomHex(32),
            "STORAGE_ENCRYPTION_KEY" to randomHex(32),
            "INITIAL_PASSWORD" to randomBase64(36)
        )
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ciphertext = cipher.doFinal(JSONObject(values).toString().toByteArray(Charsets.UTF_8))
        check(prefs.edit()
            .putString("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()) { "Could not persist Friday's OmniRoute runtime secrets." }
        return values
    }

    private fun decrypt(ciphertext: String?, iv: String?): Map<String, String>? {
        if (ciphertext.isNullOrBlank() || iv.isNullOrBlank()) return null
        return runCatching {
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
            )
            val json = JSONObject(String(
                cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)),
                Charsets.UTF_8
            ))
            listOf("JWT_SECRET", "API_KEY_SECRET", "STORAGE_ENCRYPTION_KEY", "INITIAL_PASSWORD")
                .associateWith { json.getString(it) }
        }.getOrNull()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun randomBase64(bytes: Int): String =
        ByteArray(bytes).also(SecureRandom()::nextBytes)
            .let { Base64.encodeToString(it, Base64.NO_WRAP) }

    private fun randomHex(bytes: Int): String =
        ByteArray(bytes).also(SecureRandom()::nextBytes)
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
}
