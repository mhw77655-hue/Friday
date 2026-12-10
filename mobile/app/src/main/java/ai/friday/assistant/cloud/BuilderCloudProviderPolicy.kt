package ai.friday.assistant.cloud

/**
 * Explicit Builder inference policy.
 *
 * OVHcloud's Olala-v1.0-mini-7A1B is listed at $0 input/$0 output and permits
 * anonymous API requests. It is the sole no-additional-payment Builder
 * inference resource. The worker accepts PUBLIC/shareable projections only,
 * applies a 429 cooldown, and has no paid-provider fallback. GitHub remains
 * the separate repository/CI execution connection.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(): List<NoAdditionalPaymentCloudProvider> =
        listOf(OvhFreeAnonymousCloudProvider())
}
