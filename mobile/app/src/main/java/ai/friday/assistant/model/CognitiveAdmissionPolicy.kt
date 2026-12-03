package ai.friday.assistant.model

import ai.friday.assistant.cognitive.UncertaintyProfile

/**
 * CognitiveAdmissionPolicy — the FEP wake gate. Per turn it decides whether
 * the turn needs the on-demand reasoning tier or stays on the resident tier.
 *
 * Doubt signal: the cognitive engine's EXISTING per-turn [UncertaintyProfile]
 * (intent ambiguity, surfaced unknowns, overall). This policy only projects
 * and thresholds that signal and gates the [ModelManager] wake — it computes
 * no new doubt score.
 *
 * CONTRADICTION RECORDED (grounded against the repo): the PRD premise of a
 * Stage 01B "prediction-error/doubt scoring mechanism" is inaccurate — Stage
 * 01B shipped REFERENCE-STORE / PRONOUN-RESOLUTION / AMBIGUOUS-REFERENCE
 * (see git log 3d0e6d1, 09aad35, d896b85, 79904d1) and the repo has no
 * prediction-error/doubt scorer. The real, existing per-turn doubt carrier is
 * the cognitive engine's uncertainty profile ([UncertaintyProfile]),
 * maintained in [ai.friday.assistant.cognitive.CognitiveEngine.processInput]. That
 * signal is reused, unmodified; the diff introduces no second/parallel
 * doubt-scoring implementation.
 */
enum class CognitiveAdmissionDecision {
    /** Stay on the resident tier; do NOT wake the reasoning organ. */
    RESIDENT,

    /** The turn needs dense reasoning: wake the on-demand reasoning organ. */
    REASONING
}

/**
 * The per-turn outcome of the FEP wake gate. [servedTier] is below
 * [requestedTier] — and [degraded] true — exactly when the governor denied or
 * degraded the reasoning wake and the turn was served from a lower tier.
 */
data class TurnServeOutcome(
    val decision: CognitiveAdmissionDecision,
    val requestedTier: ModelTier,
    val servedTier: ModelTier,
    val degraded: Boolean,
    /** The real local handle selected for this turn, when one is available. */
    val servedHandle: ModelHandle? = null
)

/**
 * Decides which local model tier should serve a turn. Below-threshold doubt
 * prefers the resident tier; the production overload verifies that tier is
 * actually available and escalates to reasoning only when no resident model
 * can serve. At-or-above-threshold doubt prefers reasoning and falls back to
 * resident when needed. A governor DENY/DEGRADE_TO is carried back on
 * [TurnServeOutcome.degraded] so the turn completes on an available tier.
 */
class CognitiveAdmissionPolicy(
    private val doubtThreshold: Double = 0.5
) {

    /**
     * Project the engine's existing [UncertaintyProfile] onto a scalar doubt
     * signal: the strongest of overall uncertainty, intent ambiguity, or 1.0
     * when the turn surfaced unknowns (a turn with unknowns is doubtful even
     * when overall was never populated).
     */
    fun doubt(uncertainty: UncertaintyProfile): Double = maxOf(
        uncertainty.overall.toDouble(),
        uncertainty.intentAmbiguity.toDouble(),
        if (uncertainty.unknowns.isNotEmpty()) 1.0 else 0.0
    )

    /** Below threshold stays resident; at-or-above threshold wakes reasoning. */
    fun decide(doubtSignal: Double): CognitiveAdmissionDecision =
        if (doubtSignal >= doubtThreshold) CognitiveAdmissionDecision.REASONING
        else CognitiveAdmissionDecision.RESIDENT

    /** Decide directly on the engine's existing per-turn uncertainty profile. */
    fun decide(uncertainty: UncertaintyProfile): CognitiveAdmissionDecision =
        decide(doubt(uncertainty))

    /**
     * The per-turn gate: decide and, on high doubt, wake the reasoning organ
     * through [wakeReasoning]. Returns the outcome; callers serve the turn
     * from the reported tier and may flag [degraded].
     */
    suspend fun serveTurn(
        uncertainty: UncertaintyProfile,
        wakeReasoning: suspend () -> WakeResult
    ): TurnServeOutcome = when (decide(uncertainty)) {
        CognitiveAdmissionDecision.RESIDENT -> TurnServeOutcome(
            decision = CognitiveAdmissionDecision.RESIDENT,
            requestedTier = ModelTier.RESIDENT,
            servedTier = ModelTier.RESIDENT,
            degraded = false
        )
        CognitiveAdmissionDecision.REASONING -> {
            val result = wakeReasoning()
            TurnServeOutcome(
                decision = CognitiveAdmissionDecision.REASONING,
                requestedTier = ModelTier.ON_DEMAND_REASONING,
                servedTier = result.servedTier,
                degraded = result.degraded,
                servedHandle = result.handle
            )
        }
    }

    /**
     * Production turn admission. Both tiers are woken through the same
     * ModelManager, and availability is checked against the live backend—not
     * inferred from a returned lifecycle token.
     *
     * A missing resident model escalates to an available reasoning model so
     * importing only Qwen3.5 still gives ordinary turns a real local LLM.
     * A missing reasoning model falls back to an available resident model.
     */
    suspend fun serveTurn(
        uncertainty: UncertaintyProfile,
        wakeResident: suspend () -> WakeResult,
        wakeReasoning: suspend () -> WakeResult,
        isAvailable: (WakeResult) -> Boolean
    ): TurnServeOutcome = when (decide(uncertainty)) {
        CognitiveAdmissionDecision.RESIDENT -> {
            val resident = wakeResident()
            if (isAvailable(resident)) {
                TurnServeOutcome(
                    decision = CognitiveAdmissionDecision.RESIDENT,
                    requestedTier = ModelTier.RESIDENT,
                    servedTier = resident.servedTier,
                    degraded = false,
                    servedHandle = resident.handle
                )
            } else {
                val reasoning = wakeReasoning()
                if (isAvailable(reasoning)) {
                    TurnServeOutcome(
                        decision = CognitiveAdmissionDecision.RESIDENT,
                        requestedTier = ModelTier.RESIDENT,
                        servedTier = reasoning.servedTier,
                        degraded = false,
                        servedHandle = reasoning.handle
                    )
                } else {
                    TurnServeOutcome(
                        decision = CognitiveAdmissionDecision.RESIDENT,
                        requestedTier = ModelTier.RESIDENT,
                        servedTier = resident.servedTier,
                        degraded = false,
                        servedHandle = resident.handle
                    )
                }
            }
        }
        CognitiveAdmissionDecision.REASONING -> {
            val reasoning = wakeReasoning()
            if (isAvailable(reasoning)) {
                TurnServeOutcome(
                    decision = CognitiveAdmissionDecision.REASONING,
                    requestedTier = ModelTier.ON_DEMAND_REASONING,
                    servedTier = reasoning.servedTier,
                    degraded = reasoning.degraded,
                    servedHandle = reasoning.handle
                )
            } else {
                val resident = wakeResident()
                if (isAvailable(resident)) {
                    TurnServeOutcome(
                        decision = CognitiveAdmissionDecision.REASONING,
                        requestedTier = ModelTier.ON_DEMAND_REASONING,
                        servedTier = resident.servedTier,
                        degraded = true,
                        servedHandle = resident.handle
                    )
                } else {
                    TurnServeOutcome(
                        decision = CognitiveAdmissionDecision.REASONING,
                        requestedTier = ModelTier.ON_DEMAND_REASONING,
                        servedTier = reasoning.servedTier,
                        degraded = reasoning.degraded,
                        servedHandle = reasoning.handle
                    )
                }
            }
        }
    }
}