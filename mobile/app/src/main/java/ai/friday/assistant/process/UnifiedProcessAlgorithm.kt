package ai.friday.assistant.process

import ai.friday.assistant.turn.TurnContext
import ai.friday.assistant.model.ResourceSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

private val SAFE_FAILURE_CLASS = Regex("^[A-Za-z0-9_.$]{1,160}$")
private val SAFE_FAILURE_METHOD = Regex("^[A-Za-z0-9_$<>]{1,120}$")

/**
 * Friday's adaptive process coordinator.
 *
 * This is an event/organ fabric, not a hard-coded cognitive pipeline. Organs
 * declare which events they can handle, score their suitability against the
 * live process context, and emit the next events they need. The coordinator
 * selects from the currently available organs using measured execution
 * evidence. New organs can be registered or removed without changing Friday's
 * identity or replacing the coordinator.
 *
 * The class has deliberately no network, cloud, provider, Android or UI
 * dependency. The human process receives only local callbacks supplied by the
 * production composition.
 */
class UnifiedProcessAlgorithm(
    private val cognitiveProcess: suspend (TurnRequest) -> Unit = {},
    /** Optional cognitive path that can return an already-completed local action result. */
    private val cognitiveReply: (suspend (TurnRequest) -> String?)? = null,
    private val experienceObserver: (String) -> Unit = {},
    private val localExpression: (String) -> String? = { null },
    private val outcomeObserver: (String, String) -> Unit = { _, _ -> },
    private val maxTransitions: Int = 16,
    private val nowNs: () -> Long = System::nanoTime,
    /** Live host evidence is local-only and supplied by the platform adapter. */
    private val resourceSnapshotProvider: () -> ResourceSnapshot? = { null },
    /** Outcome feedback is forwarded to Nano/NAE by the production composition. */
    private val workloadOutcomeRecorder: (String, Boolean, Long) -> Unit = { _, _, _ -> },
    /** Receives bounded, content-free transition evidence for durable diagnostics. */
    private val transitionObserver: (Transition) -> Unit = {}
) {
    /** Open event names let new organs extend the process without editing its core. */
    data class ProcessEvent(val type: String) {
        init { require(type.isNotBlank()) { "Process event type must not be blank." } }

        companion object {
            const val USER_INPUT = "human.user_input"
            const val SITUATION_OBSERVED = "human.situation_observed"
            const val COGNITION_REQUIRED = "human.cognition_required"
            const val LOCAL_EXPRESSION_REQUIRED = "human.local_expression_required"
            const val OUTCOME_OBSERVED = "human.outcome_observed"
        }
    }

    data class TurnRequest(
        val text: String,
        val sessionContext: TurnContext?,
        val interlocutor: String?,
        /** True only for a locally hosted/offline neural backend. */
        val allowLocalModelWake: Boolean,
        /** The supplied sender must itself be bound to the offline human runtime. */
        val sendBlock: (String) -> Unit,
        /** Opaque per-exchange correlation used only to join local trace events. */
        val traceCorrelationId: String? = null
    )

    data class ProcessContext internal constructor(
        val request: TurnRequest,
        val processId: Long,
        val resources: ResourceSnapshot? = null,
        internal var replyText: String? = null,
        internal val evidence: MutableMap<String, String> = linkedMapOf()
    )

    data class OrganResult(
        val next: List<ProcessEvent> = emptyList(),
        val evidence: Map<String, String> = emptyMap()
    )

    interface Organ {
        val id: String
        val priority: Double
        fun accepts(event: ProcessEvent, context: ProcessContext): Boolean
        fun suitability(event: ProcessEvent, context: ProcessContext): Double = 0.0
        /** Events to enqueue when this organ fails; empty means terminal failure. */
        fun fallbackEventsOnFailure(event: ProcessEvent, context: ProcessContext): List<ProcessEvent> = emptyList()
        suspend fun execute(event: ProcessEvent, context: ProcessContext): OrganResult
    }

    data class Transition(
        val event: String,
        val organId: String,
        val durationMs: Long,
        val success: Boolean,
        val evidence: Map<String, String> = emptyMap(),
        val processId: Long = 0L,
        /** Exception identity and sanitized call frames; never includes exception messages. */
        val failureClass: String? = null,
        val failureStack: List<String> = emptyList()
    )

    data class Result(
        val processId: Long,
        val success: Boolean,
        val transitions: List<Transition>,
        val replyText: String?,
        val failure: String? = null,
        val unhandledEvents: List<String> = emptyList(),
        /** True when a failed organ was hidden behind a local fallback. */
        val degraded: Boolean = false
    )

    private data class OrganMetrics(
        var successes: Long = 0,
        var failures: Long = 0,
        var totalDurationNs: Long = 0
    )

    private val processIds = AtomicLong(0)
    private val organs = CopyOnWriteArrayList<Organ>()
    private val metrics = ConcurrentHashMap<String, OrganMetrics>()

    @Volatile
    var lastResult: Result? = null
        private set

    init {
        require(maxTransitions in 1..128) { "Process transition budget must be between 1 and 128." }
        register(object : Organ {
            override val id = "experience.capture"
            override val priority = 100.0
            override fun accepts(event: ProcessEvent, context: ProcessContext) = event.type == ProcessEvent.USER_INPUT
            override suspend fun execute(event: ProcessEvent, context: ProcessContext): OrganResult {
                experienceObserver(context.request.text)
                val situationEvent = ProcessEvent(ProcessEvent.SITUATION_OBSERVED)
                val nextEvents = buildList {
                    // Optional organs join the real turn path without replacing
                    // the existing cognition owner or creating a second router.
                    if (organs.any { it.accepts(situationEvent, context) }) add(situationEvent)
                    add(ProcessEvent(ProcessEvent.COGNITION_REQUIRED))
                }
                return OrganResult(
                    next = nextEvents,
                    evidence = mapOf("experience" to "captured")
                )
            }
        })
        register(object : Organ {
            override val id = "cognition.integrator"
            override val priority = 100.0
            override fun accepts(event: ProcessEvent, context: ProcessContext) = event.type == ProcessEvent.COGNITION_REQUIRED
            override fun suitability(event: ProcessEvent, context: ProcessContext): Double {
                if (!context.request.allowLocalModelWake) return 0.0
                return if (isResourceConstrained(context.resources)) -80.0 else 10.0
            }
            override fun fallbackEventsOnFailure(event: ProcessEvent, context: ProcessContext) =
                listOf(ProcessEvent(ProcessEvent.LOCAL_EXPRESSION_REQUIRED))
            override suspend fun execute(event: ProcessEvent, context: ProcessContext): OrganResult {
                val reply = cognitiveReply?.invoke(context.request)?.takeIf { it.isNotBlank() }
                if (cognitiveReply == null) cognitiveProcess(context.request)
                if (reply != null) {
                    context.replyText = reply
                    return OrganResult(
                        next = listOf(ProcessEvent(ProcessEvent.OUTCOME_OBSERVED)),
                        evidence = mapOf("cognition" to "processed", "route" to "local_action_result")
                    )
                }
                val next = if (context.request.allowLocalModelWake) emptyList()
                    else listOf(ProcessEvent(ProcessEvent.LOCAL_EXPRESSION_REQUIRED))
                return OrganResult(
                    next = next,
                    evidence = mapOf("cognition" to "processed", "route" to
                        if (context.request.allowLocalModelWake) "offline_neural" else "offline_cognitive")
                )
            }
        })
        register(object : Organ {
            override val id = "cognition.resource_conservative"
            override val priority = 95.0
            override fun accepts(event: ProcessEvent, context: ProcessContext) =
                event.type == ProcessEvent.COGNITION_REQUIRED &&
                    context.request.allowLocalModelWake && isResourceConstrained(context.resources)
            override fun suitability(event: ProcessEvent, context: ProcessContext) = 120.0
            override fun fallbackEventsOnFailure(event: ProcessEvent, context: ProcessContext) =
                listOf(ProcessEvent(ProcessEvent.LOCAL_EXPRESSION_REQUIRED))
            override suspend fun execute(event: ProcessEvent, context: ProcessContext): OrganResult {
                // Under critical host pressure, keep Friday's cognition alive
                // without waking the local neural backend on this turn.
                val constrainedRequest = context.request.copy(allowLocalModelWake = false, sendBlock = {})
                val reply = cognitiveReply?.invoke(constrainedRequest)?.takeIf { it.isNotBlank() }
                if (cognitiveReply == null) cognitiveProcess(constrainedRequest)
                if (reply != null) {
                    context.replyText = reply
                    return OrganResult(
                        next = listOf(ProcessEvent(ProcessEvent.OUTCOME_OBSERVED)),
                        evidence = mapOf("route" to "offline_cognitive_resource_result")
                    )
                }
                return OrganResult(
                    next = listOf(ProcessEvent(ProcessEvent.LOCAL_EXPRESSION_REQUIRED)),
                    evidence = mapOf("route" to "offline_cognitive_resource_fallback")
                )
            }
        })
        register(object : Organ {
            override val id = "expression.local"
            override val priority = 100.0
            override fun accepts(event: ProcessEvent, context: ProcessContext) =
                event.type == ProcessEvent.LOCAL_EXPRESSION_REQUIRED
            override suspend fun execute(event: ProcessEvent, context: ProcessContext): OrganResult {
                context.replyText = localExpression(context.request.text)?.takeIf { it.isNotBlank() }
                return OrganResult(
                    next = if (context.replyText == null) emptyList()
                        else listOf(ProcessEvent(ProcessEvent.OUTCOME_OBSERVED)),
                    evidence = mapOf("expression" to if (context.replyText == null) "unavailable" else "produced")
                )
            }
        })
        register(object : Organ {
            override val id = "learning.outcome"
            override val priority = 100.0
            override fun accepts(event: ProcessEvent, context: ProcessContext) =
                event.type == ProcessEvent.OUTCOME_OBSERVED
            override suspend fun execute(event: ProcessEvent, context: ProcessContext): OrganResult {
                val reply = context.replyText ?: return OrganResult()
                outcomeObserver(context.request.text, reply)
                return OrganResult(evidence = mapOf("outcome" to "observed"))
            }
        })
    }

    private fun safeFailureCode(problem: Throwable): String =
        when (problem.javaClass.simpleName) {
            "IllegalStateException" -> "ILLEGAL_STATE"
            "IllegalArgumentException" -> "ILLEGAL_ARGUMENT"
            "SecurityException" -> "SECURITY"
            "IOException" -> "IO"
            "SQLiteException" -> "DATABASE"
            "NullPointerException" -> "NULL_POINTER"
            "TimeoutCancellationException" -> "TIMEOUT"
            "RemoteException" -> "REMOTE"
            else -> "OTHER"
        }

    private fun isResourceConstrained(resources: ResourceSnapshot?): Boolean =
        resources?.let {
            it.isLowMemory ||
                it.thermalLevel >= 2 ||
                it.shizukuMemoryPressureLevel == 2 ||
                it.recentOomKills > 0
        } == true

    /** Register a replaceable organ. An existing organ with the same id is rejected. */
    fun register(organ: Organ) {
        require(organ.id.isNotBlank()) { "Organ id must not be blank." }
        require(organs.none { it.id == organ.id }) { "Organ already registered: ${organ.id}" }
        organs += organ
        metrics.putIfAbsent(organ.id, OrganMetrics())
    }

    /** Remove an organ without changing the coordinator or other organs. */
    fun unregister(organId: String): Boolean {
        val removed = organs.removeIf { it.id == organId }
        if (removed) metrics.remove(organId)
        return removed
    }

    fun registeredOrgans(): List<String> = organs.map { it.id }.sorted()

    /**
     * Execute one event-driven process. Each event is routed to the currently
     * best-scoring compatible organ; that organ determines the next event(s).
     * Repeated event types are valid (e.g. iterative reasoning); the hard transition
     * budget is the cycle/runaway-work guard.
     */
    suspend fun processTurn(request: TurnRequest): Result {
        require(request.text.isNotBlank()) { "A process turn requires non-blank input." }
        val resources = runCatching(resourceSnapshotProvider).getOrNull()
        val context = ProcessContext(request, processIds.incrementAndGet(), resources)
        val queue = ArrayDeque<ProcessEvent>().apply { add(ProcessEvent(ProcessEvent.USER_INPUT)) }
        val transitions = mutableListOf<Transition>()
        val unhandled = mutableListOf<String>()
        var failure: String? = null
        var degraded = false

        while (queue.isNotEmpty() && transitions.size < maxTransitions) {
            val event = queue.removeFirst()
            val candidates = organs.filter { it.accepts(event, context) }
            val selected = candidates.maxWithOrNull(
                compareBy<Organ> { organ ->
                    val m = metrics[organ.id]
                    val reliability = if (m == null || m.successes + m.failures == 0L) 0.0
                        else (m.successes.toDouble() / (m.successes + m.failures)) * 12.0 - m.failures * 0.25
                    val latencyPenalty = if (m == null || m.successes == 0L) 0.0
                        else ((m.totalDurationNs / m.successes) / 100_000_000.0).coerceAtMost(8.0)
                    organ.priority + organ.suitability(event, context) + reliability - latencyPenalty
                }.thenBy { it.priority }
                    .thenBy { it.id }
            )
            if (selected == null) {
                unhandled += event.type
                continue
            }

            val start = nowNs()
            try {
                val result = selected.execute(event, context)
                val duration = (nowNs() - start).coerceAtLeast(0L)
                metrics.compute(selected.id) { _, old ->
                    (old ?: OrganMetrics()).also {
                        it.successes++
                        it.totalDurationNs += duration
                    }
                }
                context.evidence.putAll(result.evidence)
                val durationMs = duration / 1_000_000L
                transitions += Transition(event.type, selected.id, durationMs, true, result.evidence, context.processId)
                runCatching { transitionObserver(transitions.last()) }
                runCatching { workloadOutcomeRecorder(selected.id, true, durationMs) }
                result.next.forEach(queue::addLast)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: Exception) {
                val duration = (nowNs() - start).coerceAtLeast(0L)
                metrics.compute(selected.id) { _, old ->
                    (old ?: OrganMetrics()).also {
                        it.failures++
                        it.totalDurationNs += duration
                    }
                }
                val durationMs = duration / 1_000_000L
                val fallbackEvents = runCatching {
                    selected.fallbackEventsOnFailure(event, context)
                }.getOrDefault(emptyList())
                // Exception messages may contain user input or credentials. Preserve
                // the fact that a message existed without copying its contents.
                val boundedMessage = if (problem.message.isNullOrBlank()) "" else "[REDACTED]"
                val boundedStack = problem.stackTrace.asSequence()
                    .take(4)
                    .mapNotNull { frame ->
                        val owner = frame.className.takeIf { SAFE_FAILURE_CLASS.matches(it) }
                            ?: return@mapNotNull null
                        val method = frame.methodName.takeIf { SAFE_FAILURE_METHOD.matches(it) } ?: "unknown"
                        "$owner#$method:${frame.lineNumber.coerceAtLeast(-1)}"
                    }
                    .toList()
                val evidence = linkedMapOf(
                    "failure_code" to safeFailureCode(problem),
                    "failure_class" to problem.javaClass.name.take(160),
                    "failure_message" to boundedMessage,
                    "failure_stack" to boundedStack.joinToString("\n")
                )
                if (fallbackEvents.isNotEmpty()) {
                    evidence["fallback"] = fallbackEvents.joinToString(",") { it.type }
                    context.evidence.putAll(evidence)
                }
                transitions += Transition(
                    event = event.type,
                    organId = selected.id,
                    durationMs = durationMs,
                    success = false,
                    evidence = evidence,
                    processId = context.processId,
                    failureClass = problem.javaClass.name.take(160),
                    failureStack = boundedStack
                )
                runCatching { transitionObserver(transitions.last()) }
                runCatching { workloadOutcomeRecorder(selected.id, false, durationMs) }
                if (fallbackEvents.isNotEmpty()) {
                    degraded = true
                    failure = "${selected.id} failed during ${event.type} (${safeFailureCode(problem)}); local fallback was used."
                    fallbackEvents.asReversed().forEach(queue::addFirst)
                } else {
                    failure = "${selected.id} failed during ${event.type} (${safeFailureCode(problem)})."
                    break
                }
            }
        }

        if (queue.isNotEmpty() && failure == null) {
            failure = "Process transition budget exhausted ($maxTransitions)."
        }
        return Result(
            processId = context.processId,
            success = failure == null && !degraded && unhandled.isEmpty(),
            transitions = transitions.toList(),
            replyText = context.replyText,
            failure = failure,
            unhandledEvents = unhandled.toList(),
            degraded = degraded
        ).also { lastResult = it }
    }

    /** Feed a later, actually delivered neural reply into the same process fabric. */
    fun recordDeliveredOutcome(input: String, output: String) {
        if (input.isBlank() || output.isBlank()) return
        runBlocking {
            val context = ProcessContext(
                request = TurnRequest(input, null, null, false, {}),
                processId = processIds.incrementAndGet(),
                resources = runCatching(resourceSnapshotProvider).getOrNull(),
                replyText = output
            )
            val organ = organs.filter { it.accepts(ProcessEvent(ProcessEvent.OUTCOME_OBSERVED), context) }
                .maxByOrNull { it.priority + it.suitability(ProcessEvent(ProcessEvent.OUTCOME_OBSERVED), context) }
                ?: return@runBlocking
            organ.execute(ProcessEvent(ProcessEvent.OUTCOME_OBSERVED), context)
        }
    }
}
