package ai.friday.assistant.humancore.mod

import ai.friday.assistant.humancore.protocol.AffectRead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanCognitiveEmotionalArchitectureTest {
    private val architecture = HumanCognitiveEmotionalArchitecture()

    private fun affect(
        valence: Double = -0.5,
        arousal: Double = 0.4,
        confidence: Double = 0.8,
        signals: Map<String, Double> = mapOf("stress" to 0.8)
    ) = AffectRead(valence, arousal, confidence, signals, null, false, 1L)

    @Test
    fun `mental state remains a hypothesis rather than a fact`() {
        val result = architecture.assess("I think they misunderstood me and I want to explain.", affect())
        assertEquals(MentalSubject.SPEAKER, result.mentalState.subject)
        assertTrue(result.mentalState.beliefs.isNotEmpty())
        assertTrue(result.mentalState.desires.isNotEmpty())
        assertTrue(result.mentalState.uncertainty > 0.0)
        assertTrue(result.mentalState.beliefs.first().confidence < 1.0)
    }

    @Test
    fun `explicit advice request selects advice instead of generic comfort`() {
        val result = architecture.assess("I'm stressed. What should I do?", affect())
        assertEquals(EmpathyStrategy.ADVISE, result.empathyStrategy)
    }

    @Test
    fun `listening request is respected even when distress is detected`() {
        val result = architecture.assess("I'm upset. Please just listen.", affect())
        assertEquals(EmpathyStrategy.LISTEN, result.empathyStrategy)
    }

    @Test
    fun `perceived loss of control changes dominance appraisal with low confidence`() {
        val result = architecture.assess("I feel helpless and trapped.", affect())
        assertEquals(0.20, result.affectiveAppraisal.dominance, 0.0001)
        assertTrue(result.affectiveAppraisal.dominanceConfidence < result.affectiveAppraisal.confidence)
    }

    @Test
    fun `unknown affect remains explicitly low confidence`() {
        val unknown = AffectRead.NEUTRAL
        val result = architecture.assess("Hello.", unknown)
        assertEquals(0.0, result.affectiveAppraisal.confidence, 0.0001)
        assertEquals(EmpathyStrategy.ACKNOWLEDGE, result.empathyStrategy)
    }
}
