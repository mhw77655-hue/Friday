package ai.friday.assistant.research.universal

import ai.friday.assistant.research.ResearchDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * Universal research (§7): evidence discipline, cross-domain catalog,
 * mechanism extraction, mapping to FRIDAY candidates. Plain JVM (JUnit 4).
 */
class UniversalResearchTest {

    private fun storedCandidate(domain: ResearchDomain = ResearchDomain.OTHER) = MechanismCandidate(
        id = "learned_quartz_lattice_dispatch",
        name = "quartz lattice dispatch",
        description = "Previously investigated dispatch mechanism for a lattice of local workers.",
        structure = "quartz lattice task scheduler",
        inputs = listOf("quartz task"),
        outputs = listOf("lattice dispatch result"),
        constraints = listOf("local and deterministic"),
        confidence = 0.72,
        source = CandidateSource.LOCAL_CATALOG,
        targetDomain = domain,
        principle = "reuse a verified local dispatch mechanism",
        implementationSketch = "route a task through the quartz lattice scheduler",
        evidence = ResearchEvidence(
            id = "ev_quartz_lattice_dispatch",
            status = EvidenceStatus.HYPOTHESIS,
            supportingFacts = listOf(
                SourceFact("fact_quartz_lattice_dispatch", domain.name, "stored candidate is unverified", "test fixture", observed = false)
            ),
            confidence = 0.72,
            caveats = listOf("must pass held-out evaluation")
        ),
        createdMs = 123L
    )

    @Test
    fun `catalog search finds mechanisms across domains`() {
        val engine = UniversalResearchEngine()
        val result = engine.research("how should FRIDAY route requests to the cheapest healthy provider?", maxResults = 4)
        assertTrue("found routing mechanisms", result.candidates.isNotEmpty())
        assertTrue(result.candidates.any { it.targetSubsystem == "routing" })
    }

    @Test
    fun `research on memory recall surfaces cross-domain mechanisms`() {
        val engine = UniversalResearchEngine()
        val result = engine.research("improve memory retrieval efficiency", maxResults = 6)
        val subsystems = result.candidates.map { it.targetSubsystem }.toSet()
        assertTrue("memory subsystem surfaced", "memory" in subsystems)
    }

    @Test
    fun `analogies are hypotheses not proof until verified`() {
        val engine = UniversalResearchEngine()
        val result = engine.research("retention of important facts over time", requireVerified = false, maxResults = 6)
        // No candidate may claim to be verified proof at this stage.
        assertTrue(result.candidates.none { it.evidence.isProof })
        // But some are at least SOURCE_FACT-derived (high confidence, still not proof).
        assertTrue(result.candidates.any { it.evidence.confidence > 0.5 })
    }

    @Test
    fun `problem statements are never fabricated into observed source facts`() {
        val engine = UniversalResearchEngine()
        val result = engine.research(
            problemStatement = "qzxvplmno",
            targetDomains = setOf(ResearchDomain.NETWORKING)
        )

        assertTrue("an unmatched problem statement is not research evidence", result.candidates.isEmpty())
        assertEquals(0, result.mechanismsSurveyed)
    }

    @Test
    fun `research recalls mechanisms persisted by an earlier investigation`() {
        val store = InMemoryMechanismsStore()
        val learned = storedCandidate()
        store.write(learned)

        val result = UniversalResearchEngine(store = store).research("quartz lattice dispatch")

        assertTrue(result.candidates.any { it.id == learned.id })
    }

    @Test
    fun `research tokenizer retains normalized Arabic lexical terms`() {
        val tokens = UniversalResearchEngine().researchTokens("توجيه شبكة ذكي")
        assertEquals(setOf("توجيه", "شبكه", "ذكي"), tokens)
    }

    @Test
    fun `catalog search does not treat unsupported scripts or blank queries as wildcards`() {
        assertTrue(UniversalCatalog.search("توجيه شبكة ذكي").isEmpty())
        assertTrue(UniversalCatalog.search("   ").isEmpty())
    }

