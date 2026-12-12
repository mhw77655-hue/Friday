package ai.friday.assistant.cloud

/**
 * A single authenticated external intelligence provider. Providers may use
 * subscription-authorized access or owner-configured API credentials.
 */
interface CloudProvider {
    val id: String

    /** Dynamic credential/endpoint readiness; unavailable resources are not advertised or selected. */
    val isAvailable: Boolean get() = true

    /** Grounded capability/context metadata; null means Friday must not guess. */
    val operationalProfile: ModelProfile? get() = null

    /** Generate a reasoning response for [prompt]. Returns a [CloudResult]. */
    fun generate(prompt: String): CloudResult

    /** True only when this adapter forwards provider deltas before completion. */
    val supportsStreaming: Boolean get() = false

    /**
     * Generate while forwarding text deltas. Non-streaming providers retain
     * compatibility through [generate]; the router emits their completed text
     * as one chunk rather than claiming token-level streaming.
     */
    fun generateStreaming(prompt: String, onDelta: (String) -> Unit): CloudResult =
        generate(prompt)
}

/**
 * Compile-time safety marker for Builder resources. The Builder's pool accepts
 * only providers that cannot incur a separate API bill; subscription quota or
 * free-tier throttling is handled as a resumable resource condition.
 */
interface NoAdditionalPaymentCloudProvider : CloudProvider

/**
 * Replaceable resource-selection contract. Builder workers depend on this
 * exchange surface, not on CloudModelRouter or any specific provider selector.
 */
interface CloudResourceRouter {
    fun generate(prompt: String, taskDescription: String = "cloud_resource"): CloudResult
    fun resourceIds(): List<String>
}

data class CloudTokenUsage(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val cacheCreationInputTokens: Int = 0,
    val cacheReadInputTokens: Int = 0
)

sealed class CloudResult {
    data class Success(
        val text: String,
        val providerId: String,
        val usage: CloudTokenUsage? = null,
        val requestId: String? = null,
        val model: String? = null
    ) : CloudResult()

    data class Failure(
        val providerId: String,
        val reason: String,
        val rateLimited: Boolean,
        /** False when switching providers would violate the caller's cost/consent policy. */
        val fallbackAllowed: Boolean = true
    ) : CloudResult()
}

/**
 * Typed request the cloud-reasoning path accepts. Note it carries reasoning
 * ONLY — there is no capability/action field, so the cloud can never select
 * which capability to execute (architectural law).
 */
data class CloudReasoningRequest(
    val prompt: String,
    val taskDescription: String = "",
    /** Declared workload skills, supplied by Friday's task compiler rather than inferred from the answer. */
    val requiredSkills: Set<ModelSkill> = emptySet()
)