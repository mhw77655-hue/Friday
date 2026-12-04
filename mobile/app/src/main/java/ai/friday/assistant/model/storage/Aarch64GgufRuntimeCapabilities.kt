package ai.friday.assistant.model.storage

/**
 * Capability declaration for the exact AArch64 worker packaged by Friday.
 * This is architecture-level support, not a list of preferred model names.
 * The worker remains the final authority for tensor layout and GGUF details.
 */
object Aarch64GgufRuntimeCapabilities {
    const val adapterId = "llm.asm-aarch64"
    private val architectures = setOf("qwen3", "qwen35")

    fun rejectionReason(inspection: GgufInspection): String? =
        if (inspection.architecture in architectures) null
        else "The packaged AArch64 runtime does not execute GGUF architecture '${inspection.architecture}'. " +
            "Its declared architecture support is: ${architectures.sorted().joinToString(", ")}. " +
            "The imported file remains stored; no model substitution was attempted."
}
