package ai.friday.assistant.tunnel

import androidx.annotation.Keep

/**
 * Thin JNI surface for the Android-hosted OpenAI Secure MCP Tunnel prototype.
 *
 * The API key is passed in memory only; callers retrieve it from the
 * Android Keystore-backed credential store and must never log or persist it
 * in plaintext. FridayTunnelRuntime owns the opt-in production lifecycle.
 */
@Keep
object TunnelNative {
    private val libraryLoaded: Boolean = runCatching {
        System.loadLibrary("fridaytunnel")
    }.isSuccess

    fun isAvailable(): Boolean = libraryLoaded

    /** Returns 0 when start is accepted, 1 for invalid configuration, 2 if already active. */
    external fun nativeStart(
        tunnelId: String,
        apiKey: String,
        organizationId: String,
        sourceRevision: String,
        snapshotPath: String
    ): Int

    /** 0 stopped, 1 starting, 2 ready, -1 failed. */
    external fun nativeStatus(): Int

    /** Sanitized native runtime error; never includes the API key. */
    external fun nativeLastError(): String

    /** Returns 0 when stopped, 1 if shutdown exceeded its timeout. */
    external fun nativeStop(): Int
}
