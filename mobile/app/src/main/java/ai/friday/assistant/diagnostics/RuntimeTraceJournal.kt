package ai.friday.assistant.diagnostics

import android.os.Build
import android.os.Debug
import android.os.Trace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Bounded, privacy-minimised execution evidence for production runtime paths.
 *
 * Events contain only fixed operation/component identifiers, process/thread
 * identity, timing, resource samples, exception class names and validated
 * Friday source locations. Inputs, prompts, outputs, URLs, arguments, exception
 * messages, credentials and personal memory are never accepted by this API.
 */
class RuntimeTraceJournal(
    private val file: File,
    private val processLabel: String,
    private val maxEvents: Int = MAX_EVENTS
) {
    init {
        require(processLabel in PROCESS_LABELS)
        require(maxEvents in 1..MAX_EVENTS)
    }

    data class MemorySample(
        val heapUsedBytes: Long,
        val heapMaxBytes: Long,
        val nativeHeapAllocatedBytes: Long?,
        val pssKb: Long?
    )

    private val lock = Any()
    private val persistenceLock = Any()
    private val events = ArrayDeque<JSONObject>()
    private var sequence = 0L
    private var version = 0L
    @Volatile private var persistedVersion = 0L
    private val persistenceScheduled = AtomicBoolean(false)
    @Volatile private var persistenceFailures = 0L
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FridayRuntimeTraceWriter-$processLabel").apply { isDaemon = true }
    }

    init {
        loadExisting()
    }

    fun recordStart(
        traceId: String,
        parentTraceId: String?,
        operation: String,
        component: String,
        sourceLocation: String?,
        threadName: String,
        threadId: Long,
        atElapsedRealtimeMs: Long,
        memory: MemorySample?
    ) = append(
        event(
            traceId, parentTraceId, operation, component, "STARTED",
            atElapsedRealtimeMs, null, null, sourceLocation, emptyList(),
            threadName, threadId, memory
        )
    )

    fun recordFinish(
        traceId: String,
        parentTraceId: String?,
        operation: String,
        component: String,
        outcome: String,
        durationMs: Long,
        sourceLocation: String?,
        failure: Throwable?,
        failureStack: List<String>,
        threadName: String,
        threadId: Long,
        atElapsedRealtimeMs: Long,
        memory: MemorySample?
    ) {
        require(outcome in OUTCOMES - "STARTED")
        append(
            event(
                traceId, parentTraceId, operation, component, outcome,
                atElapsedRealtimeMs, durationMs.coerceAtLeast(0L),
                failure?.javaClass?.simpleName?.takeIf(::validErrorClass),
                sourceLocation, failureStack, threadName, threadId, memory
            )
        )
        // Preserve the evidence for terminal failures/cancellations before the
        // process can be killed; normal span events remain asynchronously flushed.
        if (outcome == "FAILED" || outcome == "CANCELLED") flush()
    }

    private fun event(
        traceId: String,
        parentTraceId: String?,
        operation: String,
        component: String,
        outcome: String,
        atElapsedRealtimeMs: Long,
        durationMs: Long?,
        errorClass: String?,
        sourceLocation: String?,
        failureStack: List<String>,
        threadName: String,
        threadId: Long,
        memory: MemorySample?
    ): JSONObject {
        require(traceId.matches(TRACE_ID))
        require(parentTraceId == null || parentTraceId.matches(TRACE_ID))
        require(operation.matches(TOKEN))
        require(component.matches(TOKEN))
        require(outcome in OUTCOMES)
        return JSONObject()
            .put("trace_id", traceId)
            .put("parent_trace_id", parentTraceId ?: JSONObject.NULL)
            .put("operation", operation)
            .put("component", component)
            .put("outcome", outcome)
            .put("at_elapsed_realtime_ms", atElapsedRealtimeMs.coerceAtLeast(0L))
            .put("duration_ms", durationMs ?: JSONObject.NULL)
            .put("process", processLabel)
            .put("thread_name", threadName.filter { it.isLetterOrDigit() || it in "._:-" }.take(80))
            .put("thread_id", threadId.coerceAtLeast(0L))
            .put("source_location", sourceLocation?.takeIf(::validSourceLocation) ?: JSONObject.NULL)
            .put("error_class", errorClass?.takeIf(::validErrorClass) ?: JSONObject.NULL)
            .put("failure_stack", JSONArray().apply {
                failureStack.take(MAX_STACK_FRAMES)
                    .filter(::validSourceLocation)
                    .forEach { put(it) }
            })
            .put("heap_used_bytes", memory?.heapUsedBytes?.coerceAtLeast(0L) ?: JSONObject.NULL)
            .put("heap_max_bytes", memory?.heapMaxBytes?.coerceAtLeast(0L) ?: JSONObject.NULL)
            .put("native_heap_allocated_bytes", memory?.nativeHeapAllocatedBytes?.coerceAtLeast(0L) ?: JSONObject.NULL)
            .put("pss_kb", memory?.pssKb?.coerceAtLeast(0L) ?: JSONObject.NULL)
    }

    private fun append(event: JSONObject) {
        synchronized(lock) {
            sequence += 1L
            event.put("sequence", sequence)
            events.addLast(event)
            while (events.size > maxEvents) events.removeFirst()
            version += 1L
        }
        schedulePersist()
    }

    fun exportJson(limit: Int = MAX_EXPORT_EVENTS): JSONObject {
        require(limit in 1..MAX_EXPORT_EVENTS)
        flush()
        val snapshot = synchronized(lock) {
            events.toList().takeLast(limit).map { JSONObject(it.toString()) }
        }
        return JSONObject()
            .put("schema", SCHEMA)
            .put("process", processLabel)
            .put("event_count", snapshot.size)
            .put("dropped_persistence_count", persistenceFailures)
            .put("events", JSONArray(snapshot))
            .put("privacy", privacyJson())
    }

    fun eventCount(): Int = synchronized(lock) { events.size }

    fun flush() {
        runCatching { persistUntilCurrent() }
            .onFailure { persistenceFailures += 1L }
    }

    private fun schedulePersist() {
        if (!persistenceScheduled.compareAndSet(false, true)) return
        try {
            writer.execute {
                var succeeded = false
                try {
                    persistUntilCurrent()
                    succeeded = true
                } catch (_: Exception) {
                    persistenceFailures += 1L
                } finally {
                    val dirty = synchronized(lock) {
                        persistenceScheduled.set(false)
                        version > persistedVersion
                    }
                    if (succeeded && dirty) schedulePersist()
                }
            }
        } catch (_: Exception) {
            persistenceScheduled.set(false)
            persistenceFailures += 1L
        }
    }

    private fun persistUntilCurrent() = synchronized(persistenceLock) {
        while (true) {
            val snapshot = synchronized(lock) {
                version to JSONObject()
                    .put("schema", SCHEMA)
                    .put("process", processLabel)
                    .put("sequence", sequence)
                    .put("events", JSONArray(events.toList()))
            }
            if (snapshot.first <= persistedVersion) return@synchronized
            writeAtomically(snapshot.second.toString())
            persistedVersion = snapshot.first
            val currentVersion = synchronized(lock) { version }
            if (currentVersion == snapshot.first) return@synchronized
        }
    }

    private fun writeAtomically(contents: String) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(temporary, false).use { output ->
            output.write(contents.toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(), file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            if (!temporary.renameTo(file)) {
                temporary.delete()
                throw IllegalStateException("runtime_trace_persist_failed")
            }
        }
    }

    private fun loadExisting() {
        if (!file.isFile) return
        runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            require(root.optString("schema") == SCHEMA)
            require(root.optString("process") == processLabel)
            val array = root.optJSONArray("events") ?: JSONArray()
            synchronized(lock) {
                for (index in 0 until minOf(array.length(), maxEvents)) {
                    val event = array.optJSONObject(index) ?: continue
                    val sanitized = sanitizeStoredEvent(event, processLabel) ?: continue
                    events.addLast(sanitized)
                    sequence = maxOf(sequence, sanitized.optLong("sequence"))
                }
                version = sequence
                persistedVersion = version
            }
        }
    }

    companion object {
        const val SCHEMA = "friday-runtime-trace-v1"
        const val MAX_EVENTS = 512
        const val MAX_EXPORT_EVENTS = 32
        const val MAX_STACK_FRAMES = 4
        val PROCESS_LABELS = setOf("main", "voice", "inference", "other")
        private val OUTCOMES = setOf("STARTED", "SUCCEEDED", "FAILED", "CANCELLED", "ABANDONED")
        private val TOKEN = Regex("^[a-z][a-z0-9._-]{1,79}$")
        private val TRACE_ID = Regex("^[A-Fa-f0-9-]{36}$")
        private val SOURCE_LOCATION = Regex("^[A-Za-z0-9_.$]+\\.[A-Za-z0-9_$<>]+\\([A-Za-z0-9_.-]+:\\d+\\)$")
        private val ERROR_CLASS = Regex("^[A-Za-z0-9_.$]{1,120}$")

        private fun validSourceLocation(value: String): Boolean =
            value.length <= 240 && SOURCE_LOCATION.matches(value)

        private fun validErrorClass(value: String): Boolean = ERROR_CLASS.matches(value)

        private fun sanitizeStoredEvent(event: JSONObject, expectedProcess: String): JSONObject? {
            val traceId = event.optString("trace_id").takeIf { it.matches(TRACE_ID) } ?: return null
            val operation = event.optString("operation").takeIf { it.matches(TOKEN) } ?: return null
            val component = event.optString("component").takeIf { it.matches(TOKEN) } ?: return null
            val outcome = event.optString("outcome").takeIf { it in OUTCOMES } ?: return null
            if (event.optString("process") != expectedProcess) return null
            val parent = event.optString("parent_trace_id")
                .takeIf { it.isNotBlank() && it != "null" && it.matches(TRACE_ID) }
            val threadName = event.optString("thread_name")
                .filter { it.isLetterOrDigit() || it in "._:-" }.take(80)
            val source = event.optString("source_location").takeIf(::validSourceLocation)
            val errorClass = event.optString("error_class").takeIf(::validErrorClass)
            val sourceStack = JSONArray()
            val stack = event.optJSONArray("failure_stack") ?: JSONArray()
            for (index in 0 until minOf(stack.length(), MAX_STACK_FRAMES)) {
                stack.optString(index).takeIf(::validSourceLocation)?.let(sourceStack::put)
            }
            fun nullableLong(key: String): Any {
                if (!event.has(key) || event.isNull(key)) return JSONObject.NULL
                return event.optLong(key, -1L).takeIf { it >= 0L } ?: JSONObject.NULL
            }
            return JSONObject()
                .put("sequence", event.optLong("sequence").coerceAtLeast(0L))
                .put("trace_id", traceId)
                .put("parent_trace_id", parent ?: JSONObject.NULL)
                .put("operation", operation)
                .put("component", component)
                .put("outcome", outcome)
                .put("at_elapsed_realtime_ms", event.optLong("at_elapsed_realtime_ms").coerceAtLeast(0L))
                .put("duration_ms", nullableLong("duration_ms"))
                .put("process", expectedProcess)
                .put("thread_name", threadName)
                .put("thread_id", event.optLong("thread_id").coerceAtLeast(0L))
                .put("source_location", source ?: JSONObject.NULL)
                .put("error_class", errorClass ?: JSONObject.NULL)
                .put("failure_stack", sourceStack)
                .put("heap_used_bytes", nullableLong("heap_used_bytes"))
                .put("heap_max_bytes", nullableLong("heap_max_bytes"))
                .put("native_heap_allocated_bytes", nullableLong("native_heap_allocated_bytes"))
                .put("pss_kb", nullableLong("pss_kb"))
        }

        fun exportFromFiles(directory: File, process: String = "all", limit: Int = MAX_EXPORT_EVENTS): JSONObject {
            require(process == "all" || process in PROCESS_LABELS)
            require(limit in 1..MAX_EXPORT_EVENTS)
            val labels = if (process == "all") listOf("main", "voice", "inference", "other") else listOf(process)
            val merged = labels.flatMap { label ->
                val file = File(directory, "runtime-trace-$label.json")
                if (!file.isFile) emptyList() else runCatching {
                    val root = JSONObject(file.readText(Charsets.UTF_8))
                    if (root.optString("schema") != SCHEMA || root.optString("process") != label) {
                        emptyList()
                    } else {
                        val array = root.optJSONArray("events") ?: JSONArray()
                        (0 until array.length()).mapNotNull { index ->
                            array.optJSONObject(index)?.let { sanitizeStoredEvent(it, label) }
                        }
                    }
                }.getOrDefault(emptyList())
            }.sortedBy { it.optLong("at_elapsed_realtime_ms") }.takeLast(limit)
            return JSONObject()
                .put("schema", SCHEMA)
                .put("process_filter", process)
                .put("event_count", merged.size)
                .put("events", JSONArray(merged))
                .put("privacy", privacyJson())
        }

        private fun privacyJson(): JSONObject = JSONObject()
            .put("prompts_included", false)
            .put("conversation_content_included", false)
            .put("model_outputs_included", false)
            .put("exception_messages_included", false)
            .put("credentials_included", false)
            .put("personal_memory_included", false)
            .put("source_locations_included", true)
    }
}

