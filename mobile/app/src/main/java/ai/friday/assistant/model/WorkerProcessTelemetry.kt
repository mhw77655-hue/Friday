package ai.friday.assistant.model

import android.os.Bundle
import java.io.File

private fun Bundle.putNullableLong(key: String, value: Long?) {
    putLong(key, value ?: -1L)
}

private fun Bundle.nullableLong(key: String): Long? =
    getLong(key, -1L).takeIf { it >= 0L }

/**
 * Bounded, privacy-safe measurements from Friday's isolated native worker.
 * Values are sampled from that worker's own /proc entries; unavailable values
 * remain null rather than being inferred from the Android app process.
 */
data class WorkerProcessTelemetrySnapshot(
    val modelId: String,
    val workerActive: Boolean,
    val sampledAtElapsedRealtimeMs: Long,
    val loadDurationMs: Long,
    val vmRssKb: Long? = null,
    val vmHwmKb: Long? = null,
    val rssAnonKb: Long? = null,
    val rssFileKb: Long? = null,
    val pssKb: Long? = null,
    val minorFaults: Long? = null,
    val majorFaults: Long? = null,
    val minorFaultDeltaLastGeneration: Long? = null,
    val majorFaultDeltaLastGeneration: Long? = null,
    val firstTokenLatencyMs: Long? = null,
    val lastGenerationDurationMs: Long? = null,
    val lastGeneratedTokens: Long? = null,
    val generationCount: Long = 0L,
    val procfsStatus: String = "unavailable"
) {
    init {
        require(modelId.isNotBlank() && modelId.length <= 256)
        require(sampledAtElapsedRealtimeMs >= 0L && loadDurationMs >= 0L && generationCount >= 0L)
        listOf(
            vmRssKb, vmHwmKb, rssAnonKb, rssFileKb, pssKb,
            minorFaults, majorFaults,
            minorFaultDeltaLastGeneration, majorFaultDeltaLastGeneration,
            firstTokenLatencyMs, lastGenerationDurationMs, lastGeneratedTokens
        ).filterNotNull().forEach { require(it >= 0L) }
        require(procfsStatus in setOf("complete", "partial", "unavailable"))
    }

    fun toBundle(): Bundle = Bundle().apply {
        putString(KEY_MODEL_ID, modelId)
        putBoolean(KEY_ACTIVE, workerActive)
        putLong(KEY_SAMPLED_AT, sampledAtElapsedRealtimeMs)
        putLong(KEY_LOAD_DURATION, loadDurationMs)
        putNullableLong(KEY_VM_RSS, vmRssKb)
        putNullableLong(KEY_VM_HWM, vmHwmKb)
        putNullableLong(KEY_RSS_ANON, rssAnonKb)
        putNullableLong(KEY_RSS_FILE, rssFileKb)
        putNullableLong(KEY_PSS, pssKb)
        putNullableLong(KEY_MINOR_FAULTS, minorFaults)
        putNullableLong(KEY_MAJOR_FAULTS, majorFaults)
        putNullableLong(KEY_MINOR_DELTA, minorFaultDeltaLastGeneration)
        putNullableLong(KEY_MAJOR_DELTA, majorFaultDeltaLastGeneration)
        putNullableLong(KEY_FIRST_TOKEN, firstTokenLatencyMs)
        putNullableLong(KEY_LAST_GENERATION, lastGenerationDurationMs)
        putNullableLong(KEY_LAST_TOKENS, lastGeneratedTokens)
        putLong(KEY_GENERATION_COUNT, generationCount)
        putString(KEY_PROCFS_STATUS, procfsStatus)
    }

    companion object {
        private const val KEY_MODEL_ID = "model_id"
        private const val KEY_ACTIVE = "worker_active"
        private const val KEY_SAMPLED_AT = "sampled_at_elapsed_realtime_ms"
        private const val KEY_LOAD_DURATION = "load_duration_ms"
        private const val KEY_VM_RSS = "vm_rss_kb"
        private const val KEY_VM_HWM = "vm_hwm_kb"
        private const val KEY_RSS_ANON = "rss_anon_kb"
        private const val KEY_RSS_FILE = "rss_file_kb"
        private const val KEY_PSS = "pss_kb"
        private const val KEY_MINOR_FAULTS = "minor_faults"
        private const val KEY_MAJOR_FAULTS = "major_faults"
        private const val KEY_MINOR_DELTA = "minor_fault_delta_last_generation"
        private const val KEY_MAJOR_DELTA = "major_fault_delta_last_generation"
        private const val KEY_FIRST_TOKEN = "first_token_latency_ms"
        private const val KEY_LAST_GENERATION = "last_generation_duration_ms"
        private const val KEY_LAST_TOKENS = "last_generated_tokens"
        private const val KEY_GENERATION_COUNT = "generation_count"
        private const val KEY_PROCFS_STATUS = "procfs_status"

        fun fromBundle(bundle: Bundle): WorkerProcessTelemetrySnapshot? {
            val modelId = bundle.getString(KEY_MODEL_ID)?.takeIf { it.isNotBlank() } ?: return null
            return runCatching {
                WorkerProcessTelemetrySnapshot(
                    modelId = modelId,
                    workerActive = bundle.getBoolean(KEY_ACTIVE, false),
                    sampledAtElapsedRealtimeMs = bundle.getLong(KEY_SAMPLED_AT, 0L),
                    loadDurationMs = bundle.getLong(KEY_LOAD_DURATION, 0L),
                    vmRssKb = bundle.nullableLong(KEY_VM_RSS),
                    vmHwmKb = bundle.nullableLong(KEY_VM_HWM),
                    rssAnonKb = bundle.nullableLong(KEY_RSS_ANON),
                    rssFileKb = bundle.nullableLong(KEY_RSS_FILE),
                    pssKb = bundle.nullableLong(KEY_PSS),
                    minorFaults = bundle.nullableLong(KEY_MINOR_FAULTS),
                    majorFaults = bundle.nullableLong(KEY_MAJOR_FAULTS),
                    minorFaultDeltaLastGeneration = bundle.nullableLong(KEY_MINOR_DELTA),
                    majorFaultDeltaLastGeneration = bundle.nullableLong(KEY_MAJOR_DELTA),
                    firstTokenLatencyMs = bundle.nullableLong(KEY_FIRST_TOKEN),
                    lastGenerationDurationMs = bundle.nullableLong(KEY_LAST_GENERATION),
                    lastGeneratedTokens = bundle.nullableLong(KEY_LAST_TOKENS),
                    generationCount = bundle.getLong(KEY_GENERATION_COUNT, 0L),
                    procfsStatus = bundle.getString(KEY_PROCFS_STATUS) ?: "unavailable"
                )
            }.getOrNull()
        }
    }
}

