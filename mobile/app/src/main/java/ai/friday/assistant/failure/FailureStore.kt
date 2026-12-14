package ai.friday.assistant.failure

import ai.friday.assistant.humancore.store.StoragePort
import ai.friday.assistant.humancore.store.StoreKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Durable incident trail attached to the shared FailureSurface.
 *
 * FailureSurface.recentFailures is a bounded StateFlow snapshot, not an event
 * queue: collectors can observe conflated snapshots and miss intermediate
 * events during bursts. This store therefore subscribes to the surface's
 * ordered event hook and drains a bounded FIFO on an IO coroutine.
 *
 * Queue overflow and exhausted disk retries are counted explicitly. The store
 * never blocks the reporting thread with disk I/O and never claims an event was
 * persisted until append returns successfully.
 */
class FailureStore(
    private val fileStorage: StoragePort,
    private val scope: CoroutineScope,
    private val persistMinSeverity: FailureSeverity = FailureSeverity.RECOVERABLE,
    private val maxPersistedIdsInMemory: Int = 512,
    private val onStorageFailure: (String, Throwable) -> Unit = { message, failure ->
        // Android's Log implementation is a stub in local JVM tests. Logging
        // is best-effort and must not replace the storage failure being reported.
        runCatching { android.util.Log.w("FailureStore", message, failure) }
        Unit
    }
) {
    private val seenIds = LinkedHashMap<String, Unit>()
    private val seenLock = Any()
    private val attachedSurfaces = ConcurrentHashMap.newKeySet<FailureSurface>()

    private val persistedCount = AtomicLong(0)
    private val queueOverflowCount = AtomicLong(0)
    private val persistenceFailureCounter = AtomicLong(0)
    private val retryBacklogOverflowCounter = AtomicLong(0)
    private val malformedRecordCounter = AtomicLong(0)

    val persistedEventCount: Long get() = persistedCount.get()
    val persistenceQueueOverflowCount: Long get() = queueOverflowCount.get()
    val persistenceFailureCount: Long get() = persistenceFailureCounter.get()
    val persistenceRetryBacklogOverflowCount: Long get() = retryBacklogOverflowCounter.get()
    /** Number of malformed persisted records skipped during history reads. */
    val malformedRecordCount: Long get() = malformedRecordCounter.get()

    init {
        require(maxPersistedIdsInMemory > 0) { "maxPersistedIdsInMemory must be positive" }
    }

    private fun hasSeen(id: String): Boolean = synchronized(seenLock) {
        val present = seenIds.remove(id) != null
        if (present) seenIds[id] = Unit
        present
    }

    private fun markSeen(id: String) = synchronized(seenLock) {
        seenIds.remove(id)
        seenIds[id] = Unit
        while (seenIds.size > maxPersistedIdsInMemory) {
            val oldest = seenIds.entries.iterator()
            if (!oldest.hasNext()) break
            oldest.next()
            oldest.remove()
        }
    }

    /**
     * Attach once per surface. Existing bounded history is replayed atomically
     * with listener registration; subsequent events enter the same FIFO.
     */
    fun attach(surface: FailureSurface) {
        if (!attachedSurfaces.add(surface)) return

        val queue = Channel<FailureEvent>(capacity = MAX_PENDING_EVENTS)
        val pendingIds = ConcurrentHashMap.newKeySet<String>()
        val retryLock = Any()
        val retryBacklog = ArrayDeque<FailureEvent>()

        fun enqueue(event: FailureEvent): Boolean {
            if (event.severity.rank < persistMinSeverity.rank || hasSeen(event.id)) return true
            if (!pendingIds.add(event.id)) return true
            if (queue.trySend(event).isSuccess) return true
            pendingIds.remove(event.id)
            queueOverflowCount.incrementAndGet()
            return false
        }

        fun defer(event: FailureEvent) {
            if (retryBacklog.none { it.id == event.id }) {
                if (retryBacklog.size < MAX_RETRY_BACKLOG) {
                    retryBacklog.addLast(event)
                } else {
                    retryBacklogOverflowCounter.incrementAndGet()
                }
            }
        }

        fun drainRetryBacklog() {
            synchronized(retryLock) {
                while (retryBacklog.isNotEmpty()) {
                    val oldest = retryBacklog.first()
                    if (enqueue(oldest)) retryBacklog.removeFirst() else break
                }
            }
        }

        val listener: (FailureEvent) -> Unit = { event ->
            synchronized(retryLock) {
                // Give previously failed appends priority over new incidents.
                while (retryBacklog.isNotEmpty()) {
                    val oldest = retryBacklog.first()
                    if (enqueue(oldest)) retryBacklog.removeFirst() else break
                }
                if (!enqueue(event)) defer(event)
            }
        }

        surface.addFailureListener(listener)
        val worker = scope.launch {
            for (event in queue) {
                try {
                    val persisted = persist(event)
                    if (!persisted) {
                        // Release the in-flight marker before placing the event
                        // back in the retry backlog for the next arrival.
                        pendingIds.remove(event.id)
                        synchronized(retryLock) { defer(event) }
                    } else {
                        // Keep draining previously overflowed incidents even
                        // when no new FailureSurface event arrives.
                        drainRetryBacklog()
                    }
                } finally {
                    pendingIds.remove(event.id)
                }
            }
        }
        worker.invokeOnCompletion {
            surface.removeFailureListener(listener)
            queue.close()
            attachedSurfaces.remove(surface)
        }
        if (!worker.isActive) {
            surface.removeFailureListener(listener)
            queue.close()
            attachedSurfaces.remove(surface)
        }
    }

    private suspend fun persist(event: FailureEvent): Boolean = withContext(Dispatchers.IO) {
        var attempt = 0
        while (attempt < MAX_APPEND_ATTEMPTS) {
            try {
                fileStorage.append(StoreKind.FAILURES, toJson(event).toString())
                markSeen(event.id)
                persistedCount.incrementAndGet()
                return@withContext true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                attempt++
                if (attempt < MAX_APPEND_ATTEMPTS) {
                    delay(RETRY_BASE_DELAY_MS shl (attempt - 1))
                } else {
                    persistenceFailureCounter.incrementAndGet()
                    runCatching {
                        onStorageFailure(
                            "persist failed after $attempt attempts for ${event.subsystem}/${event.operation}",
                            failure
                        )
                    }
                }
            }
        }
        false
    }

    /** Load the most recent persisted failures (newest first). Best-effort. */
    fun loadRecent(limit: Int = 50): List<FailureEvent> {
        if (limit <= 0) return emptyList()
        return try {
            val content = fileStorage.read(StoreKind.FAILURES) ?: return emptyList()
            val parsed = mutableListOf<FailureEvent>()
            content.lineSequence().forEachIndexed { index, line ->
                if (line.isBlank()) return@forEachIndexed
                try {
                    parsed += fromJson(JSONObject(line))
                } catch (failure: Exception) {
                    malformedRecordCounter.incrementAndGet()
                    // Do not log the raw record: persisted failure metadata may
                    // contain sensitive diagnostic values. The line number and
                    // parse exception are sufficient to locate the corruption.
                    runCatching {
                        onStorageFailure(
                            "discarded malformed failure record at line ${index + 1}",
                            failure
                        )
                    }
                }
            }
            parsed.takeLast(limit).asReversed()
        } catch (failure: Exception) {
            runCatching { onStorageFailure("load failed", failure) }
            emptyList()
        }
    }

    private fun toJson(e: FailureEvent): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("ts", e.timestamp)
        put("source", e.source)
        put("subsystem", e.subsystem)
        put("operation", e.operation)
        put("severity", e.severity.name)
        put("category", e.category.name)
        put("message", e.message)
        put("cause", e.cause ?: JSONObject.NULL)
        put("state", e.state ?: JSONObject.NULL)
        put("dependency", e.dependency ?: JSONObject.NULL)
        put("recoverability", e.recoverability.name)
        put("correlationId", e.correlationId ?: JSONObject.NULL)
        put("attempt", e.attempt)
        put("recoveryAction", e.recoveryAction.name)
        put("userMessage", e.userMessage ?: JSONObject.NULL)
        put("failureCause", e.failureCause?.name ?: JSONObject.NULL)
        put("relatedStepId", e.relatedStepId ?: JSONObject.NULL)
        put("relatedCapability", e.relatedCapability ?: JSONObject.NULL)
        put("environment", e.environment ?: JSONObject.NULL)
        put("rootCauseHypothesis", e.rootCauseHypothesis ?: JSONObject.NULL)
        put("resourceState", e.resourceState ?: JSONObject.NULL)
        if (e.metadata.isNotEmpty()) {
            val metadataJson = JSONObject()
            e.metadata.forEach { (key, value) -> metadataJson.put(key, value) }
            put("metadata", metadataJson)
        }
    }

    private fun fromJson(j: JSONObject): FailureEvent {
        fun optString(key: String): String? = if (j.isNull(key)) null else j.optString(key)
        val metadata = mutableMapOf<String, String>()
        j.optJSONObject("metadata")?.keys()?.forEach { key ->
            metadata[key] = j.getJSONObject("metadata").optString(key)
        }
        fun severity(name: String) =
            FailureSeverity.entries.firstOrNull { it.name == name } ?: FailureSeverity.INFO
        fun category(name: String) =
            FailureCategory.entries.firstOrNull { it.name == name } ?: FailureCategory.UNKNOWN
        fun recoverability(name: String) =
            Recoverability.entries.firstOrNull { it.name == name } ?: Recoverability.NONE
        fun action(name: String) =
            RecoveryAction.entries.firstOrNull { it.name == name } ?: RecoveryAction.NONE
        fun failureCause(name: String?) =
            name?.let { value -> FailureCause.entries.firstOrNull { it.name == value } }

        return FailureEvent(
            id = j.optString("id"),
            timestamp = j.optLong("ts"),
            source = j.optString("source"),
            subsystem = j.optString("subsystem"),
            operation = j.optString("operation"),
            severity = severity(j.optString("severity")),
            category = category(j.optString("category")),
            message = j.optString("message"),
            cause = optString("cause"),
            state = optString("state"),
            dependency = optString("dependency"),
            recoverability = recoverability(j.optString("recoverability")),
            correlationId = optString("correlationId"),
            attempt = j.optInt("attempt", 1),
            recoveryAction = action(j.optString("recoveryAction")),
            metadata = metadata,
            userMessage = optString("userMessage"),
            failureCause = failureCause(optString("failureCause")),
            relatedStepId = optString("relatedStepId"),
            relatedCapability = optString("relatedCapability"),
            environment = optString("environment"),
            rootCauseHypothesis = optString("rootCauseHypothesis"),
            resourceState = optString("resourceState")
        )
    }

    companion object {
        const val MAX_PENDING_EVENTS = 1_024
        const val MAX_RETRY_BACKLOG = 256
        const val MAX_APPEND_ATTEMPTS = 3
        const val RETRY_BASE_DELAY_MS = 100L
    }
}
