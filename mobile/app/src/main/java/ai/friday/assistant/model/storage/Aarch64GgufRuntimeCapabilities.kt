package ai.friday.assistant.model.storage

/**
 * Capability declaration for the exact pinned AArch64 llm.asm worker packaged
 * by Friday. Architecture, tensor storage and known chat-template fingerprints
 * are checked before the worker is launched; its own loader remains the final
 * authority for shapes, token IDs and model-specific layout constraints.
 */
object Aarch64GgufRuntimeCapabilities {
    const val adapterId = "llm.asm-aarch64"

    private val architectures = setOf("qwen3", "qwen35")

    // Exact FNV-1a fingerprints from the pinned worker's gguf.s template table.
    // The importer remains model-neutral; this is the selected adapter's real
    // execution capability declaration.
    private val supportedChatTemplateFingerprints = mapOf(
        "qwen3" to setOf(
            "25c53352722a3ce6",
            "16df8fc8bc7d0164",
            "b54ff7c6019392bd",
            "959a4551391a6549"
        ),
        "qwen35" to setOf("ec78de75eacfb478")
    )

    // GGML tensor type IDs from GGUF. These are the types accepted by the
    // pinned worker's GGUF loader; Q4_0, IQ types and unknown future types
    // are deliberately not guessed or passed through as if compatible.
    private val supportedTensorTypes = mapOf(
        0L to "F32",
        1L to "F16",
        8L to "Q8_0",
        10L to "Q2_K",
        11L to "Q3_K",
        12L to "Q4_K",
        13L to "Q5_K",
        14L to "Q6_K",
        30L to "BF16"
    )

    fun rejectionReason(
        inspection: GgufInspection,
        workerSupportsQ4K: Boolean = true
    ): String? {
        if (inspection.q4kEmbeddingUnsupported) {
            return "This GGUF uses a Q4_K token embedding, but the pinned AArch64 worker has no Q4_K embedding kernel. The model is retained; no conversion or substitution was attempted."
        }
        return rejectionReason(
            architecture = inspection.architecture,
            tensorTypes = inspection.tensorTypes,
            workerSupportsQ4K = workerSupportsQ4K,
            q4kEmbeddingUnsupported = inspection.q4kEmbeddingUnsupported,
            chatTemplateFnv1a64 = inspection.chatTemplateFnv1a64,
            chatTemplateFormat = inspection.chatTemplateFormat
        )
    }

    /** Fast preflight from the verified metadata already held by the vault registry. */
    fun rejectionReason(
        architecture: String,
        tensorTypes: Set<Long>,
        workerSupportsQ4K: Boolean = true,
        q4kEmbeddingUnsupported: Boolean = false,
        chatTemplateFnv1a64: String? = null,
        chatTemplateFormat: String? = null
    ): String? {
        if (architecture !in architectures) {
            return "The packaged AArch64 runtime does not execute GGUF architecture '$architecture'. " +
                "Its declared architecture support is: ${architectures.sorted().joinToString(", ")}. " +
                "The imported file remains stored; no model substitution was attempted."
        }

        if (12L in tensorTypes && !workerSupportsQ4K) {
            return "The selected portable ARMv8.0 worker cannot execute Q4_K tensors; Q4_K requires the dot-product optimized worker. " +
                "The imported file remains stored; no model substitution was attempted."
        }

        val unsupported = tensorTypes - supportedTensorTypes.keys
        if (unsupported.isNotEmpty()) {
            val labels = unsupported.sorted().joinToString(", ") { type ->
                GGML_TYPE_NAMES[type] ?: "unknown GGML type $type"
            }
            return "The packaged AArch64 runtime cannot load GGUF tensor type(s): $labels. " +
                "Supported tensor types are: ${supportedTensorTypes.values.sorted().joinToString(", ")}. " +
                "The imported file remains stored; no model substitution was attempted."
        }

        if (q4kEmbeddingUnsupported) {
            return "This GGUF uses Q4_K embeddings for token_embd.weight, which the packaged worker cannot execute. The imported file remains stored; no model substitution was attempted."
        }

        // Null format is reserved for legacy registry records written before
        // template fingerprints existed. Their private GGUF is re-inspected
        // during activation; a confirmed missing or unsupported template fails closed.
        if (chatTemplateFormat != null) {
            if (chatTemplateFormat != "STRING" || chatTemplateFnv1a64 == null) {
                return "GGUF tokenizer.chat_template is $chatTemplateFormat, but this worker requires a string chat template. The imported file remains stored; no model substitution was attempted."
            }
            val supported = supportedChatTemplateFingerprints[architecture].orEmpty()
            if (chatTemplateFnv1a64 !in supported) {
                val known = supported.sorted().joinToString(", ") { "0x$it" }.ifBlank { "none" }
                return "The packaged AArch64 worker does not support this $architecture chat-template fingerprint (0x$chatTemplateFnv1a64). Supported fingerprints for this adapter: $known. The imported file remains stored; no model substitution was attempted."
            }
        }

        return null
    }

    private val GGML_TYPE_NAMES = mapOf(
        2L to "Q4_0",
        3L to "Q4_1",
        4L to "Q4_2",
        5L to "Q4_3",
        6L to "Q5_0",
        7L to "Q5_1",
        9L to "Q8_1",
        15L to "Q8_K",
        16L to "IQ2_XXS",
        17L to "IQ2_XS",
        18L to "IQ3_XXS",
        19L to "IQ1_S",
        20L to "IQ4_NL",
        21L to "IQ3_S",
        22L to "IQ2_S",
        23L to "IQ4_XS",
        24L to "I8",
        25L to "I16",
        26L to "I32",
        27L to "I64",
        28L to "F64",
        29L to "IQ1_M",
        31L to "Q4_0_4_4 (removed)",
        32L to "Q4_0_4_8 (removed)",
        33L to "Q4_0_8_8 (removed)",
        34L to "TQ1_0",
        35L to "TQ2_0",
        39L to "MXFP4",
        40L to "NVFP4",
        41L to "Q1_0",
        42L to "Q2_0",
        43L to "F8_E4M3"
    )
}
