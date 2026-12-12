package ai.friday.assistant.cloud

import android.content.Context

/**
 * Builder inference is routed through Friday's self-hosted OmniRoute gateway.
 * The adapter pins auto/subscription, so it can consume only live-verified
 * included plan quota and never falls through to billed API models.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(context: Context): List<NoAdditionalPaymentCloudProvider> =
        configuredProviders(OmniRouteCredentialStore(context.applicationContext))

    /** Injectable seam keeps policy tests independent of Android storage and Keystore. */
    internal fun configuredProviders(
        credentials: OmniRouteCredentialSource
    ): List<NoAdditionalPaymentCloudProvider> =
        listOf(OmniRouteCloudProvider(credentials))
}
