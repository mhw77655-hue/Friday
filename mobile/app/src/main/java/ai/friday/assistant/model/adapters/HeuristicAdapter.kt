package ai.friday.assistant.model.adapters

import ai.friday.assistant.model.GenerateRequest
import ai.friday.assistant.model.GenerateResult
import ai.friday.assistant.model.LoadRequest
import ai.friday.assistant.model.LoadResult
import ai.friday.assistant.model.ModelInfo
import ai.friday.assistant.model.ModelProvider
import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.ProviderHealth
import ai.friday.assistant.model.StreamEvent
import ai.friday.assistant.model.TokenUsage
import ai.friday.assistant.model.UnloadRequest
import ai.friday.assistant.model.UnloadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * HeuristicAdapter - offline fallback using deterministic keyword-based responses.
 * Used when no model is available or in offline/safe modes.
 * Based on the existing HeuristicModelPort in ModelPort.kt
 */
class HeuristicAdapter : ModelProvider {
    override val providerType = ModelProviderType.HEURISTIC

    override suspend fun generate(request: GenerateRequest): GenerateResult = withContext(Dispatchers.IO) {
        val lastUserMessage = request.messages.lastOrNull { it.role == ai.friday.assistant.model.MessageRole.USER }?.content ?: ""
        val response = generateHeuristicResponse(lastUserMessage)
        GenerateResult(
            content = response,
            finishReason = ai.friday.assistant.model.FinishReason.STOP,
            usage = TokenUsage(0, 0, 0)
        )
    }

    override fun stream(request: GenerateRequest) = flow {
        val lastUserMessage = request.messages.lastOrNull { it.role == ai.friday.assistant.model.MessageRole.USER }?.content ?: ""
        val response = generateHeuristicResponse(lastUserMessage)

        // Simulate streaming by emitting word by word
        var accumulated = ""
        response.split(" ").forEach { word ->
            accumulated += word + " "
            emit(StreamEvent.Token(word + " ", accumulated.trim()))
            kotlinx.coroutines.delay(50) // Small delay for effect
        }
        emit(StreamEvent.Done(TokenUsage(0, 0, 0)))
    }.flowOn(Dispatchers.IO)

    override suspend fun health(): ProviderHealth = withContext(Dispatchers.IO) {
        ProviderHealth(
            isHealthy = true,
            latencyMs = 0,
            modelLoaded = true,
            currentModel = "heuristic-fallback",
            error = null
        )
    }

    override suspend fun load(request: LoadRequest): LoadResult = withContext(Dispatchers.IO) {
        LoadResult(true, request.modelId)
    }

    override suspend fun unload(request: UnloadRequest): UnloadResult = withContext(Dispatchers.IO) {
        UnloadResult(true, request.modelId)
    }

    override suspend fun modelInfo(): ModelInfo = withContext(Dispatchers.IO) {
        ModelInfo(
            id = "heuristic-fallback",
            name = "Heuristic Fallback (Offline)",
            providerType = providerType,
            contextWindow = 2048,
            maxOutputTokens = 512,
            supportsStreaming = true,
            supportsTools = false,
            supportsVision = false
        )
    }

    override suspend fun tokenUsage(): TokenUsage = withContext(Dispatchers.IO) {
        TokenUsage(0, 0, 0)
    }

    private fun generateHeuristicResponse(input: String): String {
        val lower = input.lowercase()
        return when {
            lower.contains("status") -> "Local fallback is active. No neural model is loaded."
            lower.contains("hello") || lower.contains("hi ") || lower == "hi" -> "Hey. I'm Friday. My neural model isn't loaded yet; local offline fallback is active."
            lower.contains("who are you") || lower.contains("what are you") -> "I'm Friday, the presence on this device. My neural model isn't loaded, so I can only handle a few local functions."
            lower.contains("help") -> "Local functions available: status, time and date. Neural generation is unavailable until the resident model is loaded."
            lower.contains("time") -> "Current time: ${java.time.LocalTime.now()}"
            lower.contains("date") -> "Today's date: ${java.time.LocalDate.now()}"
            lower.contains("model") -> "No neural model is loaded. The local fallback is active."
            lower.contains("environment") -> "Friday is running in the local offline environment."
            else -> "My neural model isn't loaded. I can still report system status, time and date."
        }
    }
}