package ai.friday.assistant.cognitive.capability

import ai.friday.assistant.cognitive.CognitiveEngine.CognitiveEvent
import ai.friday.assistant.cognitive.DecisionOutcome
import ai.friday.assistant.cognitive.execution.ActionFailure
import ai.friday.assistant.cognitive.execution.ActionRequest
import ai.friday.assistant.cognitive.execution.ExecutionResult
import ai.friday.assistant.cognitive.execution.ExecutionState
import ai.friday.assistant.cognitive.execution.ExecutionStatus
import ai.friday.assistant.cognitive.execution.PlanDriver
import ai.friday.assistant.cognitive.immune.PartialFailureEvaluator
import ai.friday.assistant.cognitive.immune.PartialFailureVerdict
import ai.friday.assistant.cognitive.planning.GoalPlanner
import ai.friday.assistant.cognitive.planning.PlanGraph
import ai.friday.assistant.cognitive.planning.PlanNode
import ai.friday.assistant.cognitive.planning.nextActionable
import ai.friday.assistant.cognitive.PlanStatus
import ai.friday.assistant.cognitive.PlanStepStatus
import ai.friday.assistant.cognitive.planning.ReplanStatus
import kotlinx.coroutines.CancellationException

/**
 * 01F — capability-resolved planning & execution.
 *
 * Connects the existing builds end-to-end without adding capabilities:
 *
 *   PlanGraph → nextActionable → ActionRequest
 *   → CapabilityResolver (explicit resolution, for state + observability)
 *   → CapabilityInvoker (through the fabric boundary — never the raw capability)
 *   → ExecutionResult → PlanDriver update → DecisionOutcome
 *   → PartialFailureEvaluator → GoalPlanner.replan when required
 *
 * Reuses every existing contract: [ActionRequest] / [ExecutionResult], the 01C
 * [PlanDriver] seam, 01B [GoalPlanner], 01D [PartialFailureEvaluator] and the
 * immune layer (the fabric invoker is the only execution path), and 01E
 * [CapabilityFabric] / [Resolution] / [CapabilityInvocation]. No new retry or
 * circuit system exists here — resolution/invocation/degradation all flow
 * through the fabric and the immune system.
 *
 * Resolution is explicit because the executor needs the structured [Resolution]
 * (which capability, or which reason) before committing to invocation; the
 * fabric's [CapabilityInvoker.invokeResolved] then enforces the same boundary
 * checks without re-resolving.
 */
