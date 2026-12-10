package ai.friday.assistant.cloud

/**
 * Explicit Builder inference policy.
 *
 * GitHub is the only configured external Builder connection. It provides
 * repository and CI operations, not model inference. Until a provider has
 * been proven available and explicitly approved for this product, Builder
 * must use a loaded local reasoning/resident model or remain blocked.
 */
internal object BuilderCloudProviderPolicy {
    fun configuredProviders(): List<NoAdditionalPaymentCloudProvider> = emptyList()
}
