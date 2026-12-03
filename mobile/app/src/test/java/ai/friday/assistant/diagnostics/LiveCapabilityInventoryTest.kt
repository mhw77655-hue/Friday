package ai.friday.assistant.diagnostics

import ai.friday.assistant.cognitive.capability.Availability
import ai.friday.assistant.cognitive.capability.CapabilityDescriptor
import ai.friday.assistant.cognitive.capability.CapabilityLifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCapabilityInventoryTest {
    @Test
    fun registeredCapabilityIsPresentButNotWorkflowVerified() {
        val descriptor = CapabilityDescriptor(
            id = "memory.read",
            name = "Memory read",
            category = "memory",
            dependencies = setOf("memory.store"),
            supportedOperations = setOf("read"),
            availability = Availability.ONLINE
        )
        val record = LiveCapabilityInventory.fromRegistryEntry(
            descriptor,
            CapabilityLifecycle.AVAILABLE,
            setOf("memory.read", "memory.store")
        )
        assertEquals(TruthImplementation.PRESENT, record.implementation)
        assertEquals(TruthWiring.CONNECTED, record.wiring)
        assertEquals(TruthRuntime.IDLE, record.runtime)
        assertEquals(TruthProvenance.UNKNOWN, record.provenance)
        assertEquals(TruthVerification.NOT_TESTED, record.verification)
        assertEquals(TruthOffline.OFFLINE_UNTESTED, record.offline)
    }

    @Test
    fun missingDependencyIsPartialAndRunningLifecycleIsActive() {
        val descriptor = CapabilityDescriptor(
            id = "voice.output",
            name = "Voice output",
            category = "voice",
            dependencies = setOf("audio.focus", "tts.engine")
        )
        val record = LiveCapabilityInventory.fromRegistryEntry(
            descriptor,
            CapabilityLifecycle.RUNNING,
            setOf("voice.output", "audio.focus")
        )
        assertEquals(TruthWiring.PARTIAL, record.wiring)
        assertEquals(1, record.missingDependencyCount)
        assertEquals(TruthRuntime.ACTIVE, record.runtime)
    }

    @Test
    fun failedLifecycleIsNotReportedAsHealthy() {
        val descriptor = CapabilityDescriptor(id = "memory.write", name = "Memory write", category = "memory")
        val record = LiveCapabilityInventory.fromRegistryEntry(
            descriptor,
            CapabilityLifecycle.FAILED,
            setOf("memory.write")
        )
        assertEquals(TruthRuntime.FAILED, record.runtime)
    }

    @Test
    fun buildAttestationIdentifiesVariantWithoutClaimingComponentProvenance() {
        val release = LiveBuildAttestation.fromBuildEvidence(
            debuggable = false,
            applicationId = "ai.friday.assistant",
            sourceRevision = "a".repeat(40)
        )
        assertEquals("RELEASE", release.buildVariant)
        assertFalse(release.debuggable)
        assertFalse(release.componentProvenanceAttested)
        assertEquals("a".repeat(40), release.sourceRevision)

        val debug = LiveBuildAttestation.fromBuildEvidence(
            debuggable = true,
            applicationId = "ai.friday.assistant",
            sourceRevision = "unknown"
        )
        assertEquals("DEBUG", debug.buildVariant)
        assertEquals("unknown", debug.sourceRevision)
        assertFalse(debug.componentProvenanceAttested)
    }

    @Test
    fun jsonNeverPromotesPresenceOrUnknownProvenanceToVerification() {
        val record = LiveCapabilityRecord(
            id = "capability.test",
            implementation = TruthImplementation.PRESENT,
            wiring = TruthWiring.CONNECTED,
            runtime = TruthRuntime.IDLE
        )
        val json = LiveCapabilityInventory(
            capturedAtEpochMs = 10L,
            sourceRevision = "a".repeat(40),
            engineState = "READY",
            registryPresent = true,
            records = listOf(record)
        ).toJson()
        val first = json.getJSONArray("records").getJSONObject(0)
        assertEquals("UNKNOWN", first.getString("provenance"))
        assertEquals("NOT_TESTED", first.getString("verification"))
        assertFalse(json.getJSONObject("truth_policy").getBoolean("presence_means_workflow_verified"))
        assertTrue(json.getJSONObject("truth_policy").getBoolean("unknown_provenance_means_fake").not())
    }
}
