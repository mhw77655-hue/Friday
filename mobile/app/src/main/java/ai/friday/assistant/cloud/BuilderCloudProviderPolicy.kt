package ai.friday.assistant.cloud

import android.content.Context
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanBackgroundConsentStore

/**
 * Builder inference is routed only through resources that cannot incur a
 * separate API bill. The owner's existing ChatGPT plan is eligible only when
 * direct plan-use OAuth scope AND explicit background consent are both present.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(context: Context): List<NoAdditionalPaymentCloudProvider> {
        if (!ExternalProviderPolicy.ALLOW_VENDOR_ACCOUNTS) return emptyList()
        val app = context.applicationContext
        val chatGpt = ChatGPTPlanCloudProvider(app)
        val backgroundConsent = ChatGPTPlanBackgroundConsentStore(app)
        val omniRoute = OmniRouteCloudProvider(
            OmniRouteCredentialStore(app),
            runtimeReady = {
                ai.friday.assistant.runtime.OmniRouteRuntimeService.ensureStarted(app)
            }
        )
        return composeProviders(
            chatGptProvider = chatGpt,
            backgroundConsentEnabled = backgroundConsent::isEnabled,
            planUsageAuthorized = { chatGpt.isConfigured },
            subscriptionProvider = omniRoute
        )
    }

    /** Pure composition seam keeps the owner-consent and provider-order policy testable. */
    internal fun composeProviders(
        chatGptProvider: CloudProvider,
        backgroundConsentEnabled: () -> Boolean,
        planUsageAuthorized: () -> Boolean,
        subscriptionProvider: NoAdditionalPaymentCloudProvider
    ): List<NoAdditionalPaymentCloudProvider> {
        if (!ExternalProviderPolicy.ALLOW_VENDOR_ACCOUNTS) return emptyList()
        return listOf(
        ChatGPTPlanBuilderCloudProvider(
            delegate = chatGptProvider,
            backgroundConsentEnabled = backgroundConsentEnabled,
            planUsageAuthorized = planUsageAuthorized
        ),
        subscriptionProvider
        )
    }

    /** Existing credential seam is policy-gated exactly like production. */
    internal fun configuredProviders(
        credentials: OmniRouteCredentialSource
    ): List<NoAdditionalPaymentCloudProvider> =
        if (ExternalProviderPolicy.ALLOW_VENDOR_ACCOUNTS) listOf(OmniRouteCloudProvider(credentials)) else emptyList()
}
