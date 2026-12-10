package ai.friday.assistant.cloud

import org.junit.Assert.assertTrue
import org.junit.Test

class BuilderCloudProviderPolicyTest {
    @Test
    fun noUnverifiedThirdPartyCloudProviderIsRegisteredForBuilder() {
        assertTrue(BuilderCloudProviderPolicy.configuredProviders().isEmpty())
    }
}
