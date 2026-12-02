package ai.friday.assistant.approvals

import ai.friday.assistant.FridayEngine
import ai.friday.assistant.humancore.store.FileStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

/**
 * Local Approval Queue - manages approval requests for high-risk actions.
 * Persists to filesDir/approvals/approvals.jsonl
 * Works offline, syncs with OS Portal when attached.
 */
class LocalApprovalQueue(
    private val fileStorage: FileStorage,
    private val scope: CoroutineScope
) {
    private val approvalsDir = fileStorage.baseDir.resolve("approvals")
    private val approvalsFile = approvalsDir.resolve("approvals.jsonl")
    private val idCounter = AtomicLong(System.currentTimeMillis())
    // Serializes read-check-write decisions so approve/deny cannot both win.
    private val mutationMutex = Mutex()

    private val _approvals = MutableStateFlow<List<ApprovalRequest>>(emptyList())
    val approvals = _approvals.asStateFlow()

    private val _pendingApprovals = MutableStateFlow<List<ApprovalRequest>>(emptyList())
    val pendingApprovals = _pendingApprovals.asStateFlow()

    init {
        approvalsDir.mkdirs()
        scope.launch { loadApprovals() }
    }

    /** UI-friendly observe method returning LiveData of ApprovalEntry */
    fun observeApprovalsForUI(): LiveData<List<ApprovalEntry>> {
        return pendingApprovals
            .map { it.map { ApprovalEntry.from(it) } }
            .asLiveData(Dispatchers.Main)
    }

    /** Request approval for an action */
    suspend fun requestApproval(
        taskId: String,
        capability: String,
        riskLevel: RiskLevel,
        description: String,
        arguments: Map<String, Any>,
        requestedBy: String,
        expiresInMs: Long = 5 * 60 * 1000 // 5 minutes default
    ): ApprovalRequest {
        val approval = ApprovalRequest(
            id = "approval-${idCounter.incrementAndGet()}",
            taskId = taskId,
            capability = capability,
            riskLevel = riskLevel,
            description = description,
            arguments = java.util.Collections.unmodifiableMap(arguments.toMap()),
            requestedBy = requestedBy,
            status = ApprovalStatus.PENDING,
            requestedAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + expiresInMs,
            decidedAt = null,
            decidedBy = null,
            decision = null
        )
        addApproval(approval)
        return approval
    }

    /** Get approval by ID */
    suspend fun getApproval(id: String): ApprovalRequest? = withContext(Dispatchers.IO) {
        _approvals.value.find { it.id == id }
    }

    /** List approvals by status */
    suspend fun listApprovals(status: ApprovalStatus? = null): List<ApprovalRequest> = withContext(Dispatchers.IO) {
        _approvals.value.filter { status == null || it.status == status }
    }

    /** Approve a request */
    suspend fun approve(approvalId: String, decidedBy: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            val approval = _approvals.value.find { it.id == approvalId }
                ?: return@withLock Result.failure(IllegalArgumentException("Approval not found"))
            if (approval.status != ApprovalStatus.PENDING) {
                return@withLock Result.failure(IllegalStateException("Approval not pending"))
            }
            val now = System.currentTimeMillis()
            if (approval.expiresAt <= now) {
                updateApprovalLocked(approval.copy(
                    status = ApprovalStatus.EXPIRED,
                    decidedAt = now,
                    decidedBy = "system",
                    decision = ApprovalDecision.EXPIRE
                ))
                return@withLock Result.failure(IllegalStateException("Approval expired"))
            }
            updateApprovalLocked(approval.copy(
                status = ApprovalStatus.APPROVED,
                decidedAt = now,
                decidedBy = decidedBy,
                decision = ApprovalDecision.APPROVE
            ))
            Result.success(Unit)
        }
    }

    /** Deny a request */
    suspend fun deny(approvalId: String, decidedBy: String, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            val approval = _approvals.value.find { it.id == approvalId }
                ?: return@withLock Result.failure(IllegalArgumentException("Approval not found"))
            if (approval.status != ApprovalStatus.PENDING) {
                return@withLock Result.failure(IllegalStateException("Approval not pending"))
            }
            val now = System.currentTimeMillis()
            if (approval.expiresAt <= now) {
                updateApprovalLocked(approval.copy(
                    status = ApprovalStatus.EXPIRED,
                    decidedAt = now,
                    decidedBy = "system",
                    decision = ApprovalDecision.EXPIRE
                ))
                return@withLock Result.failure(IllegalStateException("Approval expired"))
            }
            updateApprovalLocked(approval.copy(
                status = ApprovalStatus.DENIED,
                decidedAt = now,
                decidedBy = decidedBy,
                decision = ApprovalDecision.DENY,
                decisionReason = reason.trim().take(500).ifBlank { null }
            ))
            Result.success(Unit)
        }
    }

    /** Defer a request */
    suspend fun defer(approvalId: String, decidedBy: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            val approval = _approvals.value.find { it.id == approvalId }
                ?: return@withLock Result.failure(IllegalArgumentException("Approval not found"))
            if (approval.status != ApprovalStatus.PENDING) {
                return@withLock Result.failure(IllegalStateException("Approval not pending"))
            }
            val now = System.currentTimeMillis()
            if (approval.expiresAt <= now) {
                updateApprovalLocked(approval.copy(
                    status = ApprovalStatus.EXPIRED,
                    decidedAt = now,
                    decidedBy = "system",
                    decision = ApprovalDecision.EXPIRE
                ))
                return@withLock Result.failure(IllegalStateException("Approval expired"))
            }
            updateApprovalLocked(approval.copy(
                status = ApprovalStatus.DEFERRED,
                decidedAt = now,
                decidedBy = decidedBy,
                decision = ApprovalDecision.DEFER
            ))
            Result.success(Unit)
        }
    }

    /**
     * Consume an approved destructive action exactly once. The approval is bound
     * to the immutable task, capability and complete string-only argument map.
     * Call this immediately before invoking the typed external operation.
     *
     * A consumed approval is never restored after an operation failure: the
     * owner must issue a fresh approval for a retry.
     */
    suspend fun consumeApproved(
        approvalId: String,
        expectedTaskId: String,
        expectedCapability: String,
        expectedArguments: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        // Snapshot caller-owned input before switching dispatchers or taking the lock.
        val expected = expectedArguments.toMap()
        return withContext(Dispatchers.IO) {
            mutationMutex.withLock {
                val approval = _approvals.value.firstOrNull { it.id == approvalId }
                    ?: return@withLock false
                if (approval.status != ApprovalStatus.APPROVED ||
                    approval.decision != ApprovalDecision.APPROVE
                ) return@withLock false

                if (approval.expiresAt <= nowEpochMs) {
                    updateApprovalLocked(approval.copy(
                        status = ApprovalStatus.EXPIRED,
                        decidedAt = nowEpochMs,
                        decidedBy = "system",
                        decision = ApprovalDecision.EXPIRE
                    ))
                    return@withLock false
                }

                val ownerDecision = approval.decidedBy?.isNotBlank() == true &&
                    !approval.decidedBy.equals("system", ignoreCase = true)
                val exactArguments = approval.arguments.size == expected.size &&
                    expected.all { (key, value) ->
                        approval.arguments[key] is String && approval.arguments[key] == value
                    }
                if (!ownerDecision ||
                    approval.taskId != expectedTaskId ||
                    approval.capability != expectedCapability ||
                    !exactArguments
                ) return@withLock false

                updateApprovalLocked(approval.copy(status = ApprovalStatus.CONSUMED))
                true
            }
        }
    }

    /** Check for expired approvals */
    suspend fun checkExpired(): List<ApprovalRequest> = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            val now = System.currentTimeMillis()
            val expired = _approvals.value.filter {
                it.status == ApprovalStatus.PENDING && it.expiresAt <= now
            }
            expired.forEach { approval ->
                updateApprovalLocked(approval.copy(
                    status = ApprovalStatus.EXPIRED,
                    decidedAt = now,
                    decidedBy = "system",
                    decision = ApprovalDecision.EXPIRE
                ))
            }
            expired
        }
    }

    private suspend fun addApproval(approval: ApprovalRequest) = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            _approvals.value = _approvals.value + approval
            persistApproval(approval)
            refreshDerivedFlows()
        }
    }

    /** Caller must hold mutationMutex. */
    private fun updateApprovalLocked(approval: ApprovalRequest) {
        val current = _approvals.value
        val index = current.indexOfFirst { it.id == approval.id }
        if (index >= 0) {
            _approvals.value = current.toMutableList().apply { set(index, approval) }
            rewriteAllApprovals()
            refreshDerivedFlows()
        }
    }

    private fun refreshDerivedFlows() {
        _pendingApprovals.value = _approvals.value.filter { it.status == ApprovalStatus.PENDING }
    }

    private suspend fun loadApprovals() = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            if (!approvalsFile.exists()) return@withLock
            val loaded = mutableListOf<ApprovalRequest>()
            approvalsFile.readLines().forEach { line ->
                if (line.isNotBlank()) {
                    try {
                        loaded.add(ApprovalRequest.fromJson(JSONObject(line)))
                    } catch (_: Exception) {
                        // Skip corrupted lines without blocking the queue.
                    }
                }
            }
            if (_approvals.value.isEmpty()) {
                _approvals.value = loaded
                refreshDerivedFlows()
            }
        }
    }

    private fun persistApproval(approval: ApprovalRequest) {
        fileStorage.append(approvalsFile, approval.toJson().toString())
    }

    private fun rewriteAllApprovals() {
        val content = _approvals.value.joinToString("\n") { it.toJson().toString() } + "\n"
        fileStorage.write(approvalsFile, content)
    }

    companion object {
        fun create(): LocalApprovalQueue = LocalApprovalQueue(
            fileStorage = FileStorage(FridayEngine.appContext().filesDir),
            scope = CoroutineScope(Dispatchers.Main)
        )
    }
}

