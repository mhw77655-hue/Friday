package ai.friday.assistant.cognitive

import ai.friday.assistant.body.MemoryItem
import ai.friday.assistant.body.MemoryStorePort
import ai.friday.assistant.body.MemoryType
import ai.friday.assistant.cognitive.memory.ContinuityPort
import ai.friday.assistant.cognitive.model.ModelContextPort
import ai.friday.assistant.failure.ContainmentStatus
import ai.friday.assistant.failure.DegradationLevel
import ai.friday.assistant.failure.FailureCause
import ai.friday.assistant.failure.FailureEvent
import ai.friday.assistant.turn.TurnContext
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.cognitive.capability.CapabilityExecutor
import ai.friday.assistant.cognitive.capability.CapabilityFabric
import ai.friday.assistant.cognitive.execution.ActionPort
import ai.friday.assistant.cognitive.execution.ExecutionEngine
import ai.friday.assistant.cognitive.execution.ExecutionStatus
import ai.friday.assistant.cognitive.execution.PlanDriver
import ai.friday.assistant.cognitive.planning.DecisionEngine
import ai.friday.assistant.cognitive.planning.DecisionRequest
import ai.friday.assistant.cognitive.planning.DecisionResult
import ai.friday.assistant.cognitive.planning.GoalPlanner
import ai.friday.assistant.cognitive.planning.PlanGraph
import ai.friday.assistant.cognitive.planning.PlanResult
import ai.friday.assistant.trace.TurnTrace
import ai.friday.assistant.trace.TurnTrace.TurnTraceRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

private const val UNADMITTED_LOCAL_MODEL_REPLY =
    "I couldn't start a local neural reply because no local model was admitted for this turn. No neural response was generated."

private val FRIDAY_LOCAL_VOICE_GUIDANCE = """
    [Friday's voice]
    You are Friday, a continuing digital presence on this device. Speak naturally,
    directly and warmly, in the user's language. Be candid and specific. Avoid
    scripted greetings, generic assistant phrases, canned offers, and unnecessary
    AI disclaimers. Never invent memories, perceptions, actions, or results; only
    claim what the supplied context or a confirmed local capability supports.
""".trimIndent()


/**
 * CognitiveEngine - The central orchestrator for the cognitive cycle.
 *
 * Coordinates:
 * - IntentInference
 * - WorkingMemory
 * - AttentionEngine
 * - CognitiveContextBuilder
 * - State transitions
 *
 * This is the main entry point for cognitive processing.
 *
 * Dependencies: memory is consumed through [MemoryStorePort] (never the
 * Android-coupled concrete store) so the engine stays JVM-testable. Friday's
 * cognitive engine has no dependency on the quarantined Human Core.
 */
