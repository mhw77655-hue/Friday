package ai.friday.assistant.launchsurvival

import ai.friday.assistant.cloud.FakeStrataServer
import ai.friday.assistant.cloud.MutableStrataConnectionSource
import ai.friday.assistant.cloud.StrataCloudProvider
import ai.friday.assistant.cloud.StrataConnectionConfig
import ai.friday.assistant.failure.FailureCategory
import ai.friday.assistant.failure.FailureReport
import ai.friday.assistant.failure.FailureSeverity
import ai.friday.assistant.failure.FailureSurface
import ai.friday.assistant.model.ModelBackendConfig
import ai.friday.assistant.model.StrataModelBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * A failing organ does not kill the body. The remote inference host is an
 * external dependency: an unverified host becomes an unavailable handle,
 * never an uncaught exception or a fabricated successful load.
 */
class FailingOrganContainmentTest {
    @Test
    fun `a synthesis-loop failure is contained and recorded while the loop keeps serving`() = runBlocking {
        val surface = FailureSurface()
        val processed = AtomicInteger(0)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val reports = java.util.Collections.synchronizedList(mutableListOf<FailureReport>())
        val job = scope.launch {
            for (segment in listOf("boom", "ok-1", "ok-2")) {
                try {
                    if (segment == "boom") throw IllegalStateException("synthesis exploded")
                    processed.incrementAndGet()
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    reports.add(
                        FailureReport(
                            subsystem = "STREAMING_TTS",
                            operation = "synthesize-segment",
                            severity = FailureSeverity.ERROR,
                            category = FailureCategory.TTS,
                            message = "Streaming TTS segment synthesis threw and was contained",
                            source = "StreamingTts",
                            cause = "${t.javaClass.simpleName}: ${t.message}"
                        )
                    )
                }
            }
        }
        job.join()
        scope.cancel()

        assertEquals("the loop kept serving after the failure", 2, processed.get())
        assertEquals("the failure was recorded, not swallowed", 1, reports.size)
        assertTrue(reports[0].cause!!.contains("IllegalStateException"))
        val event = surface.report(reports[0])
        assertEquals(FailureSeverity.ERROR, event.severity)
        assertFalse(event.userMessage.isNullOrBlank())
    }

    @Test
    fun `an unverified inference host degrades to an unavailable handle instead of throwing`() = runBlocking {
        FakeStrataServer(serviceName = "not-strata").use { fake ->
            val source = MutableStrataConnectionSource().apply {
                config = StrataConnectionConfig(fake.endpoint, "friday-model", "test-key-12345678")
            }
            val backend = StrataModelBackend(StrataCloudProvider(source))
            val handle = backend.loadModel(ModelBackendConfig(modelId = "resident"))

            assertEquals("resident", handle.modelId)
            assertTrue("the handle remains tracked for recovery", backend.isLoaded(handle))
            assertFalse("a non-Strata endpoint must never be marked available", backend.isAvailable(handle))
            assertEquals("user context is not sent to an unverified endpoint", 0, fake.chatRequests)
        }
    }
}
