package ai.friday.assistant.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuilderCloudProviderPolicyTest {
    private class Credentials : OmniRouteCredentialSource {
        override fun readBaseUrl(): String = OmniRouteCredentialStore.DEFAULT_BASE_URL
        override fun readApiKey(): String? = null
    }

    @Test
    fun registersOnlyTheOmniRouteSubscriptionProviderWithoutPaidApiFallback() {
        val providers = BuilderCloudProviderPolicy.configuredProviders(Credentials())
        assertEquals(1, providers.size)
        val provider = providers.single()
        assertEquals("omniroute-subscription-builder", provider.id)
        assertTrue(provider is NoAdditionalPaymentCloudProvider)
        assertEquals("auto/subscription", OmniRouteCloudProvider.SUBSCRIPTION_ONLY_MODEL)
        assertFalse(provider.isAvailable)
    }
}
