package ai.friday.assistant.voice

/**
 * R2 — the voice model manifest: the surviving-artifact recipe for every model
 * the habitat can lazily acquire. Records what to download, where from, what
 * it costs (disk/RAM), and which provider speaks through it. Models are NOT
 * eagerly loaded — [VoiceModelManager] acquires on first use and can unload.
 *
 * Sources: sherpa-onnx public GitHub releases `tts-models` and `asr-models`.
 * TTS packs use provider-specific model/tokens/voice files; Moonshine ASR packs
 * use `encoder_model.ort`, `decoder_model_merged.ort`, and `tokens.txt`.
 */
object VoiceModelManifest {

    const val BASE_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models"
    const val ASR_BASE_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models"

    /** kokoro-en-v0_19 (int8) — the first production native model: English, 11 speakers, CPU-friendly. */
    val kokoroEnInt8 = VoiceModelEntry(
        id = "kokoro-int8-en-v0_19",
        providerId = "sherpa",
        displayName = "Kokoro English (int8)",
        languages = setOf("en"),
        sizeMb = 103,
        expectedRamMb = 220,
        expectedCpuPercent = 25.0,
        downloadUrl = "$BASE_URL/kokoro-int8-en-v0_19.tar.bz2",
        archiveFileName = "kokoro-int8-en-v0_19.tar.bz2",
        modelFile = "model.onnx",
        tokensFile = "tokens.txt",
        voicesFile = "voices.bin",
        speakerCount = 11,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.HIGH,
        startupCostMs = 6_000,
        latencyMs = 350
    )


    /** Piper VITS Amy Low — compact, speed-first English US voice for phone CPU inference. */
    val piperEnglishAmyLow = VoiceModelEntry(
        id = "piper-en-us-amy-low",
        providerId = "piper",
        displayName = "Piper English US (Amy · Low)",
        languages = setOf("en"),
        sizeMb = 64,
        expectedRamMb = 128,
        expectedCpuPercent = 18.0,
        downloadUrl = "$BASE_URL/vits-piper-en_US-amy-low.tar.bz2",
        archiveFileName = "vits-piper-en_US-amy-low.tar.bz2",
        modelFile = "en_US-amy-low.onnx",
        tokensFile = "tokens.txt",
        voicesFile = "",
        speakerCount = 1,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.MEDIUM,
        startupCostMs = 2_500,
        latencyMs = 180
    )

    /** kokoro-en-v0_19 (fp32) — slightly higher quality, ~3x the download. */
    val kokoroEnFp32 = kokoroEnInt8.copy(
        id = "kokoro-en-v0_19",
        displayName = "Kokoro English (fp32)",
        sizeMb = 320,
        expectedRamMb = 400,
        downloadUrl = "$BASE_URL/kokoro-en-v0_19.tar.bz2",
        archiveFileName = "kokoro-en-v0_19.tar.bz2",
        startupCostMs = 9_000
    )

    /**
     * kokoro-multilingual v1.0 (int8) — 8 languages (en/ja/zh/es/fr/de/hi/it),
     * 53 speakers. The future swap when multilingual Kokoro is promoted.
     */
    val kokoroMultiLangInt8 = kokoroEnInt8.copy(
        id = "kokoro-int8-multi-lang-v1_0",
        providerId = "sherpa",
        displayName = "Kokoro Multilingual (int8)",
        languages = setOf("en", "ja", "zh", "es", "fr", "de", "hi", "it"),
        sizeMb = 132,
        expectedRamMb = 280,
        downloadUrl = "$BASE_URL/kokoro-int8-multi-lang-v1_0.tar.bz2",
        archiveFileName = "kokoro-int8-multi-lang-v1_0.tar.bz2",
        speakerCount = 53,
        startupCostMs = 7_000,
        latencyMs = 400
    )

    /**
     * Nabra-82M Arabic int8 Kokoro pack. Offline Arabic speech, but MSA rather
     * than Egyptian dialect; use as a truthful local Arabic baseline.
     * Archive SHA-256: e7c644fabb1529190de9a2f7d6044f88c26bf6d9b717ad41ef5d2b748e01459b.
     */
    val nabraArabicInt8 = VoiceModelEntry(
        id = "nabra-82m-arabic-int8",
        providerId = "sherpa-arabic",
        displayName = "Nabra Arabic (int8 · MSA)",
        languages = linkedSetOf("ar-EG", "ar"),
        sizeMb = 85,
        expectedRamMb = 190,
        expectedCpuPercent = 28.0,
        downloadUrl = "$BASE_URL/nabra-82m-arabic-int8.tar.bz2",
        archiveFileName = "nabra-82m-arabic-int8.tar.bz2",
        modelFile = "model.int8.onnx",
        tokensFile = "tokens.txt",
        voicesFile = "voices.bin",
        speakerCount = 1,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.HIGH,
        startupCostMs = 4_000,
        latencyMs = 500,
        archiveSha256 = "e7c644fabb1529190de9a2f7d6044f88c26bf6d9b717ad41ef5d2b748e01459b"
    )