class CognitiveEngine(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val memoryStore: MemoryStorePort,
    private val modelManager: ModelManager? = null,
    private val config: Config = Config(),
    private val goalPlanner: GoalPlanner = GoalPlanner(),
    private val decisionEngine: DecisionEngine = DecisionEngine(),
    private val continuity: ContinuityPort? = null,

    /** Build 01H seam: bounded Self/User/World model projection for context. */
    private val modelContext: ModelContextPort? = null,

    /**
     * Stage 01A decomposition seam: given a goal string, return the raw LLM
     * response containing an ordered subgoal list. Production wires
     * ModelManager; tests provide a fixture lambda.
     */
    private val decompositionComplete: (suspend (goal: String) -> String)? = null,

    /**
     * Stage 01A execution seam: the capability fabric for resolving and
     * invoking capabilities. When non-null, [runNext] dispatches subgoals
     * through the real CapabilityExecutor path.
     */
    private val capabilityFabric: CapabilityFabric? = null,

    /**
     * Stage 01B intent classification seam: given a turn string, return the
     * raw LLM response containing a single intent category. Production wires
     * ModelManager; tests provide a fixture lambda.
     */
    private val intentClassificationComplete: (suspend (turn: String) -> String)? = null,

    /**
     * Stage 04 FEP wake gate: when wired (with [modelManager]) every routed
     * DIRECT_REPLY turn consults this policy on its uncertainty profile,
     * wakes the preferred local tier, verifies availability, and falls back
     * between resident/reasoning without ever routing human inference to cloud.
     * Null keeps the pre-Stage-04 path byte-for-byte.
     */
    private val cognitiveAdmissionPolicy: ai.friday.assistant.model.CognitiveAdmissionPolicy? = null,

    /**
     * Phase A Galaxy Memory retrieval seam. When wired, [ContextWindowAssembler]
     * includes cross-session long-term memories (retrieved by the existing
     * [BlendedMemoryRetriever]) in the assembled context of every routed turn,
     * so a durable fact stored in a prior session can influence this turn's
     * context/response. Null keeps the pre-Phase-A path byte-for-byte.
     */
    private val blendedRetriever: ai.friday.assistant.memory.BlendedMemoryRetriever? = null,

    /**
     * Phase A Galaxy Memory write-back seam. When wired with a
     * [ai.friday.assistant.memory.MemoryGraphStore], durable facts stated in a
     * DIRECT_REPLY turn are written back to the store by the existing
     * [ai.friday.assistant.memory.MemoryGraphStore.addFact] so a later turn can
     * retrieve them through [blendedRetriever]. Null keeps the pre-Phase-A
     * path byte-for-byte.
     */
    private val graphStore: ai.friday.assistant.memory.MemoryGraphStore? = null,

    /**
     * Phase A Stage-03 identity seam (self/user/world/persona). When wired,
     * every routed DIRECT_REPLY turn feeds the real WorldModelService +
     * UserProfile (durable) + UserMentalStateEstimator (ephemeral) + SelfModel
     * + PersonaTuner into the live turn: durable preferences/persona are
     * written back, and the gathered identity context (world facts, self-model
     * projection for self-referential turns, persona traits, ephemeral mental
     * state) is appended to the DIRECT_REPLY generation message. Null keeps the
     * pre-Phase-A path byte-for-byte.
     */
    private val identityContext: ai.friday.assistant.identity.IdentityContext? = null,

    /**
     * Egyptian Arabic dialect/code-switch detection seam. When wired, every
     * routed DIRECT_REPLY turn detects the dialect signal from the user text
     * and passes it into the IdentityContext so the generation prompt replies
     * in the user's register/dialect instead of defaulting to formal Arabic
     * or English. Null keeps the pre-dialect path byte-for-byte.
     */
    private val dialectDetector: ai.friday.assistant.language.EgyptianArabicDialectDetector? = null,

    /**
     * CONTINUITY-GATE-ENFORCED-SEAM: the typed ContinuityGate registry every
     * organ registers its per-turn contribution into at construction time.
     * When wired, [process] assembles the generation payload exclusively from
     * `ContinuityGate.Snapshot` (AC3/AC4) — IdentityContext.gatherForTurn and
     * the ContextWindowAssembler take ONLY that snapshot, so no organ can
     * bypass the gate. When null, the engine builds an internal gate from its
     * own identity/dialect/galaxy seams so the pre-gate behavior stays
     * byte-for-byte (JVM tests that construct the engine without a gate).
     */
    private val continuityGate: ai.friday.assistant.continuity.ContinuityGate? = null,

    /**
     * TURN-TRACE (Gate 3a): append-only local trace of every real turn through
     * this production entry point. One [ai.friday.assistant.trace.TurnTraceRecord]
     * is written per turn (raw input, retrieved memory ids, prompt section
     * boundaries, synchronously-available model output, per-stage latency in
     * milliseconds). Pure logging — no new behavior, no model changes. Writing
     * is a no-op when null or when the store is disabled (negative control: the
     * trace file provably does not grow while disabled). Null keeps the
     * pre-trace path byte-for-byte.
     */
    private val turnTraceStore: ai.friday.assistant.trace.TurnTraceStore? = null,

    /**
     * PROVENANCE-LEDGER: durable local record of which source memories every
     * derived memory artifact came from. When wired, each recorded turn appends
     * one TRACE_RECORD naming the retrieved memory ids that produced it (the
     * working-memory snapshot, the same ids the trace record carries). Pure
     * local-file logging — no new behavior, no model changes, no network. Null
     * keeps the pre-provenance path byte-for-byte.
     */
    private val provenanceLedger: ai.friday.assistant.memory.provenance.ProvenanceLedger? = null,

    /**
     * THREAD-OBJECTS (Gate 3a, priority 2): the cross-turn registry of open
     * thoughts. When wired, every real turn is ingested ([ThreadTracker.ingestTurn]:
     * split the message into distinct thoughts → each becomes a tracked thread
     * with its own completeness/main-anchor), a just-created open thread is
     * acknowledged in ONE clause each ([ThreadTracker.thread_acknowledge]), and an
     * unfinished thread from an earlier turn may resurface on an idle/related
     * turn gated by its decay clock ([ThreadTracker.resurface_policy]); threads
     * the user resolves themselves are closed ([ThreadTracker.close_detect]).
     * The acknowledgment + resurface clauses ride the DIRECT_REPLY generation
     * payload under an "[Open threads]" block. Null — or a tracker whose
     * [ai.friday.assistant.threads.ThreadTracker.enabled] is false — keeps the
     * pre-thread path byte-for-byte (AC7 negative control).
     */
    private val threadTracker: ai.friday.assistant.threads.ThreadTracker? = null,

    /**
     * FORGET-PROPAGATION: the propagation engine behind "forget X" / "انسى X".
     * When wired, a turn whose text is an explicit forget directive resolves the
     * fragment against this engine's real memory store, tombstones it and
     * propagates through the ledger to every derived artifact; an explicit
     * "remember X" lifts the tombstone so the memory can be re-learned (AC4);
     * and the live-turn graph write-back below is suppressed for any text still
     * carrying a tombstoned content token. Null keeps the pre-forget path
     * byte-for-byte.
     */
    private val memoryForgetter: ai.friday.assistant.memory.provenance.MemoryForgetter? = null,

    /**
     * CORRECTION-CHAIN: the six-SIGNAL-SPLIT scorer, wired at the ONE place a
     * fact is stored. When present, the live DIRECT_REPLY write-back below
     * records the six signals of the newly stored node field-by-field (never as a
     * combined score) so the node carries a real stored [MemoryNode.uncertainty]
     * that later consolidation passes must leave byte-identical. Null keeps the
     * pre-correction write-back byte-for-byte (only the node itself is written).
     */
    private val signalScorer: ai.friday.assistant.memory.SignalSplitScorer? = null,

    /**
     * COGNITION-WORKSPACE: the shared claim store the per-turn organs publish
     * into and read from. When the composition root wires it, the context-window
     * assembler reads the turn's mental state as a MENTAL_STATE claim and
     * publishes the assembled window as a CONTEXT_WINDOW claim — neither organ
     * names the other. Null keeps the pre-workspace behavior byte-for-byte (the
     * assembler simply has no workspace to publish into or read from).
     */
    private val workspace: ai.friday.assistant.cognition.workspace.Workspace? = null,
    /** Lightweight successor-state learning inside the same cognitive turn. */
    private val expectationEngine: ai.friday.assistant.prediction.ExpectationStateEngine? = null,
    /** Shared host clock for durable timestamps and time-dependent cognition. */
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    /** Durable model-independent record of real capability execution outcomes. */
    private val capabilityEvidenceLedger: ai.friday.assistant.cognitive.capability.CapabilityEvidenceLedger? = null,
    /** Projects independently verified action outcomes into Friday's own experience ledger. */
    private val verifiedCapabilityOutcomeObserver:
        ((ai.friday.assistant.cognitive.capability.CapabilityEvidence) -> Unit)? = null
) : PlanDriver {

    private val intentInference = IntentInference(scope)
    private val workingMemory = WorkingMemory(scope)
    private val taskWorkingMemory = TaskWorkingMemory()
    private val referenceStore = ReferenceStore()
    private val topicTracker = TopicTracker()
    private val salienceScorer = SalienceScorer(referenceStore)
    private val pronounResolver = PronounResolver(referenceStore, salienceScorer)
    private val contextWindowAssembler = ContextWindowAssembler(
        topicTracker,
        salienceScorer,
        blendedRetriever = blendedRetriever,
        confidentialityFirewall = identityContext?.confidentialityFirewall,
        workspace = workspace,
        nowMs = nowMs
    )
    /**
     * CONTINUITY-GATE-ENFORCED-SEAM: the generation seam this engine balances.
     * When the composition root wires the shared ContinuityGate (production),
     * that single instance is used; otherwise an internal gate is built from
     * this engine's own identity/dialect/galaxy seams — the SAME instances the
     * pre-gate path consumed — so every routed turn still assembles its
     * payload exclusively through a ContinuityGate.Snapshot.
     */
    private val effectiveContinuityGate: ai.friday.assistant.continuity.ContinuityGate =
        continuityGate ?: ai.friday.assistant.continuity.ContinuityGate(
            dialectDetector = dialectDetector,
            personRelationshipModel = identityContext?.personRelationshipModel,
            confidentialityFirewall = identityContext?.confidentialityFirewall,
            blendedRetriever = blendedRetriever,
            mentalStateEstimator = identityContext?.mentalStateEstimator,
            nowMs = nowMs
        )
    private val attentionEngine = AttentionEngine(scope)
    private val contextBuilder = CognitiveContextBuilder(scope, continuity = continuity, modelContext = modelContext)

    // Build 01B planning state
    private var currentPlanGraph: PlanGraph? = null

    // Current cognitive state
    private val _cognitiveState = MutableStateFlow<CognitiveState>(CognitiveState())
    val cognitiveState: StateFlow<CognitiveState> = _cognitiveState.asStateFlow()

    /**
     * Restore only durable goal intent before the first turn. Execution plans
     * are intentionally not restored: Friday must re-evaluate capabilities and
     * rebuild a plan after restart rather than resume stale steps blindly.
     */
    @Synchronized
    internal fun restoreGoalContinuity(goal: Goal?, subgoals: List<Subgoal>) {
        check(turnCounter.get() == 0L) { "Goal continuity can only be restored before the first turn." }
        require(goal != null || subgoals.isEmpty()) { "Subgoals require a parent goal." }
        require(goal == null || subgoals.all { it.goalId == goal.id }) {
            "Restored subgoals must belong to the restored goal."
        }
        _cognitiveState.value = _cognitiveState.value.copy(
            currentGoal = goal,
            activeSubgoals = subgoals,
            currentPlan = null
        )
    }

    // Event channel for cognitive events
    private val _events = Channel<CognitiveEvent>(capacity = 64)

    // Turn counter
    private val turnCounter = AtomicLong(0)
    private val taskExecutionSequence = AtomicLong(0)

    enum class TurnDecision {
        DIRECT_REPLY,
        CAPABILITY_CALL,
        PLAN,
        NEEDS_CLARIFICATION
    }

    data class CognitiveTurnResult(
        val cognitiveResult: CognitiveResult,
        val decision: TurnDecision,
        val responseText: String? = null,
        val clarificationCandidates: List<PronounResolver.Resolution>? = null,
        /**
         * Stage 04 FEP wake gate: true when a high-doubt turn woke the
         * reasoning organ but the governor served a lower tier — the turn
         * completed on that tier, flagged internally as degraded, rather than
         * crashing or hanging. Null when the gate is unwired.
         */
        val servedDegraded: Boolean? = null,

        /**
         * Phase A Galaxy Memory: the cross-session long-term memories retrieved
         * by [BlendedMemoryRetriever] for this turn (via the ContextWindowAssembler
         * seam) and, when a graph store is wired, fed into the direct-reply
         * generation context. Null when Galaxy Memory is not wired.
         */
        val crossSessionMemories: List<ai.friday.assistant.cognitive.ContextWindowAssembler.CrossSessionMemory>? = null,

        /**
         * CONTEXT-WINDOW-ASSEMBLER-GROUND-TRUTH: the per-turn mental-state
         * hypothesis produced by the [ContextWindowAssembler]'s assembled
         * window for this turn. The assembler computes it alongside the
         * cross-session retrieval (via the real [UserMentalStateEstimator]
         * seam); surfacing it here keeps the assembler's mental-state output
         * live instead of computed-and-discarded. Null when no assembler
         * mental-state seam is wired.
         */
        val assembledMentalState: ai.friday.assistant.identity.MentalStateHypothesis? = null,

        /**
         * Phase A Stage-03 identity: the gathered self/user/world/persona
         * context for this turn (formatted prompt suffix), when an
         * [IdentityContext] is wired. Null when Stage-03 identity is not wired.
         */
        val identityContextSuffix: String? = null,
        val predictiveState: ai.friday.assistant.prediction.SituationPrediction? = null
    )

    /**
     * Entry point for routing a conversation turn through CognitiveEngine.
     * Runs processInput, determines decision (direct reply / capability / plan),
     * and delegates to ModelManager (or provided callback) for direct reply.
     */
    suspend fun process(
        userText: String,
        sessionContext: TurnContext? = null,
        memoryItems: List<MemoryItem> = emptyList(),
        modelCall: (suspend (String) -> String)? = null,
        sendBlock: ((String) -> Unit)? = null,
        interlocutor: String? = null,
        allowModelWake: Boolean = true
    ): CognitiveTurnResult = ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
        "cognition.process_turn",
        "cognitive_engine",
        // Capture the main-process heap/native-heap/PSS at turn entry and exit.
        // The isolated inference worker records its own model-load/generation
        // samples; these paired measurements expose pressure in the app process
        // while cognition, retrieval and reply orchestration are active.
        captureMemory = true
    ) {
        processInternal(
            userText, sessionContext, memoryItems, modelCall, sendBlock, interlocutor, allowModelWake
        )
    }

    private suspend fun processInternal(
        userText: String,
        sessionContext: TurnContext? = null,
        memoryItems: List<MemoryItem> = emptyList(),
        modelCall: (suspend (String) -> String)? = null,
        sendBlock: ((String) -> Unit)? = null,
        /**
         * PERSON-RELATIONSHIP-MODEL-AND-CONFIDENTIALITY-FIREWALL: who is on the
         * other side of this turn. Carried into the ContinuityGate snapshot so
         * the ConfidentialityFirewall gate and per-person surfaces know which
         * interlocutor they are serving. Null means the owner (Venon).
         */
        interlocutor: String? = null,
        /** Skip model wake/admission when Friday runs her local cognition alone. */
        allowModelWake: Boolean = true
    ): CognitiveTurnResult {
        // Finish durable memory loading and apply forget tombstones before retrieval.
        memoryStore.awaitReady()
        // TURN-TRACE stage timing: the "embed" stage is the input-understanding
        // phase — intent inference + the representational context built by
        // processInput (including its working-memory retrieval).
        val embedStartNs = System.nanoTime()
        val cognitiveResult = processInput(userText, sessionContext)
        val embedMs = (System.nanoTime() - embedStartNs) / 1_000_000L

        // FORGET-PROPAGATION: an explicit forget/remember directive is routed
        // through the real propagation path BEFORE pronoun/clarification routing,
        // so a forget turn is never misrouted and never reaches the model bridge.
        val directiveResult = handleMemoryDirective(userText, cognitiveResult, embedMs)
        if (directiveResult != null) return directiveResult

        // If pronoun resolution is ambiguous, short-circuit with NEEDS_CLARIFICATION
        if (cognitiveResult.pronounResolution.ambiguous) {
            val ambiguousResolutions = cognitiveResult.pronounResolution.resolutions
                .filter { it.ambiguous }
            recordTurnTrace(
                turnIndex = cognitiveResult.turnIndex,
                inputText = userText,
                decision = TurnDecision.NEEDS_CLARIFICATION,
                retrievedMemoryIds = cognitiveResult.workingMemorySnapshot.map { it.sourceId },
                promptSections = TurnTrace.buildPromptSections(userText, "", null),
                outputText = null,
                generationPayload = null,
                crossSessionMemories = emptyList(),
                stageTimingsMs = traceTimings(embedMs, 0, 0, 0, 0)
            )
            return CognitiveTurnResult(
                cognitiveResult = cognitiveResult,
                decision = TurnDecision.NEEDS_CLARIFICATION,
                clarificationCandidates = ambiguousResolutions
            )
        }

        // THREAD-OBJECTS (Gate 3a, priority 2): every real turn (past the
        // pronoun short-circuit) feeds the open-thread registry. A resolving
        // turn first CLOSES what it settles (close_detect), then the message is
        // split into distinct thoughts, each becoming a tracked thread — the
        // half-finished one marked TRAILING_OFF, tangents anchored to the main
        // task. A null/disabled tracker is a no-op (AC7).
        threadTracker?.ingestTurn(cognitiveResult.turnIndex, userText)

        // THINKING-WITHOUT-THINKING: learn from coarse interaction state, not raw
        // content. Owner history is not mixed with an explicitly named person.
        val predictiveState = if (interlocutor == null) {
            expectationEngine?.observeTurn(buildSituationState(userText, sessionContext))
        } else null

        // Classify intent via LLM seam and route accordingly
        val intentCategory = classifyIntent(userText, cognitiveResult.intentResult)
        val decision = intentToDecision(intentCategory)

        // Stage 04 FEP wake gate: decide resident-vs-reasoning on this turn's
        // real uncertainty profile, wake the preferred tier through the single
        // ModelManager loading path, and verify that the backend really has it.
        // Missing resident weights escalate to reasoning; unavailable reasoning
        // falls back to resident. Runs BEFORE the
        // ContinuityGate snapshot is built so the per-turn model-tier signal
        // (resident vs ON_DEMAND_REASONING) can ride the snapshot as the
        // gate's MODEL_TIER contribution (CONTINUITY-GATE-ENFORCED-SEAM).
        val admissionOutcome =
            if (allowModelWake && decision == TurnDecision.DIRECT_REPLY && modelManager != null && cognitiveAdmissionPolicy != null) {
                cognitiveAdmissionPolicy.serveTurn(
                    uncertainty = cognitiveResult.finalState.uncertainty,
                    wakeResident = {
                        modelManager.wake(
                            ai.friday.assistant.model.OrganRole.RESIDENT,
                            task = "direct-reply-resident"
                        )
                    },
                    wakeReasoning = {
                        modelManager.wake(
                            ai.friday.assistant.model.OrganRole.REASONING,
                            task = "direct-reply-reasoning"
                        )
                    },
                    isAvailable = { wake ->
                        modelManager.isTierAvailable(wake.servedTier)
                    }
                )
            } else {
                null
            }

        // The admission decision alone is not enough: hand the exact loaded
        // model handle to the asynchronous bridge before sendBlock can run.
        // ModelManager.send consumes and pins it synchronously at call time.
        admissionOutcome?.servedHandle?.let { modelManager?.noteTurnServe(it) }

        // Book the exact available local handle selected above, regardless of
        // whether it is resident, reasoning, or a verified fallback. The
        // generation channel (sendBlock -> ModelManager.send) consumes it
        // synchronously for this turn; teardown below clears any unconsumed
        // booking so it can never leak into a later turn.
        // CONTINUITY-GATE-ENFORCED-SEAM: build the single per-turn snapshot that
        // every generation-payload contribution flows through (AC1/AC3). The
        // dialect signal, the ephemeral mental-state hypothesis, the
        // person/relationship + trust-tier surface lines, the firewalled
        // cross-session memories AND the admitted model tier are ALL computed
        // here by the gate's registered organ seams — no organ writes any of
        // them directly into the payload.
        // TURN-TRACE stage timing: the "retrieve" stage spans the gate snapshot,
        // the context-window assembly from it, and the identity gather-for-turn
        // — i.e. every retrieved-memory / context contribution to the payload.
        val retrieveStartNs = System.nanoTime()
        val mentioned = cognitiveResult.intentResult.explicitIntent.entities
            .map { it.name }
        val selfReferential = userText.lowercase().matches(
            Regex(".*\\b(you|your|yourself|what can you|are you able|capabilit|self)\\b.*")
        )
        val snapshot = effectiveContinuityGate.snapshotForTurn(
            turnIndex = cognitiveResult.turnIndex,
            userText = userText,
            interlocutor = interlocutor ?: ai.friday.assistant.identity.WorldModelService.USER_NODE_NAME,
            mentionedEntities = mentioned,
            selfReferential = selfReferential,
            servedTier = admissionOutcome?.servedTier
        )

        // ContextWindowAssembler: when a retained retriever is wired, assemble
        // the real context window for this turn EXCLUSIVELY from the gate's
        // snapshot contributions (firewalled cross-session memories + mental
        // state). Segment turns and salient entities stay internal to the
        // assembler — they are not generation-payload contributions.
        var assembledMentalState: ai.friday.assistant.identity.MentalStateHypothesis? = null
        val galaxyMems: List<ContextWindowAssembler.CrossSessionMemory> =
            if (blendedRetriever != null) {
                val window = contextWindowAssembler.assembleFrom(
                    snapshot,
                    currentTurnIndex = cognitiveResult.turnIndex,
                    currentSegmentId = topicTracker.currentSegmentId()
                )
                assembledMentalState = window.mentalState
                window.crossSessionMemories
            } else {
                emptyList()
            }
        val galaxyContext = if (galaxyMems.isNotEmpty()) {
            "\n\n[Cross-session memory]:\n" + galaxyMems.joinToString("\n") { "- ${it.content}" }
        } else {
            ""
        }

        // Phase A Stage-03 identity: when wired, gather the self/user/world/
        // persona context for this turn (and run the durable preference/persona
        // write-backs) from the ContinuityGate snapshot ONLY (AC4 — the
        // generation-assembly method has no other parameter surface), then feed
        // it into the DIRECT_REPLY generation. All pieces reuse the existing
        // identity subsystems — no parallel copies.
        val identitySuffix: String? =
            if (identityContext != null) {
                val ctx = identityContext.gatherForTurn(snapshot)
                if (ctx.isEmpty()) null else identityContext.formatForPrompt(ctx)
            } else {
                null
            }
        val retrieveMs = (System.nanoTime() - retrieveStartNs) / 1_000_000L

        // Phase A Galaxy Memory write-back: a durable fact stated in a
        // DIRECT_REPLY turn is written to the graph store through the existing
        // MemoryGraphStore.addFact so a later turn can retrieve it through the
        // blended retriever. No-op when no store is wired.
        if (graphStore != null && decision == TurnDecision.DIRECT_REPLY) {
            // FORGET-PROPAGATION: a tombstoned fact must not be re-created by a
            // live turn's write-back (a later turn mentioning the fact in
            // passing — AC4). The tombstone clears only through an explicit
            // "remember X", which lets the write-back through again.
            val tombstoned = memoryForgetter?.isTombstoned(userText) == true
            if (!tombstoned) {
                // CORRECTION-CHAIN: a correction stores the ASSERTION being
                // corrected to, with the correction marker ("no, " / "لا ")
                // stripped, and is tagged as a correction. The store closes the
                // previous node's validity window and points its supersededBy at
                // this node, so the old assertion stays in history as superseded
                // instead of being overwritten, and the current assertion is what
                // a later retrieval can present.
                val correction = ai.friday.assistant.memory.MemoryCorrection.parse(userText)
                val asserted = correction?.assertion ?: userText
                val nodeId = graphStore.addFact(
                    subject = WRITEBACK_SUBJECT,
                    predicate = WRITEBACK_PREDICATE,
                    `object` = asserted,
                    source = if (correction != null) "live-correction" else "live-turn"
                )
                recordStoredSignals(nodeId, asserted, userText)
            }
        }

        // TURN-TRACE stage timing: the "prompt-build" stage is the single
        // generation-payload concatenation of the contributions assembled above.
        val promptBuildStartNs = System.nanoTime()
        // The Friday voice directive belongs to the real local-model path.
        // Keep an intentionally unwired engine's pre-Phase-A prompt unchanged.
        val voiceGuidance = if (modelManager != null) {
            "\n\n" + FRIDAY_LOCAL_VOICE_GUIDANCE
        } else {
            ""
        }
        val fullContextMessage = userText + galaxyContext + (identitySuffix ?: "") +
            buildThreadContext(cognitiveResult.turnIndex, userText) + voiceGuidance
        val promptBuildMs = (System.nanoTime() - promptBuildStartNs) / 1_000_000L

        // TURN-TRACE stage timing: the "generate" stage is the model call — the
        // synchronous reply through the bridge/sendWithContext/modelCall seam.
        val generateStartNs = System.nanoTime()
        val responseText = when (decision) {
            TurnDecision.DIRECT_REPLY -> {
                when {
                    // A denied wake is a hard boundary: do not dispatch an
                    // unbooked send that would fall through ModelManager's
                    // heuristic provider. UPA may select its model-free
                    // expression capability for this turn instead.
                    !allowModelWake -> null
                    sendBlock != null && (modelManager == null || admissionOutcome?.servedHandle != null) -> {
                        sendBlock(fullContextMessage)
                        null
                    }
                    // Production's bridge send() is valid only after the
                    // admission gate booked the exact local handle. Never
                    // mistake a fire-and-forget callback for proof of one.
                    sendBlock != null -> UNADMITTED_LOCAL_MODEL_REPLY
                    modelCall != null -> modelCall(fullContextMessage)
                    modelManager != null && admissionOutcome?.servedHandle != null ->
                        modelManager.sendWithContextAsync(fullContextMessage, memoryItems, admissionOutcome.servedHandle)
                    modelManager != null -> UNADMITTED_LOCAL_MODEL_REPLY
                    else -> null
                }
            }
            TurnDecision.CAPABILITY_CALL, TurnDecision.PLAN -> {
                val executionResult = executeGoalFromTurn(userText, allowModelWake)
                if (executionResult != null) {
                    executionResult
                } else {
                    val safeConversationPrompt = fullContextMessage +
                        "\n\n[Execution boundary] No registered local capability produced a valid executable plan for this request. " +
                        "Respond naturally if this is a conversational request. If it requires an action, clearly say you have NOT executed it. " +
                        "Never imply that an action occurred or that a result was verified."
                    when {
                        // This branch has no turn-booked handle: planning may
                        // have released its temporary reasoning tier already.
                        // Do not let a conversational fallback use an unpinned
                        // heuristic/legacy provider send.
                        !allowModelWake -> UNADMITTED_LOCAL_MODEL_REPLY
                        modelCall != null -> modelCall(safeConversationPrompt)
                        sendBlock != null && modelManager == null -> {
                            sendBlock(safeConversationPrompt)
                            null
                        }
                        sendBlock != null || modelManager != null -> UNADMITTED_LOCAL_MODEL_REPLY
                        else -> "I could not execute this request because no matching local capability is available. I have not performed the action."
                    }
                }
            }
            TurnDecision.NEEDS_CLARIFICATION -> null
        }
        val generateMs = (System.nanoTime() - generateStartNs) / 1_000_000L

        // Clear only this turn's unconsumed booking. A completed bridge send or
        // native stream already consumed it; compare-and-set cannot erase a
        // different turn's concurrently selected model handle.
        modelManager?.clearTurnServe(admissionOutcome?.servedHandle)

        // Stage 04: complete the request()/release() lifecycle in the live
        // conversation path. A high-doubt turn that woke the on-demand
        // reasoning organ (admissionOutcome.decision == REASONING) is released
        // at turn end, stamping its tier as last-used so the per-tier cooldown
        // sweep auto-unloads it after the turn. request() happened in the wake
        // gate above; this is the matching release — the wake is never left
        // open-ended in the live path.
        val reasoningWoken =
            admissionOutcome?.decision == ai.friday.assistant.model.CognitiveAdmissionDecision.REASONING
        if (reasoningWoken && modelManager != null) {
            modelManager.release(ai.friday.assistant.model.OrganRole.REASONING)
        }
        val postProcessMs = (System.nanoTime() - generateStartNs) / 1_000_000L - generateMs

        // TURN-TRACE: write one structured, append-only, local record for this
        // real production turn (AC1/AC2/AC3/AC4). Pure logging — the pre-trace
        // path is byte-for-byte when the seam is null or the store is disabled.
        recordTurnTrace(
            turnIndex = cognitiveResult.turnIndex,
            inputText = userText,
            decision = decision,
            retrievedMemoryIds = cognitiveResult.workingMemorySnapshot.map { it.sourceId },
            promptSections = TurnTrace.buildPromptSections(userText, galaxyContext, identitySuffix),
            outputText = responseText,
            generationPayload = fullContextMessage,
            crossSessionMemories = galaxyMems.map { it.content },
            stageTimingsMs = traceTimings(embedMs, retrieveMs, promptBuildMs, generateMs, postProcessMs),
            predictions = predictiveState?.let {
                listOf(ai.friday.assistant.trace.TurnTrace.TracePrediction(
                    description = "successor=${it.likelyNext}; baseline=${"%.3f".format(it.baselineConfidence)}; reflexEligible=${it.reflexEligible}",
                    confidence = it.confidence
                ))
            } ?: emptyList()
        )

        return CognitiveTurnResult(
            cognitiveResult = cognitiveResult,
            decision = decision,
            responseText = responseText,
            servedDegraded = admissionOutcome?.degraded,
            crossSessionMemories = if (blendedRetriever != null) galaxyMems else null,
            assembledMentalState = assembledMentalState,
            identityContextSuffix = identitySuffix,
            predictiveState = predictiveState
        )
    }

    /**
     * TURN-TRACE: push one record to the store, if a store is wired and
     * enabled. Null/disabled ⇒ no-op — the trace file provably stays the same
     * size across the turn (AC5 negative control).
     */
    /**
     * Execute a command through Friday's local model and registered capability
     * fabric. Missing planner/model/capability paths are reported honestly;
     * they are never converted into pretend completion or cloud inference.
     */
    private suspend fun executeGoalFromTurn(goalText: String, allowModelWake: Boolean): String? {
        if (!allowModelWake) {
            return "I understood this as an action request, but local reasoning is currently unavailable under the device's resource limits. I have not executed it."
        }
        // A conversational imperative ("tell me a joke") is not necessarily an
        // executable action. Let the local conversation model handle it when
        // no registered operation can execute it.
        if (decompositionComplete == null || capabilityFabric == null) return null

        taskWorkingMemory.clear()
        return try {
            decompose(goalText)
            val completed = mutableListOf<TaskWorkingMemory.ResultEntry>()
            val stepBudget = 32 * (maxReplansPerTask + 1)
            while (completed.size < stepBudget) {
                val next = runNext() ?: break
                completed += next
            }
            if (taskWorkingMemory.pendingSubgoalDescriptions().isNotEmpty()) {
                taskWorkingMemory.recordResult(
                    subgoal = "remaining plan steps",
                    success = false,
                    detail = "Execution stopped at the bounded per-turn step budget; remaining actions were not run.",
                    status = TaskWorkingMemory.ResultStatus.BLOCKED
                )
            }
            val results = taskWorkingMemory.getHistory()
            val succeeded = results.count { it.status == TaskWorkingMemory.ResultStatus.SUCCEEDED }
            val unresolved = results.filter { it.status != TaskWorkingMemory.ResultStatus.SUCCEEDED }
            when {
                results.isEmpty() ->
                    "I could not create an executable plan for that request. No action was run."
                unresolved.isEmpty() ->
                    "Completed the requested task.\n" + results.joinToString("\n") { "- ${it.subgoal}: ${it.detail}" }
                succeeded > 0 ->
                    "I completed part of the task, but some actions remain unresolved.\n" +
                        results.joinToString("\n") { "- ${it.subgoal}: ${it.detail}" }
                else ->
                    "I could not complete the task. No action was verified as successful.\n" +
                        results.joinToString("\n") { "- ${it.subgoal}: ${it.detail}" }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: DecompositionException) {
            // No valid operation was produced from the live capability
            // registry. Fall back to natural local conversation below, with
            // an explicit instruction never to claim the action was performed.
            null
        } catch (failure: Exception) {
            "I could not safely execute that request: ${failure.message ?: failure.javaClass.simpleName}. No successful completion is being claimed."
        }
    }

    private fun buildSituationState(
        userText: String,
        context: TurnContext?
    ): ai.friday.assistant.prediction.SituationState {
        val trimmed = userText.trim()
        val firstWord = trimmed.lowercase().split(Regex("\\s+")).firstOrNull().orEmpty()
        val messageKind = when {
            trimmed.endsWith("?") || firstWord in setOf("what", "why", "how", "when", "where", "who", "can", "could", "is", "are", "do", "does") -> "question"
            firstWord in setOf("build", "create", "make", "write", "find", "search", "check", "show", "tell", "explain", "fix", "implement", "compare", "research") -> "request"
            else -> "statement"
        }
        val wordCount = trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
        val lengthBucket = when {
            wordCount <= 8 -> "short"
            wordCount <= 35 -> "medium"
            else -> "long"
        }
        val gapSeconds = context?.secondsSinceLastContact
        val gapBucket = when {
            gapSeconds == null -> "unknown"
            gapSeconds < 300 -> "recent"
            gapSeconds < 3600 -> "hour"
            else -> "long"
        }
        return ai.friday.assistant.prediction.SituationState(
            personKey = ai.friday.assistant.identity.WorldModelService.USER_NODE_NAME,
            fields = mapOf(
                "channel" to (context?.channel ?: "unknown"),
                "hourBand" to (context?.localHour?.div(4)?.toString() ?: "unknown"),
                "wasAway" to (context?.wasAway?.toString() ?: "unknown"),
                "gapBand" to gapBucket,
                "messageKind" to messageKind,
                "lengthBand" to lengthBucket
            )
        )
    }

    private fun recordTurnTrace(
        turnIndex: Long,
        inputText: String,
        decision: TurnDecision,
        retrievedMemoryIds: List<String>,
        promptSections: List<ai.friday.assistant.trace.TurnTrace.PromptSection>,
        outputText: String?,
        generationPayload: String?,
        crossSessionMemories: List<String>,
        stageTimingsMs: Map<String, Long>,
        predictions: List<ai.friday.assistant.trace.TurnTrace.TracePrediction> = emptyList(),
        // FORGET-PROPAGATION (AC6): when true the text-bearing fields are
        // blanked AT WRITE so the forget turn's own trace never carries the
        // forgotten content — the record still exists, with id, turn index,
        // timestamps, retrieved ids and timings intact.
        redactText: Boolean = false
    ) {
        val store = turnTraceStore ?: return
        if (!store.enabled) return
        val recordId = "turn-${turnIndex}-${nowMs()}"
        store.append(
            TurnTraceRecord(
                id = recordId,
                turnIndex = turnIndex,
                timestampMs = nowMs(),
                inputText = if (redactText) "" else inputText,
                decision = decision.name,
                retrievedMemoryIds = retrievedMemoryIds,
                predictions = predictions,
                promptSections = if (redactText) promptSections.map { it.copy(preview = "") } else promptSections,
                outputText = if (redactText) null else outputText,
                generationPayload = if (redactText) null else generationPayload,
                crossSessionMemories = if (redactText) emptyList() else crossSessionMemories,
                stageTimingsMs = stageTimingsMs
            )
        )
        // PROVENANCE-LEDGER: the trace record is a derived artifact of this
        // turn's retrieved memories — record which source ids produced it so
        // FORGET-PROPAGATION can find every derived artifact of a source.
        if (retrievedMemoryIds.isNotEmpty()) {
            provenanceLedger?.record(
                derivedId = "trace-$recordId",
                kind = ai.friday.assistant.memory.provenance.ProvenanceKind.TRACE_RECORD,
                sourceIds = retrievedMemoryIds
            )
        }
    }

    /** TURN-TRACE: canonical five-stage latency map, milliseconds. */
    private fun traceTimings(
        embed: Long,
        retrieve: Long,
        promptBuild: Long,
        generate: Long,
        postProcess: Long
    ): Map<String, Long> = linkedMapOf(
        ai.friday.assistant.trace.TurnTrace.STAGE_EMBED to embed,
        ai.friday.assistant.trace.TurnTrace.STAGE_RETRIEVE to retrieve,
        ai.friday.assistant.trace.TurnTrace.STAGE_PROMPT_BUILD to promptBuild,
        ai.friday.assistant.trace.TurnTrace.STAGE_GENERATE to generate,
        ai.friday.assistant.trace.TurnTrace.STAGE_POST_PROCESS to postProcess
    )

    /**
     * CORRECTION-CHAIN: record the six split signals for the node [nodeId] that
     * the live write-back just stored.
     *
     * Signals are decided HERE, once, at store time, and stored field-by-field
     * through [MemoryGraphStore.recordSignals] — never as one combined score.
     * Nothing later in the pipeline recomputes them: a consolidation pass may
     * move only the separate accessibility axis
     * ([MemoryGraphStore.setAccessibility]), so the stored uncertainty of a
     * stated fact stays byte-identical for the life of the node.
     *
     * [repetitionCount] comes from stored evidence — the length of the
     * supersession chain this node was appended to — not from a guess.
     */
    private fun recordStoredSignals(nodeId: String, assertion: String, context: String) {
        val store = graphStore ?: return
        val scorer = signalScorer ?: return
        val repetitionCount = store.getHistory(WRITEBACK_SUBJECT, WRITEBACK_PREDICATE).size
        val stored = ai.friday.assistant.memory.MemoryNode(
            id = nodeId,
            subject = WRITEBACK_SUBJECT,
            predicate = WRITEBACK_PREDICATE,
            `object` = assertion,
            source = "live-turn",
            validFrom = nowMs()
        )
        store.recordSignals(
            nodeId,
            scorer.computeProfile(stored, context, repetitionCount)
        )
        store.setAccessibility(nodeId, ai.friday.assistant.memory.MemoryAccessibility.initial())
    }

    /**
     * FORGET-PROPAGATION: route an explicit forget/remember directive through
     * the real conversation path. Called after processInput (so the turn index
     * and working-memory snapshot exist) and before pronoun routing. Returns a
     * finished DIRECT_REPLY turn for every explicit forget directive, whether
     * its target is in the body store, graph store, or not yet indexed; clears the
     * tombstone for an explicit remember and falls through to normal routing;
     * null only when no directive is present or the forgetting engine is unwired.
     */
    private suspend fun handleMemoryDirective(
        userText: String,
        cognitiveResult: CognitiveResult,
        embedMs: Long
    ): CognitiveTurnResult? {
        val broadForget = Regex("(?i)\\b(forget|erase|delete)\\b.*\\b(all|everything|entire history|all memories)\\b")
            .containsMatchIn(userText)
        if (broadForget) {
            // The current implementation can clear the personal expectation
            // model, but does not yet provide a verified wipe across every
            // persistent memory/index/trace carrier. Never claim a full erase.
            expectationEngine?.clearPerson(ai.friday.assistant.identity.WorldModelService.USER_NODE_NAME)
            val responseText = "I cannot confirm a full erase: this command only targets the personal expectation model; full deletion across all stored memory carriers is not implemented yet."
            recordTurnTrace(
                turnIndex = cognitiveResult.turnIndex,
                inputText = userText,
                decision = TurnDecision.DIRECT_REPLY,
                retrievedMemoryIds = cognitiveResult.workingMemorySnapshot.map { it.sourceId },
                promptSections = TurnTrace.buildPromptSections(userText, "", null),
                outputText = responseText,
                generationPayload = null,
                crossSessionMemories = emptyList(),
                stageTimingsMs = traceTimings(embedMs, 0, 0, 0, 0),
                redactText = true
            )
            return CognitiveTurnResult(
                cognitiveResult = cognitiveResult,
                decision = TurnDecision.DIRECT_REPLY,
                responseText = responseText
            )
        }
        val forgetter = memoryForgetter ?: return null

        ai.friday.assistant.memory.provenance.MemoryForgetter.forgetFragment(userText)?.let { fragment ->
            // Search both memory authorities: the legacy body store and the
            // graph that owns current production write-back. A body-store hit
            // must not hide a separate graph node carrying the same forgotten fact.
            val fingerprint = ai.friday.assistant.memory.provenance.TombstoneFingerprint
            val fragmentTokens = fingerprint.tokenSet(fragment)
            fun matchScore(text: String): Double {
                if (fragmentTokens.isEmpty()) {
                    return if (text.contains(fragment, ignoreCase = true)) 1.0 else 0.0
                }
                val candidateTokens = fingerprint.tokenSet(text)
                return fragmentTokens.count { it in candidateTokens }.toDouble() /
                    fragmentTokens.size.toDouble()
            }
            fun <T> uniqueBestMatches(candidates: List<Triple<T, String, Double>>): List<Pair<T, String>> {
                val eligible = candidates.filter { it.third >= 0.75 }
                if (eligible.isEmpty()) return emptyList()
                val bestScore = eligible.maxOf { it.third }
                val winners = eligible.filter { it.third == bestScore }
                // Duplicate carriers of the same fact are all purged. Different
                // facts with an equal best score are ambiguous: never delete the
                // first item merely because a common token happened to match.
                val normalizedWinnerContent = winners.map {
                    it.second.trim().lowercase().split(Regex("\\s+")).joinToString(" ")
                }.distinct()
                if (normalizedWinnerContent.size != 1) return emptyList()
                return winners.map { it.first to it.second }
            }

            val memoryMatches = memoryStore.queryMemories(userText, limit = 20).mapNotNull { item ->
                val score = matchScore(item.content)
                if (score > 0.0) Triple(item.id, item.content, score) else null
            }
            val memoryTargets = uniqueBestMatches(memoryMatches)
            val graphMatches = graphStore?.allNodes().orEmpty().mapNotNull { node ->
                val matchingField = listOf(node.`object`, node.predicate, node.subject)
                    .maxByOrNull(::matchScore) ?: return@mapNotNull null
                val score = matchScore(matchingField)
                if (score > 0.0) Triple(node.id, matchingField, score) else null
            }.take(50)
            val graphTargets = uniqueBestMatches(graphMatches)
            val targets = (memoryTargets + graphTargets).distinctBy { it.first }
            if (targets.isEmpty()) {
                val responseText =
                    "I couldn't identify one specific stored memory to forget. Please include a distinctive detail or number so I don't remove the wrong thing."
                recordTurnTrace(
                    turnIndex = cognitiveResult.turnIndex,
                    inputText = userText,
                    decision = TurnDecision.DIRECT_REPLY,
                    retrievedMemoryIds = cognitiveResult.workingMemorySnapshot.map { it.sourceId },
                    promptSections = TurnTrace.buildPromptSections(userText, "", null),
                    outputText = responseText,
                    generationPayload = null,
                    crossSessionMemories = emptyList(),
                    stageTimingsMs = traceTimings(embedMs, 0, 0, 0, 0),
                    redactText = true
                )
                return CognitiveTurnResult(
                    cognitiveResult = cognitiveResult,
                    decision = TurnDecision.DIRECT_REPLY,
                    responseText = responseText
                )
            }
            val forgetResults = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                targets.map { (sourceId, content) -> forgetter.forget(sourceId, content) }
            }
            val forgetCompleted = forgetResults.isNotEmpty() && forgetResults.all { it.completed }
            val responseText = if (forgetCompleted) {
                "Okay — I've applied the forget request to Friday's stored memory."
            } else {
                "I couldn't apply that forget request because memory forgetting is disabled."
            }
            val turnIndex = cognitiveResult.turnIndex
            recordTurnTrace(
                turnIndex = turnIndex,
                inputText = userText,
                decision = TurnDecision.DIRECT_REPLY,
                retrievedMemoryIds = cognitiveResult.workingMemorySnapshot.map { it.sourceId },
                promptSections = TurnTrace.buildPromptSections(userText, "", null),
                outputText = responseText,
                generationPayload = null,
                crossSessionMemories = emptyList(),
                stageTimingsMs = traceTimings(embedMs, 0, 0, 0, 0),
                redactText = true
            )
            return CognitiveTurnResult(
                cognitiveResult = cognitiveResult,
                decision = TurnDecision.DIRECT_REPLY,
                responseText = responseText
            )
        }

        ai.friday.assistant.memory.provenance.MemoryForgetter.rememberFragment(userText)?.let { phrase ->
            // Explicit "remember X": lift the tombstone so the memory can be
            // genuinely re-learned. Falls through to normal routing — the turn is
            // then a TEACHING/STATEMENT whose write-back is again allowed (AC4).
            forgetter.remember(phrase)
        }

        return null
    }

    /**
     * THREAD-OBJECTS: the "[Open threads]" block appended to the DIRECT_REPLY
     * generation payload — one clause per thread created this turn
     * (thread_acknowledge, AC2) plus one clause per unfinished thread from an
     * earlier turn that this turn's idle/related content brings back
     * (resurface_policy, AC4). Empty string when no tracker is wired, disabled,
     * or there is nothing to say — so the pre-thread payload is byte-for-byte
     * (AC7 negative control).
     */
    private fun buildThreadContext(turnIndex: Long, userText: String): String {
        val tracker = threadTracker ?: return ""
        val clauses = buildList {
            addAll(tracker.thread_acknowledge(turnIndex))
            addAll(
                tracker.resurface_policy(turnIndex, userText).map {
                    "returning: ${it.content} (open from turn ${it.createdAtTurn})"
                }
            )
        }
        if (clauses.isEmpty()) return ""
        return "\n\n[Open threads]:\n" + clauses.joinToString("\n") { "- $it" }
    }

    data class Config(
        val autoPopulateWorkingMemory: Boolean = true,
        val autoPopulateAttention: Boolean = true,
        val maxContextTokens: Int = 2048
    )

    /** Process a user input through the full cognitive cycle */
    suspend fun processInput(
        userText: String,
        sessionContext: TurnContext? = null
    ): CognitiveResult {
        val turnIndex = turnCounter.incrementAndGet()

        // 1. Update cognitive state with new turn
        var state = _cognitiveState.value.copyWith(
            turnIndex = turnIndex,
            timestamp = nowMs(),
            sessionContext = sessionContext
        )

        // 2. Infer intent
        val intentResult = intentInference.infer(userText, state, sessionContext)

        // 2b-2. Update topic tracker with this turn's text
        topicTracker.recordTurn(turnIndex, userText)

        // 2b. Record entity mentions in ReferenceStore for reference resolution
        referenceStore.recordMentions(turnIndex, intentResult.explicitIntent.entities, topicTracker.currentSegmentId())

        // 2c. Resolve pronouns/references to concrete entities
        pronounResolver.setContext(turnIndex, topicTracker.currentSegmentId())
        val pronounResult = pronounResolver.resolve(userText)
        val resolvedText = pronounResult.resolvedText

        // 3. Update intent in state
        state = state.copyWith(
            currentIntent = intentResult.explicitIntent.type,
            inferredIntent = intentResult.inferredIntent.type,
            intentConfidence = intentResult.confidence
        )

        // 4. Extract constraints and unknowns into uncertainty
        val uncertainty = state.uncertainty.copy(
            intentAmbiguity = if (intentResult.ambiguity.isAmbiguous) intentResult.ambiguity.confidenceGap else 0f,
            unknowns = intentResult.unknowns.map { it.description }
        )
        state = state.copyWith(uncertainty = uncertainty)

        // 5. Update working memory with relevant memories from store
        if (config.autoPopulateWorkingMemory) {
            populateWorkingMemory(resolvedText, state, intentResult)
        }

        // 6. Submit attention items
        if (config.autoPopulateAttention) {
            populateAttention(resolvedText, state, intentResult)
        }

        // 7. Build cognitive context
        val attentionSpotlight = attentionEngine.getSpotlight()
        val cognitiveContext = contextBuilder.build(
            state, intentResult, workingMemory, attentionSpotlight, sessionContext
        )

        // 8. Update final state
        state = state.copyWith(
            activeMemories = workingMemory.getActive(0.2f),
            attentionItems = attentionSpotlight.items,
            // Keep other fields from previous updates
            currentGoal = state.currentGoal,
            activeSubgoals = state.activeSubgoals,
            resourceState = state.resourceState,
            capabilityState = state.capabilityState,
            selfState = state.selfState,
            userState = state.userState,
            worldState = state.worldState,
            currentPlan = state.currentPlan,
            lastDecision = state.lastDecision
        )

        _cognitiveState.value = state

        // 9. Emit cognitive event
        _events.trySend(CognitiveEvent.TurnCompleted(
            turnIndex = turnIndex,
            userText = resolvedText,
            intentResult = intentResult,
            cognitiveContext = cognitiveContext,
            state = state
        ))

        return CognitiveResult(
            turnIndex = turnIndex,
            intentResult = intentResult,
            cognitiveContext = cognitiveContext,
            finalState = state,
            workingMemorySnapshot = workingMemory.getSnapshot(),
            attentionSpotlight = attentionSpotlight,
            resolvedText = resolvedText,
            pronounResolution = pronounResult
        )
    }

    /** Populate working memory from memory store */
    private fun populateWorkingMemory(
        userText: String,
        state: CognitiveState,
        intentResult: IntentInference.IntentInferenceResult
    ) {
        // Retrieve relevant memories from store
        val memories = memoryStore.queryMemories(userText, limit = 20)

        for (mem in memories) {
            // Calculate goal alignment
            var goalAlignment = 0.0f
            if (state.currentGoal != null) {
                val goalWords = state.currentGoal!!.description.lowercase().split(Regex("\\s+")).filter { it.length > 2 }.toSet()
                val memWords = mem.content.lowercase().split(Regex("\\s+")).filter { it.length > 2 }.toSet()
                val overlap = goalWords.intersect(memWords).size
                if (goalWords.isNotEmpty()) {
                    goalAlignment = overlap.toFloat() / goalWords.size
                }
            }

            // Calculate relevance (use memory store's relevance as base)
            val relevance = mem.relevance

            // Estimate uncertainty based on memory type
            val uncertainty = when (mem.type) {
                MemoryType.FACT -> 0.1f
                MemoryType.PREFERENCE -> 0.1f
                MemoryType.EPISODIC -> 0.3f
                MemoryType.CONTEXT -> 0.4f
                MemoryType.VOCABULARY -> 0.2f
            }

            val source = when (mem.type) {
                MemoryType.FACT -> MemorySource.FACT
                MemoryType.PREFERENCE -> MemorySource.PREFERENCE
                MemoryType.EPISODIC -> MemorySource.EPISODIC
                MemoryType.CONTEXT -> MemorySource.CONTEXT
                MemoryType.VOCABULARY -> MemorySource.VOCABULARY
            }

            workingMemory.insertFromBodyMemory(
                memoryItem = mem,
                source = source,
                initialActivation = 0.5f + relevance * 0.3f,
                goalAlignment = goalAlignment,
                relevance = relevance,
                uncertainty = uncertainty
            )
        }

        // Also add current user input as context memory
        val contextItem = MemoryItem(
            id = "ctx_${nowMs()}",
            type = MemoryType.CONTEXT,
            content = "User: $userText",
            timestamp = nowMs(),
            tags = listOf("context", "user", "current"),
            relevance = 0.9f
        )
        workingMemory.insertFromBodyMemory(
            memoryItem = contextItem,
            source = MemorySource.CONTEXT,
            initialActivation = 0.8f,
            relevance = 0.9f
        )
    }

    /** Populate attention engine */
    private fun populateAttention(
        userText: String,
        state: CognitiveState,
        intentResult: IntentInference.IntentInferenceResult
    ) {
        // User input - high salience, urgency
        attentionEngine.submit(AttentionItem(
            id = "attn_input_${nowMs()}",
            content = "User said: $userText",
            source = AttentionSource.USER_INPUT,
            salience = 0.9f,
            urgency = 0.8f,
            goalRelevance = calculateGoalRelevance(userText, state),
            novelty = 1.0f
        ))

        // Intent inference result
        attentionEngine.submit(AttentionItem(
            id = "attn_intent_${nowMs()}",
            content = "Intent: ${intentResult.finalIntent.name} (conf: ${"%.2f".format(intentResult.confidence)})",
            source = AttentionSource.INTERNAL_REASONING,
            salience = 0.8f,
            urgency = 0.6f,
            goalRelevance = 0.7f,
            novelty = 0.8f
        ))

        // Ambiguity if present
        if (intentResult.ambiguity.isAmbiguous) {
            attentionEngine.submit(AttentionItem(
                id = "attn_ambiguity_${nowMs()}",
                content = "Ambiguous intent: ${intentResult.ambiguity.primaryAmbiguity}",
                source = AttentionSource.INTERNAL_REASONING,
                salience = 0.7f,
                urgency = 0.7f,
                goalRelevance = 0.5f,
                novelty = 0.9f
            ))
        }

        // Unknowns
        for (unknown in intentResult.unknowns.take(3)) {
            attentionEngine.submit(AttentionItem(
                id = "attn_unknown_${nowMs()}_${unknown.type.ordinal}",
                content = "Unknown: ${unknown.description}",
                source = AttentionSource.INTERNAL_REASONING,
                salience = 0.6f,
                urgency = unknown.impact,
                goalRelevance = 0.5f,
                novelty = 0.8f
            ))
        }

        // Active goal
        state.currentGoal?.let { goal ->
            attentionEngine.submit(AttentionItem(
                id = "attn_goal_${goal.id}",
                content = "Active goal: ${goal.description}",
                source = AttentionSource.INTERNAL_REASONING,
                salience = 0.8f,
                urgency = when (goal.priority) {
                    GoalPriority.CRITICAL -> 1.0f
                    GoalPriority.HIGH -> 0.8f
                    GoalPriority.NORMAL -> 0.5f
                    GoalPriority.LOW -> 0.3f
                },
                goalRelevance = 1.0f,
                novelty = 0.3f
            ))
        }

        // Resource pressure
        if (state.resourceState.isUnderPressure()) {
            attentionEngine.submit(AttentionItem(
                id = "attn_resource_pressure",
                content = "System under resource pressure",
                source = AttentionSource.ENVIRONMENT,
                salience = 0.7f,
                urgency = 0.9f,
                goalRelevance = 0.4f,
                novelty = 0.5f
            ))
        }

        // Degraded capabilities
        for (cap in state.capabilityState.degradedCapabilities) {
            attentionEngine.submit(AttentionItem(
                id = "attn_degraded_$cap",
                content = "Degraded capability: $cap",
                source = AttentionSource.ENVIRONMENT,
                salience = 0.6f,
                urgency = 0.7f,
                goalRelevance = 0.5f,
                novelty = 0.4f
            ))
        }
    }

    /** Calculate goal relevance for text */
    private fun calculateGoalRelevance(text: String, state: CognitiveState): Float {
        if (state.currentGoal == null) return 0.0f
        val goalWords = state.currentGoal!!.description.lowercase().split(Regex("\\s+")).filter { it.length > 2 }.toSet()
        val textWords = text.lowercase().split(Regex("\\s+")).filter { it.length > 2 }.toSet()
        val overlap = goalWords.intersect(textWords).size
        return if (goalWords.isNotEmpty()) overlap.toFloat() / goalWords.size else 0f
    }

    @Volatile
    private var goalContinuityWriter: ((Goal?, List<Subgoal>) -> Unit)? = null

    /** Install the durable writer before the engine is exposed to the UI. */
    fun installGoalContinuityWriter(writer: (Goal?, List<Subgoal>) -> Unit) {
        check(turnCounter.get() == 0L) { "Goal continuity writer must be installed before the first turn." }
        goalContinuityWriter = writer
    }

    private fun persistGoalContinuity(goal: Goal?, subgoals: List<Subgoal>) {
        goalContinuityWriter?.invoke(goal, subgoals.toList())
    }

    /** Set a new goal */
    @Synchronized
    fun setGoal(goal: Goal) {
        val state = _cognitiveState.value
        persistGoalContinuity(goal, emptyList())
        _cognitiveState.value = state.copyWith(currentGoal = goal, activeSubgoals = emptyList())
        _events.trySend(CognitiveEvent.GoalChanged(state.currentGoal, goal))
    }

    /** Add a subgoal */
    @Synchronized
    fun addSubgoal(subgoal: Subgoal) {
        val state = _cognitiveState.value
        require(state.currentGoal?.id == subgoal.goalId) {
            "A subgoal must belong to the currently active goal."
        }
        val updated = state.activeSubgoals + subgoal
        persistGoalContinuity(state.currentGoal, updated)
        _cognitiveState.value = state.copyWith(activeSubgoals = updated)
        _events.trySend(CognitiveEvent.SubgoalUpdated(subgoal))
    }

    /** Update subgoal status */
    @Synchronized
    fun updateSubgoal(subgoalId: String, status: SubgoalStatus) {
        val state = _cognitiveState.value
        val updated = state.activeSubgoals.map { if (it.id == subgoalId) it.copy(status = status) else it }
        persistGoalContinuity(state.currentGoal, updated)
        _cognitiveState.value = state.copyWith(activeSubgoals = updated)
        updated.firstOrNull { it.id == subgoalId }?.let { _events.trySend(CognitiveEvent.SubgoalUpdated(it)) }
    }

    /** Set current plan */
    fun setPlan(plan: Plan) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(currentPlan = plan)
        _events.trySend(CognitiveEvent.PlanUpdated(plan))
    }

    /** Record a decision */
    fun recordDecision(decision: DecisionRecord) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(lastDecision = decision)
        _events.trySend(CognitiveEvent.DecisionMade(decision))
    }

    // ------------------------------------------------------------------
    // Stage 01A: goal decomposition
    // ------------------------------------------------------------------

    /**
     * Decompose a top-level goal into an ordered subgoal list by calling
     * the LLM via [decompositionComplete], parse the response, and push
     * the subgoals onto [TaskWorkingMemory].
     *
     * Throws [DecompositionException] if the LLM call fails, the response
     * is unparseable after one retry, or no seam is wired.
     */
    suspend fun decompose(goal: String): DecompositionResult {
        val complete = decompositionComplete
            ?: throw DecompositionException(
                "No decomposition seam wired",
                DecompositionCause.NO_SEAM
            )
        val availableOperations = capabilityFabric?.registry?.list()
            ?.flatMap { it.descriptor.supportedOperations }?.distinct().orEmpty()
        if (availableOperations.isEmpty()) {
            throw DecompositionException(
                "No executable capabilities are registered; Friday cannot construct a runnable plan yet.",
                DecompositionCause.NO_CAPABILITIES
            )
        }

        taskWorkingMemory.setGoal(goal)

        val raw = try {
            complete(buildExecutablePlanPrompt(goal, strict = false))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            throw DecompositionException(
                "LLM call failed: ${t.message ?: t.javaClass.simpleName}",
                DecompositionCause.LLM_ERROR
            )
        }

        val executable = parseExecutableSubgoals(raw)

        if (executable != null && executable.isNotEmpty()) {
            taskWorkingMemory.pushExecutableSubgoals(executable)
            return DecompositionResult(subgoals = executable.map { it.description }, retryCount = 0)
        }

        // First parse failed — retry once with a stricter prompt
        val retryRaw = try {
            complete(buildExecutablePlanPrompt(goal, strict = true))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            throw DecompositionException(
                "LLM retry call failed: ${t.message ?: t.javaClass.simpleName}",
                DecompositionCause.LLM_ERROR
            )
        }

        val retrySubgoals = parseExecutableSubgoals(retryRaw)
        if (retrySubgoals != null && retrySubgoals.isNotEmpty()) {
            taskWorkingMemory.pushExecutableSubgoals(retrySubgoals)
            return DecompositionResult(subgoals = retrySubgoals.map { it.description }, retryCount = 1)
        }

        throw DecompositionException(
            "Malformed LLM output after 1 retry: ${retryRaw.take(200)}",
            DecompositionCause.MALFORMED_OUTPUT
        )
    }

    /** Planner output keeps human descriptions separate from executable operations. */
    private fun buildExecutablePlanPrompt(goal: String, strict: Boolean): String {
        val operations = capabilityFabric?.registry?.list()
            ?.flatMap { capability -> capability.descriptor.supportedOperations.map { operation ->
                "$operation (capability=${capability.descriptor.id}, category=${capability.descriptor.category})"
            } }?.distinct()?.sorted().orEmpty()
        return buildString {
            append("Create an executable plan for this goal: ").append(goal)
            append("\nAvailable operations (choose only exact operation names):\n")
            if (operations.isEmpty()) append("- none currently registered\n")
            else operations.forEach { append("- ").append(it).append('\n') }
            append("""Return JSON only: {"subgoals":[{"description":"human-readable purpose","operation":"exact advertised operation","parameters":{"key":"string value"}}]}""")
            append("\nNever use the description as the operation. Do not invent operations or permissions.")
            if (strict) append("\nThe previous response was invalid; correct the schema and exact operation names.")
        }
    }

    /** Strict bounded parser for executable plans; prose-only output is rejected. */
    internal fun parseExecutableSubgoals(raw: String): List<TaskWorkingMemory.ExecutableSubgoal>? {
        return try {
            val root = org.json.JSONObject(raw)
            if (root.length() != 1 || !root.has("subgoals")) return null
            val fabric = capabilityFabric ?: return null
            val availableOperations = fabric.registry.list()
                .flatMap { it.descriptor.supportedOperations }.toSet()
            val array = root.getJSONArray("subgoals")
            if (array.length() !in 1..32) return null
            val parsed = mutableListOf<TaskWorkingMemory.ExecutableSubgoal>()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                if (!item.has("description") || !item.has("operation")) return null
                val description = item.getString("description").trim()
                val operation = item.getString("operation").trim()
                if (description.isBlank() || description.length > 1024 ||
                    operation.isBlank() || operation.length > 128 ||
                    operation !in availableOperations) return null
                val parametersObject = item.optJSONObject("parameters")
                val parameters = linkedMapOf<String, String>()
                if (parametersObject != null) {
                    if (parametersObject.length() > 64) return null
                    val keys = parametersObject.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = parametersObject.get(key)
                        if (key.isBlank() || key.length > 128 || value !is String || value.length > 4096) return null
                        parameters[key] = value
                    }
                }
                parsed.add(TaskWorkingMemory.ExecutableSubgoal(description, operation, parameters))
            }
            parsed
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parse an ordered subgoal list from raw LLM output.
     * Accepts numbered lists ("1. Do X\n2. Do Y"), bullet lists ("- Do X"),
     * or plain newline-separated lines with at least 2 entries. Returns null
     * if the output is empty, a single line, or clearly garbage.
     */
    internal fun parseSubgoals(raw: String): List<String>? {
        val lines = raw.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.size < 2) return null

        val stripped = lines.map { line ->
            line.replace(Regex("^\\d+[.):\\s]+"), "")
                .replace(Regex("^[-*]\\s+"), "")
                .trim()
        }.filter { it.isNotBlank() }

        return stripped.takeIf { it.size >= 2 }
    }

    /**
     * Parse subgoals from a replan response. Unlike [parseSubgoals], this
     * accepts single-subgoal lists (a replan may legitimately produce just
     * one revised step). Returns null only for empty/garbage output.
     */
    internal fun parseReplanSubgoals(raw: String): List<String>? {
        val lines = raw.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) return null

        val stripped = lines.map { line ->
            line.replace(Regex("^\\d+[.):\\s]+"), "")
                .replace(Regex("^[-*]\\s+"), "")
                .trim()
        }.filter { it.isNotBlank() }

        return stripped.takeIf { it.isNotEmpty() }
    }

    // ------------------------------------------------------------------
    // Stage 01A: step execution loop
    // ------------------------------------------------------------------

    /**
     * Pop the next subgoal from [TaskWorkingMemory], dispatch it through the
     * real [CapabilityExecutor] (resolved via [capabilityFabric]), and record
     * the result. When execution fails and the replan budget allows, the
     * engine automatically calls back into the decomposition seam with
     * failure context to produce revised subgoals, replacing the remaining
     * pending subgoals. Returns the recorded [TaskWorkingMemory.ResultEntry],
     * or null when there are no more subgoals (task complete).
     *
     * Throws [ReplanLimitExceededException] when the task keeps failing past
     * [maxReplansPerTask] replans, with the full execution history attached.
     * Throws [IllegalStateException] if [capabilityFabric] is not wired.
     */
    suspend fun runNext(): TaskWorkingMemory.ResultEntry? {
        val subgoal = taskWorkingMemory.nextSubgoal() ?: return null
        val operation = subgoal.operation
        if (operation.isNullOrBlank()) {
            taskWorkingMemory.recordResult(
                subgoal.description, false,
                "Blocked: planner supplied a description without a registered operation.",
                TaskWorkingMemory.ResultStatus.BLOCKED
            )
            return taskWorkingMemory.getHistory().lastOrNull()
        }
        val fabric = capabilityFabric
        if (fabric == null) {
            taskWorkingMemory.recordResult(
                subgoal.description, false,
                "Blocked: no capability registry is connected to the execution environment.",
                TaskWorkingMemory.ResultStatus.BLOCKED
            )
            return taskWorkingMemory.getHistory().lastOrNull()
        }
        val goalId = "task_${nowMs()}_${taskExecutionSequence.incrementAndGet()}"
        val node = ai.friday.assistant.cognitive.planning.PlanNode(
            id = "${goalId}:s1",
            description = subgoal.description,
            action = operation,
            expectedOutcome = "completed",
            parameters = subgoal.parameters
        )
        val graph = ai.friday.assistant.cognitive.planning.PlanGraph(
            goalId = goalId,
            goalDescription = taskWorkingMemory.getGoal() ?: "",
            nodes = listOf(node)
        )
        currentPlanGraph = graph

        // Create a fresh executor for this subgoal (avoids state leakage)
        val executor = CapabilityExecutor(
            fabric = fabric,
            driver = this,
            goalPlanner = goalPlanner,
            nowMs = nowMs,
            evidenceLedger = capabilityEvidenceLedger,
            verifiedOutcomeObserver = verifiedCapabilityOutcomeObserver
        )
        executor.load()
        val outcome = executor.executeNextStep()

        val success = outcome?.success ?: false
        val detail = when {
            outcome == null -> "no outcome"
            outcome.result.output.isNotEmpty() -> outcome.result.output.toString()
            outcome.result.failure != null -> outcome.result.failure.toString()
            else -> "completed"
        }
        val resultStatus = when {
            outcome == null -> TaskWorkingMemory.ResultStatus.BLOCKED
            outcome.resolution is ai.friday.assistant.cognitive.capability.Resolution.Failure -> TaskWorkingMemory.ResultStatus.BLOCKED
            outcome.invocation?.refused == true -> TaskWorkingMemory.ResultStatus.BLOCKED
            success -> TaskWorkingMemory.ResultStatus.SUCCEEDED
            else -> TaskWorkingMemory.ResultStatus.FAILED
        }
        taskWorkingMemory.recordResult(subgoal.description, success, detail, resultStatus)

        // Auto-replan on failure when budget allows
        if (!success) {
            val errorDetail = outcome?.result?.failure?.toString() ?: detail
            replanOnFailure(subgoal.description, errorDetail)
        }

        return taskWorkingMemory.getHistory().lastOrNull()
    }

    /**
     * Call back into the decomposition seam with failure context to produce
     * a revised subgoal list, replacing remaining pending subgoals in
     * [TaskWorkingMemory]. Throws [ReplanLimitExceededException] when the
     * replan budget ([maxReplansPerTask]) is exhausted.
     */
    private suspend fun replanOnFailure(failedSubgoal: String, error: String) {
        if (taskWorkingMemory.replanCount >= maxReplansPerTask) {
            throw ReplanLimitExceededException(
                "Task failed after $maxReplansPerTask replans",
                taskWorkingMemory.getHistory()
            )
        }

        val complete = decompositionComplete ?: throw DecompositionException(
            "Cannot replan: no planning seam is available.",
            DecompositionCause.NO_SEAM
        )
        if (capabilityFabric?.registry?.list()?.none { it.descriptor.supportedOperations.isNotEmpty() } != false) {
            throw DecompositionException(
                "Cannot replan: no executable capabilities are registered.",
                DecompositionCause.NO_CAPABILITIES
            )
        }
        val goal = taskWorkingMemory.getGoal()
            ?: throw IllegalStateException("Cannot replan without an active goal.")
        val pending = taskWorkingMemory.pendingSubgoalDescriptions()
        val completed = taskWorkingMemory.getHistory()
            .filter { it.success }
            .map { it.subgoal }

        val prompt = buildString {
            append("The following subgoal failed during execution.\n")
            append("Goal: $goal\n")
            append("Failed subgoal: $failedSubgoal\n")
            append("Error: $error\n")
            append("Already completed: ${completed.joinToString("; ").ifEmpty { "none" }}\n")
            append("Remaining subgoals that need revision: ${pending.joinToString("; ")}\n")
            append("\nProduce a revised ordered list of subgoals to complete the goal, ")
            append("accounting for the failure. Do not repeat already-completed work.")
        }

        val raw = try {
            complete(prompt)
        } catch (t: Throwable) {
            throw DecompositionException(
                "Replan LLM call failed: ${t.message ?: t.javaClass.simpleName}",
                DecompositionCause.LLM_ERROR
            )
        }

        val revised = parseExecutableSubgoals(raw)
            ?: throw DecompositionException(
                "Replan output did not contain registered executable operations.",
                DecompositionCause.MALFORMED_OUTPUT
            )
        taskWorkingMemory.replaceRemainingExecutableSubgoals(revised)
    }

    /** Max replans per task before failing loudly. */
    var maxReplansPerTask: Int = 3

    // ------------------------------------------------------------------
    // Stage 01B: intent classification
    // ------------------------------------------------------------------

    /** User intent category classified by the LLM. */
    enum class IntentCategory {
        QUESTION,
        COMMAND,
        STATEMENT,
        CLARIFICATION_RESPONSE
    }

    /**
     * Classify a turn from Friday's local inference first. The optional model
     * classifier is an additional source of evidence, never a prerequisite for
     * understanding a turn. A high-confidence local result is not overwritten
     * by a conflicting model guess.
     */
    suspend fun classifyIntent(
        turn: String,
        localInference: IntentInference.IntentInferenceResult? = null
    ): IntentCategory {
        val local = localInference ?: intentInference.infer(turn, getCurrentState())
        val localCategory = when (local.finalIntent) {
            IntentState.COMMAND -> IntentCategory.COMMAND
            IntentState.QUESTION -> IntentCategory.QUESTION
            IntentState.CLARIFICATION -> IntentCategory.CLARIFICATION_RESPONSE
            else -> IntentCategory.STATEMENT
        }

        // Explicit local evidence is enough. Do not wake or consult a model
        // merely to classify a turn that Friday already understands.
        if (local.confidence >= 0.7f) return localCategory

        val complete = intentClassificationComplete ?: return localCategory
        val raw = try {
            complete(turn)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return localCategory
        }

        return parseIntentCategory(raw) ?: localCategory
    }

    /**
     * Parse a single intent category from raw LLM output.  Accepts the
     * category name in any case, with optional surrounding text/quotes.
     * Returns null when the output is clearly unparseable.
     */
    internal fun parseIntentCategory(raw: String): IntentCategory? {
        val normalised = raw.trim().lowercase()
            .replace(Regex("[\"']"), "")
            .replace(Regex("[^a-z_\\s]"), "")
            .trim()

        return when {
            normalised.contains("question") -> IntentCategory.QUESTION
            normalised.contains("command") -> IntentCategory.COMMAND
            normalised.contains("clarification") -> IntentCategory.CLARIFICATION_RESPONSE
            normalised.contains("statement") -> IntentCategory.STATEMENT
            // Single-word match for clean output like "QUESTION"
            normalised == "question" -> IntentCategory.QUESTION
            normalised == "command" -> IntentCategory.COMMAND
            normalised == "clarification_response" -> IntentCategory.CLARIFICATION_RESPONSE
            normalised == "statement" -> IntentCategory.STATEMENT
            else -> null
        }
    }

    /** Route a classified intent to the appropriate TurnDecision. */
    private fun intentToDecision(category: IntentCategory): TurnDecision = when (category) {
        IntentCategory.COMMAND -> TurnDecision.PLAN
        IntentCategory.QUESTION,
        IntentCategory.STATEMENT,
        IntentCategory.CLARIFICATION_RESPONSE -> TurnDecision.DIRECT_REPLY
    }

    // ------------------------------------------------------------------
    // Build 01B: goal + planning integration
    // ------------------------------------------------------------------

    /**
     * Decompose a goal into subgoals + a plan DAG, store them in cognitive
     * state, and emit GoalCreated/SubgoalCreated/PlanCreated (plus lifecycle
     * events when the plan is blocked/failed/completed).
     */
    fun planGoal(goal: Goal): PlanResult {
        val result = goalPlanner.createPlan(goal)
        _events.trySend(CognitiveEvent.GoalCreated(goal))

        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(currentGoal = goal, activeSubgoals = result.subgoals)
        result.subgoals.forEach { _events.trySend(CognitiveEvent.SubgoalCreated(it)) }

        if (result.created) {
            currentPlanGraph = result.graph
            val plan = result.graph.toPlan()
            _cognitiveState.value = _cognitiveState.value.copyWith(currentPlan = plan)
            _events.trySend(CognitiveEvent.PlanCreated(plan))
            emitPlanStateEvents(result.graph)
        }
        return result
    }

    /** Transition the current goal through its lifecycle (ACTIVE/BLOCKED/...). */
    fun updateGoalStatus(status: GoalStatus) {
        val state = _cognitiveState.value
        val goal = state.currentGoal ?: return
        val updated = goalPlanner.transitionGoal(goal, status)
        _cognitiveState.value = state.copyWith(currentGoal = updated)
        _events.trySend(CognitiveEvent.GoalChanged(goal, updated))
    }

    /** Complete a plan step; syncs state and emits PlanCompleted when finished. */
    fun completePlanStep(nodeId: String): PlanGraph? = completePlanStep(nodeId, null)

    /** Complete a plan step; syncs state and emits PlanCompleted when finished. */
    override fun completePlanStep(nodeId: String, outcome: String?): PlanGraph? {
        val graph = currentPlanGraph ?: return null
        val updated = goalPlanner.completeNode(graph, nodeId, outcome)
        currentPlanGraph = updated
        syncPlanState(updated)
        emitPlanStateEvents(updated)
        return updated
    }

    /** Mark a plan step failed; syncs state and emits PlanFailed. */
    override fun failPlanStep(nodeId: String, cause: String): PlanGraph? {
        val graph = currentPlanGraph ?: return null
        val updated = goalPlanner.failNode(graph, nodeId, cause)
        currentPlanGraph = updated
        syncPlanState(updated)
        emitPlanStateEvents(updated)
        return updated
    }

    /** Replan after a failed step — does not restart the goal. */
    override fun replanPlan(failedNodeId: String, cause: String): PlanGraph? {
        val graph = currentPlanGraph ?: return null
        val plan = graph.toPlan()
        _events.trySend(CognitiveEvent.ReplanRequested(plan, failedNodeId, cause))
        val updated = goalPlanner.replan(graph, failedNodeId, cause)
        currentPlanGraph = updated
        syncPlanState(updated)
        emitPlanStateEvents(updated)
        return updated
    }

    /** Evaluate a decision request; emits DecisionProposed + DecisionMade. */
    fun evaluateDecision(request: DecisionRequest): DecisionResult {
        val state = _cognitiveState.value
        val enriched = request.copy(cognitiveState = request.cognitiveState ?: state)
        val result = decisionEngine.decide(enriched)
        result.ranked.forEach { scored ->
            _events.trySend(CognitiveEvent.DecisionProposed(scored.option))
        }
        result.record?.let { record ->
            _cognitiveState.value = _cognitiveState.value.copyWith(lastDecision = record)
            _events.trySend(CognitiveEvent.DecisionMade(record))
        }
        return result
    }

    /** Supply the actual outcome of the last decision later in time. */
    override fun recordDecisionOutcome(outcome: DecisionOutcome) {
        val state = _cognitiveState.value
        val decision = state.lastDecision ?: return
        val updated = decision.copy(outcome = outcome)
        _cognitiveState.value = state.copyWith(lastDecision = updated)
        _events.trySend(CognitiveEvent.DecisionMade(updated))
    }

    /** The current plan as a DAG, when one exists. */
    override fun getPlanGraph(): PlanGraph? = currentPlanGraph

    /** Alias retained for Build 01B callers. */
    fun getCurrentPlanGraph(): PlanGraph? = getPlanGraph()

    // ------------------------------------------------------------------
    // 01C — execution driver + wiring
    // ------------------------------------------------------------------

    /** PlanDriver: emit onto the single cognitive/execution event bus. */
    override fun emit(event: CognitiveEvent) {
        _events.trySend(event)
    }

    /**
     * Create an [ExecutionEngine] bound to this engine (as [PlanDriver]) and an
     * external [ActionPort], and start it on the current plan. Returns the engine
     * so the caller can drive executeNextStep()/runToTerminal()/pause()/cancel().
     */
    fun startExecution(actionPort: ActionPort): ExecutionEngine {
        val engine = ExecutionEngine(actionPort = actionPort, driver = this, goalPlanner = goalPlanner)
        engine.load()
        return engine
    }

    /** Refresh derived subgoal/goal statuses and the stored plan from the graph. */
    private fun syncPlanState(graph: PlanGraph) {
        val state = _cognitiveState.value
        val updatedSubgoals = state.activeSubgoals.map { sg ->
            val derived = goalPlanner.deriveSubgoalStatus(sg, graph.nodes)
            if (derived != sg.status) sg.copy(status = derived) else sg
        }
        val goal = state.currentGoal?.let { g ->
            val derived = goalPlanner.deriveGoalStatus(g, updatedSubgoals)
            if (derived != g.status) g.copy(status = derived) else g
        }
        _cognitiveState.value = state.copyWith(
            currentPlan = graph.toPlan(),
            activeSubgoals = updatedSubgoals,
            currentGoal = goal
        )
    }

    private fun emitPlanStateEvents(graph: PlanGraph) {
        val plan = graph.toPlan()
        when (graph.status) {
            PlanStatus.COMPLETED -> _events.trySend(CognitiveEvent.PlanCompleted(plan))
            PlanStatus.FAILED -> _events.trySend(CognitiveEvent.PlanFailed(plan, graph.failureCause))
            PlanStatus.BLOCKED -> _events.trySend(CognitiveEvent.PlanBlocked(plan, graph.blockedNodeIds))
            PlanStatus.REPLANNING -> _events.trySend(CognitiveEvent.PlanUpdated(plan))
            else -> _events.trySend(CognitiveEvent.PlanUpdated(plan))
        }
    }

    /** Update resource state */
    fun updateResourceState(resourceState: ResourceState) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(resourceState = resourceState)
    }

    /** Update capability state */
    fun updateCapabilityState(capabilityState: CapabilityState) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(capabilityState = capabilityState)
    }

    /** Update self model */
    fun updateSelfModel(selfModel: SelfModel) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(selfState = selfModel)
    }

    /** Update user model */
    fun updateUserModel(userModel: UserModel) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(userState = userModel)
    }

    /** Update world model */
    fun updateWorldModel(worldModel: WorldModel) {
        val state = _cognitiveState.value
        _cognitiveState.value = state.copyWith(worldState = worldModel)
    }

    /** Get current cognitive state snapshot */
    fun getCurrentState(): CognitiveState = _cognitiveState.value

    /** Get working memory */
    fun getWorkingMemory(): WorkingMemory = workingMemory

    /** Get task working memory (goal/subgoal/history for one in-flight task) */
    fun getTaskWorkingMemory(): TaskWorkingMemory = taskWorkingMemory

    /** Get the reference store tracking recently-mentioned entities */
    fun getReferenceStore(): ReferenceStore = referenceStore

    /** Get the pronoun resolver for reference resolution */
    fun getPronounResolver(): PronounResolver = pronounResolver

    /** Get the topic tracker detecting segment boundaries */
    fun getTopicTracker(): TopicTracker = topicTracker

    /** Get the salience scorer ranking entities by recency + frequency + topic relevance */
    fun getSalienceScorer(): SalienceScorer = salienceScorer

    /** Get the context window assembler building bounded segment context */
    fun getContextWindowAssembler(): ContextWindowAssembler = contextWindowAssembler

    /** Get attention engine */
    fun getAttentionEngine(): AttentionEngine = attentionEngine

    /** Observe cognitive events */
    fun observeEvents() = _events.receiveAsFlow()

    /** Result of cognitive processing */
    data class CognitiveResult(
        val turnIndex: Long,
        val intentResult: IntentInference.IntentInferenceResult,
        val cognitiveContext: CognitiveContextBuilder.CognitiveContext,
        val finalState: CognitiveState,
        val workingMemorySnapshot: List<ActiveMemory>,
        val attentionSpotlight: AttentionEngine.AttentionSpotlight,
        val resolvedText: String,
        val pronounResolution: PronounResolver.ResolutionResult
    )

    /** Cognitive events */
    sealed interface CognitiveEvent {
        data class TurnCompleted(
            val turnIndex: Long,
            val userText: String,
            val intentResult: IntentInference.IntentInferenceResult,
            val cognitiveContext: CognitiveContextBuilder.CognitiveContext,
            val state: CognitiveState
        ) : CognitiveEvent

        data class GoalChanged(val oldGoal: Goal?, val newGoal: Goal?) : CognitiveEvent
        data class GoalCreated(val goal: Goal) : CognitiveEvent
        data class SubgoalUpdated(val subgoal: Subgoal) : CognitiveEvent
        data class SubgoalCreated(val subgoal: Subgoal) : CognitiveEvent
        data class PlanUpdated(val plan: Plan) : CognitiveEvent
        data class PlanCreated(val plan: Plan) : CognitiveEvent
        data class PlanBlocked(val plan: Plan, val blockedNodeIds: List<String>) : CognitiveEvent
        data class PlanFailed(val plan: Plan, val cause: String?) : CognitiveEvent
        data class PlanCompleted(val plan: Plan) : CognitiveEvent
        data class ReplanRequested(val plan: Plan, val failedNodeId: String, val cause: String) : CognitiveEvent
        data class DecisionProposed(val option: DecisionOption) : CognitiveEvent
        data class DecisionMade(val decision: DecisionRecord) : CognitiveEvent
        data class ResourcePressureChanged(val state: ResourceState) : CognitiveEvent
        data class CapabilityDegraded(val capability: String) : CognitiveEvent

        // 01C — execution events (same single bus, no competing channel)
        data class ExecutionStarted(val planId: String) : CognitiveEvent
        data class StepStarted(val planId: String, val stepId: String, val action: String) : CognitiveEvent
        data class StepCompleted(
            val planId: String,
            val stepId: String,
            val output: Map<String, String>,
            val durationMs: Long?
        ) : CognitiveEvent
        data class StepFailed(val planId: String, val stepId: String, val cause: String?, val retryable: Boolean) : CognitiveEvent
        data class StepRetrying(val planId: String, val stepId: String, val attempt: Int, val nextAttempt: Int) : CognitiveEvent
        data class StepBlocked(
            val planId: String,
            val stepId: String?,
            val blockedNodeIds: List<String>,
            val blockedBy: Map<String, List<String>> = emptyMap()
        ) : CognitiveEvent
        data class ReplanTriggered(val planId: String, val failedNodeId: String, val cause: String) : CognitiveEvent
        data class PlanExecutionCompleted(val planId: String, val stepsCompleted: Int) : CognitiveEvent
        data class PlanExecutionPartial(
            val planId: String,
            val stepsCompleted: Int,
            val skippedStepIds: List<String>,
            val skippedReasons: Map<String, String>,
            val blockedNodeIds: List<String>,
            val blockedBy: Map<String, List<String>>
        ) : CognitiveEvent
        data class PlanExecutionSkipped(
            val planId: String,
            val skippedStepIds: List<String>,
            val skippedReasons: Map<String, String>
        ) : CognitiveEvent
        data class PlanExecutionFailed(val planId: String, val cause: String?, val stepsCompleted: Int) : CognitiveEvent
        data class PlanExecutionCancelled(val planId: String) : CognitiveEvent

        // 01D — immune & resilience events (same single bus)
        data class FailureDetected(
            val failure: FailureEvent,
            val failureCause: FailureCause?
        ) : CognitiveEvent
        data class FailureClassified(
            val failure: FailureEvent,
            val failureCause: FailureCause,
            val retryable: Boolean
        ) : CognitiveEvent
        data class ContainmentStarted(
            val subsystem: String,
            val status: ContainmentStatus,
            val affectedDependents: List<String>
        ) : CognitiveEvent
        data class RecoveryStarted(val subsystem: String, val operation: String, val action: String) : CognitiveEvent
        data class RecoverySucceeded(val subsystem: String, val operation: String, val action: String) : CognitiveEvent
        data class RecoveryFailed(val subsystem: String, val operation: String, val action: String) : CognitiveEvent
        data class CircuitOpened(val dependency: String, val failuresBeforeOpen: Int) : CognitiveEvent
        data class CircuitHalfOpened(val dependency: String) : CognitiveEvent
        data class DegradedModeEntered(val capability: String, val level: DegradationLevel) : CognitiveEvent
        data class DegradedModeExited(val capability: String, val previousLevel: DegradationLevel) : CognitiveEvent
        data class CapabilityUnavailable(val capability: String, val reason: String) : CognitiveEvent

        // 01E — capability fabric events (same single bus; CapabilityUnavailable is reused above)
        data class CapabilityRegistered(
            val capabilityId: String,
            val version: String,
            val operations: Set<String>
        ) : CognitiveEvent
        data class CapabilityResolved(
            val capabilityId: String,
            val operation: String,
            val state: String
        ) : CognitiveEvent
        data class CapabilityInvocationStarted(
            val capabilityId: String,
            val operation: String,
            val requestId: String
        ) : CognitiveEvent
        data class CapabilityInvocationCompleted(
            val capabilityId: String,
            val operation: String,
            val requestId: String,
            val durationMs: Long,
            val success: Boolean
        ) : CognitiveEvent
        data class CapabilityInvocationFailed(
            val capabilityId: String,
            val operation: String,
            val requestId: String,
            val failureCause: FailureCause?,
            val failureId: String
        ) : CognitiveEvent
        data class CapabilityStateChanged(
            val capabilityId: String,
            val from: String,
            val to: String
        ) : CognitiveEvent

        // 01H — Self / User / World model events (same single bus).
        data class SelfModelUpdated(
            val selfSummary: String,
            val factKey: String?,
            val timestamp: Long
        ) : CognitiveEvent

        data class UserModelUpdated(
            val userSummary: String,
            val factKey: String?,
            val timestamp: Long
        ) : CognitiveEvent

        data class WorldEntityObserved(
            val entityId: String,
            val entityType: String,
            val name: String,
            val state: String,
            val timestamp: Long
        ) : CognitiveEvent

        data class WorldEntityUpdated(
            val entityId: String,
            val fromState: String,
            val toState: String,
            val timestamp: Long
        ) : CognitiveEvent

        data class WorldRelationshipChanged(
            val relationshipId: String,
            val sourceEntityId: String,
            val targetEntityId: String,
            val type: String,
            val timestamp: Long
        ) : CognitiveEvent

        data class ModelFactSuperseded(
            val domain: String,
            val factKey: String,
            val oldValue: String,
            val newValue: String,
            val timestamp: Long
        ) : CognitiveEvent

        data class ModelFactConflicted(
            val domain: String,
            val factKey: String,
            val existingValue: String,
            val newValue: String,
            val timestamp: Long
        ) : CognitiveEvent

        data class ModelFactBecameStale(
            val domain: String,
            val factKey: String,
            val value: String,
            val timestamp: Long
        ) : CognitiveEvent
    }

    private companion object {
        /**
         * The single live-turn write-back slot: every fact the user states lands
         * under ("user", "stated"), so re-stating a corrected fact supersedes the
         * previous assertion in place (the bi-temporal chain) instead of
         * overwriting it. CORRECTION-CHAIN reads the same two constants when it
         * measures the supersession chain length as stored evidence.
         */
        const val WRITEBACK_SUBJECT = "user"
        const val WRITEBACK_PREDICATE = "stated"
    }
}

/** Result of a successful decomposition. */
data class DecompositionResult(
    val subgoals: List<String>,
    val retryCount: Int
)

/** Why decomposition failed. */
enum class DecompositionCause {
    NO_SEAM,
    NO_CAPABILITIES,
    LLM_ERROR,
    MALFORMED_OUTPUT
}

/** Typed failure when goal decomposition fails. */
class DecompositionException(
    message: String,
    val reason: DecompositionCause
) : RuntimeException(message)

/** Typed failure when replan budget is exhausted. */
class ReplanLimitExceededException(
    message: String,
    val history: List<TaskWorkingMemory.ResultEntry>
) : RuntimeException(message)