class CapabilityExecutor(
    private val fabric: CapabilityFabric,
    private val driver: PlanDriver,
    private val goalPlanner: GoalPlanner = GoalPlanner(),
    private val granted: Set<CapabilityPermission> = emptySet(),
    private val timeoutMs: Long? = null,
    private val maxReplans: Int = 3,
    private val maxSteps: Int = 100,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val evidenceLedger: CapabilityEvidenceLedger? = null,
    private val evidenceSessionId: String = java.util.UUID.randomUUID().toString(),
    /** Independent postcondition check; an invocation's own success flag is not verification. */
    private val evidenceVerifier: suspend (ActionRequest, CapabilityInvocation) -> Boolean =
        { request, invocation -> fabric.invoker.verifyPostcondition(request, invocation) },
    /** Receives only durable evidence that passed the independent postcondition verifier. */
    private val verifiedOutcomeObserver: ((CapabilityEvidence) -> Unit)? = null
) {

    var state: ExecutionState = ExecutionState()
        private set

    /** The most recent partial-failure verdict (after the last failed step). */
    var lastVerdict: PartialFailureVerdict? = null
        private set

    private val outcomes = mutableListOf<CapabilityStepOutcome>()
    private val evidenceAttemptLock = Any()
    private val evidenceAttempts = mutableMapOf<String, Int>()
    private val terminalEvidenceRecorded = mutableSetOf<String>()

    /** Number of replans performed so far (bounded by [maxReplans]). */
    var replanCount: Int = 0
        private set

    /** Last persistence error; action execution remains independent of the evidence store. */
    var evidenceRecordingError: String? = null
        private set
    /** Separate failure surface for the optional autobiographical projection. */
    var characterEvidenceRecordingError: String? = null
        private set

    val executedOutcomes: List<CapabilityStepOutcome> get() = outcomes.toList()

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    /** Load the driver's current plan and start. Idempotent. */
    fun load(): ExecutionState {
        if (state.status != ExecutionStatus.IDLE) return state
        val graph = driver.getPlanGraph()
        if (graph == null || graph.nodes.isEmpty()) {
            state = state.copy(status = ExecutionStatus.FAILED, failureCause = "plan has no steps")
            graph?.let { driver.emit(CognitiveEvent.PlanExecutionFailed(it.goalId, "plan has no steps", 0)) }
            return state
        }
        state = state.copy(
            planId = graph.goalId,
            status = ExecutionStatus.EXECUTING,
            startedAt = nowMs()
        )
        driver.emit(CognitiveEvent.ExecutionStarted(graph.goalId))
        return state
    }

    // ------------------------------------------------------------------
    // Execution
    // ------------------------------------------------------------------

    /** Execute one full step: resolve → invoke → update → (partial-failure
     *  verdict + replan decision). Returns null at a terminal boundary. */
    suspend fun executeNextStep(): CapabilityStepOutcome? {
        val graph = driver.getPlanGraph() ?: return terminal(ExecutionStatus.FAILED, "plan has no steps")
        if (graph.nodes.isEmpty()) return terminal(ExecutionStatus.FAILED, "plan has no steps")
        if (graph.isComplete) {
            state = state.copy(status = ExecutionStatus.COMPLETED)
            driver.emit(CognitiveEvent.PlanExecutionCompleted(graph.goalId, state.completedSteps))
            return null
        }

        val node = nextActionable(graph.nodes)
        if (node == null) {
            val recoveredOriginal = graph.replanning
                ?.takeIf { it.status == ReplanStatus.COMPLETED }
                ?.originalNodeId
            val effective = graph.nodes.filterNot { it.id == recoveredOriginal }
            val skipped = effective.filter { it.isSkipped }
            val blockedNodes = effective.filter { it.blocked || it.status == PlanStepStatus.BLOCKED }
            val failed = effective.filter { it.isFailed }
            val blockedIds = blockedNodes.map { it.id }
            val skippedIds = skipped.map { it.id }
            val skippedReasons = skipped.associate { it.id to (it.skipReason ?: "No skip reason recorded") }
            val blockedBy = blockedNodes.filter { it.blockedBy.isNotEmpty() }.associate { it.id to it.blockedBy }

            // Preserve terminal outcomes that never reached the invoker. A
            // skipped or dependency-blocked step is not a failed invocation.
            (skipped.map { it to EvidenceOutcome.SKIPPED } +
                blockedNodes.map { it to EvidenceOutcome.BLOCKED }).forEach { (terminalNode, outcome) ->
                val terminalRequest = ActionRequest(
                    planId = graph.goalId,
                    stepId = terminalNode.id,
                    action = terminalNode.action,
                    description = terminalNode.description,
                    context = buildContext(terminalNode),
                    constraints = emptyList()
                )
                val requestKey = requestId(terminalRequest)
                val firstObservation = synchronized(evidenceAttemptLock) {
                    terminalEvidenceRecorded.add(requestKey)
                }
                if (firstObservation) {
                    recordEvidence(
                        capabilityId = "unresolved:${terminalNode.action}",
                        request = terminalRequest,
                        outcome = outcome,
                        detail = if (outcome == EvidenceOutcome.SKIPPED) {
                            terminalNode.skipReason ?: "step skipped before invocation"
                        } else {
                            terminalNode.failureCause ?: "step blocked before invocation"
                        }
                    )
                }
            }

            val (terminalStatus, cause) = when {
                effective.isEmpty() -> ExecutionStatus.FAILED to "replan left no replacement steps"
                failed.isNotEmpty() || graph.status == PlanStatus.FAILED ->
                    ExecutionStatus.FAILED to (graph.failureCause ?: failed.firstOrNull()?.failureCause ?: "plan failed")
                blockedNodes.isNotEmpty() ->
                    if (effective.any { it.isCompleted }) {
                        ExecutionStatus.PARTIAL to ("partially completed: " + skipped.size + " skipped, " + blockedNodes.size + " blocked")
                    } else {
                        ExecutionStatus.BLOCKED to ("blocked: " + blockedIds.take(3))
                    }
                skipped.size == effective.size ->
                    ExecutionStatus.SKIPPED to ("all " + skipped.size + " effective plan steps were skipped")
                skipped.isNotEmpty() && effective.any { it.isCompleted } ->
                    ExecutionStatus.PARTIAL to ("partially completed: " + skipped.size + " step(s) skipped")
                else -> ExecutionStatus.BLOCKED to ("no actionable step remains; unresolved steps: " + effective.filter { !it.isCompleted }.map { it.id }.take(3))
            }
            state = state.copy(
                status = terminalStatus,
                failureCause = cause,
                skippedSteps = skipped.size,
                blockedSteps = blockedNodes.size
            )
            if (blockedNodes.isNotEmpty()) {
                driver.emit(CognitiveEvent.StepBlocked(graph.goalId, null, blockedIds, blockedBy))
            }
            when (terminalStatus) {
                ExecutionStatus.BLOCKED -> Unit
                ExecutionStatus.PARTIAL -> driver.emit(CognitiveEvent.PlanExecutionPartial(
                    graph.goalId, state.completedSteps, skippedIds, skippedReasons, blockedIds, blockedBy
                ))
                ExecutionStatus.SKIPPED -> driver.emit(CognitiveEvent.PlanExecutionSkipped(graph.goalId, skippedIds, skippedReasons))
                ExecutionStatus.FAILED -> driver.emit(CognitiveEvent.PlanExecutionFailed(graph.goalId, cause, state.completedSteps))
                else -> Unit
            }
            return null
        }

        return executeNode(graph, node)
    }

    /** Run to a terminal boundary with an explicit step budget. */
    suspend fun run(): CapabilityExecutionSummary {
        load()
        var guard = 0
        while (guard < maxSteps) {
            if (state.status == ExecutionStatus.CANCELLED || state.status == ExecutionStatus.PAUSED) break
            val next = executeNextStep() ?: break
            guard++
        }
        return summary()
    }

    private suspend fun executeNode(graph: PlanGraph, node: PlanNode): CapabilityStepOutcome {
        state = state.copy(
            planId = graph.goalId,
            currentStepId = node.id,
            currentAction = node.action,
            status = ExecutionStatus.EXECUTING,
            attemptCount = 1,
            lastExecutedAt = nowMs()
        )
        driver.emit(CognitiveEvent.StepStarted(graph.goalId, node.id, node.action))

        val request = ActionRequest(
            planId = graph.goalId,
            stepId = node.id,
            action = node.action,
            description = node.description,
            context = buildContext(node),
            constraints = emptyList()
        )

        // Resolution is explicit: the executor needs the structured Resolution
        // for state + observability before committing to execution. Resolution
        // itself never executes anything.
        val resolution = fabric.resolver.resolve(request, granted)
        val resolvedId = (resolution as? Resolution.Success)?.capability?.descriptor?.id
        state = state.copy(resolutionResult = resolutionLabel(resolution))
        driver.emit(CognitiveEvent.CapabilityResolved(resolvedId ?: "", request.action, resolutionLabel(resolution)))

        if (resolution is Resolution.Failure) {
            val reason = resolution.reason
            val result = ExecutionResult.fail(
                ActionFailure.Error("RESOLUTION_${reason.name}", reason.name, recoverable = false)
            )
            recordEvidence(
                capabilityId = "unresolved:${request.action}",
                request = request,
                outcome = EvidenceOutcome.BLOCKED,
                detail = "resolution:${reason.name}"
            )
            return failStep(graph, node, request, resolution, result, invocation = null)
        }

        // Invocation through the fabric boundary — never the raw capability.
        driver.emit(CognitiveEvent.CapabilityInvocationStarted(
            capabilityId = resolvedId ?: "",
            operation = request.action,
            requestId = request.stepId
        ))

        val invocation = try {
            fabric.invoker.invokeResolved(request, resolution as Resolution.Success, timeoutMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val result = ExecutionResult.fail(
                ActionFailure.Error("PORT_EXCEPTION", e.message ?: "invocation threw", recoverable = false)
            )
            recordEvidence(
                capabilityId = resolvedId ?: "unknown:${request.action}",
                request = request,
                outcome = EvidenceOutcome.FAILED,
                detail = "invocation_exception:${e.message ?: "unknown"}"
            )
            return failStep(graph, node, request, resolution, result, invocation = null)
        }
        val result = CapabilityActionPort.toExecutionResult(invocation)
        val invocationSucceeded = result.success && !invocation.refused
        val independentlyVerified = if (invocationSucceeded) {
            try {
                evidenceVerifier(request, invocation)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        } else false
        // A capability's success flag proves only that it accepted/completed its
        // invocation. It does not prove the requested postcondition happened.
        // Missing or failed independent verification must therefore fail the
        // plan step instead of allowing a false COMPLETED state.
        val evidenceOutcome = when {
            invocation.refused -> EvidenceOutcome.REFUSED
            invocationSucceeded && independentlyVerified -> EvidenceOutcome.SUCCEEDED
            else -> EvidenceOutcome.FAILED
        }
        recordEvidence(
            capabilityId = invocation.capabilityId ?: resolvedId ?: "unknown:${request.action}",
            request = request,
            outcome = evidenceOutcome,
            verified = independentlyVerified,
            detail = when {
                invocation.refused -> invocation.refusalReason ?: "refused"
                invocationSucceeded && independentlyVerified -> "postcondition independently verified"
                invocationSucceeded -> "postcondition_not_independently_verified"
                else -> failureText(result)
            }
        )

        // One completion event per invocation — covers success AND refusal
        // (circuit open / permission), reflected in the `success` flag.
        driver.emit(CognitiveEvent.CapabilityInvocationCompleted(
            capabilityId = invocation.capabilityId ?: resolvedId ?: "",
            operation = invocation.operation,
            requestId = invocation.requestId,
            durationMs = invocation.durationMs,
            success = invocation.success
        ))

        state = state.copy(
            currentCapabilityId = invocation.capabilityId,
            invocationResult = invocationLabel(invocation),
            failureIdentity = if (invocation.success || invocation.refused) null else failureIdentityFor(request, result)
        )

        if (result.success && !independentlyVerified) {
            val unverified = ExecutionResult.fail(
                ActionFailure.Error(
                    "POSTCONDITION_UNVERIFIED",
                    "Capability invocation reported success, but the requested postcondition was not independently verified.",
                    recoverable = false
                )
            )
            return failStep(graph, node, request, resolution, unverified, invocation)
        }

        if (result.success && independentlyVerified) {
            val outcomeText = result.output["outcome"] ?: node.expectedOutcome
            val updated = driver.completePlanStep(node.id, outcomeText) ?: graph
            state = state.copy(
                lastResult = result,
                completedSteps = state.completedSteps + 1,
                executedSteps = state.executedSteps + 1,
                failureCause = null,
                retryable = false
            )
            driver.recordDecisionOutcome(DecisionOutcome.SUCCESS)
            driver.emit(CognitiveEvent.StepCompleted(graph.goalId, node.id, result.output, result.durationMs))
            val outcome = CapabilityStepOutcome(
                stepId = node.id,
                action = node.action,
                resolution = resolution,
                invocation = invocation,
                result = result,
                attempt = 1,
                nextStepId = nextActionable(updated.nodes)?.id
            )
            outcomes.add(outcome)
            return outcome
        }

        return failStep(graph, node, request, resolution, result, invocation)
    }

    private suspend fun failStep(
        graph: PlanGraph,
        node: PlanNode,
        request: ActionRequest,
        resolution: Resolution,
        result: ExecutionResult,
        invocation: CapabilityInvocation?
    ): CapabilityStepOutcome {
        val cause = failureText(result)
        val failed = driver.failPlanStep(node.id, cause) ?: graph
        state = state.copy(
            lastResult = result,
            failedSteps = state.failedSteps + 1,
            executedSteps = state.executedSteps + 1,
            retryable = result.retryable,
            failureCause = cause,
            invocationResult = state.invocationResult ?: "FAILURE",
            failureIdentity = state.failureIdentity ?: failureIdentityFor(request, result)
        )
        driver.recordDecisionOutcome(DecisionOutcome.FAILED)
        driver.emit(CognitiveEvent.StepFailed(graph.goalId, node.id, cause, retryable = result.retryable))

        // Partial-failure evaluation over every outcome so far INCLUDING the
        // current failed step: a failed step must not fail unrelated steps; the
        // verdict decides whether replanning is required. The executor never
        // restarts the goal — completed work stays completed (failNode/replan
        // preserve it).
        val failures = outcomes.associate { it.stepId to !it.result.success } + (node.id to true)
        val verdict = PartialFailureEvaluator.evaluate(failed, failures)
        lastVerdict = verdict
        state = state.copy(alternativeAvailable = verdict.alternativeCapabilityExists)

        val outcome = CapabilityStepOutcome(
            stepId = node.id,
            action = node.action,
            resolution = resolution,
            invocation = invocation,
            result = result,
            attempt = 1,
            failureIdentity = state.failureIdentity,
            verdict = verdict
        )
        outcomes.add(outcome)

        if (verdict.needsReplan && replanCount < maxReplans) {
            replanCount++
            state = state.copy(replanTriggered = true)
            driver.emit(CognitiveEvent.ReplanTriggered(graph.goalId, node.id, cause))
            val replanned = driver.replanPlan(node.id, cause) ?: failed
            // After a successful replan the verdict reflects the replacement
            // path: an alternative capability now exists for the failed step.
            val refreshed = verdict.copy(alternativeCapabilityExists = true)
            lastVerdict = refreshed
            state = state.copy(alternativeAvailable = true)
            val finalOutcome = outcome.copy(
                replanned = true,
                verdict = refreshed,
                nextStepId = nextActionable(replanned.nodes)?.id
            )
            outcomes[outcomes.lastIndex] = finalOutcome
            return finalOutcome
        }

        // No replan needed (acceptable partial result, or replan budget spent):
        // the next executeNextStep() call naturally picks up any unrelated
        // actionable step, or reaches a terminal boundary.
        return outcome
    }

    // ------------------------------------------------------------------
    // State / helpers
    // ------------------------------------------------------------------

    private fun summary(): CapabilityExecutionSummary {
        val graph = driver.getPlanGraph()
        return CapabilityExecutionSummary(
            planId = state.planId ?: "",
            status = state.status,
            stepsCompleted = state.completedSteps,
            stepsFailed = state.failedSteps,
            failureCause = state.failureCause,
            replanTriggered = state.replanTriggered,
            lastVerdict = lastVerdict,
            steps = outcomes.toList(),
            stepsSkipped = graph?.skippedCount ?: state.skippedSteps,
            skippedStepIds = graph?.skippedNodeIds.orEmpty(),
            skippedReasons = graph?.skippedReasons.orEmpty(),
            blockedStepIds = graph?.blockedNodeIds.orEmpty(),
            blockedBy = graph?.blockedBy.orEmpty()
        )
    }

    private fun terminal(status: ExecutionStatus, cause: String): CapabilityStepOutcome? {
        state = state.copy(status = status, failureCause = cause)
        return null
    }

    private fun buildContext(node: PlanNode): Map<String, String> = buildMap {
        put("step", node.description)
        put("expectedOutcome", node.expectedOutcome)
        node.subgoalId?.let { put("subgoal", it) }
        node.completionCondition?.let { put("completionCondition", it) }
        node.parameters.forEach { (key, value) -> put("arg:$key", value) }
    }

    private fun failureText(result: ExecutionResult): String = when (val f = result.failure) {
        is ActionFailure.Error -> "${f.code}: ${f.message}"
        is ActionFailure.Timeout -> "timeout after ${f.durationMs}ms"
        is ActionFailure.Unsupported -> "unsupported action: ${f.action}"
        null -> "failure"
    }

    private fun resolutionLabel(resolution: Resolution): String = when (resolution) {
        is Resolution.Success -> "AVAILABLE"
        is Resolution.Failure -> resolution.reason.name
    }

    private fun invocationLabel(invocation: CapabilityInvocation): String = when {
        invocation.refused -> "REFUSED"
        invocation.success -> "SUCCESS"
        else -> "FAILURE"
    }

    private fun recordEvidence(
        capabilityId: String,
        request: ActionRequest,
        outcome: EvidenceOutcome,
        verified: Boolean = false,
        detail: String
    ) {
        val ledger = evidenceLedger ?: return
        val requestKey = requestId(request)
        val attempt = synchronized(evidenceAttemptLock) {
            val next = (evidenceAttempts[requestKey] ?: 0) + 1
            evidenceAttempts[requestKey] = next
            next
        }
        try {
            val evidence = CapabilityEvidence(
                capabilityId = capabilityId,
                operation = request.action.ifBlank { "step:${request.stepId}" },
                outcome = outcome,
                observedAtMs = nowMs().coerceAtLeast(0L),
                source = "capability-executor",
                verified = verified,
                detail = detail.take(1_000),
                eventId = "$evidenceSessionId:${evidenceKeyHash(requestKey)}#$attempt"
            )
            ledger.record(evidence)
            evidenceRecordingError = null
            if (outcome == EvidenceOutcome.SUCCEEDED && verified) {
                try {
                    verifiedOutcomeObserver?.invoke(evidence)
                    characterEvidenceRecordingError = null
                } catch (failure: Exception) {
                    // The verified action remains complete even if the optional
                    // autobiographical projection cannot be committed.
                    characterEvidenceRecordingError =
                        failure.message?.take(240) ?: "Verified character evidence could not be persisted."
                }
            }
        } catch (failure: Exception) {
            evidenceRecordingError = failure.message?.take(240) ?: "Capability evidence could not be persisted."
        }
    }

    private fun evidenceKeyHash(value: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun requestId(request: ActionRequest): String = "${request.planId}|${request.stepId}|${request.action}"

    private fun failureIdentityFor(request: ActionRequest, result: ExecutionResult): String {
        val code = when (val f = result.failure) {
            is ActionFailure.Error -> f.code
            is ActionFailure.Timeout -> "TIMEOUT"
            is ActionFailure.Unsupported -> "UNSUPPORTED"
            null -> "FAILURE"
        }
        return "${requestId(request)}:$code"
    }
}

/** One resolved + executed plan step. Structured trace of the 01F path. */
data class CapabilityStepOutcome(
    val stepId: String,
    val action: String,
    val resolution: Resolution,
    val invocation: CapabilityInvocation?,
    val result: ExecutionResult,
    val attempt: Int,
    val failureIdentity: String? = null,
    val verdict: PartialFailureVerdict? = null,
    val nextStepId: String? = null,
    val replanned: Boolean = false
) {
    val resolvedCapabilityId: String?
        get() = (resolution as? Resolution.Success)?.capability?.descriptor?.id
    val success: Boolean get() = result.success
}

/** Terminal summary of a capability-resolved execution run. */
data class CapabilityExecutionSummary(
    val planId: String,
    val status: ExecutionStatus,
    val stepsCompleted: Int,
    val stepsFailed: Int,
    val failureCause: String? = null,
    val replanTriggered: Boolean = false,
    val lastVerdict: PartialFailureVerdict? = null,
    val steps: List<CapabilityStepOutcome> = emptyList(),
    val stepsSkipped: Int = 0,
    val skippedStepIds: List<String> = emptyList(),
    val skippedReasons: Map<String, String> = emptyMap(),
    val blockedStepIds: List<String> = emptyList(),
    val blockedBy: Map<String, List<String>> = emptyMap()
)
