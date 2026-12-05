package ai.friday.assistant.voice

import android.content.Context
import android.util.Log
import ai.friday.assistant.failure.FailureCategory
import ai.friday.assistant.failure.FailureReport
import ai.friday.assistant.failure.FailureSeverity
import ai.friday.assistant.genome.Genome
import ai.friday.assistant.genome.ResourceBudget
import ai.friday.assistant.resource.ResourceGovernor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "VoiceModelManager"

/**
 * R2 — voice model lifecycle inside the `:voice` habitat.
 *
 * The demand-paging mechanism studied from the Voicebox archive applied to
 * Friday: models are downloaded lazily on first use, resident only while
 * requested, tracked by [ModelState], admitted through the shared
 * [ResourceGovernor] (never a second governor), and reported to the failure
 * surface on any download/extract/load failure.
 *
 * A model is NOT loaded merely because it exists on disk.
 */
class VoiceModelManager(
    private val context: Context,
    private val governor: ResourceGovernor?,
    private val scope: CoroutineScope,
    /** Returns a denial reason when the adaptive host policy refuses this model. */
    private val admissionGate: ((VoiceModelEntry) -> String?)? = null,
    private val onFailure: (FailureReport) -> Unit = {}
) {

    enum class ModelState { UNKNOWN, NOT_PRESENT, DOWNLOADING, READY, ACTIVE, IDLE, FAILED }

    data class ModelStatus(
        val modelId: String,
        val state: ModelState = ModelState.UNKNOWN,
        val present: Boolean = false,
        val memoryMb: Long = 0,
        val activeRequests: Int = 0,
        val lastUsedMs: Long = 0,
        val error: String? = null
    )

    private val statuses = ConcurrentHashMap<String, MutableStateFlow<ModelStatus>>()
    private val refcounts = ConcurrentHashMap<String, AtomicInteger>()
    private val downloads = Mutex()
    private val modelDirs = ConcurrentHashMap<String, File>()

    val modelsDir: File by lazy {
        File(context.filesDir, "voice/models").apply { mkdirs() }
    }

    private fun status(id: String): MutableStateFlow<ModelStatus> =
        statuses.getOrPut(id) {
            MutableStateFlow(ModelStatus(modelId = id, present = isPresent(id)))
        }

    fun statusFlow(id: String): StateFlow<ModelStatus> = status(id).asStateFlow()

    fun isPresent(id: String): Boolean {
        val entry = VoiceModelManifest.byId(id) ?: return false
        val dir = modelDirFor(entry)
        return containsRequiredFiles(dir, entry)
    }

    private fun containsRequiredFiles(dir: File, entry: VoiceModelEntry): Boolean {
        val primary = listOf(entry.modelFile, entry.tokensFile, entry.voicesFile)
            .filter { it.isNotBlank() }
        return (primary + entry.requiredFiles).distinct().all { File(dir, it).exists() }
    }

    private fun modelDirFor(entry: VoiceModelEntry): File = File(modelsDir, entry.id)

    /** All files present for [entry] (model + tokens + voices). */
    fun modelFiles(entry: VoiceModelEntry): Map<String, File>? {
        val dir = modelDirFor(entry)
        if (!containsRequiredFiles(dir, entry)) return null
        return mapOf(
            "model" to File(dir, entry.modelFile),
            "tokens" to File(dir, entry.tokensFile),
            "voices" to File(dir, entry.voicesFile)
        )
    }

    /**
     * Bring [entry] into an acquired (active) state: download if needed, admit
     * through the resource governor, refcount++, update state. Returns the
     * model directory, or a failure explaining why (download/disk/admission).
     */
    suspend fun acquire(entry: VoiceModelEntry): Result<File> = withContext(Dispatchers.IO) {
        val s = status(entry.id)
        // Serialize admission, download and refcounting. A native model already
        // resident in a provider cache owns its memory lease; subsequent uses
        // only increment the reference count instead of reserving RAM twice.
        downloads.withLock {
            val alreadyActive = s.value.activeRequests > 0
            if (!alreadyActive) {
                val adaptiveDenial = admissionGate?.invoke(entry)
                if (!adaptiveDenial.isNullOrBlank()) {
                    s.update { it.copy(state = ModelState.FAILED, error = adaptiveDenial) }
                    return@withLock Result.failure(IllegalStateException(adaptiveDenial))
                }
            }

            val dir = modelDirFor(entry)
            if (!isPresent(entry.id)) {
                if (alreadyActive) {
                    s.update { it.copy(state = ModelState.FAILED, error = "active model files disappeared") }
                    return@withLock Result.failure(IllegalStateException("active voice model ${entry.id} is incomplete"))
                }
                s.update { it.copy(state = ModelState.DOWNLOADING, error = null) }
                val downloaded = downloadAndExtract(entry)
                if (downloaded.isFailure) {
                    val failure = downloaded.exceptionOrNull() ?: IllegalStateException("voice model ${entry.id} download failed")
                    s.update { it.copy(state = ModelState.FAILED, error = failure.message) }
                    return@withLock Result.failure(failure)
                }
            }

            if (!containsRequiredFiles(dir, entry)) {
                s.update { it.copy(state = ModelState.FAILED, error = "one or more required model files are missing after download") }
                return@withLock Result.failure(IllegalStateException("model files missing after download"))
            }

            if (!alreadyActive) {
                governor?.requestAdmission(
                    Genome(
                        id = "voice_model_${entry.id}",
                        resourceBudget = ResourceBudget(
                            maxMemoryMb = entry.expectedRamMb,
                            maxCpuPercent = entry.expectedCpuPercent
                        )
                    ),
                    caller = admissionKey(entry.id)
                )
            }

            val refs = refcounts.getOrPut(entry.id) { AtomicInteger(0) }
            val activeRequests = refs.incrementAndGet()
            s.update {
                it.copy(
                    state = ModelState.ACTIVE,
                    present = true,
                    memoryMb = entry.expectedRamMb,
                    activeRequests = activeRequests,
                    lastUsedMs = System.currentTimeMillis(),
                    error = null
                )
            }
            Result.success(dir)
        }
    }

    /** Decrement a request's hold on [entry]; drops to IDLE when no one holds it. */
    fun release(entry: VoiceModelEntry) {
        val refs = refcounts.getOrPut(entry.id) { AtomicInteger(0) }
        val n = refs.decrementAndGet().coerceAtLeast(0)
        val s = status(entry.id)
        s.update {
            it.copy(
                state = if (n == 0) ModelState.IDLE else ModelState.ACTIVE,
                activeRequests = n,
                lastUsedMs = System.currentTimeMillis()
            )
        }
        if (n == 0) {
            governor?.release(admissionKey(entry.id))
        }
    }

    /**
     * Explicitly unload [entry] (e.g. on habitat suspend). [onModelUnloaded]
     * lets the provider drop the native instance before state settles.
     */
    fun unload(entry: VoiceModelEntry, onModelUnloaded: (() -> Unit)? = null) {
        val s = status(entry.id)
        if (s.value.activeRequests > 0) return
        onModelUnloaded?.invoke()
        governor?.release(admissionKey(entry.id))
        refcounts[entry.id]?.set(0)
        s.update { it.copy(state = ModelState.READY, activeRequests = 0, memoryMb = 0) }
    }

    private fun admissionKey(id: String) = "voice_model_$id"

    // ─────────────────────────────────────────────── download + extract

    private fun downloadAndExtract(entry: VoiceModelEntry): Result<File> {
        val target = modelDirFor(entry)
        val tmpArchive = File(modelsDir, "${entry.id}.downloading")
        val tmpExtract = File(modelsDir, "${entry.id}.extracting")
        return try {
            tmpArchive.delete(); tmpExtract.deleteRecursively()
            // Stream download (GitHub asset URL 302-redirects; HttpURLConnection follows).
            val conn = (URL(entry.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 30_000
                readTimeout = 120_000
                setInstanceFollowRedirects(true)
            }
            val code = conn.responseCode
            if (code !in 200..399) {
                conn.disconnect()
                return Result.failure(RuntimeException("download ${entry.id} HTTP $code"))
            }
            conn.inputStream.use { input ->
                FileOutputStream(tmpArchive).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var n = input.read(buffer)
                    while (n > 0) {
                        out.write(buffer, 0, n)
                        n = input.read(buffer)
                    }
                }
            }
            conn.disconnect()

            entry.archiveSha256?.let { expected ->
                val digest = MessageDigest.getInstance("SHA-256")
                FileInputStream(tmpArchive).use { input ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        digest.update(buffer, 0, n)
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
                check(actual.equals(expected, ignoreCase = true)) {
                    "SHA-256 mismatch for voice model archive ${entry.id}"
                }
            }

            // Most voice packs are tar.bz2. Small standalone ONNX models
            // (such as Silero VAD) use the same checksum-verified acquisition path.
            tmpExtract.mkdirs()
            if (entry.archiveFileName.endsWith(".onnx") && entry.modelFile == entry.archiveFileName) {
                tmpArchive.copyTo(File(tmpExtract, entry.modelFile), overwrite = true)
            } else {
                // Archive root is one top-level directory. Strip only that first
                // segment and preserve nested provider data beneath it.
                FileInputStream(tmpArchive).use { fis ->
                    BZip2CompressorInputStream(BufferedInputStream(fis)).use { bz ->
                        TarArchiveInputStream(bz).use { tar ->
                            var entryStream = tar.nextEntry
                            while (entryStream != null) {
                                val relative = entryStream.name.split('/').drop(1).joinToString("/")
                                if (relative.isNotEmpty() && !relative.startsWith("test_wavs/")) {
                                    val outFile = File(tmpExtract, relative)
                                    if (entryStream.isDirectory) {
                                        outFile.mkdirs()
                                    } else {
                                        outFile.parentFile?.mkdirs()
                                        FileOutputStream(outFile).use { out ->
                                            tar.copyTo(out, 64 * 1024)
                                        }
                                    }
                                }
                                entryStream = tar.nextEntry
                            }
                        }
                    }
                }
            }
            tmpArchive.delete()
            if (containsRequiredFiles(tmpExtract, entry)) {
                target.deleteRecursively()
                if (!tmpExtract.renameTo(target)) {
                    target.mkdirs()
                    tmpExtract.copyRecursively(target, overwrite = true)
                    tmpExtract.deleteRecursively()
                }
                onFailure(
                    FailureReport(
                        subsystem = "VOICE_MODEL",
                        operation = "download",
                        severity = FailureSeverity.INFO,
                        category = FailureCategory.MODEL,
                        message = "voice model ${entry.id} downloaded (${entry.sizeMb}MB)",
                        recoverability = ai.friday.assistant.failure.Recoverability.NONE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.NONE
                    )
                )
                Result.success(target)
            } else {
                tmpExtract.deleteRecursively()
                Result.failure(RuntimeException("extract of ${entry.id} produced no model file"))
            }
        } catch (e: Exception) {
            tmpArchive.delete(); tmpExtract.deleteRecursively()
            onFailure(
                FailureReport(
                    subsystem = "VOICE_MODEL",
                    operation = "download",
                    severity = FailureSeverity.RECOVERABLE,
                    category = FailureCategory.MODEL,
                    message = "voice model ${entry.id} download failed: ${e.message}",
                    recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                    recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY_WITH_BACKOFF
                )
            )
            Result.failure(e)
        }
    }

    /** Disk footprint of all acquired voice models (MB). */
    fun diskUsageMb(): Long = modelsDir.walkTopDown()
        .filter { it.isFile }
        .sumOf { it.length() } / (1024 * 1024)
}