/** Approval request entity */
data class ApprovalRequest(
    val id: String,
    val taskId: String,
    val capability: String,
    val riskLevel: RiskLevel,
    val description: String,
    val arguments: Map<String, Any>,
    val requestedBy: String,
    val status: ApprovalStatus,
    val requestedAt: Long,
    val expiresAt: Long,
    val decidedAt: Long?,
    val decidedBy: String?,
    val decision: ApprovalDecision?,
    val decisionReason: String? = null
) {
    /** Manual JSON round-trip (kotlinx-serialization is not in the build). */
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("taskId", taskId)
        put("capability", capability)
        put("riskLevel", riskLevel.name)
        put("description", description)
        put("arguments", JSONObject(arguments.mapValues { (_, v) -> jsonApprovalValue(v) }))
        put("requestedBy", requestedBy)
        put("status", status.name)
        put("requestedAt", requestedAt)
        put("expiresAt", expiresAt)
        decidedAt?.let { put("decidedAt", it) }
        decidedBy?.let { put("decidedBy", it) }
        decision?.let { put("decision", it.name) }
        decisionReason?.let { put("decisionReason", it) }
    }

    companion object {
        fun fromJson(o: JSONObject): ApprovalRequest = ApprovalRequest(
            id = o.getString("id"),
            taskId = o.optString("taskId"),
            capability = o.optString("capability"),
            riskLevel = runCatching { RiskLevel.valueOf(o.getString("riskLevel")) }
                .getOrDefault(RiskLevel.MEDIUM),
            description = o.optString("description"),
            arguments = o.optJSONObject("arguments")?.let { fromJsonArguments(it) } ?: emptyMap(),
            requestedBy = o.optString("requestedBy"),
            // Unknown/corrupt states must never become actionable pending approvals.
            status = runCatching { ApprovalStatus.valueOf(o.getString("status")) }
                .getOrDefault(ApprovalStatus.EXPIRED),
            requestedAt = o.optLong("requestedAt"),
            expiresAt = o.optLong("expiresAt"),
            decidedAt = if (o.has("decidedAt")) o.optLong("decidedAt") else null,
            decidedBy = o.optString("decidedBy").takeIf { it.isNotBlank() },
            decision = o.optString("decision").takeIf { it.isNotBlank() }
                ?.let { runCatching { ApprovalDecision.valueOf(it) }.getOrNull() },
            decisionReason = o.optString("decisionReason").takeIf { it.isNotBlank() }
        )

        private fun fromJsonArguments(jo: JSONObject): Map<String, Any> {
            val out = mutableMapOf<String, Any>()
            jo.keys().forEach { key ->
                val v = jo.opt(key)
                if (v != null && v != org.json.JSONObject.NULL) out[key] = v
            }
            return java.util.Collections.unmodifiableMap(out)
        }
    }
}

