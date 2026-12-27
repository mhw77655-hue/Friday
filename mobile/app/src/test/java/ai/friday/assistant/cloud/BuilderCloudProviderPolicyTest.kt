package ai.friday.assistant.cloud

import org.junit.Assert.*
import org.junit.Test

class BuilderCloudProviderPolicyTest {
    private class Credentials : OmniRouteCredentialSource {
        override fun readBaseUrl(): String = OmniRouteCredentialStore.DEFAULT_BASE_URL
        override fun readApiKey(): String? = null
    }

    private class FakeProvider : CloudProvider {
        override val id = "openai-chatgpt-plan"
        override val isAvailable = true
        override fun generate(prompt: String) = CloudResult.Success("ok", id)
    }

    @Test
    fun registersOnlyTheOmniRouteSubscriptionProviderInTheCredentialTestSeam() {
        val providers = BuilderCloudProviderPolicy.configuredProviders(Credentials())
        assertEquals(1, providers.size)
        val provider = providers.single()
        assertEquals("omniroute-subscription-builder", provider.id)
        assertTrue(provider is NoAdditionalPaymentCloudProvider)
        assertEquals("auto/subscription", OmniRouteCloudProvider.SUBSCRIPTION_ONLY_MODEL)
        assertFalse(provider.isAvailable)
    }

    @Test
    fun productionCompositionAddsChatGptPlanOnlyBehindBothOwnerGates() {
        val omniRoute = OmniRouteCloudProvider(Credentials())
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { false },
            planUsageAuthorized = { true },
            subscriptionProvider = omniRoute
        )

        assertEquals(listOf("openai-chatgpt-plan", "omniroute-subscription-builder"), providers.map { it.id })
        assertTrue(providers.all { it is NoAdditionalPaymentCloudProvider })
        assertFalse(providers.first().isAvailable)
        assertFalse(providers.last().isAvailable)
    }
}
