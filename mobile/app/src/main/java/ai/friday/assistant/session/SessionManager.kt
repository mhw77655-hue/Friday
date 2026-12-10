package ai.friday.assistant.session

import android.content.Context
import ai.friday.assistant.humancore.store.FileStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

/**
 * SessionManager - manages conversation sessions locally.
 * Persists to filesDir/sessions/sessions.jsonl.
 *
 * Initialization is an explicit barrier: callers cannot mutate state while the
 * asynchronous disk snapshot is still loading. All compound state/file updates
 * are serialized so startup reads cannot overwrite a just-created session and
 * concurrent mutations cannot lose one another.
 */
class SessionManager(
    private val context: Context,
    private val fileStorage: FileStorage,
    private val scope: CoroutineScope
) {
    private val sessionsDir = fileStorage.baseDir.resolve("sessions")
    private val sessionsFile = sessionsDir.resolve("sessions.jsonl")
    private val activeSessionFile = sessionsDir.resolve("active.json")
    private val idCounter = AtomicLong(System.currentTimeMillis())
    private val operationMutex = Mutex()
    private val initialized = CompletableDeferred<Unit>()

    @Volatile
    private var initializationFailure: Exception? = null

    private val _sessions = MutableStateFlow<List<Session>>(emptyList())
    val sessions = _sessions.asStateFlow()

    private val _activeSession = MutableStateFlow<Session?>(null)
    val activeSession = _activeSession.asStateFlow()

    init {
        sessionsDir.mkdirs()
        scope.launch {
            try {
                loadSessionsFromDisk()
            } catch (cancelled: CancellationException) {
                initializationFailure = IllegalStateException(
                    "Session storage initialization was cancelled.",
                    cancelled
                )
                throw cancelled
            } catch (failure: Exception) {
                initializationFailure = failure
            } finally {
                initialized.complete(Unit)
            }
        }
    }

    private suspend fun awaitInitialized() {
        initialized.await()
        initializationFailure?.let {
            throw IllegalStateException("Session storage could not be initialized.", it)
        }
    }

    /** Start a new session and make it active as one serialized operation. */
    suspend fun startSession(
        environmentId: String,
        initialMessage: String? = null
    ): Session = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            val session = Session(
                id = "session-${idCounter.incrementAndGet()}",
                environmentId = environmentId,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                messageCount = if (initialMessage == null) 0 else 1,
                metadata = mutableMapOf(),
                messages = initialMessage?.let {
                    listOf(
                        SessionMessage(
                            id = "msg-${idCounter.incrementAndGet()}",
                            role = MessageRole.USER,
                            content = it,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                } ?: emptyList()
            )
            persistSession(session)
            val updated = _sessions.value + session
            _sessions.value = updated
            persistActiveSessionId(session.id)
            _activeSession.value = session
            session
        }
    }

    /** Get session by ID after the durable startup snapshot is available. */
    suspend fun getSession(id: String): Session? = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock { _sessions.value.find { it.id == id } }
    }

    /** Set active session; only sessions in the durable store may become active. */
    suspend fun setActiveSession(session: Session) = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            val stored = _sessions.value.find { it.id == session.id }
                ?: throw IllegalArgumentException("Session not found: ${session.id}")
            persistActiveSessionId(stored.id)
            _activeSession.value = stored
        }
    }

    /** Set active session by ID. */
    suspend fun setActiveSession(sessionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            val session = _sessions.value.find { it.id == sessionId }
                ?: return@withLock Result.failure(IllegalArgumentException("Session not found"))
            persistActiveSessionId(session.id)
            _activeSession.value = session
            Result.success(Unit)
        }
    }

    /** Add a message to a persisted session. */
    suspend fun addMessage(
        sessionId: String,
        role: MessageRole,
        content: String,
        metadata: Map<String, String> = emptyMap()
    ): Result<SessionMessage> = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            val session = _sessions.value.find { it.id == sessionId }
                ?: return@withLock Result.failure(IllegalArgumentException("Session not found"))

            val message = SessionMessage(
                id = "msg-${idCounter.incrementAndGet()}",
                role = role,
                content = content,
                timestamp = System.currentTimeMillis(),
                metadata = metadata
            )
            val updatedSession = session.copy(
                messages = session.messages + message,
                messageCount = session.messageCount + 1,
                updatedAt = System.currentTimeMillis()
            )
            val updated = _sessions.value.map { existing ->
                if (existing.id == sessionId) updatedSession else existing
            }
            rewriteAllSessions(updated)
            _sessions.value = updated
            if (_activeSession.value?.id == sessionId) {
                _activeSession.value = updatedSession
            }
            Result.success(message)
        }
    }

    /** End the active session without losing its last durable update. */
    suspend fun endSession(): Result<Unit> = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            val active = _activeSession.value
            if (active != null) {
                val updatedSession = active.copy(updatedAt = System.currentTimeMillis())
                val updated = _sessions.value.map { existing ->
                    if (existing.id == active.id) updatedSession else existing
                }
                rewriteAllSessions(updated)
                _sessions.value = updated
            }
            persistActiveSessionId(null)
            _activeSession.value = null
            Result.success(Unit)
        }
    }

    /** Delete a session and preserve unrelated active sessions. */
    suspend fun deleteSession(sessionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            _sessions.value.find { it.id == sessionId }
                ?: return@withLock Result.failure(IllegalArgumentException("Session not found"))
            val updated = _sessions.value.filterNot { it.id == sessionId }
            val deletingActive = _activeSession.value?.id == sessionId
            if (deletingActive) {
                persistActiveSessionId(null)
                _activeSession.value = null
            }
            rewriteAllSessions(updated)
            _sessions.value = updated
            Result.success(Unit)
        }
    }

    /** List sessions for an environment. */
    suspend fun listSessions(environmentId: String? = null): List<Session> = withContext(Dispatchers.IO) {
        awaitInitialized()
        operationMutex.withLock {
            _sessions.value
                .filter { environmentId == null || it.environmentId == environmentId }
                .sortedByDescending { it.updatedAt }
        }
    }

    private suspend fun loadSessionsFromDisk() = withContext(Dispatchers.IO) {
        val loaded = mutableListOf<Session>()
        if (sessionsFile.exists()) {
            sessionsFile.readLines().forEach { line ->
                if (line.isNotBlank()) {
                    runCatching { Session.fromJson(JSONObject(line)) }
                        .getOrNull()
                        ?.let(loaded::add)
                }
            }
        }
        val activeId = if (activeSessionFile.exists()) activeSessionFile.readText().trim() else ""
        _sessions.value = loaded
        _activeSession.value = loaded.find { it.id == activeId }
    }

    private fun persistSession(session: Session) {
        fileStorage.append(sessionsFile, session.toJson().toString())
    }

    private fun rewriteAllSessions(sessions: List<Session>) {
        val content = if (sessions.isEmpty()) {
            ""
        } else {
            sessions.joinToString("\n") { it.toJson().toString() } + "\n"
        }
        fileStorage.write(sessionsFile, content)
    }

    private fun persistActiveSessionId(sessionId: String?) {
        fileStorage.write(activeSessionFile, sessionId ?: "")
    }

    /** UI-friendly observe method returning LiveData of all sessions. */
    fun observeSessionsForUI(): LiveData<List<Session>> = sessions.asLiveData(Dispatchers.Main)

    /** UI-friendly observe method returning LiveData of active session. */
    fun observeActiveSessionForUI(): LiveData<Session?> = activeSession.asLiveData(Dispatchers.Main)

    companion object {
        fun create(context: Context = android.app.Application()): SessionManager = SessionManager(
            context = context,
            fileStorage = FileStorage(context.filesDir),
            scope = CoroutineScope(Dispatchers.Main)
        )
    }
}

