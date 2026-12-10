package ai.friday.assistant.cloud

import org.junit.Assert.assertEquals
import org.junit.Test

class BuilderCloudProviderPolicyTest {
    @Test
    fun registersOnlyTheDocumentedZeroPriceAnonymousProvider() {
        val providers = BuilderCloudProviderPolicy.configuredProviders()
        assertEquals(1, providers.size)
        assertEquals(OvhFreeAnonymousCloudProvider.ID, providers.single().id)
    }
}
