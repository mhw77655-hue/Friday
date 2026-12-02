package ai.friday.assistant.cloud

import org.junit.Assert.assertTrue
import org.junit.Test

class StrataCloudProviderTest {
    @Test
    fun `public cleartext endpoint is rejected before any network request`() {
        val source = StrataConnectionSource {
            StrataConnectionConfig(
                endpoint = "http://inference.example.com/v1",
                model = "friday-model",
                apiKey = "test-key-12345678"
            )
        }
        val result = StrataCloudProvider(source).generate("hello")

        assertTrue(result is CloudResult.Failure)
        assertTrue((result as CloudResult.Failure).reason.contains("HTTPS"))
    }

    @Test
    fun `missing connection is reported as a typed failure`() {
        val result = StrataCloudProvider(StrataConnectionSource { null }).generate("hello")

        assertTrue(result is CloudResult.Failure)
        assertTrue((result as CloudResult.Failure).reason.contains("not configured"))
    }
    @Test
    fun `verified Strata identity allows a real chat completion request`() {
        FakeStrataServer(serviceName = "strata").use { server ->
            val source = StrataConnectionSource {
                StrataConnectionConfig(server.endpoint, "friday-model", "test-key-12345678")
            }
            val result = StrataCloudProvider(source).generate("hello Friday")

            assertTrue("a verified Strata host should return a successful completion: $result", result is CloudResult.Success)
            assertTrue("the completion endpoint is reached only after identity verification", server.chatRequests == 1)
        }
    }

    @Test
    fun `a generic OpenAI endpoint cannot impersonate Strata`() {
        FakeStrataServer(serviceName = "other-service").use { server ->
            val source = StrataConnectionSource {
                StrataConnectionConfig(server.endpoint, "friday-model", "test-key-12345678")
            }
            val result = StrataCloudProvider(source).generate("private context")

            assertTrue(result is CloudResult.Failure)
            assertTrue((result as CloudResult.Failure).reason.contains("did not identify itself"))
            assertTrue("user context must not be sent to an unverified host", server.chatRequests == 0)
        }
    }

}