/** Optional capability implemented only by backends that can inspect their native worker. */
interface ModelBackendWorkerTelemetry {
    fun workerTelemetrySnapshot(): WorkerProcessTelemetrySnapshot?
}

internal data class WorkerProcessProcSample(
    val vmRssKb: Long?,
    val vmHwmKb: Long?,
    val rssAnonKb: Long?,
    val rssFileKb: Long?,
    val pssKb: Long?,
    val minorFaults: Long?,
    val majorFaults: Long?,
    val status: String
)

/**
 * Reads only the worker PID's bounded procfs status/stat/smaps_rollup files.
 * No shell, root, Shizuku, network, prompts, or model contents are involved.
 */
internal object WorkerProcessTelemetryReader {
    private const val MAX_PROC_FILE_CHARS = 32 * 1024

    fun findChildPid(
        parentPid: Long,
        expectedExecutablePath: String,
        procRoot: File = File("/proc")
    ): Long? {
        if (parentPid <= 0L || expectedExecutablePath.isBlank()) return null
        val taskDirectories = runCatching {
            procRoot.resolve("$parentPid/task").listFiles()
                ?.filter { it.isDirectory && it.name.toLongOrNull() != null }
        }.getOrNull() ?: return null
        val childPids = taskDirectories.asSequence()
            .flatMap { taskDirectory ->
                (readBounded(taskDirectory.resolve("children")) ?: "")
                    .trim()
                    .split(Regex("\\s+"))
                    .asSequence()
                    .mapNotNull { it.toLongOrNull() }
            }
            .distinct()
        val expectedName = File(expectedExecutablePath).name
        return childPids.firstOrNull { childPid ->
            val commandLine = readBounded(procRoot.resolve("$childPid/cmdline"))
                ?: return@firstOrNull false
            val argv0 = commandLine.substringBefore('\u0000').takeIf { it.isNotBlank() }
                ?: return@firstOrNull false
            argv0 == expectedExecutablePath || File(argv0).name == expectedName
        }
    }

