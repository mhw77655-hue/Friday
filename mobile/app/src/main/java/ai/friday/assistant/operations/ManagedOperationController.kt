package ai.friday.assistant.operations

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

/**
 * Shared lifecycle for long-running Friday operations.
 *
 * A successful operation must pass an independent postcondition before its
 * commit action is allowed. The controller serializes access to shared
 * operation state and gives every caller the same cancellation/failure model.
 */
enum class ManagedOperationPhase {
    IDLE, STARTING, RUNNING, VERIFYING, COMMITTING, SUCCEEDED, FAILED, CANCELLED
}

data class ManagedOperationSnapshot(
    val kind: String? = null,
    val operationId: String? = null,
    val phase: ManagedOperationPhase = ManagedOperationPhase.IDLE,
    val detail: String? = null,
    val completedUnits: Long = 0L,
    val totalUnits: Long? = null,
    val errorCode: String? = null
) {
    val isActive: Boolean
        get() = phase in setOf(
            ManagedOperationPhase.STARTING,
            ManagedOperationPhase.RUNNING,
            ManagedOperationPhase.VERIFYING,
            ManagedOperationPhase.COMMITTING
        )
}

class OperationAlreadyRunningException :
    IllegalStateException("Friday is already running another managed operation.")

class OperationVerificationException(message: String) : IllegalStateException(message)

class ManagedOperationController {
    private val gate = Mutex()
    private val mutableState = MutableStateFlow(ManagedOperationSnapshot())
    val state = mutableState.asStateFlow()

    suspend fun <T> execute(
        kind: String,
        operationId: String,
        block: suspend ManagedOperationSession.() -> T
    ): T {
        require(kind.matches(Regex("[a-z][a-z0-9._-]{1,63}")))
        require(operationId.matches(Regex("[A-Za-z0-9._:-]{1,96}")))
        if (!gate.tryLock()) throw OperationAlreadyRunningException()

        val session = ManagedOperationSession { mutableState.value = it }
        try {
            session.begin(kind, operationId)
            val result = session.block()
            check(session.isCommitted) {
                "A managed operation cannot succeed without verified commit."
            }
            session.finish(ManagedOperationPhase.SUCCEEDED)
            return result
        } catch (cancelled: CancellationException) {
            session.finish(ManagedOperationPhase.CANCELLED, "CANCELLED")
            throw cancelled
        } catch (failure: Throwable) {
            session.finish(
                ManagedOperationPhase.FAILED,
                failure::class.java.simpleName.take(64).ifBlank { "FAILURE" }
            )
            throw failure
        } finally {
            gate.unlock()
        }
    }
}

class ManagedOperationSession internal constructor(
    private val publish: (ManagedOperationSnapshot) -> Unit
) {
    private var snapshot = ManagedOperationSnapshot()
    private var verified = false
    internal var isCommitted: Boolean = false
        private set

    internal fun begin(kind: String, operationId: String) {
        update(ManagedOperationPhase.STARTING, detail = "START")
        snapshot = snapshot.copy(kind = kind, operationId = operationId)
        publish(snapshot)
        update(ManagedOperationPhase.RUNNING, detail = "RUN")
    }

    fun stage(name: String) {
        require(name.matches(Regex("[A-Z][A-Z0-9_]{0,47}")))
        check(snapshot.isActive) { "Cannot update a terminal operation." }
        snapshot = snapshot.copy(detail = name)
        publish(snapshot)
    }

    fun reportProgress(completed: Long, total: Long? = null) {
        require(completed >= 0L && (total == null || total >= completed))
        check(snapshot.isActive) { "Cannot report progress for a terminal operation." }
        snapshot = snapshot.copy(completedUnits = completed, totalUnits = total)
        publish(snapshot)
    }

    suspend fun verify(
        failureMessage: String,
        postcondition: suspend () -> Boolean
    ) {
        check(!verified) { "A managed operation may only be verified once." }
        update(ManagedOperationPhase.VERIFYING, detail = "VERIFY")
        if (!postcondition()) throw OperationVerificationException(failureMessage)
        verified = true
    }

    suspend fun commit(action: suspend () -> Unit) {
        check(verified) { "Commit is forbidden until the independent postcondition passes." }
        check(!isCommitted) { "A managed operation may only commit once." }
        update(ManagedOperationPhase.COMMITTING, detail = "COMMIT")
        action()
        isCommitted = true
    }

    internal fun finish(phase: ManagedOperationPhase, errorCode: String? = null) {
        snapshot = snapshot.copy(phase = phase, detail = phase.name, errorCode = errorCode)
        publish(snapshot)
    }

    private fun update(phase: ManagedOperationPhase, detail: String) {
        snapshot = snapshot.copy(phase = phase, detail = detail)
        publish(snapshot)
    }
}