/** Production facade. Trace spans are propagated across coroutine thread switches. */
object FridayRuntimeTrace {
    private val activeTraceId = ThreadLocal<String?>()
    private val nextCookie = AtomicInteger(1)
    @Volatile private var journal: RuntimeTraceJournal? = null
    @Volatile private var processLabel: String = "main"

    fun initialize(filesDirectory: File, processName: String, packageName: String) {
        processLabel = when {
            processName == packageName -> "main"
            processName.endsWith(":voice") -> "voice"
            processName.endsWith(":inference") -> "inference"
            else -> "other"
        }
        journal = RuntimeTraceJournal(
            File(filesDirectory, "diagnostics/runtime-trace/runtime-trace-$processLabel.json"),
            processLabel
        )
        instant("process.started", "android.process")
    }

    fun instant(operation: String, component: String, failure: Throwable? = null, captureMemory: Boolean = false) {
        val active = journal ?: return
        val traceId = UUID.randomUUID().toString()
        val now = android.os.SystemClock.elapsedRealtime()
        val thread = Thread.currentThread()
        val memory = if (captureMemory) memorySample() else null
        active.recordStart(
            traceId, activeTraceId.get(), operation, component, callerLocation(),
            thread.name, thread.id, now, memory
        )
        active.recordFinish(
            traceId, activeTraceId.get(), operation, component,
            if (failure == null) "SUCCEEDED" else "FAILED",
            0L, callerLocation(), failure, failureStack(failure),
            thread.name, thread.id, android.os.SystemClock.elapsedRealtime(),
            if (captureMemory) memorySample() else null
        )
    }

