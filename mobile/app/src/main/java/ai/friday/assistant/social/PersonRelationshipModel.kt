package ai.friday.assistant.social

import ai.friday.assistant.cognition.workspace.Claim
import ai.friday.assistant.cognition.workspace.ClaimKind
import ai.friday.assistant.cognition.workspace.ContinuityLaw
import ai.friday.assistant.identity.EntityType
import ai.friday.assistant.identity.WorldModelService
import ai.friday.assistant.memory.MemoryGraphStore
import java.util.UUID

/**
 * PERSON-RELATIONSHIP-MODEL-AND-CONFIDENTIALITY-FIREWALL: the real per-person
 * Person/Relationship model, persisted through the REAL Galaxy Memory graph
 * store via the [WorldModelService] seam — no second store, no parallel copy.
 *
 * Persistence encoding (reuses the store's supersession-aware one-node schema):
 *
 *  - type tag: `(person, "type", "PERSON")` via [WorldModelService.registerEntity].
 *  - identity: `(person, "identity", <value>)`.
 *  - profile entries: `(person, "profile:<category>:<descriptor>:<tier>", <value>)`
 *    — the tier lives in the predicate, so the EXPLICIT and INFERRED record of
 *    the SAME trait coexist as distinct facts (never merged, AC4) while
 *    re-stating at the SAME tier supersedes the prior value.
 *  - relationship: `(Venon, "relationship:<person>:trust", <tier>)`,
 *    `(Venon, "relationship:<person>:trajectory", <stage>)` and
 *    `(Venon, "relationship:<person>:emotionalBaseline", <value>)` on the
 *    user's own node.
 *
 * Venon-mediated for now: FRIDAY models people strictly through what Venon
 * tells him (the API below IS the write path); there is no autonomous
 * extraction in this story.
 */
