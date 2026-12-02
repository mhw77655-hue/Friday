package ai.friday.assistant.launchsurvival

import ai.friday.assistant.anchor.AnchorEngine
import ai.friday.assistant.cloud.FakeStrataServer
import ai.friday.assistant.cloud.MutableStrataConnectionSource
import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.cloud.StrataConnectionConfig
import ai.friday.assistant.model.CognitiveAdmissionPolicy
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.ResourceGovernor
import ai.friday.assistant.model.StrataModelBackend
import ai.friday.assistant.model.MODEL_SERVER_UNREACHABLE_REPLY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrataHostDownSurvivalTest {
    private fun managerFor(source: MutableStrataConnectionSource): ModelManager =
        ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.IO),
            backend = StrataModelBackend(StrataCloudProvider(source)),
            resourceGovernor = ResourceGovernor(),
            autoSweep = false
        )

    @Test
    fun `anchor and model request survive while Strata is unavailable`() = runBlocking {
        val source = MutableStrataConnectionSource()
        val manager = managerFor(source)
        val anchor = AnchorEngine(manager, CognitiveAdmissionPolicy())

        assertNotNull(anchor.anchor())
        assertNotNull(manager.request(OrganRole.RESIDENT, task = "strata-host-down.anchor"))
        assertFalse("an unavailable remote host must not be represented as a held model", anchor.anchorHeld())
    }

    @Test
    fun `typed turn reports the actual unavailable Strata host without crashing`() = runBlocking {
        val source = MutableStrataConnectionSource()
        val manager = managerFor(source)
        val handle = manager.request(OrganRole.RESIDENT, task = "strata-host-down.turn")
        manager.noteTurnServe(handle)
        manager.send("hello Friday")

        var waited = 0
        while (manager.lastReply.value.isBlank() && waited < 5_000) {
            delay(50)
            waited += 50
        }
        val reply = manager.lastReply.value
        assertTrue("the turn must complete with an explicit explanation", reply.isNotBlank())
        assertTrue(reply.contains("Strata", ignoreCase = true))
        assertTrue(reply.contains("unavailable", ignoreCase = true))
        assertTrue(reply.contains(MODEL_SERVER_UNREACHABLE_REPLY.substringBefore(" I am still here")))
    }

    @Test
    fun `same manager recovers when a verified Strata host appears`() = runBlocking {
        val source = MutableStrataConnectionSource()
        val manager = managerFor(source)
        val anchor = AnchorEngine(manager, CognitiveAdmissionPolicy())

        anchor.anchor()
        assertFalse(anchor.anchorHeld())

        FakeStrataServer().use { server ->
            source.config = StrataConnectionConfig(server.endpoint, "friday-model", "test-key-12345678")
            anchor.anchor()
            assertTrue("the resident tier should become available after identity verification", anchor.anchorHeld())
        }
    }
}