    /**
     * Pocket TTS int8 — offline English zero-shot voice cloning from a WAV
     * reference. No transcript is required. The ~99MB pack is downloaded only
     * when a reference voice is actually used; it is never bundled or preloaded.
     */
    val pocketTtsEnInt8 = VoiceModelEntry(
        id = "pocket-tts-int8-en-2026-01-26",
        providerId = "pocket",
        displayName = "Pocket TTS English (int8 · reference cloning)",
        languages = setOf("en"),
        sizeMb = 150,
        expectedRamMb = 512,
        expectedCpuPercent = 35.0,
        downloadUrl = "$BASE_URL/sherpa-onnx-pocket-tts-int8-2026-01-26.tar.bz2",
        archiveFileName = "sherpa-onnx-pocket-tts-int8-2026-01-26.tar.bz2",
        modelFile = "lm_flow.int8.onnx",
        tokensFile = "vocab.json",
        voicesFile = "token_scores.json",
        speakerCount = 1,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.HIGH,
        startupCostMs = 12_000,
        latencyMs = 1_200,
        archiveSha256 = "2f3b88823cbbb9bf0b2477ec8ae7b3fec417b3a87b6bb5f256dba66f2ad967cb",
        requiredFiles = listOf(
            "lm_main.int8.onnx",
            "encoder.onnx",
            "decoder.int8.onnx",
            "text_conditioner.onnx",
            "vocab.json",
            "token_scores.json"
        )
    )
    val moonshineArabicV2 = VoiceModelEntry(
        id = "moonshine-base-ar-v2-2026-02-27", providerId = "sherpa-moonshine-ar",
        displayName = "Moonshine v2 Arabic (int8)", languages = linkedSetOf("ar", "ar-EG"),
        sizeMb = 135, expectedRamMb = 512, expectedCpuPercent = 35.0,
        downloadUrl = "$ASR_BASE_URL/sherpa-onnx-moonshine-base-ar-quantized-2026-02-27.tar.bz2",
        archiveFileName = "sherpa-onnx-moonshine-base-ar-quantized-2026-02-27.tar.bz2",
        modelFile = "encoder_model.ort", tokensFile = "tokens.txt", voicesFile = "", speakerCount = 0,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.HIGH,
        startupCostMs = 2_000, latencyMs = 400,
        archiveSha256 = "4d3f16fe354d8536d3323d3eaf4c12fafb1976b5dc0a12862ab25934da94285b",
        requiredFiles = listOf("decoder_model_merged.ort", "LICENSE")
    )

    val moonshineEnglishV2 = VoiceModelEntry(
        id = "moonshine-base-en-v2-2026-02-27", providerId = "sherpa-moonshine-en",
        displayName = "Moonshine v2 English (int8)", languages = linkedSetOf("en", "en-US", "en-GB"),
        sizeMb = 135, expectedRamMb = 512, expectedCpuPercent = 35.0,
        downloadUrl = "$ASR_BASE_URL/sherpa-onnx-moonshine-base-en-quantized-2026-02-27.tar.bz2",
        archiveFileName = "sherpa-onnx-moonshine-base-en-quantized-2026-02-27.tar.bz2",
        modelFile = "encoder_model.ort", tokensFile = "tokens.txt", voicesFile = "", speakerCount = 0,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.HIGH,
        startupCostMs = 2_000, latencyMs = 350,
        archiveSha256 = "43232c1d13013d37317163baec3135bd771a186a4356f28c889bab453bb0e891",
        requiredFiles = listOf("decoder_model_merged.ort", "LICENSE")
    )

    /** Language-agnostic Silero VAD v5 int8 front-end (official sherpa-onnx release asset). */
    val sileroVadInt8 = VoiceModelEntry(
        id = "silero-vad-v5-int8",
        providerId = "sherpa-vad",
        displayName = "Silero VAD v5 (int8)",
        languages = emptySet(),
        sizeMb = 1,
        expectedRamMb = 16,
        expectedCpuPercent = 2.0,
        downloadUrl = "$ASR_BASE_URL/silero_vad.int8.onnx",
        archiveFileName = "silero_vad.int8.onnx",
        modelFile = "silero_vad.int8.onnx",
        tokensFile = "",
        voicesFile = "",
        speakerCount = 0,
        quality = ai.friday.assistant.voice.provider.VoiceQuality.HIGH,
        startupCostMs = 250,
        latencyMs = 20,
        archiveSha256 = "c36d490aff5ab924ca6c7aeec4d8f6bd3d22db6fa17611b9c5b17eae58ac3a20"
    )

    val ALL: List<VoiceModelEntry> = listOf(
        piperEnglishAmyLow, kokoroEnInt8, kokoroEnFp32, kokoroMultiLangInt8,
        nabraArabicInt8, pocketTtsEnInt8, moonshineArabicV2, moonshineEnglishV2, sileroVadInt8
    )

    fun byId(id: String): VoiceModelEntry? = ALL.firstOrNull { it.id == id }
}

/**
 * One downloadable model. [expectedRamMb]/[expectedCpuPercent] feed
 * [ai.friday.assistant.resource.ResourceGovernor] admission so the habitat never
 * loads a second model the device can't afford.
 */
data class VoiceModelEntry(
    val id: String,
    val providerId: String,
    val displayName: String,
    val languages: Set<String>,
    val sizeMb: Long,
    val expectedRamMb: Long,
    val expectedCpuPercent: Double,
    val downloadUrl: String,
    val archiveFileName: String,
    val modelFile: String,
    val tokensFile: String,
    val voicesFile: String,
    val speakerCount: Int,
    val quality: ai.friday.assistant.voice.provider.VoiceQuality,
    val startupCostMs: Long,
    val latencyMs: Long,
    /** Optional SHA-256 of the downloaded archive, verified before extraction. */
    val archiveSha256: String? = null,
    /** Additional files required by multi-graph TTS packs. */
    val requiredFiles: List<String> = emptyList()
)
