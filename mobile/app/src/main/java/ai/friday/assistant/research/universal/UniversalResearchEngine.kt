package ai.friday.assistant.research.universal

import ai.friday.assistant.cloud.CloudModelRouter
import ai.friday.assistant.research.Mechanism
import ai.friday.assistant.research.ResearchDomain
import ai.friday.assistant.research.universal.CrossDomainMapper.MappedCandidate
import java.text.Normalizer
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/**
 * Universal Research Engine (§7) — FRIDAY's highest-level research mechanism:
 * search across domains, extract mechanisms, map them to candidate
 * implementations, and hand them to the evolution loop as experiments.
 *
 *   DOMAIN → MECHANISM → PROBLEM SOLVED → PROPERTIES → TRANSFERABLE PRINCIPLE
 *     → FRIDAY CANDIDATE → EXPERIMENT
 *
 * The engine is *demand-driven*: a research request is created only when a
 * capability gap or a hard problem reaches the evolution layer (§18 — no
 * permanent autonomous research loop). The catalog is the built-in knowledge
 * base; web/academic providers plug in behind the same evidence contract.
 */
class UniversalResearchEngine(
    private val catalog: UniversalCatalog = UniversalCatalog,
    private val mapper: CrossDomainMapper = CrossDomainMapper,
    private val cloudRouter: CloudModelRouter? = null,
    private val fabricatorChannel: FabricatorChannel? = null,
    private val store: MechanismsStore? = null
) {

    /** The candidate FRIDAY implementations the engine hands to evolution. */
    data class ResearchResult(
        val problemStatement: String,
        val candidates: List<MappedCandidate>,
        val mechanismsSurveyed: Int,
        val verifiedOnly: Boolean
    )

    /**
     * Result of the persisted research pipeline. [storedCount] is the number
     * of candidates written into the [MechanismsStore].
     */
    data class PersistedResearchResult(
        val problemStatement: String,
        val candidates: List<MechanismCandidate>,
        val channels: Set<CandidateSource>,
        val storedCount: Int
    )

    /**
     * Research a problem. [requireVerified] filters out unproven analogies
     * (per §7); the default keeps them as hypotheses to *test*, clearly marked.
     */
    fun research(
        problemStatement: String,
        targetDomains: Set<ResearchDomain> = emptySet(),
        requireVerified: Boolean = false,
        maxResults: Int = 6
    ): ResearchResult {
        val catalogCandidates = catalog.search(problemStatement, targetDomains)
            .map(mapper::map)
        val queryTokens = researchTokens(problemStatement)
        val rememberedCandidates = if (queryTokens.isEmpty()) {
            emptyList()
        } else {
            store?.readAll().orEmpty()
                .asSequence()
                .filter { candidate ->
                    targetDomains.isEmpty() ||
                        candidate.targetDomain == ResearchDomain.OTHER ||
                        candidate.targetDomain in targetDomains
                }
                .mapNotNull { candidate ->
                    val candidateTokens = researchTokens(
                        listOf(
                            candidate.name,
                            candidate.description,
                            candidate.structure,
                            candidate.principle,
                            candidate.implementationSketch,
                            candidate.targetDomain.name
                        ).plus(candidate.inputs).plus(candidate.outputs).plus(candidate.constraints)
                            .joinToString(" ")
                    )
                    val score = queryTokens.intersect(candidateTokens).size
                    val requiredMatches = if (queryTokens.size == 1) 1 else 2
                    if (score >= requiredMatches) score to mapper.map(candidate) else null
                }
                .sortedByDescending { it.first }
                .map { it.second }
                .toList()
        }

        // A problem statement describes the gap; it is not a source observation.
        // Only catalog entries or previously persisted evidence-bearing candidates
        // may enter this result. New observations must arrive through REA, a
        // documented source, or a measured experiment.
        val combined = (catalogCandidates + rememberedCandidates)
            .sortedWith(
                compareByDescending<MappedCandidate> { evidenceRank(it.evidence) }
                    .thenByDescending { it.evidence.confidence }
            )
            .distinctBy { it.mechanismId }
        val filtered = if (requireVerified) {
            combined.filter { it.evidence.isProof }
        } else {
            combined
        }
        val limited = filtered.take(maxResults)

        return ResearchResult(
            problemStatement = problemStatement,
            candidates = limited,
            mechanismsSurveyed = limited.size,
            verifiedOnly = requireVerified
        )
    }

    /**
     * The transferable principles surfaced for a problem (for diagnostics).
     */
    fun principles(problemStatement: String, targetDomains: Set<ResearchDomain> = emptySet()): List<String> =
        catalog.search(problemStatement, targetDomains).map { it.transferablePrinciple }

    /**
     * Full persisted research pipeline: given a capability gap description,
     * research it through every wired channel (local catalog always;
     * CloudModelRouter reasoning and Fabricator fiction-mining when wired) and
     * write every candidate [MechanismCandidate] into the [MechanismsStore].
     *
     * Channels are consulted independently and ALL results land in the same
     * store, so cloud-research and Fabricator output are interchangeable input
     * paths to one real table.
     */
    suspend fun researchPersist(
        gapDescription: String,
        targetDomains: Set<ResearchDomain> = emptySet(),
        maxResults: Int = 10
    ): PersistedResearchResult {
        val candidates = mutableListOf<MechanismCandidate>()
        val channels = mutableSetOf<CandidateSource>()

        // Channel 1: local catalog. Previously persisted candidates are recalled
        // by research(), but are not re-created/re-written as fresh discoveries here.
        val local = catalog.search(gapDescription, targetDomains).map(mapper::map).take(maxResults)
        candidates += local.map { toMechanismCandidate(it) }
        channels += CandidateSource.LOCAL_CATALOG

        // Channel 2: cloud reasoning via the real CloudModelRouter.
        if (cloudRouter != null && cloudRouter.poolMembers().isNotEmpty()) {
            val provider = CloudResearchProvider(cloudRouter)
            val cloudMechanisms = provider.search(
                gapDescription,
                targetDomains.ifEmpty { ResearchDomain.values().toSet() },
                emptyList()
            )
            candidates += cloudMechanisms.take(maxResults).map { toMechanismCandidate(gapDescription, it) }
            channels += CandidateSource.CLOUD_REASONING
        }

        // Channel 3: Fabricator's fiction-mining output channel (same shape).
        if (fabricatorChannel != null) {
            candidates += fabricatorChannel.research(gapDescription).take(maxResults).map(ResearchCandidateIdentity::version)
            channels += CandidateSource.FABRICATOR
        }

        val storedCount = store?.writeAll(candidates) ?: 0

        return PersistedResearchResult(
            problemStatement = gapDescription,
            candidates = candidates,
            channels = channels,
            storedCount = storedCount
        )
    }

    /**
     * Assimilate a validated REA packet into the durable mechanism library.
     * Every imported proposal remains a HYPOTHESIS; packet/tool output never
     * becomes execution authority or VERIFIED evidence.
     */
    fun assimilateReaPacket(packetJson: String): PersistedResearchResult {
        val packet = JSONObject(packetJson)
        require(packet.optString("schema") == "friday.rea-assimilation/v1") {
            "Unsupported REA assimilation packet schema."
        }
        val trust = packet.optJSONObject("trust")
            ?: throw IllegalArgumentException("REA packet has no trust boundary.")
        require(
            trust.optString("source_content") == "untrusted" &&
                !trust.optBoolean("model_or_tool_output_is_authority", true) &&
                !trust.optBoolean("executable_instructions", true)
        ) { "REA packet cannot be assimilated without its untrusted-evidence boundary." }
        val assimilation = packet.optJSONObject("assimilation")
            ?: throw IllegalArgumentException("REA packet has no assimilation state.")
        val adaptation = packet.optJSONObject("adaptation_plan")
            ?: throw IllegalArgumentException("REA packet has no adaptation plan.")
        require(!assimilation.optBoolean("execution_allowed", true) &&
            !adaptation.optBoolean("execution_allowed", true) &&
            adaptation.optBoolean("owner_review_required", false)
        ) { "REA proposals cannot authorize execution or bypass owner review." }

        val target = packet.optJSONObject("target")
            ?: throw IllegalArgumentException("REA packet has no target identity.")
        val targetKind = target.optString("kind").take(64)
        val targetLocator = target.optString("locator").take(2048)
        val targetRevision = target.optString("revision").ifBlank { target.optString("commit_sha") }.take(128)
        val targetDigest = target.optString("sha256").ifBlank { target.optString("artifact_sha256") }.take(64)
        require(targetKind.isNotBlank() && targetLocator.isNotBlank()) {
            "REA packet target identity is incomplete."
        }
        val packetId = packet.optString("packet_id")
        require(packetId.matches(Regex("rea_packet_[0-9a-f]{32}"))) {
            "REA packet identity is invalid."
        }

        val proposals = packet.optJSONArray("capability_candidates") ?: JSONArray()
        require(proposals.length() <= MAX_REA_PROPOSALS) {
            "REA packet exceeds the local proposal assimilation limit."
        }
        val evidenceRecords = packet.optJSONArray("evidence_records") ?: JSONArray()
        val evidenceById = (0 until evidenceRecords.length()).associate { index ->
            val record = evidenceRecords.getJSONObject(index)
            record.optString("evidence_id") to record
        }
        val externalRefs = packet.optJSONArray("external_evidence_refs") ?: JSONArray()
        val allowedEvidenceRefs = evidenceById.keys + (0 until externalRefs.length()).map { externalRefs.optString(it) }
        val candidateIds = linkedSetOf<String>()
        val candidates = (0 until proposals.length()).map { index ->
            val proposal = proposals.getJSONObject(index)
            val proposalId = proposal.optString("candidate_id")
            require(proposalId.isNotBlank() && proposalId.length <= 256 && candidateIds.add(proposalId)) {
                "REA proposal identity is invalid or duplicated."
            }
            require(!proposal.optBoolean("execution_allowed", true)) {
                "REA proposal unexpectedly carries execution authority."
            }
            val refs = proposal.optJSONArray("evidence_refs") ?: JSONArray()
            val proposalRefs = (0 until refs.length()).map { refs.optString(it) }
            require(proposalRefs.all { it in allowedEvidenceRefs }) {
                "REA proposal references evidence that is absent from the packet."
            }
            val externalEvidenceIds = (0 until externalRefs.length())
                .map { externalRefs.optString(it) }
                .toSet()
            val facts = proposalRefs.mapNotNull { evidenceId ->
                val record = evidenceById[evidenceId]
                if (record == null) {
                    if (evidenceId !in externalEvidenceIds) return@mapNotNull null
                    SourceFact(
                        id = evidenceId,
                        domain = targetKind,
                        claim = "REA referenced external evidence that Friday has not fetched or independently verified.",
                        reference = "rea-external:$packetId#$evidenceId",
                        observed = false
                    )
                } else {
                    val operation = record.optString("operation", "REA observation").take(160)
                    val subject = record.optJSONObject("subject")?.optString("name").orEmpty().take(160)
                    val confidence = record.optString("confidence").lowercase()
                    SourceFact(
                        id = evidenceId,
                        domain = targetKind,
                        claim = "REA observed $operation${if (subject.isBlank()) "" else " for $subject"}.",
                        reference = "rea-packet:$packetId#$evidenceId",
                        observed = confidence == "observed"
                    )
                }
            }
            val title = proposal.optString("title", proposalId).ifBlank { proposalId }.take(160)
            val description = proposal.optString("description", title).ifBlank { title }.take(4_000)
            ResearchCandidateIdentity.version(
                MechanismCandidate(
                    id = "rea_$proposalId",
                    name = title,
                    description = description,
                    structure = "Untrusted REA capability proposal for $targetKind",
                    inputs = facts.map { it.reference }.take(100),
                    outputs = listOf("Owner-reviewed candidate for isolated evaluation"),
                    constraints = listOf(
                        "target=$targetLocator",
                        "target_revision=$targetRevision",
                        "target_sha256=$targetDigest",
                        "packet=$packetId",
                        "execution_allowed=false",
                        "owner_review_required=true",
                        "independent_verification_required=true"
                    ),
                    confidence = 0.25,
                    source = CandidateSource.REA,
                    targetDomain = ResearchDomain.OTHER,
                    principle = description,
                    implementationSketch = "Do not execute this proposal. Derive a bounded Friday-native implementation and test it in isolation before independent verification.",
                    evidence = ResearchEvidence(
                        id = "rea_" + sha256("$packetId:$proposalId").take(48),
                        status = EvidenceStatus.HYPOTHESIS,
                        supportingFacts = facts,
                        confidence = 0.25,
                        caveats = listOf(
                            "Imported from untrusted REA output.",
                            "Proposal is not proof of capability or permission to execute.",
                            "Owner policy, isolated testing and independent verification are required."
                        ) + if (facts.any { it.reference.startsWith("rea-external:") }) {
                            listOf("External evidence references have not been fetched or independently verified.")
                        } else {
                            emptyList()
                        }
                    )
                )
            )
        }
        val proposalIds = adaptation.optJSONArray("proposal_ids")
            ?: throw IllegalArgumentException("REA adaptation plan has no proposal identity list.")
        val plannedIds = (0 until proposalIds.length()).map { proposalIds.optString(it) }.toSet()
        require(plannedIds.size == proposalIds.length() && plannedIds == candidateIds) {
            "REA adaptation plan proposal IDs do not match the packet candidates."
        }
        val storedCount = store?.writeAll(candidates) ?: 0
        return PersistedResearchResult(
            problemStatement = "REA packet $packetId for $targetKind",
            candidates = candidates,
            channels = setOf(CandidateSource.REA),
            storedCount = storedCount
        )
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private companion object {
        const val MAX_REA_PROPOSALS = 500
    }

    private fun evidenceRank(evidence: ResearchEvidence): Int = when (evidence.status) {
        EvidenceStatus.VERIFIED -> 4
        EvidenceStatus.SOURCE_FACT -> 3
        EvidenceStatus.ABSTRACTION -> 2
        EvidenceStatus.HYPOTHESIS -> 1
        else -> 0
    }

    internal fun researchTokens(text: String): Set<String> {
        val ignored = setOf(
            "the", "and", "for", "with", "from", "that", "this", "into", "when", "where", "what", "how",
            "friday", "system", "capability", "problem", "gap", "research", "candidate", "mechanism",
            "implementation", "task", "tasks", "build", "create", "make", "use", "using", "need", "needs",
            "want", "wants", "something", "everything", "service", "external",
            "الذي", "التي", "هذا", "هذه", "ذلك", "هناك", "عندما", "كيف", "ماذا", "لكن", "لان",
            "عليه", "عليها", "بين", "بعد", "قبل", "على", "من", "في", "عن", "مع", "كل", "كانت",
            "يكون", "تكون", "وهي", "وهو"
        )
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[أإآٱ]"), "ا")
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .lowercase()
        return Regex("[\\p{L}\\p{N}]+")
            .findAll(normalized)
            .map { it.value }
            .filter { it.length >= 3 && it !in ignored }
            .toSet()
    }

    private fun toMechanismCandidate(mapped: MappedCandidate): MechanismCandidate = ResearchCandidateIdentity.version(MechanismCandidate(
        id = "local_${mapped.id}",
        name = mapped.principle,
        description = mapped.implementationSketch,
        structure = "local catalog mechanism mapped to ${mapped.targetSubsystem}",
        inputs = listOf("gap description"),
        outputs = listOf("implementable candidate for ${mapped.targetSubsystem}"),
        constraints = listOf("cross-domain transfer is a hypothesis until FRIDAY experiments"),
        confidence = mapped.evidence.confidence,
        source = CandidateSource.LOCAL_CATALOG,
        targetDomain = ResearchDomain.OTHER,
        principle = mapped.principle,
        implementationSketch = mapped.implementationSketch,
        evidence = mapped.evidence
    ))

    private fun toMechanismCandidate(gapDescription: String, mechanism: Mechanism): MechanismCandidate = ResearchCandidateIdentity.version(MechanismCandidate(
        id = "cloud_${mechanism.id}",
        name = mechanism.name,
        description = mechanism.description,
        structure = mechanism.properties.toList().joinToString(", ") { "${it.first}=${it.second}" }
            .ifEmpty { "category=${mechanism.category}" },
        inputs = listOf(gapDescription),
        outputs = listOf("adapted mechanism for the gap: $gapDescription"),
        constraints = listOf(mechanism.provenance.sourceReference, "cloud-proposed, unverified"),
        confidence = mechanism.provenance.verified.takeIf { it }?.let { 0.9 } ?: 0.5,
        source = CandidateSource.CLOUD_REASONING,
        targetDomain = mechanism.domain,
        principle = mechanism.description,
        implementationSketch = "Adapt '${mechanism.name}' to resolve: $gapDescription",
        evidence = ResearchEvidence(
            id = "ev_${mechanism.id}",
            status = EvidenceStatus.HYPOTHESIS,
            supportingFacts = listOf(
                SourceFact(mechanism.id, mechanism.domain.name, mechanism.description, mechanism.provenance.sourceReference)
            ),
            confidence = 0.5,
            caveats = listOf("cloud-proposed mechanism is a hypothesis until FRIDAY experiments")
        )
    ))
}