    fun <T> trace(
        operation: String,
        component: String,
        captureMemory: Boolean = false,
        block: () -> T
    ): T {
        val active = journal ?: return block()
        val parent = activeTraceId.get()
        val traceId = UUID.randomUUID().toString()
        val started = android.os.SystemClock.elapsedRealtime()
        val thread = Thread.currentThread()
        val spanName = "$component.$operation".take(127)
        val cookie = nextCookie.getAndIncrement()
        val memoryAtStart = if (captureMemory) memorySample() else null
        if (Build.VERSION.SDK_INT >= 29) Trace.beginAsyncSection(spanName, cookie)
        active.recordStart(traceId, parent, operation, component, callerLocation(), thread.name, thread.id, started, memoryAtStart)
        val previous = activeTraceId.get()
        activeTraceId.set(traceId)
        try {
            val result = block()
            finish(active, traceId, parent, operation, component, "SUCCEEDED", started, null, captureMemory)
            return result
        } catch (cancelled: CancellationException) {
            finish(active, traceId, parent, operation, component, "CANCELLED", started, cancelled, captureMemory)
            throw cancelled
        } catch (failure: Throwable) {
            finish(active, traceId, parent, operation, component, "FAILED", started, failure, captureMemory)
            throw failure
        } finally {
            activeTraceId.set(previous)
            if (Build.VERSION.SDK_INT >= 29) Trace.endAsyncSection(spanName, cookie)
        }
    }

