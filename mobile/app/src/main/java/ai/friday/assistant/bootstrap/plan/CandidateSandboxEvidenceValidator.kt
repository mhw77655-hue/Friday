package ai.friday.assistant.bootstrap.plan

import org.json.JSONObject

/**
 * Validates the bounded REA provenance summary before it can enter repair synthesis.
 *
 * This validates the summary carried by the candidate sandbox artifact. The
 * separate exact-candidate REA contract independently verifies the full
 * assimilation packet bytes and evidence-record/ID correspondence.
 */
internal object CandidateSandboxEvidenceValidator {
    private val COMMIT_SHA = Regex("[0-9a-f]{40}")
    private val SHA256 = Regex("[0-9a-f]{64}")
    private val EVIDENCE_ID = Regex("ev_[0-9a-f]{64}")

    private const val PINNED_REA_VERSION = "6.10.1"
    private const val ASSIMILATION_PACKET = "candidate-friday-assimilation.json"
    private const val MAX_EVIDENCE_IDS = 512
    private const val MAX_EVIDENCE_EXCERPT_CHARS = 12_000

    fun hasValidReaProvenance(summary: JSONObject, expectedCandidateSha: String): Boolean {
        if (!COMMIT_SHA.matches(expectedCandidateSha)) return false
        if (summary.optString("rea_status") != "COMPLETED") return false

        val apkSha = summary.optString("apk_sha256")
        if (!SHA256.matches(apkSha)) return false

        // This is a bounded, deliberately opaque excerpt. It may be truncated
        // mid-JSON; parsing it would turn a safe size limit into a false reject.
        val excerpt = summary.optString("rea_evidence_excerpt")
        if (excerpt.isBlank() || excerpt.length > MAX_EVIDENCE_EXCERPT_CHARS) return false

        val rea = summary.optJSONObject("rea_summary") ?: return false
        if (rea.optInt("schema_version", -1) != 1) return false
        if (rea.optString("candidate_commit_sha") != expectedCandidateSha) return false
        if (rea.optString("apk_sha256") != apkSha) return false
        if (rea.optString("rea_version") != PINNED_REA_VERSION) return false

        val reportSha = rea.optString("report_sha256")
        if (!SHA256.matches(reportSha) || reportSha != summary.optString("rea_report_sha256")) {
            return false
        }
        if (rea.optString("assimilation_packet") != ASSIMILATION_PACKET) return false
        if (!SHA256.matches(rea.optString("assimilation_packet_sha256"))) return false

        val ids = rea.optJSONArray("evidence_ids") ?: return false
        if (ids.length() !in 1..MAX_EVIDENCE_IDS) return false
        val seen = HashSet<String>(ids.length())
        for (index in 0 until ids.length()) {
            val id = ids.optString(index)
            if (!EVIDENCE_ID.matches(id) || !seen.add(id)) return false
        }
        return true
    }
}
