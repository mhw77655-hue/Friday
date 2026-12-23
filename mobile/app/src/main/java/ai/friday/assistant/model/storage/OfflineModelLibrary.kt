package ai.friday.assistant.model.storage

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Trace
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ai.friday.assistant.operations.ManagedOperationController
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

enum class OfflineModelInstallPhase { IDLE, OPENING_SOURCE, DOWNLOADING, COPYING, VERIFYING, PROMOTING, COMPLETE, FAILED, CANCELLED }

data class OfflineModelInstallState(
    val modelId: String? = null,
    val importedBytes: Long = 0,
    val expectedBytes: Long = -1,
    val installedPath: String? = null,
    val error: String? = null,
    val complete: Boolean = false,
    val phase: OfflineModelInstallPhase = OfflineModelInstallPhase.IDLE,
    /** Closed, privacy-safe failure classification for remote diagnostics. */
    val errorCode: String? = null,
    /** Last active import phase when a terminal failure/cancellation occurred. */
    val failurePhase: String? = null
) {
    val fraction: Float?
        get() = if (expectedBytes > 0) (importedBytes.toFloat() / expectedBytes).coerceIn(0f, 1f) else null

    /** Terminal failure/cancellation is never rendered as an active spinner. */
    val isActive: Boolean
        get() = phase in setOf(
            OfflineModelInstallPhase.OPENING_SOURCE,
            OfflineModelInstallPhase.DOWNLOADING,
            OfflineModelInstallPhase.COPYING,
            OfflineModelInstallPhase.VERIFYING,
            OfflineModelInstallPhase.PROMOTING
        )
}

/** Capability token created only after OfflineModelLibrary verifies the native artifact marker. */
data class VerifiedNativeModelArtifact internal constructor(
    val assetId: String,
    val file: File,
    val sha256: String,
    val bytes: Long,
    val sourceSha256: String,
    val mappedWeightBytes: Long
)

/** Private model vault with local import and owner-confirmed, pinned downloads; never auto-downloads. */
class OfflineModelLibrary(context: Context) {
    private val appContext = context.applicationContext
    private val modelDir = File(appContext.filesDir, "models").apply { mkdirs() }
    private val mutableState = MutableStateFlow(OfflineModelInstallState())
    private val operationController = ManagedOperationController()
    private val vaultMutex = Mutex()

    /** Runtime dependencies are replaceable only by same-module tests. */
    internal var pinnedDownloader: PinnedModelDownloader = HttpsPinnedModelDownloader()
    internal var downloadNetworkPolicy: ModelDownloadNetworkPolicy =
        AndroidUnmeteredModelNetworkPolicy(appContext)
    internal var pinnedAssets: List<OfflineModelAsset> = OfflineModelCatalog.all
    internal var runtimeCompatibilityAssetIds: Set<String> =
        OfflineModelCatalog.all.map { it.id }.toSet()
    val state = mutableState.asStateFlow()
    val operationState = operationController.state

    fun installedFile(asset: OfflineModelAsset): File {
        validateAssetPath(asset)
        return File(modelDir, asset.filename)
    }

    fun nativeArtifactFile(asset: OfflineModelAsset): File {
        validateAssetPath(asset)
        return File(modelDir, asset.filename + ".asmbin")
    }

