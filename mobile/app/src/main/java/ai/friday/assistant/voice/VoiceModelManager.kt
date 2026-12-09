package ai.friday.assistant.voice

import android.content.Context
import ai.friday.assistant.failure.FailureReport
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
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * R2 — voice model lifecycle inside the `:voice` habitat.
 *
 * Voice packs are provisioned locally before use. Friday never downloads
 * model weights during conversations. Models are resident only while
 * requested, tracked by [ModelState], admitted through the shared
 * [ResourceGovernor] (never a second governor), and reported to the failure
 * surface when local model admission or loading fails.
 *
 * A model is NOT loaded merely because it exists on disk.
 */
class VoiceModelManager(
    private val context: Context,
    private val governor: ResourceGovernor?,
    @Suppress("UNUSED_PARAMETER") private val scope: CoroutineScope,
    /** Returns a denial reason when the adaptive host policy refuses this model. */
    private val admissionGate: ((VoiceModelEntry) -> String?)? = null,
    @Suppress("UNUSED_PARAMETER") private val onFailure: (FailureReport) -> Unit = {}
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
    private val acquireMutex = Mutex()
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
     * Bring an already-provisioned local [entry] into an acquired (active)
     * state, admit it through the resource governor, refcount++, and update
     * state. Missing model files fail closed; this method never accesses a URL.
     */
    suspend fun acquire(entry: VoiceModelEntry): Result<File> = withContext(Dispatchers.IO) {
        val s = status(entry.id)
        // Serialize admission, download and refcounting. A native model already
        // resident in a provider cache owns its memory lease; subsequent uses
        // only increment the reference count instead of reserving RAM twice.
        acquireMutex.withLock {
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
                val reason = "Voice model ${entry.displayName} is not installed. Friday never downloads voice packs during conversations; use an installed offline Android voice or provision this model locally."
                s.update {
                    it.copy(state = ModelState.NOT_PRESENT, present = false, error = reason)
                }
                return@withLock Result.failure(IllegalStateException(reason))
            }

            if (!containsRequiredFiles(dir, entry)) {
                val reason = "Voice model ${entry.displayName} is incomplete in local storage."
                s.update { it.copy(state = ModelState.NOT_PRESENT, present = false, error = reason) }
                return@withLock Result.failure(IllegalStateException(reason))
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

    /** Disk footprint of all acquired voice models (MB). */
    fun diskUsageMb(): Long = modelsDir.walkTopDown()
        .filter { it.isFile }
        .sumOf { it.length() } / (1024 * 1024)
}