class PersonRelationshipModel(
    private val graphStore: MemoryGraphStore,
    private val worldModel: WorldModelService,
    private val continuityLaw: ContinuityLaw? = null,
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    @Synchronized
    fun registerPerson(person: String, source: String = "social-relational") {
        // Re-registering an existing person must not rotate the type-fact ID:
        // that opaque graph identity scopes their predictive history.
        if (!isRegisteredPerson(person)) {
            worldModel.registerEntity(person, EntityType.PERSON, source)
        }
    }

    /** True when [person] is tagged as a PERSON entity in the world model. */
    fun isRegisteredPerson(person: String): Boolean =
        worldModel.getEntity(person)?.type == EntityType.PERSON

    /**
     * Stable opaque identity for person-scoped learning. The graph's persisted
     * type-fact ID is unique to the person and avoids storing their display name
     * in the predictive-state ledger. Unknown entities receive no prediction key.
     */
    @Synchronized
    fun predictionIdentityKey(person: String): String? {
        if (!isRegisteredPerson(person)) return null
        val typeFact = worldModel.getFactsAbout(person).firstOrNull {
            it.predicate == WorldModelService.TYPE_PREDICATE &&
                it.`object` == EntityType.PERSON.name
        } ?: return null
        return typeFact.id.takeIf { it.isNotBlank() }?.let { "person:$it" }
    }

    /**
     * Persist one statement about [person] at its own confidence tier.
     * Re-stating the same category+descriptor+tier supersedes the prior value;
     * a different tier for the same trait is kept as a SEPARATE fact.
     */
    fun recordStatement(
        person: String,
        category: ProfileCategory,
        descriptor: String,
        value: String,
        tier: StatementConfidence,
        source: String = "social-relational"
    ) {
        graphStore.addFact(
            subject = person,
            predicate = "profile:${category.tag}:$descriptor:${tier.name.lowercase()}",
            `object` = value,
            source = source
        )
    }

    /** Persist/replace [person]'s identity line. */
    fun recordIdentity(person: String, identity: String, source: String = "social-relational") {
        graphStore.addFact(subject = person, predicate = "identity", `object` = identity, source = source)
    }

    /** Re-read the durable profile of [person] from the real graph store. */
    fun loadProfile(person: String): PersonProfile {
        val facts = worldModel.getFactsAbout(person)
        return PersonProfile(
            name = person,
            identity = facts.firstOrNull { it.predicate == "identity" }?.`object`,
            behaviorPatterns = profileEntries(facts, ProfileCategory.BEHAVIOR),
            preferences = profileEntries(facts, ProfileCategory.PREFERENCE),
            history = profileEntries(facts, ProfileCategory.HISTORY)
        )
    }

    /**
     * Propose a durable per-person trust-tier change. In the production
     * composition this must pass the shared continuity law; a rejected
     * proposal remains evidence but never replaces the currently accepted tier.
     *
     * @return true only when the value was written (or the legacy ungated
     *         constructor was deliberately used by an isolated test fixture).
     */
    fun setTrust(person: String, tier: TrustTier, source: String = "social-relational"): Boolean {
        val target = "relationship:$person:trust"
        continuityLaw?.let { law ->
            val decision = law.propose(
                Claim(
                    id = "trust-${UUID.randomUUID()}",
                    kind = ClaimKind.TRUST_TIER,
                    payload = tier.name,
                    confidence = 0.6,
                    sourceOrgan = "social.personRelationshipModel",
                    createdAt = nowMs(),
                    target = target
                )
            )
            if (!decision.accepted) return false
        }
        graphStore.addFact(
            subject = WorldModelService.USER_NODE_NAME,
            predicate = target,
            `object` = tier.name,
            source = source
        )
        return true
    }

    fun setTrajectory(person: String, stage: RelationshipStage, source: String = "social-relational") {
        graphStore.addFact(
            subject = WorldModelService.USER_NODE_NAME,
            predicate = "relationship:$person:trajectory",
            `object` = stage.name,
            source = source
        )
    }

    fun setEmotionalBaseline(person: String, baseline: String, source: String = "social-relational") {
        graphStore.addFact(
            subject = WorldModelService.USER_NODE_NAME,
            predicate = "relationship:$person:emotionalBaseline",
            `object` = baseline,
            source = source
        )
    }

    /** Re-read the durable relationship state from the real graph store. */
    fun relationshipState(person: String): RelationshipState {
        val facts = worldModel.getFactsAbout(WorldModelService.USER_NODE_NAME)
        val trustTarget = "relationship:$person:trust"
        val acceptedTrust = continuityLaw?.valueOf(trustTarget)
            ?: facts.firstOrNull { it.predicate == trustTarget }?.`object`
        return RelationshipState(
            person = person,
            trustTier = acceptedTrust?.let { TrustTier.fromName(it) } ?: TrustTier.STRANGER,
            emotionalBaseline = facts.firstOrNull { it.predicate == "relationship:$person:emotionalBaseline" }?.`object`,
            trajectoryStage = facts.firstOrNull { it.predicate == "relationship:$person:trajectory" }
                ?.`object`?.let { RelationshipStage.fromName(it) } ?: RelationshipStage.NEW
        )
    }

    /**
     * The prompt surface lines for [person]: the profile line and the
     * relationship line, both derived on-the-fly from the real persisted
     * facts — never from a cached copy. Empty for entities that are not
     * registered as people (so places/topics don't get a phantom relationship).
     */
    fun personSurface(person: String): List<String> {
        if (!isRegisteredPerson(person)) return emptyList()
        val profile = loadProfile(person)
        val state = relationshipState(person)
        val lines = mutableListOf<String>()
        lines += "- person $person: identity=${profile.identity ?: "(none)"}, " +
            "behaviors=[${summary(profile.behaviorPatterns)}], " +
            "preferences=[${summary(profile.preferences)}], " +
            "history=[${summary(profile.history)}]"
        lines += "- relationship: $person trust=${state.trustTier.name} " +
            "trajectory=${state.trajectoryStage.name} " +
            "baseline=${state.emotionalBaseline ?: "(none)"}"
        return lines
    }

    private fun summary(entries: List<TieredValue>): String {
        if (entries.isEmpty()) return "(none)"
        return entries.joinToString(", ") { "${it.value}(${it.tier.name.lowercase()})" }
    }

    private fun profileEntries(facts: List<ai.friday.assistant.memory.MemoryNode>, category: ProfileCategory): List<TieredValue> =
        facts
            .filter { it.predicate.startsWith("profile:${category.tag}:") }
            .mapNotNull { node ->
                val tier = StatementConfidence.fromTag(node.predicate.substringAfterLast(':'))
                    ?: return@mapNotNull null
                TieredValue(value = node.`object`, tier = tier)
            }
            .sortedBy { it.tier.name }
}