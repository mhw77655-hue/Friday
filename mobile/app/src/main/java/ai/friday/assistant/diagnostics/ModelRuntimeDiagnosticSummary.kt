package ai.friday.assistant.diagnostics

/**
 * Human-readable local inference status derived from the isolated GGUF backend,
 * never from the legacy active-provider selector (which intentionally remains
 * HEURISTIC/NONE for the human runtime).
 */
internal object ModelRuntimeDiagnosticSummary {
    fun summarize(
        residentLoaded: Boolean,
        residentAvailable: Boolean,
        reasoningLoaded: Boolean,
        reasoningAvailable: Boolean,
        selectedLocalModel: Boolean
    ): String = when {
        residentAvailable -> "offline GGUF resident tier loaded"
        reasoningAvailable -> "offline GGUF reasoning tier loaded"
        residentLoaded || reasoningLoaded ->
            "offline GGUF handle cached; isolated inference service unavailable; next wake will revalidate it"
        selectedLocalModel ->
            "offline GGUF selected; lazy load is waiting for a request and safe resource admission; model-free fallback remains available"
        else -> "no offline GGUF selected; model-free fallback active"
    }
}