enum class ApprovalStatus {
    PENDING,
    APPROVED,
    DENIED,
    DEFERRED,
    EXPIRED,
    CONSUMED
}

enum class ApprovalDecision {
    APPROVE,
    DENY,
    DEFER,
    EXPIRE
}

enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}

/** UI-friendly approval entry */
data class ApprovalEntry(
    val id: String,
    val taskId: String,
    val capability: String,
    val riskLevel: String,
    val description: String,
    val status: String,
    val expiresAt: Long
) {
    companion object {
        fun from(approval: ApprovalRequest): ApprovalEntry = ApprovalEntry(
            id = approval.id,
            taskId = approval.taskId,
            capability = approval.capability,
            riskLevel = approval.riskLevel.name,
            description = approval.description,
            status = approval.status.name,
            expiresAt = approval.expiresAt
        )
    }
}

/** Map value that JSONObject can store directly. */
internal fun jsonApprovalValue(v: Any?): Any = when (v) {
    is Int, is Long, is Double, is Float, is Boolean, is String -> v
    is Map<*, *> -> JSONObject(v.mapKeys { it.key.toString() }.mapValues { jsonApprovalValue(it.value) })
    is List<*> -> org.json.JSONArray(v.map { jsonApprovalValue(it) })
    null -> org.json.JSONObject.NULL
    else -> v.toString()
}