/** Conversation session */
data class Session(
    val id: String,
    val environmentId: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int,
    val metadata: Map<String, String>,
    val messages: List<SessionMessage>
) {
    /** Manual JSON round-trip (kotlinx-serialization is not in the build). */
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("environmentId", environmentId)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
        put("messageCount", messageCount)
        put("metadata", JSONObject(metadata))
        put("messages", org.json.JSONArray(messages.map { it.toJson() }))
    }

    companion object {
        fun fromJson(o: JSONObject): Session = Session(
            id = o.getString("id"),
            environmentId = o.optString("environmentId"),
            createdAt = o.optLong("createdAt"),
            updatedAt = o.optLong("updatedAt"),
            messageCount = o.optInt("messageCount"),
            metadata = o.optJSONObject("metadata")?.let { jo ->
                buildMap {
                    jo.keys().forEach { k -> this[k] = jo.optString(k) }
                }
            } ?: emptyMap(),
            messages = o.optJSONArray("messages")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    runCatching { SessionMessage.fromJson(arr.getJSONObject(i)) }.getOrNull()
                }
            } ?: emptyList()
        )
    }
}

/** Session message */
data class SessionMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Long,
    val metadata: Map<String, String> = emptyMap()
) {
    /** Manual JSON round-trip (kotlinx-serialization is not in the build). */
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role.name)
        put("content", content)
        put("timestamp", timestamp)
        put("metadata", JSONObject(metadata))
    }

    companion object {
        fun fromJson(o: JSONObject): SessionMessage = SessionMessage(
            id = o.getString("id"),
            role = runCatching { MessageRole.valueOf(o.getString("role")) }
                .getOrDefault(MessageRole.USER),
            content = o.optString("content"),
            timestamp = o.optLong("timestamp"),
            metadata = o.optJSONObject("metadata")?.let { jo ->
                buildMap {
                    jo.keys().forEach { k -> this[k] = jo.optString(k) }
                }
            } ?: emptyMap()
        )
    }
}

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM,
    TOOL
}