    @Test
    fun `research recalls remembered mechanisms from Arabic requests`() {
        val store = InMemoryMechanismsStore()
        val learned = storedCandidate().copy(
            name = "توجيه شبكة ذكي",
            description = "آلية توجيه الطلبات عبر شبكة محلية",
            structure = "شبكة توجيه",
            inputs = listOf("طلب خدمة"),
            outputs = listOf("مسار مناسب"),
            principle = "اختيار المسار الأنسب",
            implementationSketch = "توجيه الطلب إلى أفضل عقدة متاحة"
        )
        store.write(learned)

        val result = UniversalResearchEngine(store = store).research("توجيه شبكة ذكي")

        assertTrue(
            "query=${UniversalResearchEngine().researchTokens("توجيه شبكة ذكي")} " +
                "stored=${store.readAll().map { it.id }} " +
                "results=${result.candidates.map { it.id }}",
            result.candidates.any { it.id == learned.id }
        )
    }

    @Test
    fun `generic project wording does not recall unrelated stored mechanisms`() {
        val store = InMemoryMechanismsStore()
        val learned = storedCandidate()
        store.write(learned)

        val result = UniversalResearchEngine(store = store).research("Friday capability gap")

        assertTrue(result.candidates.none { it.id == learned.id })
    }

    @Test
    fun `verified-only research does not promote remembered hypotheses`() {
        val store = InMemoryMechanismsStore()
        val learned = storedCandidate()
        store.write(learned)

        val result = UniversalResearchEngine(store = store).research(
            problemStatement = "quartz lattice dispatch",
            requireVerified = true
        )

        assertTrue(result.candidates.none { it.id == learned.id })
    }

    @Test
    fun `repeating persisted research does not duplicate or overwrite prior candidates`() = runBlocking {
        val store = InMemoryMechanismsStore()
        val engine = UniversalResearchEngine(store = store)
        val gap = "route requests to the cheapest healthy provider"

        val first = engine.researchPersist(gap)
        val countAfterFirst = store.count()
        val second = engine.researchPersist(gap)

        assertTrue(first.storedCount > 0)
        assertEquals(countAfterFirst, store.count())
        assertEquals(first.storedCount, second.storedCount)
    }

    @Test
    fun `stronger catalog provenance is not shadowed by a weaker remembered candidate`() {
        val store = InMemoryMechanismsStore()
        store.write(
            MechanismCandidate(
                id = "weaker_mech_cdn_routing",
                name = "DNS CDN routing",
                description = "routes an internet name to the nearest healthy server",
                structure = "DNS CDN routing cache",
                inputs = listOf("internet name"),
                outputs = listOf("nearest healthy server"),
                constraints = listOf("health-aware"),
                confidence = 0.72,
                source = CandidateSource.CLOUD_REASONING,
                targetDomain = ResearchDomain.NETWORKING,
                principle = "resolve to a healthy replica",
                implementationSketch = "cache the selected healthy server",
                evidence = ResearchEvidence(
                    id = "mech_cdn_routing",
                    status = EvidenceStatus.HYPOTHESIS,
                    supportingFacts = emptyList(),
                    confidence = 0.72,
                    caveats = listOf("unverified remembered hypothesis")
                ),
                createdMs = 1L
            )
        )

        val result = UniversalResearchEngine(store = store).research(
            problemStatement = "How the internet routes a name to the nearest healthy server",
            targetDomains = setOf(ResearchDomain.NETWORKING)
        )
        val selected = result.candidates.single { it.mechanismId == "mech_cdn_routing" }

        assertEquals(EvidenceStatus.SOURCE_FACT, selected.evidence.status)
        assertEquals(0.85, selected.evidence.confidence, 0.0)
    }

