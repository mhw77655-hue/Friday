package ai.friday.assistant.cloud

import android.content.Context
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanAuth
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanCredentialStore
import ai.friday.assistant.aiworkforce.table.ChatGPTPlanSeat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Optional ChatGPT-plan resource for Friday's machine-side research router.
 *
 * It is not injected into the human-side voice/cognition turn path. It reuses
 * the documented Sign in with ChatGPT OAuth and encrypted Android Keystore
 * credentials, does not consume the separate background-task consent, and
 * forbids silent paid-provider fallback if the plan request cannot complete.
 */
class ChatGPTPlanCloudProvider(context: Context) : CloudProvider {
    private val appContext = context.applicationContext
    private val credentials = ChatGPTPlanCredentialStore(appContext)
    // Bound external reasoning requests; they do not hold the human-side turn open.
    // Background/Table operations use their own ChatGPTPlanSeat and longer budget.
    private val conversationHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(28, TimeUnit.SECONDS)
        .build()
    private val auth = ChatGPTPlanAuth(
        context = appContext,
        credentials = credentials,
        http = conversationHttp
    )
    private val seat = ChatGPTPlanSeat(
        context = appContext,
        tokenProvider = auth,
        credentials = credentials,
        appContext = appContext,
        http = conversationHttp
    )

    override val id: String = "openai-chatgpt-plan"

    val isConfigured: Boolean
        get() = credentials.read()?.scopes?.contains(ChatGPTPlanAuth.REQUIRED_SCOPE) == true

    override val supportsStreaming: Boolean = true

    override fun generate(prompt: String): CloudResult =
        generateInternal(prompt, onDelta = {})

    override fun generateStreaming(prompt: String, onDelta: (String) -> Unit): CloudResult =
        generateInternal(prompt, onDelta)

    private fun generateInternal(prompt: String, onDelta: (String) -> Unit): CloudResult {
        if (!isConfigured) {
            return CloudResult.Failure(
                providerId = id,
                reason = "ChatGPT external reasoning is not authorized in Friday Settings.",
                rateLimited = false,
                fallbackAllowed = false
            )
        }
        return try {
            val response = runBlocking {
                seat.respondToExternalReasoningTask(
                    systemPrompt = FridayConversationPrompt.SYSTEM_INSTRUCTIONS,
                    prompt = prompt,
                    onDelta = onDelta
                )
            }
            CloudResult.Success(
                text = response.text,
                providerId = id,
                model = response.model
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            val reason = failure.message ?: "ChatGPT external reasoning request failed."
            CloudResult.Failure(
                providerId = id,
                reason = reason,
                rateLimited = reason.contains("rate-limited", ignoreCase = true) ||
                    reason.contains("usage limit", ignoreCase = true),
                fallbackAllowed = false
            )
        }
    }
}
