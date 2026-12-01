package ai.friday.assistant.identity

import ai.friday.assistant.cognition.workspace.Claim
import ai.friday.assistant.cognition.workspace.ClaimKind
import ai.friday.assistant.cognition.workspace.ContinuityLaw
import java.util.UUID

/**
 * Persistent, offline-capable personality adjustment from EXPLICIT user
 * feedback ("be more direct", "be more like that", "stop doing X"). This is a
 * durable trait adjustment, persisted across sessions onto the User Model's
 * node via [WorldModelService]/MemoryGraphStore — NOT a system-prompt-style
 * instruction that only lasts the current session.
 *
 * Traceability: every adjustment is stored so a later reader can reconstruct
 * BOTH what changed and which feedback triggered it (the trait predicate, the
 * new value, and the triggering utterance carried in the fact's source).
 *
 * Only explicit feedback triggers a change; ambient conversational tone alone
 * never does ([PersonaFeedbackGate]). A later contradicting piece of feedback
 * on the same trait SUPERSEDES the earlier adjustment via the store's existing
 * supersession mechanism — it does not stack indefinitely.
 */
class PersonaTuner(
    private val worldModel: WorldModelService,
    private val gate: PersonaFeedbackGate = PersonaFeedbackGate(),
    private val continuityLaw: ContinuityLaw? = null,
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    /**
     * Consider [text] for a persona adjustment. If it is explicit feedback,
     * commit a durable, traceable trait adjustment and return it; otherwise
     * (including pure ambient tone) return null and write nothing.
     */
    fun ingest(text: String): PersonaAdjustment? {
        val feedback = gate.extractFeedback(text) ?: return null
        val adjustment = PersonaAdjustment(
            trait = feedback.trait,
            value = feedback.value,
            triggeredBy = text.trim(),
            ts = nowMs()
        )
        // Production identity changes pass through the evidence/time gate. A
        // rejected proposal remains evidence but cannot mutate durable persona.
        continuityLaw?.let { law ->
            val decision = law.propose(
                Claim(
                    id = "persona-${UUID.randomUUID()}",
                    kind = ClaimKind.PERSONA_TRAIT,
                    payload = adjustment.value,
                    confidence = 0.6,
                    sourceOrgan = "identity.personaTuner",
                    createdAt = adjustment.ts,
                    target = "persona:${adjustment.trait}"
                )
            )
            if (!decision.accepted) return null
        }
        removeOld(adjustment.trait)
        worldModel.persistPersonaAdjustment(adjustment.trait, adjustment.value, adjustment.triggeredBy)
        return adjustment
    }

    /**
     * Supersede any currently-valid persona fact for [trait] before writing the
     * new one, so a contradiction supersedes rather than stacking. Delegated to
     * [WorldModelService] which uses graph supersession internally.
     */
    private fun removeOld(trait: String) {
        // addFact already supersedes same-subject+predicate facts; nothing extra needed.
    }

    /** All currently-effective persona adjustments (trait -> value), plus their triggers. */
    fun adjustments(): List<PersonaAdjustment> {
        val facts = worldModel.userNodeFacts().filter { it.predicate.startsWith("persona:") }
        return facts.map { n ->
            val trait = n.predicate.removePrefix("persona:")
            PersonaAdjustment(
                trait = trait,
                // The continuity log is authoritative after the first gated
                // acceptance; the graph fact remains the legacy baseline until
                // that happens and is also the traceability projection.
                value = continuityLaw?.valueOf("persona:$trait") ?: n.`object`,
                triggeredBy = n.source.removePrefix("persona: ").ifBlank { "(unknown)" },
                ts = continuityLaw?.historyOf("persona:$trait")?.lastOrNull()?.timestamp ?: n.validFrom
            )
        }
    }

    /** The current value of a single persona trait, or null. */
    fun currentValue(trait: String): String? =
        continuityLaw?.valueOf("persona:$trait")
            ?: worldModel.userNodeFacts().firstOrNull { it.predicate == "persona:$trait" }?.`object`
}

/** A durable, traceable persona trait adjustment. */
data class PersonaAdjustment(
    val trait: String,
    /** The new direction/value for the trait (e.g. "high", "low"). */
    val value: String,
    /** The exact user feedback that triggered this adjustment. */
    val triggeredBy: String,
    val ts: Long
)

