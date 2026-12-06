package ai.friday.assistant.tunnel

import android.content.Context
import ai.friday.assistant.diagnostics.FridayInspectionRelayRuntime

/**
 * Compatibility facade retained for existing Friday lifecycle/settings call
 * sites. The old embedded OpenAI MCP tunnel and its parallel task/command
 * workers are retired. The only active remote transport is the enrolled,
 * outbound, device-authenticated Live Control WebSocket.
 */
object FridayTunnelRuntime {
    fun isEnabled(context: Context): Boolean =
        FridayTunnelCredentialStore(context.applicationContext).isEnabled()

    fun status(context: Context): String {
        if (!isEnabled(context)) return "disabled"
        return FridayInspectionRelayRuntime.status(context.applicationContext)
    }

    /** The replacement relay exposes classified status, not raw native errors. */
    fun lastError(context: Context): String = ""

    @Synchronized
    fun start(context: Context) {
        val app = context.applicationContext
        if (!isEnabled(app) || !FridayInspectionRelayRuntime.isEnrolled(app)) return
        FridayInspectionRelayRuntime.startFromExistingTunnelAuthorization(app)
    }

    @Synchronized
    fun stop() {
        FridayInspectionRelayRuntime.stopFromExistingTunnelAuthorization()
    }

    /**
     * Retire the old transport without touching the enrolled device identity.
     * Explicit credential clearing remains a separate owner action.
     */
    suspend fun clearCredentials(context: Context) {
        stop()
        FridayInspectionRelayRuntime.stop()
        FridayTunnelCredentialStore(context.applicationContext).clear()
    }
}