    @Test
    fun `remembered mechanisms respect requested research domains`() {
        val store = InMemoryMechanismsStore()
        val learned = storedCandidate(domain = ResearchDomain.DATABASES)
        store.write(learned)

        val mismatch = UniversalResearchEngine(store = store).research(
            problemStatement = "quartz lattice dispatch",
            targetDomains = setOf(ResearchDomain.NETWORKING)
        )
        val match = UniversalResearchEngine(store = store).research(
            problemStatement = "quartz lattice dispatch",
            targetDomains = setOf(ResearchDomain.DATABASES)
        )

        assertTrue(mismatch.candidates.none { it.id == learned.id })
        assertTrue(match.candidates.any { it.id == learned.id })
    }

    @Test
    fun `requireVerified filters unproven analogies out`() {
        val engine = UniversalResearchEngine()
        val all = engine.research("retention of important facts over time", requireVerified = false)
        val verified = engine.research("retention of important facts over time", requireVerified = true)
        assertTrue(all.candidates.isNotEmpty())
        assertTrue(verified.candidates.isEmpty()) // nothing is VERIFIED yet
        assertTrue(verified.verifiedOnly)
    }

    @Test
    fun `mechanism extractor abstracts a source fact into a transferable principle`() {
        val source = SourceFact(
            id = "fact_test",
            domain = "insects",
            claim = "ants reinforce trails with pheromone that evaporates",
            reference = "textbook"
        )
        val mechanism = MechanismExtractor.extract(source, ResearchDomain.INSECTS)
        assertEquals("stigmergic trail", mechanism.name)
        assertTrue(mechanism.abstraction.contains("decay"))
        assertEquals(EvidenceStatus.ABSTRACTION, mechanism.evidence.status)
        assertFalse(mechanism.evidence.isProof)
    }

    @Test
    fun `cross-domain mapper targets the right friday subsystem`() {
        val source = SourceFact("fact_cdn", "networking", "CDNs route to the nearest healthy replica", "ops")
        val mechanism = MechanismExtractor.extract(source, ResearchDomain.NETWORKING)
        val mapped = CrossDomainMapper.map(mechanism)
        assertEquals("routing", mapped.targetSubsystem)
        assertTrue(mapped.implementationSketch.isNotBlank())
    }

