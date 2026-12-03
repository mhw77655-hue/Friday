package ai.friday.assistant.model.storage

import android.content.Context
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

data class OfflineModelInstallState(
    val modelId: String? = null,
    val importedBytes: Long = 0,
    val expectedBytes: Long = -1,
    val installedPath: String? = null,
    val error: String? = null,
    val complete: Boolean = false
) {
    val fraction: Float?
        get() = if (expectedBytes > 0) (importedBytes.toFloat() / expectedBytes).coerceIn(0f, 1f) else null
}

/**
 * Friday's local-only model vault. Model weights are imported from a user-
 * selected device document; this component has no HTTP client, URL fetcher,
 * cloud drive integration or network permission path.
 */
class OfflineModelLibrary(context: Context) {
    private val appContext = context.applicationContext
    private val modelDir = File(appContext.filesDir, "models").apply { mkdirs() }
    private val mutableState = MutableStateFlow(OfflineModelInstallState())
    val state = mutableState.asStateFlow()

    fun installedFile(asset: OfflineModelAsset): File = File(modelDir, asset.filename)

    /** True only when a complete GGUF passes the catalog's pinned SHA-256. */
    fun isInstalled(asset: OfflineModelAsset): Boolean {
        val digest = asset.sha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) } ?: return false
        val target = installedFile(asset)
        val marker = verifiedMarker(asset)
        return target.isFile &&
            target.length() >= asset.expectedMinimumBytes &&
            hasGgufHeader(target) &&
            marker.isFile &&
            runCatching { marker.readText().trim().equals(digest, ignoreCase = true) }.getOrDefault(false)
    }

    /** Full digest verification runs on IO, never on a composable/UI thread. */
    suspend fun isVerifiedInstalled(asset: OfflineModelAsset): Boolean =
        withContext(Dispatchers.IO) {
            val digest = asset.sha256 ?: return@withContext false
            isInstalled(asset) && matchesSha256(installedFile(asset), digest)
        }

    fun availableStorageBytes(): Long = StatFs(modelDir.absolutePath).availableBytes

    /**
     * Import a local document into Friday's private vault. Only content:// and
     * file:// URIs are accepted; network URLs are rejected. A document provider
     * may itself synchronize remote storage, so the UI requests local-only
     * documents and Friday never initiates a network transfer.
     */
    suspend fun importFromUri(uri: Uri, asset: OfflineModelAsset): File =
        withContext(Dispatchers.IO) {
            require(uri.scheme == "content" || uri.scheme == "file") {
                "Choose a local document from device storage; network URLs are not accepted."
            }
            val expectedSha256 = asset.sha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
                ?: throw IllegalArgumentException("Friday refuses to install a model without a pinned SHA-256 digest.")
            if (isVerifiedInstalled(asset)) {
                val installed = installedFile(asset)
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id,
                    importedBytes = installed.length(),
                    expectedBytes = installed.length(),
                    installedPath = installed.absolutePath,
                    complete = true
                )
                return@withContext installed
            }

            val required = asset.expectedMinimumBytes + MIN_FREE_BYTES
            check(availableStorageBytes() >= required) {
                "Not enough private storage for this model plus Friday's safety reserve."
            }

            val partial = File(modelDir, asset.filename + ".importing")
            partial.delete()
            try {
                val source = appContext.contentResolver.openInputStream(uri)
                    ?: throw IOException("Android could not open the selected local model document.")
                source.use { input ->
                    FileOutputStream(partial, false).use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        var copied = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            copied += count
                            mutableState.value = OfflineModelInstallState(
                                modelId = asset.id,
                                importedBytes = copied,
                                expectedBytes = asset.expectedMinimumBytes
                            )
                        }
                        output.fd.sync()
                    }
                }

                check(partial.length() >= asset.expectedMinimumBytes) {
                    "The selected model file is smaller than the pinned asset."
                }
                check(hasGgufHeader(partial)) {
                    "The selected file is not a valid GGUF model."
                }
                check(matchesSha256(partial, expectedSha256)) {
                    "The selected model SHA-256 does not match Friday's pinned asset."
                }

                val target = installedFile(asset)
                AtomicModelFilePromoter.replace(partial, target)
                val markerTemp = File(modelDir, asset.filename + ".verified.tmp")
                markerTemp.writeText(expectedSha256)
                AtomicModelFilePromoter.replace(markerTemp, verifiedMarker(asset))
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id,
                    importedBytes = target.length(),
                    expectedBytes = target.length(),
                    installedPath = target.absolutePath,
                    complete = true
                )
                target
            } catch (failure: Throwable) {
                partial.delete()
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id,
                    error = failure.message ?: "Local model import failed."
                )
                throw failure
            }
        }

    fun remove(asset: OfflineModelAsset): Boolean {
        val target = installedFile(asset)
        val partial = File(modelDir, asset.filename + ".importing")
        val marker = verifiedMarker(asset)
        val targetRemoved = !target.exists() || target.delete()
        val partialRemoved = !partial.exists() || partial.delete()
        val markerRemoved = !marker.exists() || marker.delete()
        if (mutableState.value.modelId == asset.id) mutableState.value = OfflineModelInstallState()
        return targetRemoved && partialRemoved && markerRemoved
    }

    private fun verifiedMarker(asset: OfflineModelAsset): File =
        File(modelDir, asset.filename + ".verified")

    private fun matchesSha256(file: File, expected: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(expected, ignoreCase = true)
    }

    private fun hasGgufHeader(file: File): Boolean {
        if (!file.isFile || file.length() < 4) return false
        return file.inputStream().use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 &&
                header[0] == 'G'.code.toByte() &&
                header[1] == 'G'.code.toByte() &&
                header[2] == 'U'.code.toByte() &&
                header[3] == 'F'.code.toByte()
        }
    }

    companion object {
        private const val MIN_FREE_BYTES = 128L * 1024L * 1024L
    }
}

/** Same-directory atomic replacement; an interrupted import never damages the installed model. */
internal object AtomicModelFilePromoter {
    fun replace(partial: File, target: File) {
        target.parentFile?.mkdirs()
        try {
            java.nio.file.Files.move(
                partial.toPath(),
                target.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: java.nio.file.AtomicMoveNotSupportedException) {
            throw IOException("Atomic model replacement is not supported.", failure)
        }
    }
}
