package ai.friday.assistant.council

import ai.friday.assistant.humancore.store.FileStorage
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class CouncilProvider(val displayName: String, val destinationUrl: String) {
    CHATGPT("ChatGPT", "https://chatgpt.com/"),
    CLAUDE("Claude", "https://claude.ai/new"),
    GEMINI("Gemini", "https://gemini.google.com/app")
}

enum class CouncilEventKind {
    HANDOFF_PREPARED,
    EXTERNAL_RESPONSE,
    HANDOFF_ABANDONED
}

data class CouncilEvent(
    val id: String,
    val handoffId: String,
    val provider: CouncilProvider,
    val kind: CouncilEventKind,
    val content: String,
    val provenance: String,
    val createdAtEpochMs: Long
) {
    init {
        require(id.isNotBlank() && id.length <= 80)
        require(handoffId.isNotBlank() && handoffId.length <= 80)
        require(content.isNotBlank() && content.length <= MAX_EVENT_CHARS)
        require(provenance in setOf("owner_prepared", "manual_copy_paste", "owner_abandoned"))
        require(createdAtEpochMs > 0L)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("handoff_id", handoffId)
        .put("provider", provider.name)
        .put("kind", kind.name)
        .put("content", content)
        .put("provenance", provenance)
        .put("created_at_epoch_ms", createdAtEpochMs)

    companion object {
        const val MAX_EVENT_CHARS = 64_000

        fun fromJson(json: JSONObject): CouncilEvent = CouncilEvent(
            id = json.getString("id"),
            handoffId = json.getString("handoff_id"),
            provider = CouncilProvider.valueOf(json.getString("provider")),
            kind = CouncilEventKind.valueOf(json.getString("kind")),
            content = json.getString("content"),
            provenance = json.getString("provenance"),
            createdAtEpochMs = json.getLong("created_at_epoch_ms")
        )
    }
}

data class CouncilHandoff(
    val id: String,
    val provider: CouncilProvider,
    val prompt: String
)

class ConsumerCouncilRelay(directory: File) {
    private val file = File(directory, "council/consumer-chat-timeline.jsonl")
    private val storage = FileStorage(directory)
    private val lock = lockFor(file)

    fun prepareHandoff(
        provider: CouncilProvider,
        task: String,
        priorResponse: String? = null,
        priorProvider: CouncilProvider? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CouncilHandoff = synchronized(lock) {
        val normalized = task.trim()
        require(normalized.isNotBlank()) { "Write the task before preparing a council handoff." }
        require(normalized.length <= MAX_TASK_CHARS) { "Council task exceeds the 12,000-character limit." }
        val handoffId = UUID.randomUUID().toString()
        val prompt = buildCouncilPrompt(provider, normalized, priorResponse, priorProvider)
        appendLocked(
            CouncilEvent(
                id = UUID.randomUUID().toString(),
                handoffId = handoffId,
                provider = provider,
                kind = CouncilEventKind.HANDOFF_PREPARED,
                content = prompt,
                provenance = "owner_prepared",
                createdAtEpochMs = nowEpochMs
            )
        )
        CouncilHandoff(handoffId, provider, prompt)
    }

    fun recordResponse(
        handoffId: String,
        provider: CouncilProvider,
        response: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CouncilEvent = synchronized(lock) {
        require(handoffId.isNotBlank() && handoffId.length <= 80) { "Council handoff identity is invalid." }
        val normalized = response.trim()
        require(normalized.isNotBlank()) { "Paste the provider's answer before saving it." }
        require(normalized.length <= CouncilEvent.MAX_EVENT_CHARS) {
            "Council response exceeds the 64,000-character limit."
        }
        val current = readLocked()
        val handoff = current.firstOrNull {
            it.handoffId == handoffId &&
                it.provider == provider &&
                it.kind == CouncilEventKind.HANDOFF_PREPARED
        } ?: throw IllegalArgumentException("That provider handoff is not in Friday's timeline.")
        require(current.none {
            it.handoffId == handoffId && it.kind in setOf(CouncilEventKind.EXTERNAL_RESPONSE, CouncilEventKind.HANDOFF_ABANDONED)
        }) { "A response is already recorded for this handoff." }
        val event = CouncilEvent(
            id = UUID.randomUUID().toString(),
            handoffId = handoff.handoffId,
            provider = provider,
            kind = CouncilEventKind.EXTERNAL_RESPONSE,
            content = normalized,
            provenance = "manual_copy_paste",
            createdAtEpochMs = nowEpochMs
        )
        appendLocked(event, current)
        event
    }

    fun abandonHandoff(
        handoffId: String,
        provider: CouncilProvider,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CouncilEvent = synchronized(lock) {
        val current = readLocked()
        val handoff = current.firstOrNull {
            it.handoffId == handoffId &&
                it.provider == provider &&
                it.kind == CouncilEventKind.HANDOFF_PREPARED
        } ?: throw IllegalArgumentException("That provider handoff is not in Friday's timeline.")
        require(current.none {
            it.handoffId == handoffId &&
                it.kind in setOf(CouncilEventKind.EXTERNAL_RESPONSE, CouncilEventKind.HANDOFF_ABANDONED)
        }) { "That council handoff is already closed." }
        val event = CouncilEvent(
            id = UUID.randomUUID().toString(),
            handoffId = handoff.handoffId,
            provider = provider,
            kind = CouncilEventKind.HANDOFF_ABANDONED,
            content = "Owner abandoned this handoff; no provider response was received.",
            provenance = "owner_abandoned",
            createdAtEpochMs = nowEpochMs
        )
        appendLocked(event, current)
        event
    }

    fun timeline(): List<CouncilEvent> = synchronized(lock) { readLocked() }

    private fun appendLocked(event: CouncilEvent, existing: List<CouncilEvent> = readLocked()) {
        require(existing.size < MAX_EVENTS) {
            "Friday's local council timeline reached its safe capacity; export or archive it before adding more."
        }
        val next = existing + event
        val content = next.joinToString(separator = "\n", postfix = "\n") { it.toJson().toString() }
        require(content.toByteArray(Charsets.UTF_8).size <= MAX_STORE_BYTES) {
            "Friday's local council timeline reached its storage limit."
        }
        storage.write(file, content)
    }

    private fun readLocked(): List<CouncilEvent> {
        if (!file.isFile) return emptyList()
        return try {
            file.readLines(Charsets.UTF_8).filter(String::isNotBlank).map { line ->
                CouncilEvent.fromJson(JSONObject(line))
            }
        } catch (failure: Exception) {
            throw IOException("Friday's council timeline is damaged; existing data was preserved.", failure)
        }
    }

    companion object {
        const val MAX_TASK_CHARS = 12_000
        const val MAX_EVENTS = 1_000
        const val MAX_STORE_BYTES = 4 * 1024 * 1024
        private val locks = ConcurrentHashMap<String, Any>()

        const val MAX_PRIOR_CONTEXT_CHARS = 16_000

        fun buildCouncilPrompt(
            provider: CouncilProvider,
            task: String,
            priorResponse: String? = null,
            priorProvider: CouncilProvider? = null
        ): String {
            val normalized = task.trim()
            val selectedPrior = priorResponse?.trim().orEmpty()
            require(normalized.isNotBlank() && normalized.length <= MAX_TASK_CHARS)
            require(selectedPrior.length <= MAX_PRIOR_CONTEXT_CHARS) {
                "Selected council context exceeds the 16,000-character limit."
            }
            require(selectedPrior.isBlank() == (priorProvider == null)) {
                "Selected council context must include its provider attribution."
            }
            val priorSection = if (selectedPrior.isBlank()) "" else """
                OWNER-SELECTED PRIOR RESPONSE FROM ${priorProvider!!.displayName}
                $selectedPrior
            """.trimIndent()
            return """
                You are ${provider.displayName}, participating in an owner-directed Friday AI council.

                TASK
                $normalized

                $priorSection

                RESPONSE CONTRACT
                1. Separate directly observed facts from hypotheses.
                2. Challenge weak assumptions and identify credible alternatives.
                3. Give concrete, testable recommendations and the evidence needed.
                4. State what you could not inspect or verify.
                5. Preserve disagreements; do not claim another provider agrees unless its answer is included here.

                PRIVACY AND ACCESS
                Friday sends only the task text above and, if explicitly selected by the owner, the prior provider response shown above. It attaches no other local context. The owner must review every included item for sensitive content before sending. Do not claim access to private Friday memory, device data, credentials, files, or other provider's private chat history.
                This is a manual consumer-chat handoff. Friday cannot read or send messages inside your private session. The owner will send this prompt and manually return your response.
            """.trimIndent()
        }

        private fun lockFor(file: File): Any {
            val key = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
            return locks.computeIfAbsent(key) { Any() }
        }
    }
}
