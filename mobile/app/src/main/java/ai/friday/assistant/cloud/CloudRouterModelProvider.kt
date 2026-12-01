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
import kotlinx.coroutines.flow.flow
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

    val isConfigured: Boolean
        get() = router.poolMembers().isNotEmpty()

    override suspend fun generate(request: GenerateRequest): GenerateResult {
        val prompt = request.messages.joinToString("\n\n") { message ->
            val role = when (message.role) {
                MessageRole.SYSTEM -> "Friday context"
                MessageRole.USER -> "Current user input"
                MessageRole.ASSISTANT -> "Prior assistant context"
                MessageRole.TOOL -> "Tool result"
            }
            "[$role]\n${message.content}"
        }.take(MAX_PROMPT_CHARS)

        if (prompt.isBlank()) return GenerateResult("", finishReason = FinishReason.ERROR)

        val result = withContext(Dispatchers.IO) {
            router.submit(CloudReasoningRequest(prompt = prompt))
        }
        return when {
            result.succeeded -> {
                val usage = result.usage?.let {
                    TokenUsage(
                        promptTokens = it.inputTokens,
                        completionTokens = it.outputTokens,
                        totalTokens = it.inputTokens + it.outputTokens
                    )
                }
                if (usage != null) lastUsage.set(usage)
                GenerateResult(
                    content = result.text.orEmpty(),
                    usage = usage,
                    finishReason = FinishReason.STOP,
                    model = result.model ?: result.succeededProviderId
                )
            }
            else -> GenerateResult(
                content = "",
                finishReason = FinishReason.ERROR,
                model = result.failures.joinToString(",") { it.providerId }.ifBlank { "cloud-router" }
            )
        }
    }

    override fun stream(request: GenerateRequest): Flow<StreamEvent> = flow {
        val result = generate(request)
        if (result.finishReason == FinishReason.ERROR || result.content.isBlank()) {
            emit(StreamEvent.Error("No configured cloud provider returned a usable response."))
        } else {
            emit(StreamEvent.Token(result.content, result.content))
            emit(StreamEvent.Done(result.usage))
        }
    }

    override suspend fun health(): ProviderHealth {
        val members = router.poolMembers()
        val configured = members.isNotEmpty()
        return ProviderHealth(
            isHealthy = configured,
            latencyMs = -1L,
            modelLoaded = configured,
            currentModel = members.joinToString(",").ifBlank { null },
            error = if (configured) {
                "Credentials/provider configuration present; live connectivity is verified on the first request."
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
            supportsStreaming = false,
            supportsTools = false,
            supportsVision = false,
            parameters = mapOf(
                "providers" to members.joinToString(","),
                "routing" to "round-robin with failover"
            )
        )
    }

    override suspend fun tokenUsage(): TokenUsage = lastUsage.get()

    override fun requestChat(
        messages: List<Pair<String, String>>,
        maxTokens: Int,
        timeoutMs: Long
    ): String? {
        if (!isConfigured || messages.isEmpty()) return null
        val prompt = messages.joinToString("\n\n") { (role, text) -> "[$role]\n$text" }
            .take(MAX_PROMPT_CHARS)
        if (prompt.isBlank()) return null
        val result = router.submit(CloudReasoningRequest(prompt = prompt))
        if (!result.succeeded) return null
        result.usage?.let {
            lastUsage.set(TokenUsage(it.inputTokens, it.outputTokens, it.inputTokens + it.outputTokens))
        }
        return result.text
    }

    companion object {
        private const val MAX_PROMPT_CHARS = 24_000
    }
}
