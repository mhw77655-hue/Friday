package ai.friday.assistant.remotecontrol

import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sequential bounded batch coordinator. The transport adapter is injected and must itself
 * enforce authenticated TLS, fixed ADB service primitives and action-specific timeouts.
 *
 * This layer never interprets arbitrary shell, never retries mutations and never marks a
 * step successful without an adapter-produced postcondition receipt.
 */
internal class RemoteTabletBatchExecutor(
    private val clock: Clock,
    private val maxBatchDurationMs: Long = DEFAULT_BATCH_DEADLINE_MS,
    allowedPackages: Set<String> = emptySet()
) {
    private val approvedPackages = allowedPackages.toSet()
    fun interface Clock { fun elapsedRealtime(): Long }

    interface Port {
        suspend fun execute(step: RemoteTabletActionPolicy.Step): Execution
        suspend fun verify(step: RemoteTabletActionPolicy.Step, execution: Execution): Verification
        suspend fun observeAfterMutation()
    }

    data class Execution(
        val commandAccepted: Boolean,
        val summary: String,
        val evidenceReference: String? = null
    )

    data class Verification(
        val satisfied: Boolean,
        val summary: String,
        val evidenceReference: String? = null
    )

    data class StepReceipt(
        val index: Int,
        val kind: RemoteTabletActionPolicy.Kind,
        val executed: Boolean,
        val verified: Boolean,
        val summary: String,
        val evidenceReference: String? = null,
        val outcomeUnknown: Boolean = false
    )

    data class BatchReceipt(
        val complete: Boolean,
        val startedAtElapsedMs: Long,
        val finishedAtElapsedMs: Long,
        val receipts: List<StepReceipt>,
        val failureCode: String? = null
    )

    suspend fun execute(
        steps: List<RemoteTabletActionPolicy.Step>,
        port: Port
    ): BatchReceipt {
        RemoteTabletActionPolicy.validate(steps, approvedPackages)
        require(maxBatchDurationMs in 1..MAX_BATCH_DEADLINE_MS) { "remote_batch_deadline_invalid" }
        val started = clock.elapsedRealtime()
        val deadline = started + maxBatchDurationMs
        val receipts = mutableListOf<StepReceipt>()

        for ((index, step) in steps.withIndex()) {
            var executionReturned = false
            if (clock.elapsedRealtime() >= deadline) {
                return receipt(false, started, receipts, "remote_batch_deadline_exceeded")
            }
            try {
                val execution = withTimeoutOrNull((deadline - clock.elapsedRealtime()).coerceAtLeast(0L)) {
                    port.execute(step)
                } ?: return timedOut(index, step, started, receipts, executionReturned = false)

                executionReturned = true
                if (!execution.commandAccepted) {
                    receipts += StepReceipt(index, step.kind, true, false, execution.summary.take(240))
                    return receipt(false, started, receipts, "remote_action_not_accepted")
                }

                val mutatesDevice = step.kind in MUTATING_KINDS
                if (mutatesDevice) {
                    val observed = withTimeoutOrNull((deadline - clock.elapsedRealtime()).coerceAtLeast(0L)) {
                        port.observeAfterMutation()
                        true
                    } ?: return timedOut(index, step, started, receipts, executionReturned = true)
                }

                val verification = withTimeoutOrNull((deadline - clock.elapsedRealtime()).coerceAtLeast(0L)) {
                    port.verify(step, execution)
                } ?: return timedOut(index, step, started, receipts, executionReturned = true)

                val evidenceBacked = verification.satisfied && !verification.evidenceReference.isNullOrBlank()
                receipts += StepReceipt(
                    index = index,
                    kind = step.kind,
                    executed = true,
                    verified = evidenceBacked,
                    summary = verification.summary.take(240),
                    evidenceReference = verification.evidenceReference?.take(512)
                )
                if (!evidenceBacked) {
                    return receipt(false, started, receipts, "remote_postcondition_failed")
                }
            } catch (failure: kotlinx.coroutines.CancellationException) {
                throw failure
            } catch (_: Exception) {
                receipts += StepReceipt(index, step.kind, executionReturned, false, "transport or verification failure", outcomeUnknown = true)
                return receipt(false, started, receipts, "remote_step_failed")
            }
        }
        return receipt(true, started, receipts, null)
    }

    private fun timedOut(
        index: Int,
        step: RemoteTabletActionPolicy.Step,
        started: Long,
        receipts: MutableList<StepReceipt>,
        executionReturned: Boolean
    ): BatchReceipt {
        receipts += StepReceipt(
            index = index,
            kind = step.kind,
            executed = executionReturned,
            verified = false,
            summary = "deadline exceeded; reconcile device state before retry",
            outcomeUnknown = true
        )
        return receipt(false, started, receipts, "remote_batch_deadline_exceeded")
    }

    private fun receipt(
        complete: Boolean,
        started: Long,
        receipts: List<StepReceipt>,
        failure: String?
    ) = BatchReceipt(
        complete = complete,
        startedAtElapsedMs = started,
        finishedAtElapsedMs = clock.elapsedRealtime(),
        receipts = receipts.toList(),
        failureCode = failure
    )

    private companion object {
        const val DEFAULT_BATCH_DEADLINE_MS = 60_000L
        const val MAX_BATCH_DEADLINE_MS = 120_000L
        val MUTATING_KINDS = setOf(
            RemoteTabletActionPolicy.Kind.TAP,
            RemoteTabletActionPolicy.Kind.TYPE,
            RemoteTabletActionPolicy.Kind.SWIPE,
            RemoteTabletActionPolicy.Kind.BACK,
            RemoteTabletActionPolicy.Kind.OPEN_APP
        )
    }
}
