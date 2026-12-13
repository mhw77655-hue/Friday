package ai.friday.assistant.cloud

import android.content.Context

/**
 * Builder inference is routed through the OmniRoute runtime embedded and supervised by Friday.
 * The adapter pins auto/subscription, so it can consume only live-verified
 * included plan quota and never falls through to billed API models.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(context: Context): List<NoAdditionalPaymentCloudProvider> =
        listOf(
            OmniRouteCloudProvider(
                OmniRouteCredentialStore(context.applicationContext),
                runtimeReady = {
                    ai.friday.assistant.runtime.OmniRouteRuntimeService.isReady(context.applicationContext)
                }
            )
        )

    /** Injectable seam keeps policy tests independent of Android storage and Keystore. */
    internal fun configuredProviders(
        credentials: OmniRouteCredentialSource
    ): List<NoAdditionalPaymentCloudProvider> =
        listOf(OmniRouteCloudProvider(credentials))
}
