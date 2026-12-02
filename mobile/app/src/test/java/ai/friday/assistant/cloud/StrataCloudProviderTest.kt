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
}
