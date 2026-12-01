package ai.friday.assistant.cognition.workspace

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileIdentityEvidenceWorkspaceTest {

    @Test
    fun `persona and relationship evidence survive restart while per-turn claims remain ephemeral`() {
        val file = File.createTempFile("friday-identity-evidence-", ".jsonl").apply { delete() }
        val first = FileIdentityEvidenceWorkspace(InMemoryWorkspace(), file)
        val persona = Claim(
            id = "persona-evidence-1",
            kind = ClaimKind.PERSONA_TRAIT,
            payload = "high",
            confidence = ContinuityLaw.EVIDENCE_CONFIDENCE,
            sourceOrgan = "identity.personaTuner",
            createdAt = 1_000L,
            target = "persona:directness"
        )
        val trust = Claim(
            id = "trust-evidence-1",
            kind = ClaimKind.TRUST_TIER,
            payload = "TRUSTED",
            confidence = ContinuityLaw.EVIDENCE_CONFIDENCE,
            sourceOrgan = "social.personRelationshipModel",
            createdAt = 1_001L,
            target = "relationship:Alice:trust"
        )
        first.publish(persona)
        first.publish(trust)
        first.publish(
            Claim(
                id = "turn-mental-state",
                kind = ClaimKind.MENTAL_STATE,
                payload = "calm",
                confidence = 0.8,
                sourceOrgan = "emotion.estimator",
                createdAt = 1_002L
            )
        )

        // ContinuityLaw promotes the same accepted evidence claim's confidence.
        first.publish(persona.copy(confidence = ContinuityLaw.ACCEPTED_CONFIDENCE))

        val restored = FileIdentityEvidenceWorkspace(InMemoryWorkspace(), file)
        assertEquals(1, restored.claims(ClaimKind.PERSONA_TRAIT).size)
        assertEquals(1, restored.claims(ClaimKind.TRUST_TIER).size)
        assertEquals(
            ContinuityLaw.ACCEPTED_CONFIDENCE,
            restored.claims(ClaimKind.PERSONA_TRAIT).single().confidence,
            0.0
        )
        assertEquals("high", restored.claims(ClaimKind.PERSONA_TRAIT).single().payload)
        assertTrue("per-turn state must not be persisted", restored.claims(ClaimKind.MENTAL_STATE).isEmpty())
        file.delete()
    }

    @Test
    fun `all valid retained evidence is restored in append order`() {
        val file = File.createTempFile("friday-evidence-order-", ".jsonl").apply { delete() }
        val first = FileIdentityEvidenceWorkspace(InMemoryWorkspace(), file)
        repeat(3) { index ->
            first.publish(
                Claim(
                    id = "trust-$index",
                    kind = ClaimKind.TRUST_TIER,
                    payload = "STRANGER",
                    confidence = 0.25,
                    sourceOrgan = "social.personRelationshipModel",
                    createdAt = 2_000L + index,
                    target = "relationship:Alice:trust"
                )
            )
        }

        val restored = FileIdentityEvidenceWorkspace(InMemoryWorkspace(), file)
        assertEquals(3, restored.claims(ClaimKind.TRUST_TIER).size)
        assertEquals(setOf("trust-0", "trust-1", "trust-2"),
            restored.claims(ClaimKind.TRUST_TIER).map { it.id }.toSet())
        file.delete()
    }
}
