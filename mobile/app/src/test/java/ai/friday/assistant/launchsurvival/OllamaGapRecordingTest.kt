package ai.friday.assistant.launchsurvival

import ai.friday.assistant.cloud.FakeStrataServer
import ai.friday.assistant.cloud.MutableStrataConnectionSource
import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.cloud.StrataConnectionConfig
import ai.friday.assistant.failure.FailureSurface
import ai.friday.assistant.failure.RecoveryResult
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.ResourceGovernor
import ai.friday.assistant.model.StrataModelBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrataGapRecordingTest {
    @Test
    fun `retries while Strata is down record one gap and recovery closes it`() = runBlocking {
        val source = MutableStrataConnectionSource()
        val surface = FailureSurface()
        val manager = ModelManager(
            context = null,
            scope = CoroutineScope(Dispatchers.IO),
            backend = StrataModelBackend(StrataCloudProvider(source)),
            resourceGovernor = ResourceGovernor(),
            failureSurface = surface,
            autoSweep = false
        )

        repeat(3) { manager.request(OrganRole.RESIDENT, task = "strata-gap-recording") }
        assertEquals("one unavailable host is one failure episode", 1, surface.currentFailures.value.size)
        assertEquals(1L, surface.totalFailureCount)
        val gap = surface.currentFailures.value.single()
        assertEquals("MODEL", gap.subsystem)

        FakeStrataServer().use { server ->
            source.config = StrataConnectionConfig(server.endpoint, "friday-model", "test-key-12345678")
            assertNotNull(manager.request(OrganRole.RESIDENT, task = "strata-gap-recording.recover"))
            val recovery = surface.recentRecoveryEvents.value.lastOrNull()
            assertNotNull("a successful host verification should be recorded as recovery", recovery)
            assertEquals(gap.key, recovery!!.aggregateKey)
            assertEquals(RecoveryResult.SUCCESS, recovery.result)
            assertFalse(surface.currentFailures.value.any { it.key == gap.key })
        }
    }
}
