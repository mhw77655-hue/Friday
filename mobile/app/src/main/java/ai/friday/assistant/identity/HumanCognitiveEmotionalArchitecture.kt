package ai.friday.assistant.identity

import ai.friday.assistant.emotion.EmotionHypothesis

/**
 * Human-cognitive/emotional assessment used by Friday's LIVE turn path.
 *
 * It builds on the existing FusionLayerTier1 emotion reading rather than
 * running a competing emotion detector. It adds attributed mental-state
 * hypotheses and a response strategy; all inferences remain uncertain and
 * ephemeral. Nothing here is a diagnosis or proof of another person's mind.
 */
class HumanCognitiveEmotionalArchitecture {
    fun assess(text: String, emotion: EmotionHypothesis): HumanCognitiveAssessment {
        val lower = text.trim().lowercase()
        val hypotheses = buildList {
            addAll(extract(BELIEF_CUES, lower, MentalStateKind.BELIEF))
            addAll(extract(DESIRE_CUES, lower, MentalStateKind.DESIRE))
            addAll(extract(INTENTION_CUES, lower, MentalStateKind.INTENTION))
        }.distinctBy { "${it.subject}:${it.kind}:${it.proposition}" }

        val confidence = when (hypotheses.size) {
            0 -> 0.10
            1 -> 0.48
            2 -> 0.62
            else -> 0.72
        }
        val distress = emotion.likelyState in setOf("frustrated", "anxious", "urgent") &&
            emotion.confidence >= 0.30
        val strategy = when {
            LISTEN_REQUEST.containsMatchIn(lower) -> EmpathyStrategy.LISTEN
            EXPLICIT_ADVICE.containsMatchIn(lower) -> EmpathyStrategy.ADVISE
            distress || emotion.tension >= 0.55 -> EmpathyStrategy.SUPPORT
            UNCERTAINTY_CUES.containsMatchIn(lower) -> EmpathyStrategy.CLARIFY
            emotion.likelyState == "pleasant" && emotion.confidence >= 0.40 -> EmpathyStrategy.CELEBRATE
            else -> EmpathyStrategy.ACKNOWLEDGE
        }

        return HumanCognitiveAssessment(
            appraisal = AffectiveAppraisal(
                valence = emotion.valence.coerceIn(-1.0, 1.0),
                arousal = emotion.arousal.coerceIn(0.0, 1.0),
                perceivedAgency = emotion.dominance.coerceIn(0.0, 1.0),
                tension = emotion.tension.coerceIn(0.0, 1.0),
                confidence = emotion.confidence.coerceIn(0.0, 1.0),
                likelyEmotion = emotion.likelyState,
                alternativeEmotions = emotion.alternatives
            ),
            mentalState = SocialMentalStateEstimate(
                hypotheses = hypotheses,
                confidence = confidence,
                uncertainty = 1.0 - confidence
            ),
            empathyStrategy = strategy
        )
    }

    private fun extract(
        patterns: List<Regex>,
        text: String,
        kind: MentalStateKind
    ): List<PerspectiveHypothesis> = patterns.flatMap { pattern ->
        pattern.findAll(text).mapNotNull { match ->
            val pronoun = match.groupValues.getOrNull(1)?.lowercase().orEmpty()
            val proposition = match.groupValues.getOrNull(2)?.trim().orEmpty()
            if (proposition.isBlank()) null else PerspectiveHypothesis(
                subject = if (pronoun in setOf("i", "we", "أنا", "انا", "احنا", "إحنا")) PerspectiveSubject.SPEAKER else PerspectiveSubject.OTHER_PERSON,
                kind = kind,
                proposition = proposition.take(160),
                evidence = match.value.take(180),
                confidence = if (pronoun in setOf("i", "we", "أنا", "انا", "احنا", "إحنا")) 0.62 else 0.48
            )
        }
    }

