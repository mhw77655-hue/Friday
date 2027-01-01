package ai.friday.assistant.cloud

/**
 * Current Friday delivery policy: no vendor accounts, paid APIs or hosted model
 * providers. External adapters remain in source for isolated tests and future
 * owner-approved policy changes, but production composition must not register them.
 *
 * A local ModelManager adapter is required before Builder and machine-side
 * research can execute model-backed tasks on-device.
 */
internal object ExternalProviderPolicy {
    const val ALLOW_EXTERNAL_MODEL_PROVIDERS: Boolean = false
    const val DISABLED_REASON: String =
        "External model providers are disabled by Friday's zero-vendor-account, on-device-only policy."
}
