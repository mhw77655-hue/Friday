package ai.friday.assistant.model.nativeengine

/**
 * Thin JNI boundary for the exact llama.cpp b12971 build.
 *
 * This is a native-build foundation only. Production InferenceService is not
 * switched to it until streaming, cancellation, model-neutral admission,
 * transactional replacement and backend-contract parity are implemented.
 * Until then this class is loaded only by native-library instrumentation.
 */
internal class LlamaCppNative {
    external fun load(path: String, contextTokens: Int, threads: Int): Long
    external fun generate(handle: Long, prompt: String, maxTokens: Int, seed: Int): String?
    external fun unload(handle: Long)
    external fun nativeBuildRevision(): String
    external fun nativeSystemInfo(): String

    companion object {
        init {
            System.loadLibrary("friday_llama_b12971")
        }
    }
}
