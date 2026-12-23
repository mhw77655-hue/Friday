package ai.friday.assistant.remoteadb

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.flyfishxu.kadb.Kadb
import com.flyfishxu.kadb.cert.KadbCert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.Inet6Address
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class RemoteAdbDeviceSnapshot(
    val model: String, val androidRelease: String, val sdk: Int,
    val width: Int, val height: Int, val densityDpi: Int
)

object RemoteAdbEndpointPolicy {
    fun requireHost(value: String): String {
        val host = value.trim()
        require(host.isNotEmpty() && host.length <= 64) { "Enter the tablet's local IP address." }
        if (host.contains(':')) {
            require(Regex("^[0-9a-fA-F:]+$").matches(host)) { "Use an IPv6 address without a zone suffix." }
            require(runCatching { InetAddress.getByName(host) }.getOrNull() is Inet6Address) {
                "The IPv6 address is invalid."
            }
        } else {
            val parts = host.split('.')
            require(parts.size == 4 && parts.all { part ->
                part.isNotEmpty() && part.length <= 3 && part.all(Char::isDigit) &&
                    part.toIntOrNull()?.let { it in 0..255 } == true
            }) { "Use the tablet's IPv4 address, not a hostname." }
        }
        val address = InetAddress.getByName(host)
        val privateIpv6 = address is Inet6Address &&
            (((address.address[0].toInt() and 0xff) and 0xfe) == 0xfc)
        require(address.isSiteLocalAddress || address.isLinkLocalAddress || privateIpv6) {
            "Only private or link-local tablet IP addresses are allowed."
        }
        return host
    }

    fun requirePort(value: Int): Int {
        require(value in 1..65535) { "Port must be between 1 and 65535." }
        return value
    }

    fun requirePairingCode(value: String): String {
        require(Regex("^[0-9]{6}$").matches(value)) { "Wireless Debugging pairing code must contain six digits." }
        return value
    }

    fun requirePackageName(value: String): String {
        val packageName = value.trim()
        require(packageName.length in 3..255 &&
            Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$").matches(packageName)
        ) { "Enter a valid Android package name." }
        return packageName
    }
}

/** Secure ADB pairing, TLS connection and bounded identity inspection; no caller-supplied shell. */
class RemoteAndroidDeviceClient(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var connection: Kadb? = null

    suspend fun pair(host: String, pairingPort: Int, pairingCode: String): String {
        val safeHost = RemoteAdbEndpointPolicy.requireHost(host)
        val safePort = RemoteAdbEndpointPolicy.requirePort(pairingPort)
        val safeCode = RemoteAdbEndpointPolicy.requirePairingCode(pairingCode)
        ensureHostIdentity()
        withContext(Dispatchers.IO) { Kadb.pair(safeHost, safePort, safeCode) }
        return withContext(Dispatchers.IO) { RemoteAdbHostIdentity.fingerprint() }
    }

    suspend fun connect(host: String, connectPort: Int): RemoteAdbDeviceSnapshot {
        val safeHost = RemoteAdbEndpointPolicy.requireHost(host)
        val safePort = RemoteAdbEndpointPolicy.requirePort(connectPort)
        ensureHostIdentity()
        val candidate = withContext(Dispatchers.IO) {
            Kadb.create(safeHost, safePort, CONNECT_TIMEOUT_MS, SOCKET_TIMEOUT_MS)
        }
        try {
            val snapshot = inspect(candidate)
            val previous = synchronized(this) { connection.also { connection = candidate } }
            withContext(Dispatchers.IO) { previous?.close() }
            return snapshot
        } catch (failure: Throwable) {
            withContext(Dispatchers.IO) { candidate.close() }
            throw failure
        }
    }

    suspend fun launchApp(packageName: String): Boolean {
        val safePackage = RemoteAdbEndpointPolicy.requirePackageName(packageName)
        val adb = connection ?: error("Connect to the tablet first.")
        val launch = runCommand(adb, "monkey -p " + safePackage + " 1")
        require(launch.contains("Events injected") || launch.contains("No activities found")) {
            "Tablet did not confirm an app launch request."
        }
        return runCommand(adb, "dumpsys activity activities").contains(safePackage)
    }

    suspend fun disconnect() {
        val previous = synchronized(this) { connection.also { connection = null } }
        withContext(Dispatchers.IO) { previous?.close() }
    }

    fun close() {
        val previous = synchronized(this) { connection.also { connection = null } }
        previous?.close()
    }

    private suspend fun ensureHostIdentity() {
        withContext(Dispatchers.IO) { RemoteAdbHostIdentity.ensure(appContext) }
    }

    private suspend fun inspect(adb: Kadb): RemoteAdbDeviceSnapshot {
        val model = runCommand(adb, "getprop ro.product.model").take(128)
        val release = runCommand(adb, "getprop ro.build.version.release").take(32)
        val sdk = runCommand(adb, "getprop ro.build.version.sdk").toIntOrNull()
            ?: error("Tablet did not return a valid Android SDK level.")
        val size = runCommand(adb, "wm size")
        val sizeMatch = Regex("(?:Physical|Override) size: ([0-9]+)x([0-9]+)")
            .findAll(size).lastOrNull() ?: error("Tablet screen dimensions could not be read.")
        val density = runCommand(adb, "wm density")
        val densityDpi = Regex("(?:Physical|Override) density: ([0-9]+)")
            .findAll(density).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
            ?: error("Tablet screen density could not be read.")
        require(model.isNotBlank() && release.isNotBlank()) { "Tablet identity response was incomplete." }
        return RemoteAdbDeviceSnapshot(
            model, release, sdk, sizeMatch.groupValues[1].toInt(),
            sizeMatch.groupValues[2].toInt(), densityDpi
        )
    }

    private suspend fun runCommand(adb: Kadb, command: String): String = withContext(Dispatchers.IO) {
        val result = adb.shell(command)
        check(result.exitCode == 0) { "Tablet inspection command failed with exit code " + result.exitCode }
        result.allOutput.trim().take(MAX_COMMAND_OUTPUT_CHARS)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 8_000
        const val SOCKET_TIMEOUT_MS = 8_000
        const val MAX_COMMAND_OUTPUT_CHARS = 2_048
    }
}

