package ai.friday.assistant.prediction

import ai.friday.assistant.identity.WorldModelService
import ai.friday.assistant.process.UnifiedProcessAlgorithm
import ai.friday.assistant.turn.TurnContext
import java.security.MessageDigest

/**
 * The predictive/cerebellar organ on Friday's existing UnifiedProcessAlgorithm.
 *
 * It records only categorical, privacy-minimized situation features. It never
 * stores user text, transcript fragments, raw prosody markers, display names or
 * relationship prose, and its prediction is evidence-only until independently
 * calibrated on held-out turns.
 */
class ExpectationStateOrgan(
    private val engine: ExpectationStateEngine,
    private val isKnownPerson: (String) -> Boolean,
    private val relationshipFeatures: (String) -> Map<String, String>,
    private val defaultPerson: String = WorldModelService.USER_NODE_NAME
) : UnifiedProcessAlgorithm.Organ {

    override val id: String = "prediction.expectation_state"
    override val priority: Double = 40.0

    override fun accepts(
        event: UnifiedProcessAlgorithm.ProcessEvent,
        context: UnifiedProcessAlgorithm.ProcessContext
    ): Boolean = event.type == UnifiedProcessAlgorithm.ProcessEvent.SITUATION_OBSERVED

    override fun suitability(
        event: UnifiedProcessAlgorithm.ProcessEvent,
        context: UnifiedProcessAlgorithm.ProcessContext
    ): Double = if (context.request.interlocutor == null) 1.0 else 2.0

    override suspend fun execute(
        event: UnifiedProcessAlgorithm.ProcessEvent,
        context: UnifiedProcessAlgorithm.ProcessContext
    ): UnifiedProcessAlgorithm.OrganResult {
        val person = context.request.interlocutor
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: defaultPerson
        if (!runCatching { isKnownPerson(person) }.getOrDefault(false)) {
            return UnifiedProcessAlgorithm.OrganResult(
                evidence = mapOf("expectation.status" to "skipped_unverified_person")
            )
        }

        val features = buildSituationFeatures(context, person)
        if (features.isEmpty()) {
            return UnifiedProcessAlgorithm.OrganResult(
                evidence = mapOf("expectation.status" to "skipped_no_observed_features")
            )
        }

        val personKey = stableExpectationPersonKey(person)
        return try {
            val prediction = engine.observeTurn(SituationState(personKey, features))
            val calibration = engine.calibration(personKey)
            val evidence = linkedMapOf(
                "expectation.status" to if (prediction == null) "warming_up" else "predicted",
                "expectation.feature_count" to features.size.toString(),
                "expectation.settled_samples" to calibration.settledSamples.toString(),
                "expectation.predictor_accuracy" to confidenceBand(calibration.predictorAccuracyEma),
                "expectation.baseline_accuracy" to confidenceBand(calibration.baselineAccuracyEma)
            )
            if (prediction != null) {
                evidence["expectation.evidence_count"] = prediction.evidenceCount.toString()
                evidence["expectation.confidence"] = confidenceBand(prediction.confidence)
                evidence["expectation.baseline_confidence"] = confidenceBand(prediction.baselineConfidence)
                evidence["expectation.lookup_cost"] = latencyBand(prediction.lookupCostNanos)
                // Diagnostic only. This flag never selects an action or reflex.
                evidence["expectation.reflex_candidate"] = prediction.reflexEligible.toString()
            }
            UnifiedProcessAlgorithm.OrganResult(evidence = evidence)
        } catch (failure: Exception) {
            // Prediction is optional. A broken local store must not break a turn.
            UnifiedProcessAlgorithm.OrganResult(
                evidence = mapOf(
                    "expectation.status" to "unavailable",
                    "expectation.failure_class" to failure.javaClass.simpleName.take(80)
                )
            )
        }
    }

    /** Use the same pseudonymous key for explicit forget/reset operations. */
    fun clearPerson(person: String) {
        if (person.isNotBlank()) engine.clearPerson(stableExpectationPersonKey(person))
    }

    private fun buildSituationFeatures(
        context: UnifiedProcessAlgorithm.ProcessContext,
        person: String
    ): Map<String, String> = buildMap {
        val relationship = runCatching { relationshipFeatures(person) }.getOrDefault(emptyMap())
        relationship["relationship_trust"]
            ?.takeIf { it in TRUST_TIERS }
            ?.let { put("relationship_trust", it) }
        relationship["relationship_stage"]
            ?.takeIf { it in RELATIONSHIP_STAGES }
            ?.let { put("relationship_stage", it) }

        val turn = context.request.sessionContext
        if (turn != null) {
            put("channel", when (turn.channel) {
                TurnContext.Channel.ANDROID_APP -> "android_app"
                TurnContext.Channel.TELEGRAM -> "telegram"
                else -> "other"
            })
            turn.localHour?.takeIf { it in 0..23 }?.let { hour ->
                put("local_time", when (hour) {
                    in 0..5 -> "night"
                    in 6..11 -> "morning"
                    in 12..17 -> "afternoon"
                    else -> "evening"
                })
            }
            turn.wasAway?.let { put("was_away", it.toString()) }
            turn.secondsSinceLastContact?.takeIf { it >= 0L }?.let { seconds ->
                put("contact_gap", when {
                    seconds < 60L -> "under_minute"
                    seconds < 600L -> "under_ten_minutes"
                    seconds < 3_600L -> "under_hour"
                    seconds < 86_400L -> "under_day"
                    else -> "day_or_more"
                })
            }
            turn.prosody?.paceFast?.let { put("speech_pace_fast", it.toString()) }
            turn.prosody?.loud?.let { put("speech_loud", it.toString()) }
        }

        put("local_model_wake_allowed", context.request.allowLocalModelWake.toString())
        context.resources?.let { resources ->
            val pressure = resources.shizukuMemoryPressureLevel
            put(
                "memory_pressure",
                when {
                    resources.isLowMemory || (pressure ?: 0) >= 2 || resources.recentOomKills > 0L -> "critical"
                    pressure == 1 || resources.availableMemoryMb < 256L -> "elevated"
                    resources.availableMemoryMb < 512L -> "constrained"
                    else -> "normal"
                }
            )
            put("ram_headroom", when {
                resources.availableMemoryMb < 256L -> "very_low"
                resources.availableMemoryMb < 512L -> "low"
                resources.availableMemoryMb < 1_024L -> "moderate"
                else -> "high"
            })
            if (resources.cpuLoadStatus != "unknown" && resources.cpuLoadPercent.isFinite()) {
                put("cpu_load", when {
                    resources.cpuLoadPercent < 40.0 -> "low"
                    resources.cpuLoadPercent < 80.0 -> "moderate"
                    else -> "high"
                })
            }
            if (resources.thermalStatus != "unknown") {
                put("thermal", when (resources.thermalLevel) {
                    0 -> "normal"
                    1 -> "throttled"
                    else -> "critical"
                })
            }
            put("battery_band", when {
                resources.batteryPercent < 15 -> "low"
                resources.batteryPercent < 50 -> "medium"
                else -> "high"
            })
        }
    }

    private fun confidenceBand(value: Double): String = when {
        !value.isFinite() -> "unknown"
        value >= 0.8 -> "high"
        value >= 0.5 -> "medium"
        else -> "low"
    }

    private fun latencyBand(nanos: Long): String = when {
        nanos < 1_000_000L -> "under_1ms"
        nanos < 5_000_000L -> "under_5ms"
        else -> "5ms_or_more"
    }

    companion object {
        private val TRUST_TIERS = setOf("STRANGER", "ACQUAINTANCE", "KNOWN", "TRUSTED")
        private val RELATIONSHIP_STAGES = setOf("NEW", "DEVELOPING", "ESTABLISHED", "STRAINED")

        /**
         * Stable pseudonymization keeps the real relationship key out of the
         * prediction file. This is pseudonymization, not cryptographic anonymity.
         */
        fun stableExpectationPersonKey(person: String): String {
            require(person.isNotBlank()) { "A stable person identifier is required." }
            val material = "friday.expectation-state.v1\u0000" + person.trim()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(material.toByteArray(Charsets.UTF_8))
            return digest.take(16).joinToString("") { byte -> "%02x".format(byte) }
        }
    }
}
