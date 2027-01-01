package ai.friday.assistant.cloud

import org.junit.Assert.*
import org.junit.Test

class BuilderCloudProviderPolicyTest {
    private class Credentials : OmniRouteCredentialSource {
        override fun readBaseUrl(): String = OmniRouteCredentialStore.DEFAULT_BASE_URL
        override fun readApiKey(): String? = "stored-but-disabled"
    }

    private class FakeProvider : CloudProvider {
        override val id = "openai-chatgpt-plan"
        override val isAvailable = true
        override fun generate(prompt: String) = CloudResult.Success("ok", id)
    }

    @Test
    fun productionPolicyBlocksOmniRouteEvenWhenCredentialsExist() {
        assertFalse(ExternalProviderPolicy.ALLOW_EXTERNAL_MODEL_PROVIDERS)
        val providers = BuilderCloudProviderPolicy.configuredProviders(Credentials())
        assertTrue(providers.isEmpty())
    }

    @Test
    fun productionPolicyBlocksChatGptAndOmniRouteEvenWhenOwnerGatesAreEnabled() {
        val omniRoute = OmniRouteCloudProvider(Credentials())
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { true },
            planUsageAuthorized = { true },
            subscriptionProvider = omniRoute
        )
        assertTrue(providers.isEmpty())
    }
}