    /** Fast private-marker check; conversion and digest verification happen in ensureNativeArtifact. */
    fun isVerifiedNativeArtifact(asset: OfflineModelAsset): Boolean {
        val digest = asset.nativeArtifactSha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) } ?: return false
        val expectedBytes = asset.nativeArtifactBytes ?: return false
        if (!isInstalled(asset)) return false
        val source = installedFile(asset)
        val target = nativeArtifactFile(asset)
        val marker = nativeArtifactMarker(asset)
        return target.isFile && target.length() == expectedBytes && marker.isFile &&
            runCatching {
                val record = marker.readLines()
                record.getOrNull(0).equals(digest, ignoreCase = true) &&
                    record.getOrNull(1) == nativeArtifactValidationTag(asset) &&
                    record.getOrNull(2) == target.length().toString() &&
                    record.getOrNull(3) == target.lastModified().toString() &&
                    record.getOrNull(4).equals(asset.sha256, ignoreCase = true) &&
                    record.getOrNull(5) == source.length().toString() &&
                    record.getOrNull(6) == source.lastModified().toString()
            }.getOrDefault(false)
    }

    /** Return an unforgeable-by-call-site capability token for a verified artifact. */
    fun verifiedNativeArtifact(asset: OfflineModelAsset): VerifiedNativeModelArtifact? {
        if (!isVerifiedNativeArtifact(asset)) return null
        val digest = asset.nativeArtifactSha256 ?: return null
        val bytes = asset.nativeArtifactBytes ?: return null
        val sourceSha = asset.sha256 ?: return null
        val source = installedFile(asset)
        val profile = runCatching { GgufInspector.inspect(source).runtimeMemoryProfile }.getOrNull() ?: return null
        if (profile.directWeightBytes <= 0L || profile.convertedWeightBytes != 0L) return null
        return VerifiedNativeModelArtifact(
            assetId = asset.id,
            file = nativeArtifactFile(asset),
            sha256 = digest.lowercase(),
            bytes = bytes,
            sourceSha256 = sourceSha.lowercase(),
            mappedWeightBytes = profile.directWeightBytes
        )
    }

    /**
     * Convert the pinned GGUF to the exact native Q8_0 row layout used by the
     * packaged worker. No memory credit is granted until the complete output
     * digest and length match the independent Python oracle and an atomic
     * private marker binds it to the verified source GGUF.
     */
    suspend fun ensureNativeArtifact(asset: OfflineModelAsset): VerifiedNativeModelArtifact = withContext(Dispatchers.IO) {
        val coroutineContext = currentCoroutineContext()
        vaultMutex.withLock {
            val lockFile = File(modelDir, asset.filename + ".asmbin.lock")
            java.io.RandomAccessFile(lockFile, "rw").channel.use { lockChannel ->
                val fileLock = lockChannel.lock()
                try {
                    coroutineContext.ensureActive()
                    require(isVerifiedInstalledLocked(asset)) {
                "The pinned GGUF source is not fully verified; native conversion is refused."
            }
            if (isVerifiedNativeArtifact(asset)) return@withLock verifiedNativeArtifact(asset)
                ?: throw IllegalStateException("Verified native artifact could not produce its capability token.")

            val expectedDigest = asset.nativeArtifactSha256
                ?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
                ?: throw IllegalStateException("The model has no pinned native artifact digest.")
            val expectedBytes = asset.nativeArtifactBytes
                ?.takeIf { it > 0L }
                ?: throw IllegalStateException("The model has no pinned native artifact length.")
            val sourceFile = installedFile(asset)
            val sourceLength = sourceFile.length()
            val sourceModified = sourceFile.lastModified()
            val availableBytes = StatFs(modelDir.absolutePath).availableBytes
            require(availableBytes >= expectedBytes + MIN_FREE_BYTES) {
                "Not enough private storage to create the verified native model artifact."
            }

            val target = nativeArtifactFile(asset)
            val staging = File(modelDir, asset.filename + ".asmbin.staging")
            val marker = nativeArtifactMarker(asset)
            val markerTemp = File(modelDir, asset.filename + ".asmbin.verified.tmp")
            listOf(staging, File(modelDir, staging.name + ".converting"), target, marker, markerTemp)
                .forEach { stale -> if (stale.exists()) require(stale.delete()) {
                    "Could not clear an invalid native artifact temporary."
                } }

            try {
                val conversionSource = GgufInspector.inspectForNativeConversion(sourceFile)
                coroutineContext.ensureActive()
                val result = GgufToAsmbinConverter.convertQwen3Q8_0(
                    sourceFile = sourceFile,
                    source = conversionSource,
                    destination = staging,
                    maxSequenceLength = 4096
                )
                coroutineContext.ensureActive()
                require(sourceFile.length() == sourceLength && sourceFile.lastModified() == sourceModified) {
                    "The verified GGUF source changed during native conversion."
                }
                require(result.bytes == expectedBytes &&
                    result.sha256.equals(expectedDigest, ignoreCase = true)) {
                    "The native artifact does not match Friday's pinned independent SHA-256 and length."
                }
                AtomicModelFilePromoter.replace(staging, target)
                writeNativeVerifiedMarker(asset, result.sha256)
                check(isVerifiedNativeArtifact(asset)) {
                    "The native artifact verification marker did not validate after promotion."
                }
                verifiedNativeArtifact(asset)
                    ?: throw IllegalStateException("Verified native artifact could not produce its capability token.")
                    } catch (failure: Throwable) {
                        staging.delete()
                        File(modelDir, staging.name + ".converting").delete()
                        if (!isVerifiedNativeArtifact(asset)) {
                            target.delete()
                            marker.delete()
                            markerTemp.delete()
                        }
                        throw failure
                    }
                } finally {
                    fileLock.release()
                }
            }
        }
    }

    /**
     * Model filenames are catalog data, never user paths. Resolve the canonical
     * target before creating, deleting or promoting any vault file so a malformed
     * descriptor cannot escape the private model directory or follow a symlink.
     */
    private fun validateAssetPath(asset: OfflineModelAsset) {
        require(asset.id.matches(Regex("[A-Za-z0-9_.-]{1,80}")) && asset.id != "." && asset.id != "..") {
            "The model catalog ID is invalid."
        }
        require(
            asset.filename.matches(Regex("[A-Za-z0-9_.-]{1,180}")) &&
                !asset.filename.startsWith(".") &&
                asset.filename != ".."
        ) {
            "The model catalog filename is invalid."
        }
        val root = modelDir.canonicalFile
        listOf(
            "", ".downloading", ".importing", ".verified", ".verified.tmp",
            ".asmbin", ".asmbin.verified", ".asmbin.verified.tmp", ".asmbin.lock",
            ".asmbin.staging", ".asmbin.staging.converting"
        ).forEach { suffix ->
            val candidateName = asset.filename + suffix
            val candidate = File(root, candidateName).canonicalFile
            require(candidate.parentFile == root && candidate.name == candidateName) {
                "The model catalog filename must remain inside Friday's private model vault."
            }
        }
    }

    /** Fast marker/header check; the cryptographic digest is checked by isVerifiedInstalled. */
    fun isInstalled(asset: OfflineModelAsset): Boolean {
        val digest = asset.sha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) } ?: return false
        val target = installedFile(asset)
        val marker = verifiedMarker(asset)
        return target.isFile && matchesPinnedModelSize(target.length(), asset) &&
            hasGgufHeader(target) && marker.isFile &&
            runCatching {
                val record = marker.readLines()
                record.getOrNull(0).equals(digest, ignoreCase = true) &&
                    record.getOrNull(1) == runtimeValidationTag(asset) &&
                    record.getOrNull(2) == target.length().toString() &&
                    record.getOrNull(3) == target.lastModified().toString()
            }.getOrDefault(false)
    }

    /**
     * The full digest is verified before the private file is atomically promoted
     * and its marker is written. Re-hashing 1+ GB on every model wake is redundant
     * and can make model activation appear frozen; the private marker is the
     * durable result of that verification transaction.
     */
    suspend fun isVerifiedInstalled(asset: OfflineModelAsset): Boolean = withContext(Dispatchers.IO) {
        vaultMutex.withLock { isVerifiedInstalledLocked(asset) }
    }

    /**
     * Caller must already hold [vaultMutex]. Keeping the lock-aware operation
     * separate prevents a non-reentrant Mutex from deadlocking when import
     * checks whether the target is already installed.
     */
    private suspend fun isVerifiedInstalledLocked(asset: OfflineModelAsset): Boolean =
        isInstalled(asset) || recoverPromotedAsset(asset)

    /**
     * Reconcile the private vault on every model-library entry. This is deliberately
     * independent of a new picker/import action: a process death after the GGUF
     * rename must not leave a valid model invisible until the owner copies it again.
     */
    internal suspend fun reconcileInstalledModels(
        candidates: List<OfflineModelAsset> = OfflineModelCatalog.all
    ): List<OfflineModelAsset> = withContext(Dispatchers.IO) {
        vaultMutex.withLock {
            candidates.forEach(::validateAssetPath)
            if (mutableState.value.isActive) {
                return@withLock candidates.filter(::isInstalled)
            }
            // A process death can leave an uncommitted transfer/copy behind.
            // These files are never trusted or resumed; discard them before reconciliation.
            candidates.forEach { asset ->
                File(modelDir, asset.filename + ".importing").delete()
                File(modelDir, asset.filename + ".downloading").delete()
            }
            candidates.forEach { asset ->
                if (!isInstalled(asset)) recoverPromotedAsset(asset)
            }
            candidates.filter(::isInstalled)
        }
    }

    /** Recover only a complete, correctly headed file whose full pinned digest matches. */
    private suspend fun recoverPromotedAsset(asset: OfflineModelAsset): Boolean {
        if (isInstalled(asset)) return true
        val expected = asset.sha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) } ?: return false
        val target = installedFile(asset)
        if (!target.isFile || !matchesPinnedModelSize(target.length(), asset) || !hasGgufHeader(target)) {
            return false
        }

        val trace = ModelImportTrace.begin("Friday.ModelImport.ReconcileVault")
        return try {
            mutableState.value = OfflineModelInstallState(
                modelId = asset.id,
                importedBytes = 0,
                expectedBytes = target.length(),
                phase = OfflineModelInstallPhase.VERIFYING
            )
            val matches = matchesSha256(target, expected) { verified ->
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id,
                    importedBytes = verified,
                    expectedBytes = target.length(),
                    phase = OfflineModelInstallPhase.VERIFYING
                )
            }
            if (!matches) {
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id,
                    importedBytes = target.length(),
                    expectedBytes = target.length(),
                    error = "A private model file exists, but its SHA-256 does not match Friday's pinned catalog. It was not installed.",
                    phase = OfflineModelInstallPhase.FAILED
                )
                return false
            }
            try {
                validateRuntimeCompatibilityIfRequired(asset, target)
            } catch (failure: Exception) {
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id,
                    importedBytes = target.length(),
                    expectedBytes = target.length(),
                    error = failure.message ?: "The recovered model is not compatible with Friday's AArch64 worker.",
                    phase = OfflineModelInstallPhase.FAILED,
                    errorCode = "UNSUPPORTED_RUNTIME_MODEL",
                    failurePhase = OfflineModelInstallPhase.VERIFYING.name
                )
                return false
            }
            mutableState.value = mutableState.value.copy(phase = OfflineModelInstallPhase.PROMOTING)
            writeVerifiedMarker(asset, expected)
            check(isInstalled(asset)) {
                "Friday verified the existing model bytes but could not register the model in its private library."
            }
            mutableState.value = OfflineModelInstallState(
                modelId = asset.id,
                importedBytes = target.length(),
                expectedBytes = target.length(),
                installedPath = target.absolutePath,
                complete = true,
                phase = OfflineModelInstallPhase.COMPLETE
            )
            true
        } finally {
            ModelImportTrace.end("Friday.ModelImport.ReconcileVault", trace)
        }
    }

    fun availableStorageBytes(): Long = StatFs(modelDir.absolutePath).availableBytes

    /**
     * Download only a catalog-pinned asset after explicit owner confirmation.
     * The transfer is Wi-Fi/unmetered-only, bounded by the pinned byte count,
     * checksum-verified, GGUF-inspected and atomically promoted. Inference never
     * performs network access; this is a one-time provisioning operation.
     */
    suspend fun downloadPinnedAsset(
        asset: OfflineModelAsset,
        ownerConfirmed: Boolean
    ): File = operationController.execute("model.download", asset.id) {
        validateAssetPath(asset)
        require(pinnedAssets.any { it == asset }) {
            "This model is not in Friday's pinned download catalog."
        }
        vaultMutex.withLock {
            withContext(Dispatchers.IO) {
                val partial = File(modelDir, asset.filename + ".downloading")
                try {
                    require(ownerConfirmed) {
                        "An explicit owner confirmation is required before downloading model weights."
                    }
                    val expectedBytes = asset.expectedBytes?.takeIf { it > 0L }
                        ?: throw IllegalArgumentException("This model has no pinned download size.")
                    val expectedSha256 = asset.sha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
                        ?: throw IllegalArgumentException("Friday refuses to download a model without a pinned SHA-256 digest.")
                    require(asset.revision.matches(Regex("[0-9a-fA-F]{40}"))) {
                        "Friday refuses to download a model from a mutable source revision."
                    }
                    if (isVerifiedInstalledLocked(asset)) {
                        val installed = installedFile(asset)
                        commit { /* Existing verified installation is already committed. */ }
                        mutableState.value = OfflineModelInstallState(
                            modelId = asset.id, importedBytes = installed.length(),
                            expectedBytes = installed.length(), installedPath = installed.absolutePath,
                            complete = true, phase = OfflineModelInstallPhase.COMPLETE
                        )
                        return@withContext installed
                    }
                    val downloadNetwork = downloadNetworkPolicy.validatedUnmeteredWifiNetwork()
                        ?: throw IllegalStateException(
                            "Connect to validated, unmetered Wi-Fi to download this model. No mobile-data download was started."
                        )
                    check(availableStorageBytes() >= expectedBytes + MIN_FREE_BYTES) {
                        "Not enough private storage for this model plus Friday's safety reserve."
                    }
                    check(!partial.exists() || partial.delete()) {
                        "Friday could not clear an incomplete previous download."
                    }

                    stage("OPENING_SOURCE")
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, expectedBytes = expectedBytes,
                        phase = OfflineModelInstallPhase.OPENING_SOURCE
                    )
                    stage("DOWNLOADING")
                    var received = 0L
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, expectedBytes = expectedBytes,
                        phase = OfflineModelInstallPhase.DOWNLOADING
                    )
                    val downloaded = pinnedDownloader.download(asset, partial, expectedBytes, downloadNetwork) { bytes ->
                        received = bytes
                        reportProgress(bytes, expectedBytes)
                        mutableState.value = OfflineModelInstallState(
                            modelId = asset.id, importedBytes = bytes, expectedBytes = expectedBytes,
                            phase = OfflineModelInstallPhase.DOWNLOADING
                        )
                    }
                    check(downloaded == expectedBytes && received == expectedBytes &&
                        matchesPinnedModelSize(partial.length(), asset)
                    ) {
                        "The model download was incomplete or did not match Friday's pinned byte count."
                    }
                    check(hasGgufHeader(partial)) {
                        "The downloaded file is not a valid GGUF model (missing GGUF header)."
                    }

                    stage("VERIFYING")
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, importedBytes = expectedBytes, expectedBytes = expectedBytes,
                        phase = OfflineModelInstallPhase.VERIFYING
                    )
                    verify("The downloaded model SHA-256 does not match Friday's pinned asset.") {
                        matchesSha256(partial, expectedSha256) { verified ->
                            reportProgress(verified, expectedBytes)
                            mutableState.value = OfflineModelInstallState(
                                modelId = asset.id, importedBytes = verified, expectedBytes = expectedBytes,
                                phase = OfflineModelInstallPhase.VERIFYING
                            )
                        }
                    }
                    validateRuntimeCompatibilityIfRequired(asset, partial)
                    currentCoroutineContext().ensureActive()

                    stage("PROMOTING")
                    val target = installedFile(asset)
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, importedBytes = expectedBytes, expectedBytes = expectedBytes,
                        phase = OfflineModelInstallPhase.PROMOTING
                    )
                    commit {
                        AtomicModelFilePromoter.replace(partial, target)
                        writeVerifiedMarker(asset, expectedSha256)
                        check(target.isFile && target.length() == expectedBytes && isInstalled(asset)) {
                            "Friday verified the download but could not commit the installed model."
                        }
                    }
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, importedBytes = target.length(), expectedBytes = target.length(),
                        installedPath = target.absolutePath, complete = true,
                        phase = OfflineModelInstallPhase.COMPLETE
                    )
                    target
                } catch (cancelled: CancellationException) {
                    partial.delete()
                    val lastState = mutableState.value
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, importedBytes = lastState.importedBytes,
                        expectedBytes = lastState.expectedBytes,
                        error = "Download cancelled. The incomplete file was discarded; the previous installed model was left untouched.",
                        phase = OfflineModelInstallPhase.CANCELLED,
                        errorCode = "DOWNLOAD_CANCELLED",
                        failurePhase = lastState.phase.name
                    )
                    throw cancelled
                } catch (failure: Exception) {
                    partial.delete()
                    val lastState = mutableState.value
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id, importedBytes = lastState.importedBytes,
                        expectedBytes = lastState.expectedBytes,
                        error = failure.message ?: "Pinned model download failed.",
                        phase = OfflineModelInstallPhase.FAILED,
                        errorCode = classifyImportFailure(failure, lastState.phase),
                        failurePhase = lastState.phase.name
                    )
                    throw failure
                }
            }
        }
    }

    /**
     * Import phases are visible independently. Hash verification reports its own
     * byte progress and checks cancellation; reaching 100% copy is not completion.
     */
    suspend fun importFromUri(uri: Uri, asset: OfflineModelAsset): File = operationController.execute("model.import", asset.id) {
        validateAssetPath(asset)
        require(pinnedAssets.any { it == asset }) {
            "Only a model in Friday's pinned catalog can be imported."
        }
        vaultMutex.withLock {
        withContext(Dispatchers.IO) {
        val partial = File(modelDir, asset.filename + ".importing")
        try {
            stage("OPENING_SOURCE")
            mutableState.value = OfflineModelInstallState(modelId = asset.id, phase = OfflineModelInstallPhase.OPENING_SOURCE)
            require(uri.scheme == "content" || uri.scheme == "file") {
                "Choose a local document from device storage; network URLs are not accepted."
            }
            val expectedSha256 = asset.sha256?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
                ?: throw IllegalArgumentException("Friday refuses to install a model without a pinned SHA-256 digest.")

            // Recover a model whose bytes were atomically promoted but whose verified
            // marker was not committed (for example, if the process died between the
            // two filesystem operations). Never make the user copy another gigabyte
            // when the already-private target itself passes the pinned digest.
            val existingTarget = installedFile(asset)
            if (existingTarget.isFile &&
                matchesPinnedModelSize(existingTarget.length(), asset) &&
                hasGgufHeader(existingTarget) &&
                !isInstalled(asset)
            ) {
                val recoveryTrace = ModelImportTrace.begin("Friday.ModelImport.RecoverPromotedFile")
                try {
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id,
                        importedBytes = existingTarget.length(),
                        expectedBytes = existingTarget.length(),
                        phase = OfflineModelInstallPhase.VERIFYING
                    )
                    verify("An existing private model file failed Friday's pinned SHA-256 recovery check.") {
                        matchesSha256(existingTarget, expectedSha256) { verified ->
                            reportProgress(verified, existingTarget.length())
                            mutableState.value = OfflineModelInstallState(
                                modelId = asset.id,
                                importedBytes = verified,
                                expectedBytes = existingTarget.length(),
                                phase = OfflineModelInstallPhase.VERIFYING
                            )
                        }
                    }
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id,
                        importedBytes = existingTarget.length(),
                        expectedBytes = existingTarget.length(),
                        phase = OfflineModelInstallPhase.PROMOTING
                    )
                    validateRuntimeCompatibilityIfRequired(asset, existingTarget)
                    mutableState.value = mutableState.value.copy(phase = OfflineModelInstallPhase.PROMOTING)
                    commit {
                        writeVerifiedMarker(asset, expectedSha256)
                        check(isInstalled(asset)) {
                            "Friday verified the existing model bytes but could not commit the installed-model marker."
                        }
                    }
                    mutableState.value = OfflineModelInstallState(
                        modelId = asset.id,
                        importedBytes = existingTarget.length(),
                        expectedBytes = existingTarget.length(),
                        installedPath = existingTarget.absolutePath,
                        complete = true,
                        phase = OfflineModelInstallPhase.COMPLETE
                    )
                    return@withContext existingTarget
                } finally {
                    ModelImportTrace.end("Friday.ModelImport.RecoverPromotedFile", recoveryTrace)
                }
            }

            if (isVerifiedInstalledLocked(asset)) {
                val installed = installedFile(asset)
                verify("The existing model no longer satisfies Friday's installed-model checks.") { isInstalled(asset) }
                commit { /* Existing verified installation is already committed. */ }
                mutableState.value = OfflineModelInstallState(
                    modelId = asset.id, importedBytes = installed.length(), expectedBytes = installed.length(),
                    installedPath = installed.absolutePath, complete = true, phase = OfflineModelInstallPhase.COMPLETE
                )
                return@withContext installed
            }

            // Avoid provider metadata queries before opening the stream; some document providers block here.
            // Admit against the catalog minimum and enforce free space continuously while streaming.
            val requiredBytes = (asset.expectedBytes ?: asset.expectedMinimumBytes) + MIN_FREE_BYTES
            check(availableStorageBytes() >= requiredBytes) {
                "Not enough private storage for this model plus Friday's safety reserve."
            }
            check(!partial.exists() || partial.delete()) { "Friday could not clear an incomplete previous import." }

            val coroutineContext = currentCoroutineContext()
            val openTrace = ModelImportTrace.begin("Friday.ModelImport.OpenSource")
            val source = try {
                withTimeout(SOURCE_OPEN_TIMEOUT_MS) { openSourceStream(uri) }
            } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                throw IOException("Android's document provider did not open the selected model within 45 seconds.", timeout)
            } finally {
                ModelImportTrace.end("Friday.ModelImport.OpenSource", openTrace)
            }
            stage("COPYING")
            mutableState.value = OfflineModelInstallState(modelId = asset.id, phase = OfflineModelInstallPhase.COPYING)
            var copied = 0L
            val copyTrace = ModelImportTrace.begin("Friday.ModelImport.Copy")
            try {
                source.use { input ->
                    FileOutputStream(partial, false).use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        var nextStorageCheck = STORAGE_CHECK_BYTES
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = readModelChunk(input, buffer)
                            if (count < 0) break
                            if (copied + count >= nextStorageCheck) {
                                check(availableStorageBytes() >= MIN_FREE_BYTES + count) {
                                    "Private storage ran low during model import; the partial copy was stopped safely."
                                }
                                nextStorageCheck = copied + count + STORAGE_CHECK_BYTES
                            }
                            output.write(buffer, 0, count)
                            copied += count
                            reportProgress(copied)
                            mutableState.value = OfflineModelInstallState(
                                modelId = asset.id, importedBytes = copied,
                                expectedBytes = asset.expectedBytes ?: -1L,
                                phase = OfflineModelInstallPhase.COPYING
                            )
                        }
                        output.fd.sync()
                    }
                }
            } finally {
                ModelImportTrace.end("Friday.ModelImport.Copy", copyTrace)
            }

            check(copied >= asset.expectedMinimumBytes) {
                "The selected model file is smaller than Friday's pinned asset."
            }
            asset.expectedBytes?.let { expected ->
                check(copied == expected) {
                    "The selected model file size does not match Friday's pinned catalog."
                }
            }
            check(hasGgufHeader(partial)) { "The selected file is not a valid GGUF model (missing GGUF header)." }

            mutableState.value = OfflineModelInstallState(
                modelId = asset.id, expectedBytes = copied, phase = OfflineModelInstallPhase.VERIFYING
            )
            val verifyTrace = ModelImportTrace.begin("Friday.ModelImport.VerifySha256")
            try {
                verify("The selected model SHA-256 does not match Friday's pinned asset. Re-select the exact catalog file; the incomplete copy was rejected.") {
                    matchesSha256(partial, expectedSha256) { verified ->
                        reportProgress(verified, copied)
                        mutableState.value = OfflineModelInstallState(
                            modelId = asset.id, importedBytes = verified, expectedBytes = copied,
                            phase = OfflineModelInstallPhase.VERIFYING
                        )
                    }
                }
            } finally {
                ModelImportTrace.end("Friday.ModelImport.VerifySha256", verifyTrace)
            }
            validateRuntimeCompatibilityIfRequired(asset, partial)

            coroutineContext.ensureActive()
            mutableState.value = OfflineModelInstallState(
                modelId = asset.id, importedBytes = copied, expectedBytes = copied,
                phase = OfflineModelInstallPhase.PROMOTING
            )
            val target = installedFile(asset)
            val promoteTrace = ModelImportTrace.begin("Friday.ModelImport.AtomicPromote")
            try {
                commit {
                    AtomicModelFilePromoter.replace(partial, target)
                    writeVerifiedMarker(asset, expectedSha256)
                    // Verify the final, discoverable vault state—not just the
                    // temporary file's digest—before declaring import successful.
                    check(target.isFile && target.length() == copied && isInstalled(asset)) {
                        "Friday copied and hashed the model but failed to commit it into the installed model library."
                    }
                }
            } finally {
                ModelImportTrace.end("Friday.ModelImport.AtomicPromote", promoteTrace)
            }
            mutableState.value = OfflineModelInstallState(
                modelId = asset.id, importedBytes = target.length(), expectedBytes = target.length(),
                installedPath = target.absolutePath, complete = true, phase = OfflineModelInstallPhase.COMPLETE
            )
            target
        } catch (cancelled: CancellationException) {
            partial.delete()
            // Preserve the last observed phase counters. Resetting them to zero
            // made a failure after a multi-gigabyte copy look like a pre-copy failure.
            val lastState = mutableState.value
            mutableState.value = OfflineModelInstallState(
                modelId = asset.id,
                importedBytes = lastState.importedBytes,
                expectedBytes = lastState.expectedBytes,
                error = "Import cancelled. The incomplete file was discarded; the previous installed model was left untouched.",
                phase = OfflineModelInstallPhase.CANCELLED,
                errorCode = "IMPORT_CANCELLED",
                failurePhase = lastState.phase.name
            )
            throw cancelled
        } catch (failure: Exception) {
            partial.delete()
            // Keep byte counts and the last known phase progress for diagnostics.
            // A FAILED snapshot must not erase evidence about how far the import got.
            val lastState = mutableState.value
            mutableState.value = OfflineModelInstallState(
                modelId = asset.id,
                importedBytes = lastState.importedBytes,
                expectedBytes = lastState.expectedBytes,
                error = failure.message ?: "Local model import failed.",
                phase = OfflineModelInstallPhase.FAILED,
                errorCode = classifyImportFailure(failure, lastState.phase),
                failurePhase = lastState.phase.name
            )
            throw failure
        }
        }
        }
    }

    fun remove(asset: OfflineModelAsset): Boolean {
        val target = installedFile(asset)
        val partial = File(modelDir, asset.filename + ".importing")
        val downloadPartial = File(modelDir, asset.filename + ".downloading")
        val marker = verifiedMarker(asset)
        val native = nativeArtifactFile(asset)
        val nativeMarker = nativeArtifactMarker(asset)
        val nativeStaging = File(modelDir, asset.filename + ".asmbin.staging")
        val nativeConverting = File(modelDir, nativeStaging.name + ".converting")
        val nativeMarkerTemp = File(modelDir, asset.filename + ".asmbin.verified.tmp")
        val targetRemoved = !target.exists() || target.delete()
        val partialRemoved = !partial.exists() || partial.delete()
        val downloadPartialRemoved = !downloadPartial.exists() || downloadPartial.delete()
        val markerRemoved = !marker.exists() || marker.delete()
        val nativeRemoved = listOf(native, nativeMarker, nativeStaging, nativeConverting, nativeMarkerTemp)
            .all { !it.exists() || it.delete() }
        if (mutableState.value.modelId == asset.id) mutableState.value = OfflineModelInstallState()
        return targetRemoved && partialRemoved && downloadPartialRemoved && markerRemoved && nativeRemoved
    }

    /**
     * Opens through Android's cancellation-aware descriptor API. The opener runs
     * on a dedicated daemon thread so a provider IPC cannot pin the import coroutine.
     * Timeout/cancellation signals are forwarded to the DocumentsProvider and the
     * descriptor stream is closed if the suspended caller no longer accepts it.
     */
    private fun classifyImportFailure(
        failure: Exception,
        phase: OfflineModelInstallPhase
    ): String {
        val message = failure.message.orEmpty().lowercase()
        return when {
            message.contains("owner confirmation") -> "OWNER_CONFIRMATION_REQUIRED"
            message.contains("unmetered wi-fi") -> "UNMETERED_NETWORK_REQUIRED"
            failure is SecurityException -> "SOURCE_ACCESS_DENIED"
            message.contains("redirect") -> "UNTRUSTED_MODEL_REDIRECT"
            message.contains("http ") -> "MODEL_SOURCE_HTTP_FAILURE"
            message.contains("content-length") -> "MODEL_SOURCE_LENGTH_MISMATCH"
            message.contains("download was incomplete") || message.contains("exceeded friday's pinned byte limit") ->
                "MODEL_DOWNLOAD_INCOMPLETE"
            message.contains("aarch64 worker") || message.contains("runtime memory estimate") ->
                "UNSUPPORTED_RUNTIME_MODEL"
            message.contains("did not open") && message.contains("45 seconds") -> "SOURCE_OPEN_TIMEOUT"
            message.contains("stopped delivering bytes") -> "SOURCE_READ_TIMEOUT"
            message.contains("pinned sha-256 digest") -> "PINNED_DIGEST_NOT_CONFIGURED"
            message.contains("sha-256") -> "SHA256_MISMATCH"
            message.contains("missing gguf header") -> "INVALID_GGUF_HEADER"
            message.contains("smaller than friday") -> "MODEL_FILE_TOO_SMALL"
            message.contains("not enough private storage") || message.contains("storage ran low") ->
                "INSUFFICIENT_PRIVATE_STORAGE"
            message.contains("could not open") || phase == OfflineModelInstallPhase.OPENING_SOURCE ->
                "SOURCE_OPEN_FAILED"
            phase == OfflineModelInstallPhase.PROMOTING -> "MODEL_PROMOTION_FAILED"
            failure is IOException -> "MODEL_IO_FAILURE"
            else -> "MODEL_IMPORT_FAILED"
        }
    }

    private suspend fun openSourceStream(uri: Uri): java.io.InputStream =
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            val opener = Thread({
                var descriptor: AssetFileDescriptor? = null
                var stream: java.io.InputStream? = null
                try {
                    // Prefer AssetFileDescriptor so providers that expose a bounded
                    // document range retain their offset/length semantics. Some
                    // providers implement openFileDescriptor but not openAssetFile;
                    // fall back to that API rather than failing an otherwise readable
                    // user-selected document.
                    val opened = try {
                        val openedDescriptor = appContext.contentResolver.openAssetFileDescriptor(uri, "r", cancellation)
                            ?: throw IOException("Android could not open the selected local model document.")
                        descriptor = openedDescriptor
                        openedDescriptor.createInputStream().also {
                            descriptor = null // AutoCloseInputStream now owns the descriptor.
                        }
                    } catch (assetFailure: Exception) {
                        if (cancellation.isCanceled) throw assetFailure
                        runCatching { descriptor?.close() }
                        descriptor = null
                        val fileDescriptor = try {
                            appContext.contentResolver.openFileDescriptor(uri, "r", cancellation)
                        } catch (fileFailure: Exception) {
                            fileFailure.addSuppressed(assetFailure)
                            throw IOException(
                                "Android's selected document provider could not open this model for reading.",
                                fileFailure
                            )
                        } ?: throw IOException("Android could not open the selected local model document.", assetFailure)
                        android.os.ParcelFileDescriptor.AutoCloseInputStream(fileDescriptor)
                    }
                    stream = opened
                    continuation.resume(opened) { _, value, _ -> runCatching { value.close() } }
                    stream = null
                } catch (failure: Exception) {
                    if (continuation.isActive) continuation.resumeWith(Result.failure(failure))
                } finally {
                    runCatching { descriptor?.close() }
                    runCatching { stream?.close() }
                }
            }, "Friday-Model-Source-Open").apply { isDaemon = true }
            continuation.invokeOnCancellation {
                cancellation.cancel()
                opener.interrupt()
            }
            opener.start()
        }
    private suspend fun matchesSha256(
        file: File, expected: String, onProgress: ((Long) -> Unit)? = null
    ): Boolean {
        val coroutineContext = currentCoroutineContext()
        val digest = MessageDigest.getInstance("SHA-256")
        var processed = 0L
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                coroutineContext.ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
                processed += count
                onProgress?.invoke(processed)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.equals(expected, ignoreCase = true)
    }

    private fun hasGgufHeader(file: File): Boolean {
        if (!file.isFile || file.length() < 4) return false
        return file.inputStream().use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 &&
                header[0] == 'G'.code.toByte() && header[1] == 'G'.code.toByte() &&
                header[2] == 'U'.code.toByte() && header[3] == 'F'.code.toByte()
        }
    }

    private fun runtimeValidationTag(asset: OfflineModelAsset): String =
        if (asset.id in runtimeCompatibilityAssetIds) "aarch64-runtime-v1" else "structure-only-v1"

    /** Inspect the pinned model without loading its tensor payloads into memory. */
    private fun validateRuntimeCompatibilityIfRequired(asset: OfflineModelAsset, file: File) {
        if (asset.id !in runtimeCompatibilityAssetIds) return
        val inspection = GgufInspector.inspect(file)
        val rejection = Aarch64GgufRuntimeCapabilities.rejectionReason(inspection)
        require(rejection == null) {
            "The GGUF is not compatible with Friday's packaged AArch64 worker: ${rejection ?: "unsupported model"}"
        }
        require(inspection.runtimeMemoryProfile.hasCompleteEstimate) {
            "The GGUF runtime memory estimate is incomplete; Friday refuses to install it."
        }
    }

    private fun writeVerifiedMarker(asset: OfflineModelAsset, digest: String) {
        val target = installedFile(asset)
        val record = listOf(
            digest.lowercase(),
            runtimeValidationTag(asset),
            target.length().toString(),
            target.lastModified().toString()
        ).joinToString("\n", postfix = "\n")
        val markerTemp = File(modelDir, asset.filename + ".verified.tmp")
        FileOutputStream(markerTemp, false).use { output ->
            output.write(record.toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        AtomicModelFilePromoter.replace(markerTemp, verifiedMarker(asset))
    }

    private fun verifiedMarker(asset: OfflineModelAsset): File {
        validateAssetPath(asset)
        return File(modelDir, asset.filename + ".verified")
    }

    private fun nativeArtifactMarker(asset: OfflineModelAsset): File {
        validateAssetPath(asset)
        return File(modelDir, asset.filename + ".asmbin.verified")
    }

    private fun nativeArtifactValidationTag(asset: OfflineModelAsset): String =
        "qwen3-q8-asmbin-v2:" + asset.sha256 + ":" + asset.nativeArtifactSha256 + ":" + asset.nativeArtifactBytes

    private fun writeNativeVerifiedMarker(asset: OfflineModelAsset, digest: String) {
        val source = installedFile(asset)
        val target = nativeArtifactFile(asset)
        val record = listOf(
            digest.lowercase(),
            nativeArtifactValidationTag(asset),
            target.length().toString(),
            target.lastModified().toString(),
            asset.sha256.orEmpty().lowercase(),
            source.length().toString(),
            source.lastModified().toString()
        ).joinToString("\n", postfix = "\n")
        val markerTemp = File(modelDir, asset.filename + ".asmbin.verified.tmp")
        FileOutputStream(markerTemp, false).use { output ->
            output.write(record.toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        AtomicModelFilePromoter.replace(markerTemp, nativeArtifactMarker(asset))
    }

    companion object {
        @Volatile private var sharedInstance: OfflineModelLibrary? = null

        /** One process-wide importer so the model screen and inspector observe identical live state. */
        fun shared(context: Context): OfflineModelLibrary =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: OfflineModelLibrary(context.applicationContext).also {
                    sharedInstance = it
                }
            }

        private const val MIN_FREE_BYTES = 128L * 1024L * 1024L
        private const val BUFFER_BYTES = 1024 * 1024
        private const val STORAGE_CHECK_BYTES = 32L * 1024L * 1024L
        private const val SOURCE_OPEN_TIMEOUT_MS = 45_000L
        private const val SOURCE_READ_IDLE_TIMEOUT_MS = 120_000L
    }
}



/**
 * A provider may ignore thread interruption while blocked in read(). Closing the
 * active stream on timeout/cancellation is the second half of cancellation: it
 * releases provider pipes and prevents a hidden read from surviving a failed import.
 */
internal suspend fun readModelChunk(input: java.io.InputStream, buffer: ByteArray): Int {
    return try {
        withTimeout(120_000L) {
            suspendCancellableCoroutine { continuation ->
                val worker = java.util.concurrent.atomic.AtomicReference<Thread?>()
                continuation.invokeOnCancellation {
                    // Close from the cancelling coroutine, not from the blocked reader.
                    // Some document providers ignore Thread.interrupt() until their
                    // underlying pipe/descriptor is closed.
                    runCatching { input.close() }
                    worker.get()?.interrupt()
                }
                Dispatchers.IO.dispatch(continuation.context) {
                    worker.set(Thread.currentThread())
                    if (!continuation.isActive) {
                        runCatching { input.close() }
                        return@dispatch
                    }
                    try {
                        continuation.resumeWith(Result.success(input.read(buffer)))
                    } catch (failure: Exception) {
                        if (continuation.isActive) {
                            continuation.resumeWith(Result.failure(failure))
                        }
                    }
                }
            }
        }
    } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
        runCatching { input.close() }
        throw IOException("The model source stopped delivering bytes for 120 seconds.", timeout)
    } catch (cancelled: CancellationException) {
        runCatching { input.close() }
        throw cancelled
    }
}

/** Cross-thread, bounded trace spans for suspendable model-import phases (API 29+). */
internal object ModelImportTrace {
    private val nextCookie = AtomicInteger(1)

    fun begin(name: String): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return INVALID_COOKIE
        val cookie = nextCookie.getAndIncrement()
        Trace.beginAsyncSection(name, cookie)
        return cookie
    }

    fun end(name: String, cookie: Int) {
        if (cookie == INVALID_COOKIE || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        Trace.endAsyncSection(name, cookie)
    }

    private const val INVALID_COOKIE = -1
}

/** Same-directory atomic replacement; an interrupted import never damages the installed model. */
internal object AtomicModelFilePromoter {
    fun replace(partial: File, target: File) {
        target.parentFile?.mkdirs()
        try {
            java.nio.file.Files.move(
                partial.toPath(), target.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: java.nio.file.AtomicMoveNotSupportedException) {
            throw IOException("Atomic model replacement is not supported.", failure)
        }
    }
}
