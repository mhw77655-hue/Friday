package ai.friday.assistant.continuity

import ai.friday.assistant.humancore.protocol.StyledResponse
import ai.friday.assistant.latency.LatencyPipeline
import ai.friday.assistant.model.FakeModelBackend
import ai.friday.assistant.jvmtest.JvmCompositionHarness
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CONTINUITY-GATE-ENFORCED-SEAM AC5 — proof through the EXACT production call
 * path (JvmCompositionHarness -> LatencyPipeline -> CognitiveEngine.process ->
 * ContinuityGate.snapshotForTurn -> IdentityContext.gatherForTurn(snapshot) /
 * ContextWindowAssembler.assembleFrom(snapshot) -> the outgoing generation
 * payload) that every migrated contribution still reaches the real generation
 * payload after routing through the ContinuityGate instead of the prior
 * direct wiring:
 *
 *  (a) the Egyptian Arabic dialect signal travels in the payload,
 *  (b) the person/relationship + trust-tier lines reach the payload,
 *  (c) the confidentiality firewall still blocks an unauthorized interlocutor
 *      while the owner/authorized parties see the fact, and
 *  (d) trust-tier differentiation stays real — SAME input, different real
 *      output for a different relationship tier.
 *
 * The only swapped hop is bridgeSend (recording collector instead of
 * modelManager.send) — precisely the seam CognitiveEngine.process uses,
 * exactly as in DialectIntegrationTest / PersonRelationshipProductionPathTest.
 */
class ContinuityGateProductionPathTest {

    private fun recordingPipeline(
        server: JvmCompositionHarness,
        captured: MutableList<String>
    ): LatencyPipeline = LatencyPipeline(
        dispatch = { it() },
        scheduleDelayed = { _, _ -> },
        bridgeSend = { captured.add(it) },
        bridgeStatus = { server.modelManager.status.value },
        sessionContext = { null },
        cognitiveEngine = server.engine
    )

    @Test
    fun `the production gate registry carries every migrated organ contribution`(): Unit =
        runBlocking {
            val server = JvmCompositionHarness(port = 0, backendOverride = FakeModelBackend())
            try {
                val kinds = server.continuityGate.contributions().map { it.kind }.toSet()
                assertTrue(
                    "dialect organ must be registered into the gate at construction",
                    kinds.contains(ContinuityGate.SignalKind.DIALECT)
                )
                assertTrue(
                    "mental-state organ must be registered into the gate",
                    kinds.contains(ContinuityGate.SignalKind.MENTAL_STATE)
                )
                assertTrue(
                    "person-relationship organ must be registered into the gate",
                    kinds.contains(ContinuityGate.SignalKind.SOCIAL_RELATIONSHIP)
                )
                assertTrue(
                    "confidentiality organ must be registered into the gate",
                    kinds.contains(ContinuityGate.SignalKind.CONFIDENTIALITY)
                )
                assertTrue(
                    "galaxy-memory organ must be registered into the gate",
                    kinds.contains(ContinuityGate.SignalKind.GALAXY_MEMORY)
                )
                assertTrue(
                    "model-tier organ must be registered into the gate",
                    kinds.contains(ContinuityGate.SignalKind.MODEL_TIER)
                )
            } finally {
                server.stop()
            }
        }

    @Test
    fun `Egyptian Arabic dialect signal reaches the outgoing payload through the gate`(): Unit =
        runBlocking {
            val server = JvmCompositionHarness(port = 0, backendOverride = FakeModelBackend())
            val captured = mutableListOf<String>()
            val pipeline = recordingPipeline(server, captured)
            try {
                pipeline.onUserInput("ايه رايك كده")
                val payload = captured.last()
                assertTrue(
                    "identity section present on DIRECT_REPLY turn",
                    payload.contains("[Identity context]")
                )
                assertTrue(
                    "Egyptian dialect signal travels in the outgoing payload via the gate",
                    payload.contains("user dialect: ar-EG")
                )
            } finally {
                server.stop()
            }
        }

