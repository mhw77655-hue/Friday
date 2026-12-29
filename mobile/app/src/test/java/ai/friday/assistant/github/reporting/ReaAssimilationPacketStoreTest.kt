package ai.friday.assistant.github.reporting

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaAssimilationPacketStoreTest {
    private fun validPacket(): JSONObject {
        val evidenceId = "ev_" + "a".repeat(64)
        return JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", "rea_packet_" + "b".repeat(32))
            .put("target", JSONObject()
                .put("kind", "website")
                .put("locator", "https://neomas.app/")
            )
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false)
            )
            .put("assimilation", JSONObject()
                .put("state", "pending_review")
                .put("execution_allowed", false)
            )
            .put("evidence_records", JSONArray().put(JSONObject().put("evidence_id", evidenceId)))
            .put("evidence_refs", JSONArray().put(evidenceId))
            .put("findings", JSONArray())
            .put("capability_candidates", JSONArray().put(JSONObject()
                .put("candidate_id", "friday_memory_resurface_review")
                .put("execution_allowed", false)))
            .put("adaptation_plan", JSONObject()
                .put("owner_review_required", true)
                .put("execution_allowed", false)
                .put("proposal_ids", JSONArray().put("friday_memory_resurface_review")))
            .put("raw_results", JSONArray().put(JSONObject().put("tool", "inspect_web_page")))
    }

    @Test fun acceptsBoundedUntrustedNeomasPacket() {
        val packet = ReaAssimilationPacketStore.validatePacket(validPacket().toString())
        assertEquals("friday.rea-assimilation/v1", packet.getString("schema"))
        assertEquals("rea_packet_" + "b".repeat(32), packet.getString("packet_id"))
        assertFalse(packet.getJSONObject("assimilation").getBoolean("execution_allowed"))
        assertEquals(1, packet.getJSONArray("capability_candidates").length())
        assertFalse(packet.getJSONObject("adaptation_plan").getBoolean("execution_allowed"))
    }

    @Test fun rejectsExecutionAuthority() {
        val packet = validPacket()
        packet.put("assimilation", JSONObject().put("execution_allowed", true))
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }

    @Test fun rejectsModelOutputPromotedToAuthority() {
        val packet = validPacket()
        packet.put("trust", JSONObject()
            .put("source_content", "untrusted")
            .put("model_or_tool_output_is_authority", true)
            .put("executable_instructions", false)
        )
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }

    @Test fun acceptsCredentialFreeHttpsWebsiteOriginsBeyondTheFirstIntegration() {
        val packet = validPacket()
        packet.put("target", JSONObject().put("kind", "website").put("locator", "https://example.com/"))
        assertEquals(
            "example.com",
            java.net.URI(ReaAssimilationPacketStore.validatePacket(packet.toString())
                .getJSONObject("target").getString("locator")).host
        )
    }

    @Test fun rejectsInsecureCredentialedOrNonstandardHttpsTargets() {
        val insecure = validPacket()
        insecure.put("target", JSONObject().put("kind", "website").put("locator", "http://neomas.app/"))
        val credentialed = validPacket()
        credentialed.put("target", JSONObject().put("kind", "website").put("locator", "https://user:pass@example.com/"))
        val nonstandardPort = validPacket()
        nonstandardPort.put("target", JSONObject().put("kind", "website").put("locator", "https://example.com:8443/"))
        assertTrue(runCatching { ReaAssimilationPacketStore.validatePacket(insecure.toString()) }.isFailure)
        assertTrue(runCatching { ReaAssimilationPacketStore.validatePacket(credentialed.toString()) }.isFailure)
        assertTrue(runCatching { ReaAssimilationPacketStore.validatePacket(nonstandardPort.toString()) }.isFailure)
    }

    @Test fun acceptsResearchPaperWithCapturedContentDigest() {
        val packet = validPacket()
        packet.put("target", JSONObject()
            .put("kind", "research-paper")
            .put("locator", "https://example.org/paper")
            .put("artifact_sha256", "e".repeat(64))
        )
        assertEquals("research-paper", ReaAssimilationPacketStore.validatePacket(packet.toString())
            .getJSONObject("target").getString("kind"))
    }

    @Test fun acceptsHashedAndroidArtifactWithUntrustedEvidenceOnly() {
        val packet = validPacket()
        packet.put("target", JSONObject()
            .put("kind", "android-apk")
            .put("locator", "sha256:" + "c".repeat(64))
            .put("artifact_sha256", "c".repeat(64))
        )
        val accepted = ReaAssimilationPacketStore.validatePacket(packet.toString())
        assertEquals("android-apk", accepted.getJSONObject("target").getString("kind"))
    }

    @Test fun rejectsConflictingLocatorAndArtifactDigests() {
        val packet = validPacket()
        packet.put("target", JSONObject()
            .put("kind", "android-apk")
            .put("locator", "sha256:" + "c".repeat(64))
            .put("sha256", "d".repeat(64))
        )
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }

    @Test fun acceptsPinnedSourceRepositoryCommit() {
        val packet = validPacket()
        packet.put("target", JSONObject()
            .put("kind", "source-repository")
            .put("locator", "https://github.com/example/project")
            .put("revision", "d".repeat(40))
        )
        val accepted = ReaAssimilationPacketStore.validatePacket(packet.toString())
        assertEquals("source-repository", accepted.getJSONObject("target").getString("kind"))
    }

    @Test fun acceptsEvidenceOnlyPacketWithoutCapabilityProposals() {
        val packet = validPacket()
        packet.put("capability_candidates", JSONArray())
        packet.put("adaptation_plan", JSONObject()
            .put("owner_review_required", true)
            .put("execution_allowed", false)
            .put("proposal_ids", JSONArray())
        )
        val accepted = ReaAssimilationPacketStore.validatePacket(packet.toString())
        assertEquals(0, accepted.getJSONArray("capability_candidates").length())
        assertEquals(0, accepted.getJSONObject("adaptation_plan").getJSONArray("proposal_ids").length())
    }

    @Test fun acceptsExternalEvidenceReferencesWithoutPromotingThemToIncludedRecords() {
        val packet = validPacket()
        packet.put("external_evidence_refs", JSONArray().put("ev_" + "f".repeat(64)))
        val accepted = ReaAssimilationPacketStore.validatePacket(packet.toString())
        assertEquals(1, accepted.getJSONArray("external_evidence_refs").length())
    }

    @Test fun rejectsArtifactTargetsWithoutImmutableIdentity() {
        val packet = validPacket()
        packet.put("target", JSONObject()
            .put("kind", "android-apk")
            .put("locator", "https://example.org/app.apk")
        )
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }

    @Test fun rejectsMismatchedEvidenceReferences() {
        val packet = validPacket()
        packet.put("evidence_refs", JSONArray().put("ev_" + "f".repeat(64)))
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }

    @Test fun acceptsCompactRawResultReferencesWithDigestAndSafeArchiveEntry() {
        val packet = validPacket()
        packet.put("raw_results", JSONArray().put(JSONObject()
            .put("tool", "inspect_android_package")
            .put("raw_result_sha256", "a".repeat(64))
            .put("artifact_entry", "friday.rea.json")
        ))
        assertEquals(
            1,
            ReaAssimilationPacketStore.validatePacket(packet.toString())
                .getJSONArray("raw_results").length()
        )
    }

    @Test fun rejectsRawResultReferencesWithUnsafeArchiveEntries() {
        val packet = validPacket()
        packet.put("raw_results", JSONArray().put(JSONObject()
            .put("tool", "inspect_android_package")
            .put("raw_result_sha256", "a".repeat(64))
            .put("artifact_entry", "../secrets.txt")
        ))
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }

    @Test fun rejectsPacketsWithoutCanonicalEvidence() {
        val packet = validPacket()
        packet.put("evidence_records", JSONArray())
        assertTrue(runCatching {
            ReaAssimilationPacketStore.validatePacket(packet.toString())
        }.isFailure)
    }
}
