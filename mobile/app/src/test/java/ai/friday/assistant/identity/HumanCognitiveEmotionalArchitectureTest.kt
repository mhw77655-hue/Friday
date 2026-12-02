package ai.friday.assistant.identity

import ai.friday.assistant.emotion.EmotionHypothesis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanCognitiveEmotionalArchitectureTest {
    private val architecture = HumanCognitiveEmotionalArchitecture()

    private fun emotion(
        state: String = "frustrated",
        confidence: Double = 0.8,
        tension: Double = 0.7
    ) = EmotionHypothesis(
        valence = -0.5, arousal = 0.7, dominance = 0.2, tension = tension,
        confidence = confidence, likelyState = state,
        alternatives = listOf("anxious"), evidence = listOf("explicit test cue"),
        temporalTrend = "steady"
    )

    @Test
    fun `beliefs desires and intentions are attributed to their grammatical perspective`() {
        val result = architecture.assess(
            "I think the deadline is close, and they want more time. I plan to ask.",
            emotion()
        )
        assertTrue(result.mentalState.hypotheses.any {
            it.kind == MentalStateKind.BELIEF && it.subject == PerspectiveSubject.SPEAKER
        })
        assertTrue(result.mentalState.hypotheses.any {
            it.kind == MentalStateKind.DESIRE && it.subject == PerspectiveSubject.OTHER_PERSON
        })
        assertTrue(result.mentalState.hypotheses.any {
            it.kind == MentalStateKind.INTENTION && it.subject == PerspectiveSubject.SPEAKER
        })
        assertTrue(result.mentalState.uncertainty > 0.0)
    }

    @Test
    fun `explicit listening preference overrides inferred distress`() {
        val result = architecture.assess("I'm upset. Please just listen.", emotion())
        assertEquals(EmpathyStrategy.LISTEN, result.empathyStrategy)
    }

    @Test
    fun `explicit advice request selects advice rather than generic comfort`() {
        val result = architecture.assess("I'm stressed. What should I do?", emotion())
        assertEquals(EmpathyStrategy.ADVISE, result.empathyStrategy)
    }

    @Test
    fun `uncertain text produces a clarification strategy when no stronger need is present`() {
        val result = architecture.assess(
            "I'm not sure what happened.",
            emotion(state = "neutral", confidence = 0.1, tension = 0.1)
        )
        assertEquals(EmpathyStrategy.CLARIFY, result.empathyStrategy)
    }

    @Test
    fun `affective appraisal preserves calibrated emotion dimensions`() {
        val result = architecture.assess("This is frustrating.", emotion())
        assertEquals(-0.5, result.appraisal.valence, 0.0001)
        assertEquals(0.7, result.appraisal.arousal, 0.0001)
        assertEquals(0.2, result.appraisal.perceivedAgency, 0.0001)
        assertEquals(0.8, result.appraisal.confidence, 0.0001)
        assertEquals("anxious", result.appraisal.alternativeEmotions.first())
    }
}