    suspend fun <T> traceSuspend(
        operation: String,
        component: String,
        captureMemory: Boolean = false,
        parentTraceId: String? = null,
        block: suspend () -> T
    ): T {
        val active = journal ?: return block()
        val parent = activeTraceId.get() ?: parentTraceId?.takeIf(::validTraceId)
        val traceId = UUID.randomUUID().toString()
        val started = android.os.SystemClock.elapsedRealtime()
        val thread = Thread.currentThread()
        val spanName = "$component.$operation".take(127)
        val cookie = nextCookie.getAndIncrement()
        if (Build.VERSION.SDK_INT >= 29) Trace.beginAsyncSection(spanName, cookie)
        active.recordStart(
            traceId, parent, operation, component, callerLocation(), thread.name, thread.id,
            started, if (captureMemory) memorySample() else null
        )
        return try {
            val result = withContext(activeTraceId.asContextElement(traceId)) { block() }
            finish(active, traceId, parent, operation, component, "SUCCEEDED", started, null, captureMemory)
            result
        } catch (cancelled: CancellationException) {
            finish(active, traceId, parent, operation, component, "CANCELLED", started, cancelled, captureMemory)
            throw cancelled
        } catch (failure: Throwable) {
            finish(active, traceId, parent, operation, component, "FAILED", started, failure, captureMemory)
            throw failure
        } finally {
            if (Build.VERSION.SDK_INT >= 29) Trace.endAsyncSection(spanName, cookie)
        }
    }

