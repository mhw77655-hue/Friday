package ai.friday.assistant.cloud

/**
 * Friday's general external-model surface remains disabled by default.
 * The Builder's narrowly scoped subscription resource selection is governed
 * separately by BuilderCloudProviderPolicy and requires its own explicit
 * provider authorization. This gate does not grant background consent, enable
 * arbitrary API-key providers, or permit paid fallback.
 */
internal object ExternalProviderPolicy {
    const val ALLOW_EXTERNAL_MODEL_PROVIDERS: Boolean = false
    const val DISABLED_REASON: String =
        "General external model providers are disabled; Builder has a separate explicit subscription-only gate."
}
