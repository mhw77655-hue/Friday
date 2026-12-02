package ai.friday.assistant.identity

import ai.friday.assistant.emotion.EmotionHypothesis
import org.junit.Assert.assertTrue
import org.junit.Test

class EgyptianArabicSocialCognitionTest {
    @Test
    fun `Egyptian Arabic beliefs desires and intentions preserve perspective`() {
        val result = HumanCognitiveEmotionalArchitecture().assess(
            "أنا شايف إن الموضوع صعب، وهي عايزة وقت أكتر. أنا هتكلم معاها بكرة.",
            EmotionHypothesis(
                valence = -0.5,
                arousal = 0.7,
                dominance = 0.2,
                tension = 0.7,
                confidence = 0.8,
                likelyState = "frustrated",
                alternatives = listOf("anxious"),
                evidence = listOf("test"),
                temporalTrend = "steady"
            )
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
    }
}
