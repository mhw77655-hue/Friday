package ai.friday.assistant.research.universal

import ai.friday.assistant.research.ResearchDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ResearchCandidateIdentityTest {

    @Test
    fun `identical content with a different creation time keeps the same id`() {
        val original = ResearchCandidateIdentity.version(candidate())
        val replay = ResearchCandidateIdentity.version(candidate().copy(createdMs = 999L))

        assertEquals(original.id, replay.id)
    }

    @Test
    fun `length prefixing prevents newline and delimiter collisions`() {
        val first = ResearchCandidateIdentity.version(
            candidate().copy(name = "alpha\nbeta", description = "gamma")
        )
        val second = ResearchCandidateIdentity.version(
            candidate().copy(name = "alpha", description = "beta\ngamma")
        )
        val third = ResearchCandidateIdentity.version(
            candidate().copy(inputs = listOf("a|b", "c"))
        )
        val fourth = ResearchCandidateIdentity.version(
            candidate().copy(inputs = listOf("a", "b|c"))
        )

        assertNotEquals(first.id, second.id)
        assertNotEquals(third.id, fourth.id)
    }

    @Test
    fun `changed implementation creates a new immutable candidate version`() {
        val original = ResearchCandidateIdentity.version(candidate())
        val changed = ResearchCandidateIdentity.version(
            candidate().copy(implementationSketch = "use a different failover strategy")
        )

        assertNotEquals(original.id, changed.id)
    }

    @Test
    fun `changed evidence status creates a new immutable candidate version`() {
        val original = ResearchCandidateIdentity.version(candidate())
        val changed = ResearchCandidateIdentity.version(
            candidate().copy(
                evidence = candidate().evidence.copy(
                    status = EvidenceStatus.VERIFIED,
                    confidence = 0.96
                )
            )
        )

        assertNotEquals(original.id, changed.id)
    }

    private fun candidate() = MechanismCandidate(
        id = "local_dns_cdn_routing",
        name = "DNS and CDN routing",
        description = "route names to healthy servers",
        structure = "hierarchical cache",
        inputs = listOf("hostname"),
        outputs = listOf("healthy endpoint"),
        constraints = listOf("respect TTL"),
        confidence = 0.85,
        source = CandidateSource.LOCAL_CATALOG,
        targetDomain = ResearchDomain.NETWORKING,
        principle = "resolve to the cheapest healthy replica",
        implementationSketch = "cache the endpoint and fail over on health change",
        evidence = ResearchEvidence(
            id = "mech_cdn_routing",
            status = EvidenceStatus.SOURCE_FACT,
            supportingFacts = listOf(
                SourceFact("fact_cdn", "networking", "CDNs select healthy endpoints", "test fixture")
            ),
            confidence = 0.85,
            caveats = listOf("TTL must be respected")
        ),
        createdMs = 123L
    )
}
