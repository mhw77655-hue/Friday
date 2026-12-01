package ai.friday.assistant.social

import ai.friday.assistant.humancore.protocol.StyledResponse
import ai.friday.assistant.latency.LatencyPipeline
import ai.friday.assistant.model.FakeModelBackend
import ai.friday.assistant.jvmtest.JvmCompositionHarness
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PERSON-RELATIONSHIP-MODEL-AND-CONFIDENTIALITY-FIREWALL AC6 — proof through
 * the EXACT production call path (JvmCompositionHarness -> LatencyPipeline ->
 * CognitiveEngine.process -> IdentityContext.gatherForTurn/Firewall ->
 * formatForPrompt -> the outgoing generation payload).
 *
 * (a) a confidential-to-one-person fact is not surfaced when the simulated
 *     interlocutor is unauthorized, and
 * (b) the trust-tier differentiated response is real — the SAME input produces
 *     different real output for a stranger-tier vs a known/trusted-tier
 *     relationship state.
 *
 * The only swapped hop is bridgeSend (recording collector instead of
 * modelManager.send) — precisely the seam CognitiveEngine.process uses,
 * exactly as in DialectIntegrationTest / IdentityInChatPipelineGroundTruthTest.
 */
class PersonRelationshipProductionPathTest {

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
                System.err.println("### AUNT SCOPE ###")
                System.err.println(auntPayload)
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
    fun `trust tier differentiation is real for the same input`(): Unit = runBlocking {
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
                "one relationship observation is retained but cannot rewrite the durable trust tier",
                trustedServer.personRelationshipModel.setTrust("Alice", TrustTier.TRUSTED)
            )
            assertEquals(TrustTier.STRANGER, trustedServer.personRelationshipModel.relationshipState("Alice").trustTier)
            assertTrue(
                "the second independent observation establishes the new trust tier",
                trustedServer.personRelationshipModel.setTrust("Alice", TrustTier.TRUSTED)
            )
            trustedServer.personRelationshipModel.setTrajectory("Alice", RelationshipStage.ESTABLISHED)

            assertFalse(strangerServer.personRelationshipModel.setTrust("Alice", TrustTier.STRANGER))
            assertTrue(strangerServer.personRelationshipModel.setTrust("Alice", TrustTier.STRANGER))

            trustedPipeline.onUserInput("who is \"Alice\"")
            strangerPipeline.onUserInput("who is \"Alice\"")
            val trustedPayload = trustedCaptured.last()
            val strangerPayload = strangerCaptured.last()

            assertTrue(
                "an accepted trusted relationship renders its trust tier",
                trustedPayload.contains("relationship: Alice trust=TRUSTED")
            )
            assertTrue(trustedPayload.contains("trajectory=ESTABLISHED"))
            assertTrue(
                "the same input in an independent production composition renders the stranger tier",
                strangerPayload.contains("relationship: Alice trust=STRANGER")
            )
            assertNotEquals("same input, different real output for a different trust tier",
                trustedPayload, strangerPayload)
        } finally {
            trustedServer.stop()
            strangerServer.stop()
        }
    }
}