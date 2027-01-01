package ai.friday.assistant.cloud

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmniRouteCloudProviderTest {
    private class Credentials(
        private val baseUrl: String?,
        private val apiKey: String?
    ) : OmniRouteCredentialSource {
        override fun readBaseUrl(): String? = baseUrl
        override fun readApiKey(): String? = apiKey
    }

    @Test
    fun `uses subscription only route and bearer credential`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"omni_req_1","model":"provider/model","choices":[{"message":{"content":"{\"files\":[],\"summary\":\"No safe change.\"}"}}],"usage":{"prompt_tokens":21,"completion_tokens":9}}"""
                )
        )
        server.start()
        try {
            val provider = OmniRouteCloudProvider(
                credentials = Credentials(server.url("/").toString(), "omni-test-api-key-1234567890")
            )
            assertTrue(provider.isAvailable)
            val result = provider.generate("Create a bounded candidate.")
            assertTrue(result is CloudResult.Success)
            result as CloudResult.Success
            assertEquals("omni_req_1", result.requestId)
            assertEquals("provider/model", result.model)
            assertEquals(21, result.usage?.inputTokens)
            assertEquals(9, result.usage?.outputTokens)

            val request = server.takeRequest()
            assertEquals("Bearer omni-test-api-key-1234567890", request.getHeader("Authorization"))
            assertEquals("/v1/chat/completions", request.path)
            val body = request.body.readUtf8()
            assertTrue(body.contains("\"model\":\"auto/subscription\""))
            assertTrue(body.contains("Create a bounded candidate."))
            assertFalse(body.contains("omni-test-api-key-1234567890"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `preferred ChatGPT plan route does not start the embedded OmniRoute runtime`() {
        var runtimeStartChecks = 0
        val chatGpt = object : CloudProvider {
            override val id = "openai-chatgpt-plan"
            override val isAvailable = true
            override fun generate(prompt: String) = CloudResult.Success("candidate", id)
        }
        val omniRoute = OmniRouteCloudProvider(
            credentials = Credentials("http://127.0.0.1:20128", "omni-test-api-key-1234567890"),
            runtimeReady = { runtimeStartChecks++; false }
        )
        val router = CloudModelRouter(
            providers = listOf(chatGpt, omniRoute),
            preferredProviderId = chatGpt.id
        )

        val result = router.generate("Build one public candidate.", "friday_builder")

        assertTrue(result is CloudResult.Success)
        assertEquals(0, runtimeStartChecks)
    }


    @Test
    fun `ChatGPT plan quota lazily starts OmniRoute only when failover selects it`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"id":"omni_fallback","model":"subscription-model","choices":[{"message":{"content":"fallback candidate"}}]}"""
                )
        )
        server.start()
        try {
            var runtimeStarts = 0
            val chatGptDelegate = object : CloudProvider {
                override val id = "openai-chatgpt-plan"
                override fun generate(prompt: String) =
                    CloudResult.Failure(id, "plan quota reached", rateLimited = true, fallbackAllowed = false)
            }
            val chatGpt = ChatGPTPlanBuilderCloudProvider(
                delegate = chatGptDelegate,
                backgroundConsentEnabled = { true },
                planUsageAuthorized = { true }
            )
            val omniRoute = OmniRouteCloudProvider(
                credentials = Credentials(server.url("/").toString(), "omni-test-api-key-1234567890"),
                runtimeReady = { runtimeStarts++; true }
            )
            val router = CloudModelRouter(
                providers = listOf(chatGpt, omniRoute),
                preferredProviderId = chatGpt.id
            )

            val result = router.generate("Build one public candidate.", "friday_builder")

            assertTrue(result is CloudResult.Success)
            assertEquals(omniRoute.id, (result as CloudResult.Success).providerId)
            assertEquals(1, runtimeStarts)
            assertEquals("/v1/chat/completions", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `missing credentials do not advertise the provider or make a request`() {
        val server = MockWebServer()
        server.start()
        try {
            val provider = OmniRouteCloudProvider(Credentials(server.url("/").toString(), null))
            assertFalse(provider.isAvailable)
            val result = provider.generate("Task")
            assertTrue(result is CloudResult.Failure)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `subscription quota exhaustion is resumable and never authorizes paid fallback`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(503).setBody("provider details are private"))
        server.start()
        try {
            val result = OmniRouteCloudProvider(
                Credentials(server.url("/").toString(), "omni-test-api-key-1234567890")
            ).generate("Task")
            assertTrue(result is CloudResult.Failure)
            result as CloudResult.Failure
            assertTrue(result.rateLimited)
            assertFalse("quota exhaustion must not trigger an unclassified or paid provider fallback", result.fallbackAllowed)
            assertFalse(result.reason.contains("provider details are private"))
        } finally {
            server.shutdown()
        }
    }


    @Test
    fun `empty subscription pool gives actionable guidance without leaking upstream details or allowing fallback`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"error":{"message":"private upstream diagnostic","code":"model_not_found"},"diagnostics":{"terminalReason":"no_executable_targets"}}"""
                )
        )
        server.start()
        try {
            val result = OmniRouteCloudProvider(
                Credentials(server.url("/").toString(), "omni-test-api-key-1234567890")
            ).generate("Task")
            assertTrue(result is CloudResult.Failure)
            result as CloudResult.Failure
            assertTrue(result.reason.contains("No local provider is configured"))
            assertTrue(result.reason.contains("zero-vendor-account policy"))
            assertTrue(result.reason.contains("local ModelManager is not yet connected"))
            assertFalse(result.reason.contains("private upstream diagnostic"))
            assertFalse(result.fallbackAllowed)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `payment required never falls back to billed model routes`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(402).setBody("payment required"))
        server.start()
        try {
            val result = OmniRouteCloudProvider(
                Credentials(server.url("/").toString(), "omni-test-api-key-1234567890")
            ).generate("Task")
            assertTrue(result is CloudResult.Failure)
            result as CloudResult.Failure
            assertFalse(result.fallbackAllowed)
            assertFalse(result.rateLimited)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `generic upstream server failure never authorizes a different provider`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(500).setBody("internal provider details"))
        server.start()
        try {
            val result = OmniRouteCloudProvider(
                Credentials(server.url("/").toString(), "omni-test-api-key-1234567890")
            ).generate("Task")
            assertTrue(result is CloudResult.Failure)
            result as CloudResult.Failure
            assertFalse("unknown provider failure must not authorize a possibly billable fallback", result.fallbackAllowed)
            assertFalse(result.rateLimited)
            assertFalse(result.reason.contains("internal provider details"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `unhealthy embedded runtime is rejected before transmission`() {
        val provider = OmniRouteCloudProvider(
            Credentials("http://127.0.0.1:20128", "omni-test-api-key-1234567890"),
            runtimeReady = { false }
        )
        val result = provider.generate("Task")
        assertTrue(result is CloudResult.Failure)
        assertTrue((result as CloudResult.Failure).reason.contains("embedded OmniRoute runtime"))
    }

    @Test
    fun `non tls remote endpoints are rejected before transmission`() {
        val provider = OmniRouteCloudProvider(
            Credentials("http://example.com:20128", "omni-test-api-key-1234567890")
        )
        assertFalse(provider.isAvailable)
        val result = provider.generate("Task")
        assertTrue(result is CloudResult.Failure)
    }

    @Test
    fun `https remote endpoints are rejected because OmniRoute must be embedded`() {
        assertFalse(OmniRouteCredentialStore.validBaseUrl("https://gateway.example.com"))
        assertFalse(OmniRouteCredentialStore.validBaseUrl("http://10.0.2.2:20128"))
        assertEquals("http://127.0.0.1:20128", OmniRouteCredentialStore.DEFAULT_BASE_URL)
    }
}
