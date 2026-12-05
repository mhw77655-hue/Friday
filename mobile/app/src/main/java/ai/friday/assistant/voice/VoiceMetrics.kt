package ai.friday.assistant.voice

import java.util.ArrayDeque

/**
 * R2 — lightweight benchmark hooks for the voice organism.
 *
 * Metrics are a bounded rolling diagnostic window. Keeping this buffer bounded
 * is important on long-lived mobile processes: CopyOnWriteArrayList made every
 * append O(n) while retaining every metric forever.
 */
object VoiceMetrics {

    enum class Kind { SYNTHESIS, MODEL_LOAD, CANCEL, RECOVERY, ERROR }

    data class Metric(
        val kind: Kind,
        val provider: String? = null,
        val model: String? = null,
        val language: String? = null,
        val durationMs: Long,
        val note: String? = null,
        val timestampMs: Long = System.currentTimeMillis()
    )

    private const val MAX_RECORDS = 512
    private val records = ArrayDeque<Metric>()

    @Synchronized
    private fun append(metric: Metric) {
        records.addLast(metric)
        while (records.size > MAX_RECORDS) records.removeFirst()
    }

    /** [wallClockMs] is end-to-end synthesis time; [audioMs] the produced audio length. */
    fun recordSynthesis(provider: String, language: String, wallClockMs: Long, audioMs: Long, sampleRate: Int = 0) {
        append(
            Metric(
                kind = Kind.SYNTHESIS,
                provider = provider,
                language = language,
                durationMs = wallClockMs,
                note = "audioMs=$audioMs,sr=$sampleRate"
            )
        )
    }

    fun recordModelLoad(model: String, durationMs: Long, ok: Boolean) {
        append(Metric(Kind.MODEL_LOAD, model = model, durationMs = durationMs, note = if (ok) "loaded" else "failed"))
    }

    fun recordCancel(durationMs: Long) {
        append(Metric(Kind.CANCEL, durationMs = durationMs))
    }

    fun recordRecovery(durationMs: Long, note: String) {
        append(Metric(Kind.RECOVERY, durationMs = durationMs, note = note))
    }

    fun recordError(provider: String?, error: String) {
        append(Metric(Kind.ERROR, provider = provider, durationMs = 0, note = error))
    }

    @Synchronized
    fun snapshot(): List<Metric> = records.toList()

    /** Rolling RTF (synthesis wall-clock / audio duration) over the last [n] synthesis metrics. */
    fun rollingRtf(n: Int = 10): Double? {
        if (n <= 0) return null
        val synths = snapshot().filter { it.kind == Kind.SYNTHESIS }.takeLast(n)
        if (synths.isEmpty()) return null
        val values = synths.mapNotNull { m ->
            val audioMs = m.note?.substringAfter("audioMs=")?.substringBefore(",")?.toLongOrNull()
            if (audioMs != null && audioMs > 0) m.durationMs.toDouble() / audioMs else null
        }
        return values.takeIf { it.isNotEmpty() }?.average()
    }

    @Synchronized
    fun clear() = records.clear()

    internal const val RETENTION_CAPACITY_FOR_TESTS = MAX_RECORDS
}