    companion object {
        private val LISTEN_REQUEST = Regex("(\\b(just listen|don't give advice|do not give advice|i need someone to listen)\\b|اسمعني|اسمعيني|بس اسمعني|بس اسمعيني|مش عايز(?:ة)? نصايح|مش عايز(?:ة)? نصيحة)")
        private val EXPLICIT_ADVICE = Regex("(\\b(what should i do|what do you recommend|how should i|give me advice|help me decide)\\b|أعمل إيه|اعمل ايه|تنصحني بإيه|تنصحني بايه|أتصرف إزاي|اتصرف ازاي|محتاج نصيحة|محتاجة نصيحة)")
        private val UNCERTAINTY_CUES = Regex("(\\b(not sure|i don't know|i am confused|i'm confused|maybe|uncertain)\\b|مش عارف|مش عارفة|مش متأكد|مش متأكدة|محتار|محتارة|مش فاهم|مش فاهمة|يمكن|مش واضح)")
        private val BELIEF_CUES = listOf(
            Regex("\\b(i|we|he|she|they)\\s+(?:think|believe|suspect|assume|know|feel like)\\s+([^.!?;]{1,160})"),
            Regex("\\b(he|she|they)\\s+(?:thought|believed|suspected|assumed|knew)\\s+([^.!?;]{1,160})"),
            Regex("(أنا|انا|احنا|إحنا|هو|هي|هما|هم)\\s+(?:فاكر(?:ة|ين)?|شايف(?:ة|ين)?|حاسس(?:ة|ين)?|معتقد(?:ة|ين)?|عارف(?:ة|ين)?)\\s+(?:إن|ان)\\s+([^،.!?؛]{1,160})")
        )
        private val DESIRE_CUES = listOf(
            Regex("\\b(i|we|he|she|they)\\s+(?:want|need|wish|hope|prefer)\\s+([^.!?;]{1,160})"),
            Regex("(أنا|انا|احنا|إحنا|هو|هي|هما|هم)\\s+(?:عايز(?:ة|ين)?|عاوز(?:ة|ين)?|محتاج(?:ة|ين)?|حابب(?:ة|ين)?)\\s+([^،.!?؛]{1,160})")
        )
        private val INTENTION_CUES = listOf(
            Regex("\\b(i|we|he|she|they)\\s+(?:will|plan to|intend to|decided to|am going to|are going to)\\s+([^.!?;]{1,160})"),
            Regex("(أنا|انا|احنا|إحنا|هو|هي|هما|هم)\\s+(?:ه(?:عمل|روح|بدأ|كلم|تكلم|حاول|سافر)|هن(?:عمل|روح|بدأ|كلم|تكلم)|ناوي(?:ة|ين)?|مخطط(?:ة|ين)?|قررت(?:وا)?)\\s+([^،.!?؛]{1,160})")
        )
    }
}

data class HumanCognitiveAssessment(
    val appraisal: AffectiveAppraisal,
    val mentalState: SocialMentalStateEstimate,
    val empathyStrategy: EmpathyStrategy
) {
    fun isMeaningful(): Boolean =
        appraisal.confidence >= 0.25 || mentalState.hypotheses.isNotEmpty() ||
            empathyStrategy != EmpathyStrategy.ACKNOWLEDGE
}

data class AffectiveAppraisal(
    val valence: Double,
    val arousal: Double,
    val perceivedAgency: Double,
    val tension: Double,
    val confidence: Double,
    val likelyEmotion: String,
    val alternativeEmotions: List<String>
)

data class SocialMentalStateEstimate(
    val hypotheses: List<PerspectiveHypothesis>,
    val confidence: Double,
    val uncertainty: Double
)

data class PerspectiveHypothesis(
    val subject: PerspectiveSubject,
    val kind: MentalStateKind,
    val proposition: String,
    val evidence: String,
    val confidence: Double
)

enum class PerspectiveSubject { SPEAKER, OTHER_PERSON }
enum class MentalStateKind { BELIEF, DESIRE, INTENTION }
enum class EmpathyStrategy { LISTEN, SUPPORT, CLARIFY, ADVISE, CELEBRATE, ACKNOWLEDGE }