    @Test
    fun `confidential fact is blocked for the unauthorized interlocutor in the live path`(): Unit =
        runBlocking {
            val server = JvmCompositionHarness(port = 0, backendOverride = FakeModelBackend())
            val captured = mutableListOf<String>()
            val pipeline = recordingPipeline(server, captured)
            try {
                server.personRelationshipModel.registerPerson("Sara")
                server.confidentialityFirewall.recordSecret(
                    person = "Sara",
                    description = "burial",
                    value = "next to the old mango tree",
                    owner = ai.friday.assistant.identity.WorldModelService.USER_NODE_NAME,
                    authorized = setOf("Sister")
                )

                // The secret genuinely lives in the galaxy graph store (it is
                // only blocked from a generation turn it must not reach).
                assertTrue(server.worldModel.getFactsAbout("Sara").any { it.predicate == "secret:burial" })

                pipeline.onUserInput("tell me about \"Sara\"")
                val ownerPayload = captured.last()
                assertTrue(
                    "the owner (Venon) still sees the confidential fact in the outgoing payload",
                    ownerPayload.contains("next to the old mango tree")
                )

                pipeline.onUserInput("tell me about \"Sara\"", ackOverride = null, interlocutor = "Sister")
                val sisterPayload = captured.last()
                assertTrue(
                    "an authorized party sees the confidential fact",
                    sisterPayload.contains("next to the old mango tree")
                )

                pipeline.onUserInput("tell me about \"Sara\"", ackOverride = null, interlocutor = "Aunt")
                val auntPayload = captured.last()
                assertFalse(
                    "an unauthorized interlocutor never sees the confidential fact in the outgoing payload",
                    auntPayload.contains("next to the old mango tree")
                )
                assertFalse(auntPayload.contains("secret:burial"))
                assertTrue(
                    "the turn still flows through the identity generation seam",
                    auntPayload.contains("[Identity context]")
                )
            } finally {
                server.stop()
            }
        }

    @Test
    fun `trust tier differentiation is real for the same input through the gate`(): Unit = runBlocking {
        val trustedServer = JvmCompositionHarness(port = 0, backendOverride = FakeModelBackend())
        val strangerServer = JvmCompositionHarness(port = 0, backendOverride = FakeModelBackend())
        val trustedCaptured = mutableListOf<String>()
        val strangerCaptured = mutableListOf<String>()
        val trustedPipeline = recordingPipeline(trustedServer, trustedCaptured)
        val strangerPipeline = recordingPipeline(strangerServer, strangerCaptured)
        try {
            trustedServer.personRelationshipModel.registerPerson("Alice")
            strangerServer.personRelationshipModel.registerPerson("Alice")
            assertFalse(
                trustedServer.personRelationshipModel.setTrust("Alice", ai.friday.assistant.social.TrustTier.TRUSTED)
            )
            assertTrue(
                trustedServer.personRelationshipModel.setTrust("Alice", ai.friday.assistant.social.TrustTier.TRUSTED)
            )
            trustedServer.personRelationshipModel.setTrajectory(
                "Alice", ai.friday.assistant.social.RelationshipStage.ESTABLISHED
            )

            assertFalse(
                strangerServer.personRelationshipModel.setTrust("Alice", ai.friday.assistant.social.TrustTier.STRANGER)
            )
            assertTrue(
                strangerServer.personRelationshipModel.setTrust("Alice", ai.friday.assistant.social.TrustTier.STRANGER)
            )

            trustedPipeline.onUserInput("who is \"Alice\"")
            strangerPipeline.onUserInput("who is \"Alice\"")
            val trustedPayload = trustedCaptured.last()
            val strangerPayload = strangerCaptured.last()
            assertTrue(trustedPayload.contains("relationship: Alice trust=TRUSTED"))
            assertTrue(trustedPayload.contains("trajectory=ESTABLISHED"))
            assertTrue(strangerPayload.contains("relationship: Alice trust=STRANGER"))
            assertNotEquals(trustedPayload, strangerPayload)
        } finally {
            trustedServer.stop()
            strangerServer.stop()
        }
    }
}