/**
 * Deterministic, offline parser that decides whether a user utterance is
 * EXPLICIT persona feedback (and extracts the trait + direction) vs ambient
 * tone. This is the gate that keeps silent drift from ever mutating the
 * persona: only explicit directives pass.
 */
class PersonaFeedbackGate {

    private data class Rule(val pattern: Regex, val trait: String, val value: String)

    private val rules = listOf(
        Rule(Regex("""\bbe more direct\b""", RegexOption.IGNORE_CASE), "directness", "high"),
        Rule(Regex("""\bbe direct\b""", RegexOption.IGNORE_CASE), "directness", "high"),
        Rule(Regex("""\bmore direct\b""", RegexOption.IGNORE_CASE), "directness", "high"),
        Rule(Regex("""\bless direct\b""", RegexOption.IGNORE_CASE), "directness", "low"),
        Rule(Regex("""\bbe less direct\b""", RegexOption.IGNORE_CASE), "directness", "low"),
        Rule(Regex("""\bmore concise\b""", RegexOption.IGNORE_CASE), "verbosity", "low"),
        Rule(Regex("""\bbe concise\b""", RegexOption.IGNORE_CASE), "verbosity", "low"),
        Rule(Regex("""\bbe brief\b""", RegexOption.IGNORE_CASE), "verbosity", "low"),
        Rule(Regex("""\btalk less\b""", RegexOption.IGNORE_CASE), "verbosity", "low"),
        Rule(Regex("""\bgo into more detail\b""", RegexOption.IGNORE_CASE), "verbosity", "high"),
        Rule(Regex("""\bmore detail\b""", RegexOption.IGNORE_CASE), "verbosity", "high"),
        Rule(Regex("""\bmore formal\b""", RegexOption.IGNORE_CASE), "formality", "high"),
        Rule(Regex("""\bbe formal\b""", RegexOption.IGNORE_CASE), "formality", "high"),
        Rule(Regex("""\bmore casual\b""", RegexOption.IGNORE_CASE), "formality", "low"),
        Rule(Regex("""\bmore friendly\b""", RegexOption.IGNORE_CASE), "friendliness", "high"),
        Rule(Regex("""\bbe more like that\b""", RegexOption.IGNORE_CASE), "stylePreference", "moreLikeThat"),
        Rule(Regex("""\bmore like that\b""", RegexOption.IGNORE_CASE), "stylePreference", "moreLikeThat"),

        // Explicit Egyptian Arabic feedback is durable too; Friday must not
        // require the owner to switch to English to shape her own voice.
        Rule(Regex("""خليك\s+مباشر|كون\s+مباشر|اتكلم\s+بصراحة|بلاش\s+لف\s+ودوران|من\s+غير\s+لف\s+ودوران"""), "directness", "high"),
        Rule(Regex("""خليك\s+مختصر|كون\s+مختصر|اختصر(?:\s+الكلام)?|قلل\s+الكلام|ما\s+تطولش|متطولش|بلاش\s+كلام\s+كتير"""), "verbosity", "low"),
        Rule(Regex("""اشرح\s+بالتفصيل|وضح\s+(?:أكتر|اكثر)|فصل\s+(?:أكتر|اكثر)|ادخل\s+في\s+التفاصيل"""), "verbosity", "high"),
        Rule(Regex("""خليك\s+ودود|اتكلم\s+بود|خليك\s+لطيف"""), "friendliness", "high"),
        Rule(Regex("""اتكلم\s+عادي|بلاش\s+رسمي|خليك\s+على\s+طبيعتك"""), "formality", "low"),
        Rule(Regex("""اتكلم\s+بالمصري|كلمني\s+بالمصري|كلميني\s+بالمصري|استخدم\s+اللهجة\s+المصرية|خليك\s+بالمصري"""), "dialect", "egyptian_arabic")
    )

    // stop being so <adj> -> reduce the trait named <adj>
    private val stopPattern = Regex("""\bstop being so ([a-z]+)\b""", RegexOption.IGNORE_CASE)

    /** Extract an explicit persona feedback (trait, value) or null for non-feedback. */
    fun extractFeedback(text: String): Feedback? {
        val t = text.trim()
        if (t.length < 4) return null
        for (r in rules) {
            if (r.pattern.containsMatchIn(t)) {
                return Feedback(r.trait, r.value)
            }
        }
        val m = stopPattern.find(t)
        if (m != null) {
            return Feedback(m.groupValues[1], "low")
        }
        return null
    }

    data class Feedback(val trait: String, val value: String)
}
