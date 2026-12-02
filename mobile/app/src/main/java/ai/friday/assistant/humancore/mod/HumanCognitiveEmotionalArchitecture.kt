package ai.friday.assistant.humancore.mod

import ai.friday.assistant.humancore.protocol.AffectRead

/**
 * Integrated human-cognitive/emotional assessment for one exchange.
 *
 * This augments (does not replace) EmotionalIntelligence, MoodSystem,
 * EmotionalRegulation, SocialIntelligence, Personality and RelationshipModeling.
 * It keeps estimates about the user separate from Friday's own bounded mood.
 * Every inferred mental state is a hypothesis with evidence and confidence,
 * never a claim to read another person's mind.
 */
class HumanCognitiveEmotionalArchitecture {

    fun assess(message: String, affect: AffectRead): HumanCognitiveAssessment {
        val text = message.trim()
        val lower = text.lowercase()
        val beliefs = extract(BELIEF_CUES, lower)
        val desires = extract(DESIRE_CUES, lower)
        val intentions = extract(INTENTION_CUES, lower)
        val allHypotheses = beliefs + desires + intentions
        val subject = when {
            allHypotheses.isNotEmpty() && allHypotheses.all { it.subject == MentalSubject.SPEAKER } -> MentalSubject.SPEAKER
            allHypotheses.isNotEmpty() && allHypotheses.all { it.subject == MentalSubject.OTHER_PERSON } -> MentalSubject.OTHER_PERSON
            FIRST_PERSON.containsMatchIn(lower) -> MentalSubject.SPEAKER
            THIRD_PERSON.containsMatchIn(lower) -> MentalSubject.OTHER_PERSON
            else -> MentalSubject.UNSPECIFIED
        }
        val evidenceCount = allHypotheses.size
        val mentalConfidence = when {
            evidenceCount == 0 -> 0.10
            evidenceCount == 1 -> 0.48
            evidenceCount == 2 -> 0.62
            else -> 0.72
        }
        val mentalState = MentalStateEstimate(
            subject = subject,
            beliefs = beliefs,
            desires = desires,
            intentions = intentions,
            confidence = mentalConfidence,
            uncertainty = 1.0 - mentalConfidence
        )

        val controlLoss = CONTROL_LOSS.containsMatchIn(lower)
        val agency = AGENCY_CUES.containsMatchIn(lower)
        val dominance = when {
            controlLoss && !agency -> 0.20
            agency && !controlLoss -> 0.80
            else -> 0.50
        }
        val appraisal = AffectiveAppraisal(
            valence = affect.valence.coerceIn(-1.0, 1.0),
            arousal = affect.arousal.coerceIn(-1.0, 1.0),
            dominance = dominance,
            confidence = affect.confidence.coerceIn(0.0, 1.0),
            dominanceConfidence = if (controlLoss || agency) 0.65 else 0.10,
            emotionHypotheses = affect.signals.entries
                .filter { it.value >= 0.30 }
                .sortedByDescending { it.value }
                .take(3)
                .map { EmotionHypothesis(it.key, it.value.coerceIn(0.0, 1.0)) }
        )

        val distress = listOf("stress", "frustration", "sadness", "anger")
            .maxOfOrNull { affect.signals[it] ?: 0.0 } ?: 0.0
        val positive = maxOf(affect.signals["excitement"] ?: 0.0, affect.signals["gratitude"] ?: 0.0)
        val strategy = when {
            EXPLICIT_ADVICE.containsMatchIn(lower) -> EmpathyStrategy.ADVISE
            LISTEN_REQUEST.containsMatchIn(lower) -> EmpathyStrategy.LISTEN
            distress >= 0.35 -> EmpathyStrategy.SUPPORT
            positive >= 0.45 && affect.valence > 0.15 -> EmpathyStrategy.CELEBRATE
            UNCERTAINTY_CUES.containsMatchIn(lower) -> EmpathyStrategy.CLARIFY
            else -> EmpathyStrategy.ACKNOWLEDGE
        }

        return HumanCognitiveAssessment(
            affectiveAppraisal = appraisal,
            mentalState = mentalState,
            empathyStrategy = strategy,
            sourceTextLength = text.length
        )
    }

