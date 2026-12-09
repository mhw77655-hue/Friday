package ai.friday.assistant.cloud

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KiloAnonymousCloudProviderTest {
    @Test
    fun freeRouterUsesNoCredentialsAndReturnsCandidate() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":"kilo-1","model":"google/gemma-4-26b-a4b-it:free","choices":[{"message":{"content":"{\"title\":\"candidate\",\"files\":[]}"}}],"usage":{"prompt_tokens":20,"completion_tokens":10}}"""
            )
        )
        server.start()
        try {
            val provider = KiloAnonymousCloudProvider(endpoint = server.url("/api/v1/chat/completions").toString())
            val result = provider.generate("Public repository task.")
            assertTrue(result is CloudResult.Success)
            val success = result as CloudResult.Success
            assertEquals("kilo-anonymous-free", success.providerId)
            assertTrue(success.model!!.endsWith(":free"))
            assertTrue(success.text.contains("candidate"))
            val request = server.takeRequest()
            assertEquals(null, request.getHeader("Authorization"))
            assertTrue(request.body.readUtf8().contains(KiloAnonymousCloudProvider.FREE_MODEL))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun anonymousRateLimitIsRetryableAndDoesNotSwitchToPaidAuth() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":"rate limit"}"""))
        server.start()
        try {
            val provider = KiloAnonymousCloudProvider(
                endpoint = server.url("/api/v1/chat/completions").toString(),
                nowMs = { 1_000L }
            )
            val result = provider.generate("Public repository task.")
            assertTrue(result is CloudResult.Failure)
            val failure = result as CloudResult.Failure
            assertTrue(failure.rateLimited)
            assertTrue(failure.fallbackAllowed)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun paidOrAuthenticatedAccessRejectionIsNotRetriedWithCredentials() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(402).setBody("""{"error":"payment required"}"""))
        server.start()
        try {
            val provider = KiloAnonymousCloudProvider(endpoint = server.url("/api/v1/chat/completions").toString())
            val result = provider.generate("Public repository task.")
            assertTrue(result is CloudResult.Failure)
            assertFalse((result as CloudResult.Failure).fallbackAllowed)
            assertEquals(null, server.takeRequest().getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }
}
