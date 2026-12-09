package ai.friday.assistant.cloud

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OvhAnonymousCloudProviderTest {
    @Test
    fun sendsPublicBuilderPromptWithoutCredentialsAndParsesCandidate() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":"req-1","model":"gpt-oss-120b","choices":[{"message":{"content":"{\"title\":\"safe change\",\"files\":[]}"}}],"usage":{"prompt_tokens":12,"completion_tokens":8}}"""
            )
        )
        server.start()
        try {
            val provider = OvhAnonymousCloudProvider(endpoint = server.url("/v1/chat/completions").toString())
            val result = provider.generate("Public repository task. No credentials.")
            assertTrue(result is CloudResult.Success)
            val success = result as CloudResult.Success
            assertEquals("ovh-open-weight-builder", success.providerId)
            assertEquals("gpt-oss-120b", success.model)
            assertTrue(success.text.contains("safe change"))
            val request = server.takeRequest()
            assertEquals(null, request.getHeader("Authorization"))
            assertTrue(request.body.readUtf8().contains("Public repository task"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun freeQuotaRejectionIsRetryableAndLocallyCooledDown() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":"quota"}"""))
        server.start()
        try {
            val provider = OvhAnonymousCloudProvider(
                endpoint = server.url("/v1/chat/completions").toString(),
                nowMs = { 1_000L }
            )
            val first = provider.generate("Public repository task.")
            assertTrue(first is CloudResult.Failure)
            val failure = first as CloudResult.Failure
            assertTrue(failure.rateLimited)
            assertTrue(failure.fallbackAllowed)

            val second = provider.generate("Public repository task.")
            assertTrue(second is CloudResult.Failure)
            assertTrue((second as CloudResult.Failure).rateLimited)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun credentialLikePromptIsRejectedBeforeNetwork() {
        val server = MockWebServer()
        server.start()
        try {
            val provider = OvhAnonymousCloudProvider(endpoint = server.url("/v1/chat/completions").toString())
            val result = provider.generate("Public context accidentally contains github_pat_abcdefghijklmnopqrstuvwxyz123456")
            assertTrue(result is CloudResult.Failure)
            assertFalse((result as CloudResult.Failure).fallbackAllowed)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
