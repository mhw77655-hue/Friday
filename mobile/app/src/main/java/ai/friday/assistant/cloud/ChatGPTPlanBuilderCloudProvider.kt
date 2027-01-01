package ai.friday.assistant.cloud

/**
 * Builder-only adapter for the owner's existing ChatGPT plan authorization.
 *
 * It is deliberately separate from ChatGPTPlanCloudProvider's foreground
 * external-reasoning use: background Builder work requires both the direct
 * plan-usage OAuth scope and the owner's explicit background-consent switch.
 * No API key, paid API route, or automatic consent is introduced.
 */
internal class ChatGPTPlanBuilderCloudProvider(
    private val delegate: CloudProvider,
    private val backgroundConsentEnabled: () -> Boolean,
    private val planUsageAuthorized: () -> Boolean
) : NoAdditionalPaymentCloudProvider {
    override val id: String = delegate.id

    override val isAvailable: Boolean
        get() = runCatching {
            backgroundConsentEnabled() && planUsageAuthorized() && delegate.isAvailable
        }.getOrDefault(false)

    override val operationalProfile: ModelProfile?
        get() = delegate.operationalProfile

    override val supportsStreaming: Boolean
        get() = delegate.supportsStreaming

    override fun generate(prompt: String): CloudResult =
        invoke { delegate.generate(prompt) }

    override fun generateStreaming(prompt: String, onDelta: (String) -> Unit): CloudResult =
        invoke {
            if (delegate.supportsStreaming) delegate.generateStreaming(prompt, onDelta)
            else delegate.generate(prompt)
        }

    private inline fun invoke(request: () -> CloudResult): CloudResult {
        if (!isAvailable) {
            return CloudResult.Failure(
                providerId = id,
                reason = "ChatGPT plan Builder use requires an authorized plan scope and explicit background consent.",
                rateLimited = false,
                fallbackAllowed = false
            )
        }
        val result = try {
            request()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            return CloudResult.Failure(
                providerId = id,
                reason = failure.message?.take(300) ?: "ChatGPT plan Builder request failed.",
                rateLimited = false,
                fallbackAllowed = false
            )
        }
        return when (result) {
            is CloudResult.Success -> {
                if (result.providerId == id && result.text.isNotBlank()) result
                else CloudResult.Failure(
                    providerId = id,
                    reason = "ChatGPT plan Builder returned an invalid provider identity or empty response.",
                    rateLimited = false,
                    fallbackAllowed = false
                )
            }
            is CloudResult.Failure -> {
                if (result.providerId != id) {
                    CloudResult.Failure(
                        providerId = id,
                        reason = "ChatGPT plan Builder returned a mismatched provider identity.",
                        rateLimited = false,
                        fallbackAllowed = false
                    )
                } else {
                    // A rate limit pauses this task. Do not spend another
                    // provider's separate subscription quota as an automatic fallback.
                    result.copy(fallbackAllowed = false)
                }
            }
        }
    }
}
