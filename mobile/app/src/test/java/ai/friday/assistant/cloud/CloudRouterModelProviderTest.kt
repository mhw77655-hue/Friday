package ai.friday.assistant.cloud

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.FinishReason
import ai.friday.assistant.model.GenerateRequest
import ai.friday.assistant.model.Message
import ai.friday.assistant.model.MessageRole
import ai.friday.assistant.model.StreamEvent
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudRouterModelProviderTest {

    private class FakeProvider(
        override val id: String = "fake-cloud",
        private val result: (String) -> CloudResult
    ) : CloudProvider {
        var calls = 0
        var lastPrompt: String? = null
        var streamed = false
        override val supportsStreaming: Boolean get() = streamed

        override fun generate(prompt: String): CloudResult {
            calls++
            lastPrompt = prompt
            return result(prompt)
        }
    }

    @Test
    fun `configured cloud pool is a real conversation provider`() = runBlocking {
        val provider = FakeProvider { prompt ->
            CloudResult.Success(
                text = "Friday's reply",
                providerId = "fake-cloud",
                usage = CloudTokenUsage(inputTokens = 12, outputTokens = 4),
                model = "test-model"
            )
        }
        val adapter = CloudRouterModelProvider(CloudModelRouter(listOf(provider)))

        val healthBeforeRequest = adapter.health()
        val result = adapter.generate(
            GenerateRequest(messages = listOf(Message(MessageRole.USER, "hello Friday")))
        )
        val healthAfterRequest = adapter.health()

        assertEquals(ModelProviderType.CLOUD, adapter.providerType)
        assertTrue(adapter.isConfigured)
        assertFalse(healthBeforeRequest.isHealthy)
        assertFalse(healthBeforeRequest.modelLoaded)
        assertTrue(healthAfterRequest.isHealthy)
        assertTrue(healthAfterRequest.modelLoaded)
        assertEquals("Friday's reply", result.content)
        assertEquals(FinishReason.STOP, result.finishReason)
        assertEquals("test-model", result.model)
        assertEquals(16, adapter.tokenUsage().totalTokens)
        assertTrue(provider.lastPrompt.orEmpty().contains("hello Friday"))
    }

    @Test
    fun `empty cloud pool reports unavailable instead of fake success`() = runBlocking {
        val adapter = CloudRouterModelProvider(CloudModelRouter(emptyList()))

        val health = adapter.health()
        val result = adapter.generate(
            GenerateRequest(messages = listOf(Message(MessageRole.USER, "hello")))
        )

        assertFalse(adapter.isConfigured)
        assertFalse(health.isHealthy)
        assertFalse(health.modelLoaded)
        assertEquals(FinishReason.ERROR, result.finishReason)
        assertTrue(result.content.isEmpty())
    }

    @Test
    fun `stream emits a complete reply and terminal event`() = runBlocking {
        val provider = FakeProvider { prompt ->
            CloudResult.Success("streamed as one complete chunk", "fake-cloud")
        }
        val adapter = CloudRouterModelProvider(CloudModelRouter(listOf(provider)))
        val events = adapter.stream(
            GenerateRequest(messages = listOf(Message(MessageRole.USER, "hello")))
        ).toList()

        assertEquals(2, events.size)
        assertTrue(events[0] is StreamEvent.Token)
        assertTrue(events[1] is StreamEvent.Done)
        assertEquals("streamed as one complete chunk", (events[0] as StreamEvent.Token).content)
    }

    @Test
    fun `real provider deltas arrive before stream completion`() = runBlocking {
        val provider = object : CloudProvider {
            override val id = "streaming-cloud"
            override val supportsStreaming = true
            override fun generate(prompt: String) =
                CloudResult.Success("complete", id, model = "stream-model")
            override fun generateStreaming(prompt: String, onDelta: (String) -> Unit): CloudResult {
                onDelta("Friday ")
                onDelta("is here.")
                return CloudResult.Success("Friday is here.", id, model = "stream-model")
            }
        }
        val adapter = CloudRouterModelProvider(CloudModelRouter(listOf(provider)))
        val events = adapter.stream(
            GenerateRequest(messages = listOf(Message(MessageRole.USER, "hello")))
        ).toList()

        assertEquals(3, events.size)
        assertEquals("Friday ", (events[0] as StreamEvent.Token).content)
        assertEquals("Friday ", (events[0] as StreamEvent.Token).accumulated)
        assertEquals("is here.", (events[1] as StreamEvent.Token).content)
        assertEquals("Friday is here.", (events[1] as StreamEvent.Token).accumulated)
        assertTrue(events[2] is StreamEvent.Done)
        assertTrue(adapter.modelInfo().supportsStreaming)
    }

    @Test
    fun `partial provider failure does not splice a fallback answer`() = runBlocking {
        var fallbackCalls = 0
        val primary = object : CloudProvider {
            override val id = "primary"
            override val supportsStreaming = true
            override fun generate(prompt: String) = CloudResult.Failure(id, "offline", false)
            override fun generateStreaming(prompt: String, onDelta: (String) -> Unit): CloudResult {
                onDelta("partial")
                return CloudResult.Failure(id, "connection lost", false)
            }
        }
        val fallback = object : CloudProvider {
            override val id = "fallback"
            override fun generate(prompt: String): CloudResult {
                fallbackCalls++
                return CloudResult.Success("different answer", id)
            }
        }
        val router = CloudModelRouter(listOf(primary, fallback))
        val deltas = mutableListOf<String>()
        val result = router.submitStreaming(CloudReasoningRequest("hello"), deltas::add)

        assertFalse(result.succeeded)
        assertEquals(listOf("partial"), deltas)
        assertEquals(0, fallbackCalls)
        assertFalse(result.failures.last().fallbackAllowed)
    }

    @Test
    fun `cloud model lifecycle is stateless and configuration-aware`() = runBlocking {
        val adapter = CloudRouterModelProvider(CloudModelRouter(emptyList()))
        assertFalse(adapter.load(ai.friday.assistant.model.LoadRequest("claude")).success)
        assertTrue(adapter.unload(ai.friday.assistant.model.UnloadRequest("claude")).success)
    }
}
