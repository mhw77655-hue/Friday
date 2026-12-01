package ai.friday.assistant.cloud

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.FinishReason
import ai.friday.assistant.model.GenerateRequest
import ai.friday.assistant.model.GenerateResult
import ai.friday.assistant.model.LoadRequest
import ai.friday.assistant.model.LoadResult
import ai.friday.assistant.model.MessageRole
import ai.friday.assistant.model.ModelInfo
import ai.friday.assistant.model.ModelProvider
import ai.friday.assistant.model.ProviderHealth
import ai.friday.assistant.model.StreamEvent
import ai.friday.assistant.model.TokenUsage
import ai.friday.assistant.model.UnloadRequest
import ai.friday.assistant.model.UnloadResult
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

/**
 * Makes Friday's configured cloud reasoning pool a real conversation provider.
 *
 * The provider returns language/reasoning only. Friday's CognitiveEngine still
 * owns identity, continuity, memory, capability selection and action authority.
 * Network I/O is moved off the caller thread; provider failures remain typed
 * generation failures rather than fabricated assistant replies.
 */
class CloudRouterModelProvider(
    private val router: CloudModelRouter,
    private val displayName: String = "Friday Cloud Intelligence"
) : ModelProvider {

    override val providerType: ModelProviderType = ModelProviderType.CLOUD
    override val config: ProviderConfig = ProviderConfig.Default

    private val lastUsage = AtomicReference(TokenUsage(0, 0, 0))
    // Configuration is not connectivity: health remains unverified until a real request succeeds.
    private val lastHealth = AtomicReference<ProviderHealth?>(null)

    val isConfigured: Boolean
        get() = router.poolMembers().isNotEmpty()

    override suspend fun generate(request: GenerateRequest): GenerateResult {
        val prompt = buildPrompt(request)
        if (prompt.isBlank()) return GenerateResult("", finishReason = FinishReason.ERROR)

        val result = withContext(Dispatchers.IO) {
            router.submit(CloudReasoningRequest(prompt = prompt))
        }
        recordHealth(result)
        return result.toGenerateResult()
    }

    override fun stream(request: GenerateRequest): Flow<StreamEvent> = channelFlow {
        val prompt = buildPrompt(request)
        if (prompt.isBlank()) {
            send(StreamEvent.Error("Friday's cloud request was empty."))
            return@channelFlow
        }

        val accumulated = StringBuilder()
        val result = withContext(Dispatchers.IO) {
            router.submitStreaming(CloudReasoningRequest(prompt = prompt)) { delta ->
                if (delta.isNotEmpty()) {
                    accumulated.append(delta)
                    trySend(StreamEvent.Token(delta, accumulated.toString()))
                }
            }
        }
        recordHealth(result)
        if (result.succeeded) {
            val usage = result.toTokenUsage()
            if (usage != null) lastUsage.set(usage)
            send(StreamEvent.Done(usage))
        } else {
            val reason = result.failures.lastOrNull()?.reason
                ?: "No configured cloud provider returned a usable response."
            send(StreamEvent.Error(reason))
        }
    }

    private fun buildPrompt(request: GenerateRequest): String =
        request.messages.joinToString("\n\n") { message ->
            val role = when (message.role) {
                MessageRole.SYSTEM -> "Friday context"
                MessageRole.USER -> "Current user input"
                MessageRole.ASSISTANT -> "Prior assistant context"
                MessageRole.TOOL -> "Tool result"
            }
            "[$role]\n${message.content}"
        }.take(MAX_PROMPT_CHARS)

    private fun CloudModelRouter.PoolResult.toTokenUsage(): TokenUsage? = usage?.let {
        TokenUsage(
            promptTokens = it.inputTokens,
            completionTokens = it.outputTokens,
            totalTokens = it.inputTokens + it.outputTokens
        )
    }

    private fun CloudModelRouter.PoolResult.toGenerateResult(): GenerateResult {
        val usage = toTokenUsage()
        if (usage != null) lastUsage.set(usage)
        return if (succeeded) {
            GenerateResult(
                content = text.orEmpty(),
                usage = usage,
                finishReason = FinishReason.STOP,
                model = model ?: succeededProviderId
            )
        } else {
            GenerateResult(
                content = "",
                finishReason = FinishReason.ERROR,
                model = failures.joinToString(",") { it.providerId }.ifBlank { "cloud-router" }
            )
        }
    }

    private fun recordHealth(result: CloudModelRouter.PoolResult) {
        val next = if (result.succeeded) {
            ProviderHealth(
                isHealthy = true,
                latencyMs = -1L,
                modelLoaded = true,
                currentModel = result.model ?: result.succeededProviderId,
                error = null
            )
        } else {
            ProviderHealth(
                isHealthy = false,
                latencyMs = -1L,
                modelLoaded = false,
                currentModel = null,
                error = result.failures.lastOrNull()?.reason
                    ?: "No configured cloud provider returned a usable response."
            )
        }
        lastHealth.set(next)
    }

    override suspend fun health(): ProviderHealth {
        lastHealth.get()?.let { return it }
        val members = router.poolMembers()
        return ProviderHealth(
            isHealthy = false,
            latencyMs = -1L,
            modelLoaded = false,
            currentModel = members.joinToString(",").takeIf { it.isNotBlank() },
            error = if (members.isNotEmpty()) {
                "Provider credentials are configured; live connectivity has not yet been verified."
            } else {
                "No authenticated cloud provider is configured."
            }
        )
    }

    override suspend fun load(request: LoadRequest): LoadResult =
        if (isConfigured) LoadResult(success = true, modelId = request.modelId)
        else LoadResult(success = false, modelId = request.modelId, error = "No cloud provider is configured.")

    override suspend fun unload(request: UnloadRequest): UnloadResult =
        UnloadResult(success = true, modelId = request.modelId)

    override suspend fun modelInfo(): ModelInfo {
        val members = router.poolMembers()
        return ModelInfo(
            id = "friday-cloud-router",
            name = displayName,
            providerType = providerType,
            contextWindow = 0,
            maxOutputTokens = 4_096,
            supportsStreaming = router.supportsStreaming,
            supportsTools = false,
            supportsVision = false,
            parameters = mapOf(
                "providers" to members.joinToString(","),
                "routing" to "round-robin with failover"
            )
        )
    }

    override suspend fun tokenUsage(): TokenUsage = lastUsage.get()

    companion object {
        private const val MAX_PROMPT_CHARS = 24_000
    }
}
