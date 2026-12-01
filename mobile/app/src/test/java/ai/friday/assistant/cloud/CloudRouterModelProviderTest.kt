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

        val health = adapter.health()
        val result = adapter.generate(
            GenerateRequest(messages = listOf(Message(MessageRole.USER, "hello Friday")))
        )

        assertEquals(ModelProviderType.CLOUD, adapter.providerType)
        assertTrue(adapter.isConfigured)
        assertTrue(health.isHealthy)
        assertTrue(health.modelLoaded)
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
    fun `cloud model lifecycle is stateless and configuration-aware`() = runBlocking {
        val adapter = CloudRouterModelProvider(CloudModelRouter(emptyList()))
        assertFalse(adapter.load(ai.friday.assistant.model.LoadRequest("claude")).success)
        assertTrue(adapter.unload(ai.friday.assistant.model.UnloadRequest("claude")).success)
    }
}