    fun read(pid: Long): WorkerProcessProcSample {
        if (pid <= 0L) return unavailable()
        val root = File("/proc/$pid")
        val statusText = readBounded(root.resolve("status"))
        val statText = readBounded(root.resolve("stat"))
        val smapsText = readBounded(root.resolve("smaps_rollup"))
        val values = parseStatus(statusText)
        val faults = parseFaults(statText)
        val pss = parsePss(smapsText)
        val fields = listOf(
            values["VmRSS"], values["VmHWM"], values["RssAnon"], values["RssFile"],
            pss, faults?.first, faults?.second
        )
        val available = fields.count { it != null }
        val status = when {
            available == 0 -> "unavailable"
            available == fields.size -> "complete"
            else -> "partial"
        }
        return WorkerProcessProcSample(
            vmRssKb = values["VmRSS"],
            vmHwmKb = values["VmHWM"],
            rssAnonKb = values["RssAnon"],
            rssFileKb = values["RssFile"],
            pssKb = pss,
            minorFaults = faults?.first,
            majorFaults = faults?.second,
            status = status
        )
    }

    internal fun parseStatus(text: String?): Map<String, Long> {
        if (text == null) return emptyMap()
        val result = mutableMapOf<String, Long>()
        text.lineSequence().forEach { line ->
            val separator = line.indexOf(':')
            if (separator <= 0) return@forEach
            val key = line.substring(0, separator)
            if (key !in setOf("VmRSS", "VmHWM", "RssAnon", "RssFile")) return@forEach
            val value = line.substring(separator + 1).trim()
                .split(Regex("\\s+")).firstOrNull()?.toLongOrNull()
            if (value != null && value >= 0L) result[key] = value
        }
        return result
    }

    /** /proc/<pid>/stat fields 10 and 12, parsed after the final ')' in comm. */
    internal fun parseFaults(text: String?): Pair<Long, Long>? {
        if (text == null) return null
        val close = text.lastIndexOf(')')
        if (close < 0 || close + 1 >= text.length) return null
        val fields = text.substring(close + 1).trim().split(Regex("\\s+"))
        val minor = fields.getOrNull(7)?.toLongOrNull()?.takeIf { it >= 0L } ?: return null
        val major = fields.getOrNull(9)?.toLongOrNull()?.takeIf { it >= 0L } ?: return null
        return minor to major
    }

    internal fun parsePss(text: String?): Long? {
        if (text == null) return null
        val line = text.lineSequence().firstOrNull { it.startsWith("Pss:") } ?: return null
        return line.substringAfter(':').trim().split(Regex("\\s+"))
            .firstOrNull()?.toLongOrNull()?.takeIf { it >= 0L }
    }

    private fun readBounded(file: File): String? = runCatching {
        file.bufferedReader().use { reader ->
            val output = StringBuilder()
            val buffer = CharArray(2048)
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                if (output.length + count > MAX_PROC_FILE_CHARS) return null
                output.append(buffer, 0, count)
            }
            output.toString()
        }
    }.getOrNull()

    private fun unavailable() = WorkerProcessProcSample(
        vmRssKb = null,
        vmHwmKb = null,
        rssAnonKb = null,
        rssFileKb = null,
        pssKb = null,
        minorFaults = null,
        majorFaults = null,
        status = "unavailable"
    )
}
