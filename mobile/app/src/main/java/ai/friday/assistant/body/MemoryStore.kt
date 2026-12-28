package ai.friday.assistant.body

import android.content.Context
import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.humancore.store.StoreKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import android.util.Log
import ai.friday.assistant.memory.provenance.TombstoneStore

private const val TAG = "MemoryStore"
private const val MAX_EPISODIC = 500
private const val MAX_FACTS = 200
private const val MAX_PREFERENCES = 200
private const val MAX_CONTEXT_TURNS = 20

internal fun <K, V> trimOldestEntries(
    entries: ConcurrentHashMap<K, V>,
    limit: Int,
    timestamp: (V) -> Long
) {
    require(limit >= 0)
    val excess = entries.size - limit
    if (excess <= 0) return
    entries.entries.sortedBy { timestamp(it.value) }
        .take(excess)
        .forEach { entry -> entries.remove(entry.key, entry.value) }
}

/**
 * Selective local memory store for FRIDAY communication body.
 *
 * Supports:
 * - Short-term conversation context (rolling window)
 * - Episodic memories (important conversations)
 * - User facts (persistent)
 * - Learned vocabulary (with pronunciation)
 * - Preferences
 * - Semantic retrieval (simple keyword/tag matching for offline)
 *
 * Memory is SELECTIVE - not every conversation line becomes permanent.
 * Only important exchanges (tagged by Human Core) are promoted.
 */
