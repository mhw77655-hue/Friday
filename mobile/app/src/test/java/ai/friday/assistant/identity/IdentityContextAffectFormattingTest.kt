package ai.friday.assistant.identity

import ai.friday.assistant.emotion.EmotionHypothesis
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityContextAffectFormattingTest {
    @Test
    fun `prompt preserves affect dimensions confidence evidence and uncertainty policy`() {
        val mental = MentalStateHypothesis.fromEmotion(
            EmotionHypothesis(
                valence = -0.7,
                arousal = 0.8,
                dominance = 0.2,
                tension = 0.9,
                confidence = 0.35,
                likelyState = "frustrated",
                alternatives = listOf("anxious"),
                evidence = listOf("matched frustration cue", "repeated failure reference"),
                temporalTrend = "escalating"
            )
        )
        val prompt = IdentityContext.formatMentalStateHypothesis(mental)
        assertTrue(prompt.contains("confidence=0.35"))
        assertTrue(prompt.contains("valence=-0.70"))
        assertTrue(prompt.contains("tension=0.90"))
        assertTrue(prompt.contains("alternative affect interpretations: anxious"))
        assertTrue(prompt.contains("matched frustration cue"))
        assertTrue(prompt.contains("fallible hypothesis, not a fact"))
    }
    @Test
    fun `live prompt format carries attributed social hypotheses and empathy strategy`() {
        val assessment = HumanCognitiveEmotionalArchitecture().assess(
            "I think they misunderstood me. What should I do?",
            EmotionHypothesis(
                valence = -0.5,
                arousal = 0.7,
                dominance = 0.2,
                tension = 0.8,
                confidence = 0.75,
                likelyState = "frustrated",
                alternatives = listOf("anxious"),
                evidence = listOf("matched frustration cue"),
                temporalTrend = "steady"
            )
        )
        val prompt = IdentityContext.formatHumanCognitiveAssessment(assessment)
        assertTrue(prompt.contains("response_mode=advise"))
        assertTrue(prompt.contains("possible belief of speaker"))
        assertTrue(prompt.contains("fallible social hypothesis"))
        assertTrue(prompt.contains("do not diagnose"))
    }

}
