package ai.friday.assistant.bootstrap.plan

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CandidateSandboxEvidenceValidatorTest {
    private val candidateSha = "a".repeat(40)
    private val apkSha = "b".repeat(64)
    private val reportSha = "c".repeat(64)
    private val packetSha = "d".repeat(64)

    private fun validSummary(): JSONObject {
        val ids = JSONArray()
            .put("ev_" + "1".repeat(64))
            .put("ev_" + "2".repeat(64))
        val rea = JSONObject()
            .put("schema_version", 1)
            .put("candidate_commit_sha", candidateSha)
            .put("apk_sha256", apkSha)
            .put("rea_version", "6.10.1")
            .put("report_sha256", reportSha)
            .put("assimilation_packet", "candidate-friday-assimilation.json")
            .put("assimilation_packet_sha256", packetSha)
            .put("evidence_ids", ids)
        return JSONObject()
            .put("rea_status", "COMPLETED")
            .put("apk_sha256", apkSha)
            .put("rea_report_sha256", reportSha)
            // Production deliberately bounds this serialized excerpt at 12 KiB;
            // it may end mid-JSON and must be treated as opaque evidence text.
            .put("rea_evidence_excerpt", "x".repeat(12_000))
            .put("rea_summary", rea)
    }

    @Test
    fun acceptsExactCandidateWithCompleteBoundedReaProvenance() {
        assertTrue(CandidateSandboxEvidenceValidator.hasValidReaProvenance(validSummary(), candidateSha))
    }

    @Test
    fun rejectsCandidateShaApkDigestAndReportDigestMismatch() {
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(validSummary(), "f".repeat(40)))
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(
            validSummary().put("apk_sha256", "e".repeat(64)), candidateSha
        ))
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(
            validSummary().put("rea_report_sha256", "not-a-digest"), candidateSha
        ))
    }

    @Test
    fun rejectsMissingMalformedOrDuplicateEvidenceIds() {
        val missing = validSummary()
        missing.getJSONObject("rea_summary").put("evidence_ids", JSONArray())
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(missing, candidateSha))

        val malformed = validSummary()
        malformed.getJSONObject("rea_summary").put(
            "evidence_ids", JSONArray().put("ev_" + "z".repeat(64))
        )
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(malformed, candidateSha))

        val duplicate = validSummary()
        duplicate.getJSONObject("rea_summary").put(
            "evidence_ids", JSONArray()
                .put("ev_" + "1".repeat(64))
                .put("ev_" + "1".repeat(64))
        )
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(duplicate, candidateSha))
    }

    @Test
    fun rejectsMissingOrUnpinnedAssimilationPacketMetadata() {
        val missingName = validSummary()
        missingName.getJSONObject("rea_summary").put("assimilation_packet", "other.json")
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(missingName, candidateSha))

        val missingDigest = validSummary()
        missingDigest.getJSONObject("rea_summary").put("assimilation_packet_sha256", "")
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(missingDigest, candidateSha))
    }

    @Test
    fun rejectsMalformedReportDigestAndOversizedEvidenceExcerpt() {
        val malformedReport = validSummary()
        malformedReport.getJSONObject("rea_summary").put("report_sha256", "not-a-digest")
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(malformedReport, candidateSha))

        val oversizedExcerpt = validSummary().put("rea_evidence_excerpt", "x".repeat(12_001))
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(oversizedExcerpt, candidateSha))
    }

    @Test
    fun rejectsInvalidExpectedCommitIdentityAndIncompleteStatus() {
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(validSummary(), "not-a-sha"))

        val incomplete = validSummary().put("rea_status", "FAILED")
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(incomplete, candidateSha))
    }

    @Test
    fun rejectsWrongReaVersionOrMissingBoundedExcerpt() {
        val wrongVersion = validSummary()
        wrongVersion.getJSONObject("rea_summary").put("rea_version", "latest")
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(wrongVersion, candidateSha))

        val missingExcerpt = validSummary().put("rea_evidence_excerpt", "")
        assertFalse(CandidateSandboxEvidenceValidator.hasValidReaProvenance(missingExcerpt, candidateSha))
    }
}