    private fun extract(patterns: List<Regex>, text: String): List<MentalStateHypothesis> =
        patterns.flatMap { pattern ->
            pattern.findAll(text).mapNotNull { match ->
                val pronoun = match.groupValues.getOrNull(1)?.lowercase().orEmpty()
                val proposition = match.groupValues.getOrNull(2)?.trim().orEmpty()
                if (proposition.isBlank()) null else MentalStateHypothesis(
                    subject = if (pronoun in setOf("i", "we")) MentalSubject.SPEAKER else MentalSubject.OTHER_PERSON,
                    proposition = proposition.take(160),
                    evidence = match.value.take(180),
                    confidence = when {
                        proposition.length < 3 -> 0.25
                        pronoun == "i" -> 0.62
                        else -> 0.48
                    }
                )
            }
        }.distinctBy { "${it.subject}:${it.proposition}" }

    companion object {
        private val FIRST_PERSON = Regex("\\b(i|me|my|we|our)\\b")
        private val THIRD_PERSON = Regex("\\b(he|she|they|him|her|them)\\b")
        private val CONTROL_LOSS = Regex("\\b(can't|cannot|helpless|powerless|no control|stuck|trapped)\\b")
        private val AGENCY_CUES = Regex("\\b(i can|i will|i decided|i managed|i choose|i'm choosing)\\b")
        private val EXPLICIT_ADVICE = Regex("\\b(what should i do|what do you recommend|how should i|give me advice|help me decide)\\b")
        private val LISTEN_REQUEST = Regex("\\b(just listen|don't give advice|do not give advice|i need someone to listen)\\b")
        private val UNCERTAINTY_CUES = Regex("\\b(not sure|i don't know|i am confused|i'm confused|maybe|uncertain)\\b")
        private val BELIEF_CUES = listOf(
            Regex("\\b(i|we|he|she|they)\\s+(?:think|believe|suspect|assume|know|feel like)\\s+([^.!?;]{1,160})"),
            Regex("\\b(he|she|they)\\s+(?:thought|believed|suspected|assumed|knew)\\s+([^.!?;]{1,160})")
        )
        private val DESIRE_CUES = listOf(
            Regex("\\b(i|we|he|she|they)\\s+(?:want|need|wish|hope|prefer)\\s+([^.!?;]{1,160})")
        )
        private val INTENTION_CUES = listOf(
            Regex("\\b(i|we|he|she|they)\\s+(?:will|plan to|intend to|decided to|am going to|are going to)\\s+([^.!?;]{1,160})")
        )
    }
}

data class HumanCognitiveAssessment(
    val affectiveAppraisal: AffectiveAppraisal,
    val mentalState: MentalStateEstimate,
    val empathyStrategy: EmpathyStrategy,
    val sourceTextLength: Int
) {
    companion object {
        val UNKNOWN = HumanCognitiveAssessment(
            AffectiveAppraisal(0.0, 0.0, 0.5, 0.0, 0.0, emptyList()),
            MentalStateEstimate(MentalSubject.UNSPECIFIED, emptyList(), emptyList(), emptyList(), 0.0, 1.0),
            EmpathyStrategy.ACKNOWLEDGE,
            0
        )
    }
}

data class AffectiveAppraisal(
    val valence: Double,
    val arousal: Double,
    /** Approximate perceived agency/control, not a clinical or objective measure. */
    val dominance: Double,
    val confidence: Double,
    val dominanceConfidence: Double,
    val emotionHypotheses: List<EmotionHypothesis>
)

data class EmotionHypothesis(val label: String, val confidence: Double)

data class MentalStateEstimate(
    val subject: MentalSubject,
    val beliefs: List<MentalStateHypothesis>,
    val desires: List<MentalStateHypothesis>,
    val intentions: List<MentalStateHypothesis>,
    val confidence: Double,
    val uncertainty: Double
)

enum class MentalSubject { SPEAKER, OTHER_PERSON, UNSPECIFIED }

data class MentalStateHypothesis(
    val subject: MentalSubject,
    val proposition: String,
    val evidence: String,
    val confidence: Double
)

enum class EmpathyStrategy { LISTEN, SUPPORT, CLARIFY, ADVISE, CELEBRATE, ACKNOWLEDGE }