    @Test
    fun `principles list is exposed for diagnostics`() {
        val engine = UniversalResearchEngine()
        val principles = engine.principles("store and recall experiences efficiently")
        assertTrue("principles surfaced: $principles", principles.isNotEmpty())
    }
    @Test
    fun `REA proposals are durably assimilated as unverified hypotheses and replay idempotently`() {
        val store = InMemoryMechanismsStore()
        val evidenceId = "ev_" + "a".repeat(64)
        val packet = JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", "rea_packet_" + "b".repeat(32))
            .put("target", JSONObject().put("kind", "website").put("locator", "https://example.org/"))
            .put("source", JSONObject().put("tool", "inspect_web_page"))
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false))
            .put("assimilation", JSONObject().put("execution_allowed", false))
            .put("adaptation_plan", JSONObject()
                .put("owner_review_required", true)
                .put("execution_allowed", false)
                .put("proposal_ids", JSONArray().put("cap_example")))
            .put("evidence_records", JSONArray().put(JSONObject()
                .put("evidence_id", evidenceId)
                .put("operation", "inspect_web_page")
                .put("confidence", "observed")
                .put("subject", JSONObject().put("name", "Example"))))
            .put("capability_candidates", JSONArray().put(JSONObject()
                .put("candidate_id", "cap_example")
                .put("title", "Example capability")
                .put("description", "A proposed capability from an inspected website.")
                .put("evidence_refs", JSONArray().put(evidenceId))
                .put("execution_allowed", false)))
        val engine = UniversalResearchEngine(store = store)

        val first = engine.assimilateReaPacket(packet.toString())
        val saved = store.readAll().single()
        val replay = engine.assimilateReaPacket(packet.toString())

        assertEquals(CandidateSource.REA, saved.source)
        assertEquals(EvidenceStatus.HYPOTHESIS, saved.evidence.status)
        assertFalse(saved.evidence.isProof)
        assertTrue(saved.evidence.supportingFacts.single().observed)
        assertEquals(1, first.storedCount)
        assertEquals(1, replay.storedCount)
        assertEquals(1, store.count())
        assertEquals(first.candidates.single().id, replay.candidates.single().id)
    }

    @Test
    fun `REA packet with execution authority is rejected before persistence`() {
        val store = InMemoryMechanismsStore()
        val packet = JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", "rea_packet_" + "c".repeat(32))
            .put("target", JSONObject().put("kind", "website").put("locator", "https://example.org/"))
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false))
            .put("assimilation", JSONObject().put("execution_allowed", true))
            .put("adaptation_plan", JSONObject()
                .put("owner_review_required", true)
                .put("execution_allowed", false)
                .put("proposal_ids", JSONArray()))
            .put("capability_candidates", JSONArray())
        val error = runCatching {
            UniversalResearchEngine(store = store).assimilateReaPacket(packet.toString())
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertEquals(0, store.count())
    }

    @Test
    fun `REA evidence-only packet does not fabricate mechanism candidates`() {
        val store = InMemoryMechanismsStore()
        val packet = JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", "rea_packet_" + "d".repeat(32))
            .put("target", JSONObject().put("kind", "website").put("locator", "https://example.org/"))
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false))
            .put("assimilation", JSONObject().put("execution_allowed", false))
            .put("adaptation_plan", JSONObject()
                .put("owner_review_required", true)
                .put("execution_allowed", false)
                .put("proposal_ids", JSONArray()))
            .put("evidence_records", JSONArray().put(JSONObject()
                .put("evidence_id", "ev_" + "e".repeat(64))
                .put("operation", "inspect_web_page")
                .put("confidence", "observed")))
            .put("capability_candidates", JSONArray())

        val result = UniversalResearchEngine(store = store).assimilateReaPacket(packet.toString())

        assertTrue(result.candidates.isEmpty())
        assertEquals(setOf(CandidateSource.REA), result.channels)
        assertEquals(0, result.storedCount)
        assertEquals(0, store.count())
    }


    @Test
    fun `external REA evidence references are retained as unresolved non-observed facts`() {
        val store = InMemoryMechanismsStore()
        val packetId = "rea_packet_" + "f".repeat(32)
        val externalEvidenceId = "ev_" + "a".repeat(64)
        val packet = JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", packetId)
            .put("target", JSONObject().put("kind", "website").put("locator", "https://example.org/"))
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false))
            .put("assimilation", JSONObject().put("execution_allowed", false))
            .put("adaptation_plan", JSONObject()
                .put("owner_review_required", true)
                .put("execution_allowed", false)
                .put("proposal_ids", JSONArray().put("cap_external")))
            .put("evidence_records", JSONArray().put(JSONObject()
                .put("evidence_id", "ev_" + "b".repeat(64))
                .put("operation", "inspect_web_page")
                .put("confidence", "observed")))
            .put("external_evidence_refs", JSONArray().put(externalEvidenceId))
            .put("capability_candidates", JSONArray().put(JSONObject()
                .put("candidate_id", "cap_external")
                .put("title", "External evidence capability")
                .put("description", "A proposal supported by an external evidence reference.")
                .put("evidence_refs", JSONArray().put(externalEvidenceId))
                .put("execution_allowed", false)))

        val result = UniversalResearchEngine(store = store).assimilateReaPacket(packet.toString())
        val fact = result.candidates.single().evidence.supportingFacts.single()

        assertEquals(externalEvidenceId, fact.id)
        assertEquals("rea-external:$packetId#$externalEvidenceId", fact.reference)
        assertFalse("external evidence has not been fetched or independently verified", fact.observed)
        assertTrue(result.candidates.single().inputs.contains(fact.reference))
        assertTrue(result.candidates.single().evidence.caveats.any { it.contains("external", ignoreCase = true) })
    }

}
