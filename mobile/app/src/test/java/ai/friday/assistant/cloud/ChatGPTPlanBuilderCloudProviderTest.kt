package ai.friday.assistant.cloud

import org.junit.Assert.*
import org.junit.Test

class ChatGPTPlanBuilderCloudProviderTest {
    private class FakeProvider(
        override val id: String = "openai-chatgpt-plan",
        var result: CloudResult = CloudResult.Success("candidate", id),
        override var isAvailable: Boolean = true
    ) : CloudProvider {
        var calls = 0
        var thrown: Exception? = null
        override fun generate(prompt: String): CloudResult {
            calls++
            thrown?.let { throw it }
            return result
        }
    }

    @Test
    fun backgroundConsentIsRequiredEvenWhenPlanScopeExists() {
        val delegate = FakeProvider()
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { false }, { true })

        assertFalse(provider.isAvailable)
        val result = provider.generate("public task")
        assertTrue(result is CloudResult.Failure)
        assertEquals(0, delegate.calls)
    }

    @Test
    fun planUsageScopeIsRequiredEvenWhenBackgroundConsentExists() {
        val delegate = FakeProvider()
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { true }, { false })

        assertFalse(provider.isAvailable)
        assertTrue(provider.generate("public task") is CloudResult.Failure)
        assertEquals(0, delegate.calls)
    }

    @Test
    fun onlyExplicitConsentAndAuthorizedPlanExposeTheNoAdditionalPaymentResource() {
        val delegate = FakeProvider()
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { true }, { true })

        assertTrue(provider is NoAdditionalPaymentCloudProvider)
        assertTrue(provider.isAvailable)
        val result = provider.generate("public task") as CloudResult.Success
        assertEquals(delegate.id, result.providerId)
        assertEquals("candidate", result.text)
        assertEquals(1, delegate.calls)
    }

    @Test
    fun revokedConsentImmediatelyHidesTheResourceAndBlocksRequests() {
        val delegate = FakeProvider()
        var consent = true
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { consent }, { true })
        assertTrue(provider.isAvailable)

        consent = false

        assertFalse(provider.isAvailable)
        assertTrue(provider.generate("public task") is CloudResult.Failure)
        assertEquals(0, delegate.calls)
    }

    @Test
    fun cancellationIsNotConvertedIntoAProviderFailure() {
        val delegate = FakeProvider().apply {
            thrown = kotlinx.coroutines.CancellationException("cancelled")
        }
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { true }, { true })

        try {
            provider.generate("public task")
            fail("Expected cancellation to propagate")
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            assertEquals("cancelled", cancelled.message)
        }
    }

    @Test
    fun mismatchedProviderIdentityIsRejected() {
        val delegate = FakeProvider(
            result = CloudResult.Success("candidate", "unexpected-provider")
        )
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { true }, { true })

        val result = provider.generate("public task") as CloudResult.Failure
        assertFalse(result.fallbackAllowed)
        assertTrue(result.reason.contains("invalid provider identity"))
    }

    @Test
    fun rateLimitMayFailOverOnlyWithinTheNoAdditionalPaymentBuilderPool() {
        val delegate = FakeProvider(
            result = CloudResult.Failure("openai-chatgpt-plan", "plan usage limit", true, false)
        )
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { true }, { true })

        val result = provider.generate("public task") as CloudResult.Failure
        assertTrue(result.rateLimited)
        assertTrue(result.fallbackAllowed)
    }

    @Test
    fun delegateFailureDoesNotAuthorizeAnUnrequestedFallback() {
        val delegate = FakeProvider(
            result = CloudResult.Failure("openai-chatgpt-plan", "authorization rejected", false, false)
        )
        val provider = ChatGPTPlanBuilderCloudProvider(delegate, { true }, { true })

        val result = provider.generate("public task") as CloudResult.Failure
        assertFalse(result.fallbackAllowed)
        assertEquals("openai-chatgpt-plan", result.providerId)
    }
}
