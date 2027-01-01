package ai.friday.assistant.cloud

import android.content.Context
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanBackgroundConsentStore

/**
 * Builder's machine-side reasoning resource selection is deliberately narrower than Friday's
 * general external-provider surface. It admits only the owner's existing
 * subscription resources:
 *
 * - ChatGPT plan: direct plan-usage scope AND explicit background consent.
 * - OmniRoute: a user-configured local loopback credential AND the
 *   auto/subscription route, with no billed fallback.
 *
 * Public-task projection and durable one-shot authorization are enforced by
 * BuilderCloudTaskWorker. This does not enable arbitrary API-key providers.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(context: Context): List<NoAdditionalPaymentCloudProvider> {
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

    /**
     * Provider registration is not provider authorization. The ChatGPT adapter
     * remains unavailable until both owner gates pass; OmniRoute remains
     * unavailable until its encrypted local credential is configured.
     */
    internal fun composeProviders(
        chatGptProvider: CloudProvider,
        backgroundConsentEnabled: () -> Boolean,
        planUsageAuthorized: () -> Boolean,
        subscriptionProvider: NoAdditionalPaymentCloudProvider
    ): List<NoAdditionalPaymentCloudProvider> {
        val chatGpt = ChatGPTPlanBuilderCloudProvider(
            delegate = chatGptProvider,
            backgroundConsentEnabled = backgroundConsentEnabled,
            planUsageAuthorized = planUsageAuthorized
        )
        // Select exactly one subscription-backed resource for a task. There is
        // no provider-entitlement pooling or automatic cross-provider failover.
        return if (chatGpt.isAvailable) listOf(chatGpt) else listOf(subscriptionProvider)
    }

    /** Test seam for the subscription-only OmniRoute adapter. */
    internal fun configuredProviders(
        credentials: OmniRouteCredentialSource
    ): List<NoAdditionalPaymentCloudProvider> = listOf(OmniRouteCloudProvider(credentials))
}
