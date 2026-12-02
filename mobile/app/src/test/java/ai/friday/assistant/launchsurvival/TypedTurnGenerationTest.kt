package ai.friday.assistant.launchsurvival

import ai.friday.assistant.cloud.FakeStrataServer
import ai.friday.assistant.cloud.MutableStrataConnectionSource
import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.cloud.StrataConnectionConfig
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.ResourceGovernor
import ai.friday.assistant.model.StrataModelBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A typed turn reaches the verified Strata chat-completions endpoint. */
class TypedTurnGenerationTest {
    @Test
    fun `one typed turn returns generated text through the Strata model path`() = runBlocking {
        FakeStrataServer(modelName = "friday-model").use { fake ->
            val source = MutableStrataConnectionSource().apply {
                config = StrataConnectionConfig(fake.endpoint, "friday-model", "test-key-12345678")
            }
            val backend = StrataModelBackend(StrataCloudProvider(source))
            val manager = ModelManager(
                context = null,
                scope = CoroutineScope(Dispatchers.IO),
                backend = backend,
                resourceGovernor = ResourceGovernor(),
                autoSweep = false
            )

            val resident = manager.request(OrganRole.RESIDENT, task = "strata-typed-turn")
            assertTrue("the lifecycle handle has a stable logical ID", resident.modelId.isNotBlank())
            assertTrue(backend.isAvailable(resident))

            manager.noteTurnServe(resident)
            manager.send("hello Friday")

            var waited = 0
            while (manager.lastReply.value.isBlank() && waited < 5_000) {
                delay(50)
                waited += 50
            }

            assertEquals("verified Strata response", manager.lastReply.value)
            assertTrue("generation reached the verified Strata server", fake.chatRequests >= 1)
            assertEquals("friday-model", fake.lastChatModel)
        }
    }
}