class MemoryStore(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val onFailure: (ai.friday.assistant.failure.FailureReport) -> Unit = {}
) : MemoryStorePort {

    // In-memory caches
    private val episodicMemories = ConcurrentHashMap<String, MemoryItem>()
    private val facts = ConcurrentHashMap<String, MemoryItem>()
    private val preferences = ConcurrentHashMap<String, MemoryItem>()
    private val conversationContext = MutableStateFlow<List<MemoryItem>>(emptyList())
    private val contextOrder = mutableListOf<String>()
    private val contextOrderLock = Any()
    private val persistLock = Any()
    private val memoryLoaded = CompletableDeferred<Unit>()
    @Volatile private var tombstoneStore: TombstoneStore? = null
    @Volatile private var tombstoneSweepPending: Boolean = false
    private val persistenceStateLock = Any()
    private var pendingPersistCount: Int = 0
    private var persistIdle = CompletableDeferred<Unit>().also { it.complete(Unit) }

    private val fileStorage = FileStorage(context.filesDir)
    private val idCounter = AtomicLong(System.currentTimeMillis())

    init {
        loadFromDisk()
    }

    override fun attachTombstoneStore(store: TombstoneStore?) {
        tombstoneStore = store
        tombstoneSweepPending = store != null
    }

    override suspend fun awaitReady() {
        memoryLoaded.await()
        awaitPersisted()
        if (!tombstoneSweepPending) return
        withContext(Dispatchers.IO) {
            synchronized(persistLock) {
                if (tombstoneSweepPending) {
                    if (purgeMatchingLocked(null) > 0) persistSnapshotLocked()
                    tombstoneSweepPending = false
                }
            }
        }
    }

    suspend fun awaitPersisted() {
        memoryLoaded.await()
        val idle = synchronized(persistenceStateLock) { persistIdle }
        idle.await()
    }

    override fun purgeContaining(needle: String): Int {
        if (needle.isBlank() && tombstoneStore == null) return 0
        synchronized(persistLock) {
            val removed = purgeMatchingLocked(needle)
            if (removed > 0) persistSnapshotLocked()
            tombstoneSweepPending = false
            return removed
        }
    }

    private fun isTombstoned(text: String): Boolean = tombstoneStore?.matchesAny(text) == true

    /** Caller holds [persistLock]. */
    private fun purgeMatchingLocked(needle: String?): Int {
        fun matches(item: MemoryItem): Boolean =
            (!needle.isNullOrBlank() && item.content.contains(needle, ignoreCase = true)) ||
                isTombstoned(item.content)

        var removed = 0
        facts.entries.removeIf { entry -> if (matches(entry.value)) { removed++; true } else false }
        episodicMemories.entries.removeIf { entry -> if (matches(entry.value)) { removed++; true } else false }
        preferences.entries.removeIf { entry -> if (matches(entry.value)) { removed++; true } else false }
        val currentContext = conversationContext.value
        val forgottenContext = currentContext.filter(::matches)
        if (forgottenContext.isNotEmpty()) {
            val forgottenIds = forgottenContext.map { it.id }.toSet()
            conversationContext.value = currentContext.filterNot(::matches)
            synchronized(contextOrderLock) { contextOrder.removeAll(forgottenIds) }
            removed += forgottenContext.size
        }
        return removed
    }

    /** Store a user fact (e.g., "user's name is Ahmed"). */
    fun storeFact(key: String, value: String, tags: List<String> = emptyList()) {
        if (isTombstoned("$key: $value")) return
        val item = MemoryItem(
            id = "fact_$key",
            type = MemoryType.FACT,
            content = "$key: $value",
            timestamp = System.currentTimeMillis(),
            tags = tags + "fact",
            relevance = 1.0f
        )
        synchronized(persistLock) {
            if (isTombstoned("$key: $value")) return
            facts[key] = item
            trimFacts()
        }
        persistAsync()
    }

    /** Retrieve a user fact. */
    fun getFact(key: String): String? = facts[key]?.content?.takeUnless(::isTombstoned)

    /** Store an episodic memory (conversation episode). */
    fun storeEpisodic(content: String, tags: List<String> = emptyList(), relevance: Float = 0.8f) {
        if (isTombstoned(content)) return
        synchronized(persistLock) {
            if (isTombstoned(content)) return
            val id = "ep_${idCounter.incrementAndGet()}"
            val item = MemoryItem(
                id = id,
                type = MemoryType.EPISODIC,
                content = content,
                timestamp = System.currentTimeMillis(),
                tags = tags + "episodic",
                relevance = relevance
            )
            episodicMemories[id] = item
            trimEpisodic()
        }
        persistAsync()
    }

    /** Store a user preference. */
    fun storePreference(key: String, value: String) {
        if (isTombstoned("$key: $value")) return
        val item = MemoryItem(
            id = "pref_$key",
            type = MemoryType.PREFERENCE,
            content = "$key: $value",
            timestamp = System.currentTimeMillis(),
            tags = listOf("preference", key),
            relevance = 1.0f
        )
        synchronized(persistLock) {
            if (isTombstoned("$key: $value")) return
            preferences[key] = item
            trimPreferences()
        }
        persistAsync()
    }

    /** Get a user preference. */
    fun getPreference(key: String): String? = preferences[key]?.content?.substringAfter(": ")
        ?.takeUnless { isTombstoned("$key: $it") }

    /** Store a full conversation exchange with associated memory items. */
    fun storeConversation(userText: String, assistantText: String, memoryItems: List<MemoryItem> = emptyList()) {
        // Add to rolling context
        addContextTurn(userText, assistantText)

        // Promote important memory items to episodic
        for (item in memoryItems) {
            if (item.relevance >= 0.7f && item.type != MemoryType.CONTEXT) {
                storeEpisodic(
                    content = item.content,
                    tags = item.tags,
                    relevance = item.relevance
                )
            }
        }
    }

    /** Add to rolling conversation context. */
    fun addContextTurn(userText: String, fridayText: String) {
        if (isTombstoned(userText) || isTombstoned(fridayText)) return
        val timestamp = System.currentTimeMillis()
        val userItem = MemoryItem(
            id = "ctx_u_${idCounter.incrementAndGet()}",
            type = MemoryType.CONTEXT,
            content = "User: $userText",
            timestamp = timestamp,
            tags = listOf("context", "user"),
            relevance = 0.9f
        )
        val fridayItem = MemoryItem(
            id = "ctx_j_${idCounter.incrementAndGet()}",
            type = MemoryType.CONTEXT,
            content = "FRIDAY: $fridayText",
            timestamp = timestamp + 1,
            tags = listOf("context", "friday"),
            relevance = 0.9f
        )

        scope.launch {
            synchronized(persistLock) {
                if (isTombstoned(userText) || isTombstoned(fridayText)) return@synchronized
                synchronized(contextOrderLock) {
                    contextOrder.add(userItem.id)
                    contextOrder.add(fridayItem.id)
                    while (contextOrder.size > MAX_CONTEXT_TURNS * 2) {
                        contextOrder.removeAt(0)
                    }
                }
                val current = conversationContext.value
                val updated = current + userItem + fridayItem
                val trimmed = if (updated.size > MAX_CONTEXT_TURNS * 2) {
                    updated.drop(updated.size - MAX_CONTEXT_TURNS * 2)
                } else {
                    updated
                }
                conversationContext.value = trimmed
            }
        }
    }

    /** Get recent conversation context. */
    fun getRecentContext(turns: Int = 5): List<MemoryItem> {
        return conversationContext.value.takeLast(turns * 2)
    }

    /** Query memories for context building (alias for retrieve with better name). */
    override fun queryMemories(query: String, limit: Int): List<MemoryItem> {
        val results = retrieve(query)
        return results.take(limit)
    }

    /** Core retrieval: find relevant memories for a query. */
    fun retrieve(query: String, context: List<MemoryItem> = emptyList()): List<MemoryItem> {
        val queryLower = query.lowercase()
        val queryWords = queryLower.split(Regex("\\s+")).filter { it.length > 2 }.toSet()
        val results = mutableListOf<MemoryItem>()

        // Score all memories
        val allMemories = mutableListOf<MemoryItem>()
        allMemories.addAll(facts.values)
        allMemories.addAll(episodicMemories.values)
        allMemories.addAll(preferences.values)
        allMemories.addAll(context)

        for (item in allMemories) {
            if (isTombstoned(item.content)) continue
            val score = calculateRelevance(item, queryLower, queryWords)
            if (score >= BodyConfig.MEMORY_RELEVANCE_THRESHOLD) {
                results.add(item.copy(relevance = score))
            }
        }

        // Sort by relevance descending, then by recency
        results.sortWith(compareByDescending<MemoryItem> { it.relevance }.thenByDescending { it.timestamp })
        return results.take(BodyConfig.MAX_MEMORY_ITEMS)
    }

    /** Calculate relevance score for a memory item. */
    private fun calculateRelevance(item: MemoryItem, queryLower: String, queryWords: Set<String>): Float {
        var score = item.relevance * 0.3f // Base relevance weight

        val contentLower = item.content.lowercase()
        val contentWords = contentLower.split(Regex("\\s+")).filter { it.length > 2 }.toSet()

        // Word overlap
        val overlap = queryWords.intersect(contentWords).size
        if (queryWords.isNotEmpty()) {
            score += (overlap.toFloat() / queryWords.size) * 0.5f
        }

        // Tag matching
        for (tag in item.tags) {
            if (queryLower.contains(tag.lowercase())) {
                score += 0.2f
            }
        }

        // Type boost
        score += when (item.type) {
            MemoryType.FACT -> 0.3f
            MemoryType.PREFERENCE -> 0.2f
            MemoryType.VOCABULARY -> 0.25f
            MemoryType.CONTEXT -> 0.1f
            MemoryType.EPISODIC -> 0.15f
        }

        // Recency boost (last 24h)
        val hoursAgo = (System.currentTimeMillis() - item.timestamp) / (1000 * 60 * 60)
        if (hoursAgo < 24) score += 0.1f * (1f - hoursAgo / 24f)

        return minOf(score, 1.0f)
    }

    /** Promote a conversation exchange to episodic memory (called by Human Core integration). */
    fun promoteToEpisodic(userText: String, fridayText: String, tags: List<String>, relevance: Float) {
        val content = "User: $userText\nFRIDAY: $fridayText"
        storeEpisodic(content, tags, relevance)
    }

    /** Trim episodic memories to max size. */
    private fun trimFacts() = trimOldestEntries(facts, MAX_FACTS) { it.timestamp }

    private fun trimPreferences() = trimOldestEntries(preferences, MAX_PREFERENCES) { it.timestamp }

    private fun trimEpisodic() {
        if (episodicMemories.size > MAX_EPISODIC) {
            val sorted = episodicMemories.values.toMutableList()
            sorted.sortBy { it.timestamp }
            val toRemove = sorted.take(episodicMemories.size - MAX_EPISODIC)
            for (item in toRemove) {
                episodicMemories.remove(item.id)
            }
        }
    }

    /** Persist to disk asynchronously. */
    private fun persistAsync() {
        synchronized(persistenceStateLock) {
            pendingPersistCount++
            if (pendingPersistCount == 1) persistIdle = CompletableDeferred()
        }
        scope.launch(Dispatchers.IO) {
            try {
                // Do not snapshot or write until the initial disk load/migration
                // has completed; otherwise a first-run mutation can erase old data.
                memoryLoaded.await()
                synchronized(persistLock) {
                    persistSnapshotLocked()
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                Log.w(TAG, "Persist failed: ${t.message}")
                onFailure(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "MEMORY",
                        operation = "persist",
                        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                        category = ai.friday.assistant.failure.FailureCategory.PERSISTENCE,
                        message = "Memory store persistence failed",
                        source = "MemoryStore",
                        cause = t.message,
                        dependency = "filesDir/humancore/body_memory.json",
                        recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                )
            } finally {
                synchronized(persistenceStateLock) {
                    pendingPersistCount--
                    if (pendingPersistCount == 0) persistIdle.complete(Unit)
                }
            }
        }
    }

    /** Snapshot and persist while [persistLock] is held. */
    private fun persistSnapshotLocked() {
        val json = JSONObject()
        val updatedAt = maxOf(
            idCounter.get(),
            episodicMemories.values.maxOfOrNull { it.timestamp } ?: 0L,
            facts.values.maxOfOrNull { it.timestamp } ?: 0L,
            preferences.values.maxOfOrNull { it.timestamp } ?: 0L
        )
        json.put("updated_at_ms", updatedAt)
        json.put("episodic", JSONArray(episodicMemories.values.map { toJson(it) }))
        json.put("facts", JSONArray(facts.values.map { toJson(it) }))
        json.put("preferences", JSONArray(preferences.values.map { toJson(it) }))
        val orderSnapshot = synchronized(contextOrderLock) { contextOrder.toList() }
        json.put("context_order", JSONArray(orderSnapshot))
        fileStorage.write(StoreKind.BODY_MEMORY, json.toString(2))
    }

    /** Load from disk. */
    private fun loadFromDisk() {
        scope.launch(Dispatchers.IO) {
            try {
                // Memory has its own document store. Older builds incorrectly
                // wrote this snapshot into DIALOGUE (an append-only JSONL log).
                // Migrate only a positively identified legacy memory document;
                // never reinterpret or overwrite actual dialogue entries.
                val current = fileStorage.read(StoreKind.BODY_MEMORY)
                val isLegacyMemory = current == null
                val json = if (current != null) {
                    JSONObject(current)
                } else {
                    val legacy = fileStorage.read(StoreKind.DIALOGUE) ?: return@launch
                    // DIALOGUE is normally JSONL. Ignore it unless it is one
                    // positively identified legacy MemoryStore JSON snapshot.
                    val candidate = runCatching { JSONObject(legacy) }.getOrNull() ?: return@launch
                    val isMemoryDocument = candidate.has("episodic") ||
                        candidate.has("facts") || candidate.has("preferences")
                    if (!isMemoryDocument) return@launch
                    candidate
                }
                loadArray(json, "episodic", episodicMemories)
                loadArray(json, "facts", facts)
                loadArray(json, "preferences", preferences)
                if (json.has("context_order")) {
                    val arr = json.getJSONArray("context_order")
                    synchronized(contextOrderLock) {
                        for (i in 0 until arr.length()) {
                            contextOrder.add(arr.getString(i))
                        }
                    }
                }
                trimEpisodic()
                trimFacts()
                trimPreferences()
                if (isLegacyMemory) {
                    fileStorage.write(StoreKind.BODY_MEMORY, json.toString(2))
                }
                Log.i(TAG, "Loaded: ${episodicMemories.size} episodic, ${facts.size} facts, ${preferences.size} prefs")
            } catch (e: Exception) {
                Log.w(TAG, "Load failed: ${e.message}")
                onFailure(
                    ai.friday.assistant.failure.FailureReport(
                        subsystem = "MEMORY",
                        operation = "load",
                        severity = ai.friday.assistant.failure.FailureSeverity.RECOVERABLE,
                        category = ai.friday.assistant.failure.FailureCategory.PERSISTENCE,
                        message = "Memory store load failed — started empty",
                        source = "MemoryStore",
                        cause = e.message,
                        dependency = "filesDir/humancore/body_memory.json",
                        recoverability = ai.friday.assistant.failure.Recoverability.RECOVERABLE,
                        recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                    )
                )
            } finally {
                memoryLoaded.complete(Unit)
            }
        }
    }

    private fun loadArray(json: JSONObject, key: String, target: ConcurrentHashMap<String, MemoryItem>) {
        if (!json.has(key)) return
        val arr = json.getJSONArray(key)
        for (i in 0 until arr.length()) {
            val item = fromJson(arr.getJSONObject(i))
            target.putIfAbsent(item.id, item)
        }
    }

    private fun toJson(item: MemoryItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("type", item.type.name)
        put("content", item.content)
        put("timestamp", item.timestamp)
        put("tags", JSONArray(item.tags))
        put("relevance", item.relevance)
    }

    private fun fromJson(json: JSONObject): MemoryItem = MemoryItem(
        id = json.getString("id"),
        type = MemoryType.valueOf(json.getString("type")),
        content = json.getString("content"),
        timestamp = json.getLong("timestamp"),
        tags = (0 until json.getJSONArray("tags").length()).map { json.getJSONArray("tags").getString(it) },
        relevance = json.getDouble("relevance").toFloat()
    )
}