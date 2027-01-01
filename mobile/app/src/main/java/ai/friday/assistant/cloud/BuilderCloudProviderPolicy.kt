package ai.friday.assistant.cloud

import android.content.Context
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanBackgroundConsentStore

/**
 * Production Builder provider selection is governed by ExternalProviderPolicy.
 * The current owner constraint is local-only and forbids vendor accounts/cloud
 * APIs; this composition remains dormant until a local ModelManager adapter
 * replaces external providers.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(context: Context): List<NoAdditionalPaymentCloudProvider> {
        if (!ExternalProviderPolicy.ALLOW_EXTERNAL_MODEL_PROVIDERS) return emptyList()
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
        if (!ExternalProviderPolicy.ALLOW_EXTERNAL_MODEL_PROVIDERS) return emptyList()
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
        if (ExternalProviderPolicy.ALLOW_EXTERNAL_MODEL_PROVIDERS) listOf(OmniRouteCloudProvider(credentials)) else emptyList()
}