private object RemoteAdbHostIdentity {
    private val lock = Any()
    @Volatile private var configuredDirectory: String? = null

    fun ensure(context: Context) = synchronized(lock) {
        val directory = context.noBackupFilesDir.canonicalPath
        if (configuredDirectory == directory) return@synchronized
        val store = AndroidKeystoreAdbIdentityStore(
            File(context.noBackupFilesDir, "remote-adb/host-identity-v1.enc")
        )
        val existing = store.read()
        if (existing != null) {
            KadbCert.set(existing.certificatePem, existing.privateKeyPem)
        } else {
            val generated = KadbCert.get(
                notAfter = System.currentTimeMillis() + TEN_YEARS_MS
            )
            store.write(generated.first, generated.second)
        }
        configuredDirectory = directory
    }

    fun fingerprint(): String {
        val certificate = KadbCert.getOrError().first
        return MessageDigest.getInstance("SHA-256").digest(certificate)
            .joinToString("") { "%02x".format(it) }
    }

    private const val TEN_YEARS_MS = 3650L * 24L * 60L * 60L * 1000L
}

private data class AdbHostIdentity(
    val certificatePem: ByteArray,
    val privateKeyPem: ByteArray
)

/** Encrypts the ADB host certificate and private key with an Android Keystore AES-GCM key. */
private class AndroidKeystoreAdbIdentityStore(private val file: File) {
    private val lock = Any()
    private val keyAlias = "ai.friday.remoteadb.hostkey.aes.v1"

    fun read(): AdbHostIdentity? = synchronized(lock) {
        if (!file.exists()) return@synchronized null
        val stored = file.readBytes()
        require(stored.size > 1 + IV_SIZE + TAG_SIZE && stored[0] == FORMAT_VERSION) {
            "Stored ADB identity has an invalid format."
        }
        val iv = stored.copyOfRange(1, 1 + IV_SIZE)
        val encrypted = stored.copyOfRange(1 + IV_SIZE, stored.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        val payload = ByteBuffer.wrap(cipher.doFinal(encrypted))
        require(payload.remaining() >= 4) { "Stored ADB identity is incomplete." }
        val certificateSize = payload.int
        require(certificateSize > 0 && certificateSize < payload.remaining()) {
            "Stored ADB certificate length is invalid."
        }
        val certificate = ByteArray(certificateSize).also(payload::get)
        val privateKey = ByteArray(payload.remaining()).also(payload::get)
        require(privateKey.isNotEmpty()) { "Stored ADB private key is missing." }
        AdbHostIdentity(certificate, privateKey)
    }

    fun write(certificatePem: ByteArray, privateKeyPem: ByteArray) = synchronized(lock) {
        require(certificatePem.isNotEmpty() && privateKeyPem.isNotEmpty()) {
            "Cannot persist an empty ADB identity."
        }
        val payload = ByteBuffer.allocate(4 + certificatePem.size + privateKeyPem.size)
            .putInt(certificatePem.size)
            .put(certificatePem)
            .put(privateKeyPem)
            .array()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val stored = byteArrayOf(FORMAT_VERSION) + cipher.iv + cipher.doFinal(payload)
        val parent = file.parentFile ?: error("ADB key directory is unavailable.")
        check(parent.exists() || parent.mkdirs()) { "Could not create ADB key directory." }
        val temporary = File.createTempFile("host-key-", ".tmp", parent)
        try {
            FileOutputStream(temporary).use { stream ->
                stream.write(stored)
                stream.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } finally {
            temporary.delete()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val FORMAT_VERSION: Byte = 1
        const val IV_SIZE = 12
        const val TAG_SIZE = 16
        const val TAG_BITS = 128
    }
}