    fun <T> traceFlow(
        operation: String,
        component: String,
        captureMemory: Boolean = false,
        upstream: kotlinx.coroutines.flow.Flow<T>
    ): kotlinx.coroutines.flow.Flow<T> = kotlinx.coroutines.flow.flow {
        val active = journal
        if (active == null) {
            upstream.collect { emit(it) }
            return@flow
        }
        val parent = activeTraceId.get()
        val traceId = UUID.randomUUID().toString()
        val started = android.os.SystemClock.elapsedRealtime()
        val thread = Thread.currentThread()
        val spanName = "$component.$operation".take(127)
        val cookie = nextCookie.getAndIncrement()
        if (Build.VERSION.SDK_INT >= 29) Trace.beginAsyncSection(spanName, cookie)
        active.recordStart(
            traceId, parent, operation, component, callerLocation(), thread.name, thread.id,
            started, if (captureMemory) memorySample() else null
        )
        try {
            upstream.collect { emit(it) }
            finish(active, traceId, parent, operation, component, "SUCCEEDED", started, null, captureMemory)
        } catch (cancelled: CancellationException) {
            finish(active, traceId, parent, operation, component, "CANCELLED", started, cancelled, captureMemory)
            throw cancelled
        } catch (failure: Throwable) {
            finish(active, traceId, parent, operation, component, "FAILED", started, failure, captureMemory)
            throw failure
        } finally {
            if (Build.VERSION.SDK_INT >= 29) Trace.endAsyncSection(spanName, cookie)
        }
    }
    fun export(filesDirectory: File, process: String = "all", limit: Int = 100): JSONObject {
        journal?.flush()
        return RuntimeTraceJournal.exportFromFiles(
            File(filesDirectory, "diagnostics/runtime-trace"),
            process,
            limit
        )
    }

    fun currentProcessLabel(): String = processLabel

    /** Current span ID for propagation over the authenticated local Binder boundary. */
    fun currentTraceId(): String? = activeTraceId.get()?.takeIf(::validTraceId)

    private fun validTraceId(value: String): Boolean =
        runCatching { UUID.fromString(value); true }.getOrDefault(false)

    private fun finish(
        active: RuntimeTraceJournal,
        traceId: String,
        parent: String?,
        operation: String,
        component: String,
        outcome: String,
        started: Long,
        failure: Throwable?,
        captureMemory: Boolean
    ) {
        val thread = Thread.currentThread()
        active.recordFinish(
            traceId, parent, operation, component, outcome,
            (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(0L),
            callerLocation(), failure, failureStack(failure),
            thread.name, thread.id, android.os.SystemClock.elapsedRealtime(),
            if (captureMemory) memorySample() else null
        )
    }

    private fun memorySample(): RuntimeTraceJournal.MemorySample {
        val runtime = Runtime.getRuntime()
        return RuntimeTraceJournal.MemorySample(
            heapUsedBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L),
            heapMaxBytes = runtime.maxMemory().coerceAtLeast(0L),
            nativeHeapAllocatedBytes = runCatching { Debug.getNativeHeapAllocatedSize() }.getOrNull(),
            pssKb = runCatching { Debug.getPss().toLong() }.getOrNull()
        )
    }

    private fun callerLocation(): String? =
        Throwable().stackTrace.firstOrNull { frame ->
            frame.className.startsWith("ai.friday.assistant.") &&
                !frame.className.contains("FridayRuntimeTrace") &&
                !frame.className.contains("RuntimeTraceJournal")
        }?.let { frame ->
            "${frame.className}.${frame.methodName}(${frame.fileName ?: "Unknown"}:${frame.lineNumber})"
        }

    private fun failureStack(failure: Throwable?): List<String> =
        failure?.stackTrace.orEmpty().asSequence()
            .filter { it.className.startsWith("ai.friday.assistant.") }
            .take(RuntimeTraceJournal.MAX_STACK_FRAMES)
            .map { "${it.className}.${it.methodName}(${it.fileName ?: "Unknown"}:${it.lineNumber})" }
            .toList()
}
