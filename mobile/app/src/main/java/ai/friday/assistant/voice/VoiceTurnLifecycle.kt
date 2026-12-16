package ai.friday.assistant.voice

import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Closed-vocabulary, content-free lifecycle evidence for one voice turn.
 *
 * Events deliberately carry no transcript, prompt, response, audio bytes, or
 * filesystem path. The recorder is a bounded in-memory diagnostic surface;
 * persistence/export must apply the app's privacy and retention policy.
 */
enum class VoiceTurnStage {
    RECOGNIZER_CREATED,
    SPEECH_SESSION_STARTED,
    FINAL_TRANSCRIPT_RECEIVED,
    EMPTY_RECOGNITION_RESULT,
    RECOGNIZER_FAILED,
    TURN_ACCEPTED,
    COGNITION_COMPLETED,
    REPLY_DELIVERED,
    TTS_STARTED,
    TTS_COMPLETED,
    TTS_INTERRUPTED,
    TURN_CANCELLED
}

data class VoiceTurnLifecycleEvent(
    val turnId: String,
    val sequence: Long,
    val stage: VoiceTurnStage,
    val localeTag: String? = null,
    val component: String,
    val timestampMs: Long
)

/**
 * Thread-safe bounded recorder. A single recorder can observe concurrent
 * turns; sequence numbers are global and monotonically increasing.
 */
class VoiceTurnLifecycleRecorder(
    private val capacity: Int = DEFAULT_CAPACITY,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    init {
        require(capacity > 0) { "Lifecycle event capacity must be positive." }
    }

    private val sequence = AtomicLong(0L)
    private val events = ArrayDeque<VoiceTurnLifecycleEvent>()
    @Volatile private var snapshotObserver: ((List<VoiceTurnLifecycleEvent>) -> Unit)? = null

    fun newTurnId(): String = newId().also {
        require(it.isNotBlank() && it.length <= MAX_TURN_ID_LENGTH) {
            "Turn ID must be non-empty and bounded."
        }
    }

    @Synchronized
    fun record(
        turnId: String,
        stage: VoiceTurnStage,
        component: String,
        localeTag: String? = null
    ): VoiceTurnLifecycleEvent {
        require(turnId.isNotBlank() && turnId.length <= MAX_TURN_ID_LENGTH)
        require(component.isNotBlank() && component.length <= MAX_COMPONENT_LENGTH)
        require(localeTag == null || (localeTag.length <= MAX_LOCALE_LENGTH && localeTag.none(Char::isISOControl)))
        val event = VoiceTurnLifecycleEvent(
            turnId = turnId,
            sequence = sequence.getAndIncrement(),
            stage = stage,
            localeTag = localeTag,
            component = component,
            timestampMs = nowMs().coerceAtLeast(0L)
        )
        events.addLast(event)
        while (events.size > capacity) events.removeFirst()
        runCatching { snapshotObserver?.invoke(events.toList()) }
        return event
    }

    @Synchronized
    fun snapshot(): List<VoiceTurnLifecycleEvent> = events.toList()

    @Synchronized
    fun snapshot(turnId: String): List<VoiceTurnLifecycleEvent> =
        events.filter { it.turnId == turnId }

    @Synchronized
    fun clear() {
        events.clear()
        runCatching { snapshotObserver?.invoke(emptyList()) }
    }

    @Synchronized
    fun restore(snapshot: List<VoiceTurnLifecycleEvent>) {
        events.clear()
        snapshot.takeLast(capacity).forEach(events::addLast)
        sequence.set((events.maxOfOrNull { it.sequence } ?: -1L) + 1L)
        runCatching { snapshotObserver?.invoke(events.toList()) }
    }

    @Synchronized
    fun observeSnapshots(observer: ((List<VoiceTurnLifecycleEvent>) -> Unit)?) {
        snapshotObserver = observer
        runCatching { observer?.invoke(events.toList()) }
    }

    companion object {
        const val DEFAULT_CAPACITY = 512
        const val MAX_TURN_ID_LENGTH = 128
        const val MAX_COMPONENT_LENGTH = 64
        const val MAX_LOCALE_LENGTH = 32
    }
}

/** Bounded process-local lifecycle evidence; no transcript, prompt, response, or audio content. */
object VoiceTurnLifecycleDiagnostics {
    const val DEFAULT_EXPORT_LIMIT = 40
    private const val PREFS = "friday_voice_diagnostics"
    private const val EVENTS_KEY = "turn_lifecycle_events"
    private val allowedComponents = setOf("stt", "turn-path", "cognition", "voice-output", "voice-service")
    val recorder = VoiceTurnLifecycleRecorder()

    @Synchronized
    fun initialize(context: android.content.Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val stored = runCatching { org.json.JSONArray(prefs.getString(EVENTS_KEY, "[]")) }.getOrDefault(org.json.JSONArray())
        val restored = buildList {
            for (index in 0 until stored.length()) {
                val item = stored.optJSONObject(index) ?: continue
                val stage = runCatching { VoiceTurnStage.valueOf(item.optString("stage")) }.getOrNull() ?: continue
                val component = item.optString("component").takeIf { it in allowedComponents } ?: "other"
                val locale = if (item.isNull("locale_tag")) null else item.optString("locale_tag")
                    .takeIf { it.isNotBlank() && it.length <= VoiceTurnLifecycleRecorder.MAX_LOCALE_LENGTH }
                val turnId = item.optString("turn_id").takeIf {
                    it.isNotBlank() && it.length <= VoiceTurnLifecycleRecorder.MAX_TURN_ID_LENGTH
                } ?: continue
                add(VoiceTurnLifecycleEvent(
                    turnId = turnId,
                    sequence = item.optLong("sequence").coerceAtLeast(0L),
                    stage = stage,
                    localeTag = locale,
                    component = component,
                    timestampMs = item.optLong("timestamp_ms").coerceAtLeast(0L)
                ))
            }
        }
        recorder.restore(restored)
        recorder.observeSnapshots { events ->
            val json = org.json.JSONArray().apply {
                events.forEach { event ->
                    put(org.json.JSONObject()
                        .put("turn_id", event.turnId)
                        .put("sequence", event.sequence)
                        .put("stage", event.stage.name)
                        .put("locale_tag", event.localeTag ?: org.json.JSONObject.NULL)
                        .put("component", event.component)
                        .put("timestamp_ms", event.timestampMs))
                }
            }
            prefs.edit().putString(EVENTS_KEY, json.toString()).apply()
        }
    }

    fun snapshotJson(
        source: VoiceTurnLifecycleRecorder = recorder,
        limit: Int = DEFAULT_EXPORT_LIMIT
    ): org.json.JSONObject {
        require(limit in 1..VoiceTurnLifecycleRecorder.DEFAULT_CAPACITY)
        val retained = source.snapshot()
        val events = retained.takeLast(limit)
        return org.json.JSONObject()
            .put("scope", "persistent_bounded_content_free")
            .put("retained_event_count", retained.size)
            .put("returned_event_count", events.size)
            .put("truncated", retained.size > events.size)
            .put("events", org.json.JSONArray().apply {
                events.forEach { event ->
                    put(
                        org.json.JSONObject()
                            .put("turn_id", event.turnId)
                            .put("sequence", event.sequence)
                            .put("stage", event.stage.name)
                            .put("locale_tag", event.localeTag ?: org.json.JSONObject.NULL)
                            .put("component", event.component.takeIf { it in allowedComponents } ?: "other")
                            .put("timestamp_ms", event.timestampMs)
                    )
                }
            })
    }
}

