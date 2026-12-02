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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Resident handles are lifecycle tokens; the configured Strata model ID is remote. */
class ResidentTierLoadTest {
    @Test
    fun `resident tier becomes available only after Strata identity verification`() = runBlocking {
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

            val resident = manager.request(OrganRole.RESIDENT, task = "strata-resident.bootstrap")

            assertTrue("the lifecycle handle has a stable logical ID", resident.modelId.isNotBlank())
            assertTrue("the resident handle is available only after remote identity verification", backend.isAvailable(resident))
            assertEquals("loading a handle verifies status without generating a chat turn", 0, fake.chatRequests)
        }
    }
}
