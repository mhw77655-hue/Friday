package ai.friday.assistant.trace

import android.content.Context
import java.io.File

/**
 * Explicit owner consent for recording raw conversation/model-prompt traces.
 * The preference is durable across process death; absence means disabled.
 */
class TurnTraceCapturePreference(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun isEnabled(): Boolean = preferences.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** The production composition uses this factory so consent and store state cannot drift. */
    fun createStore(file: File): JsonlTurnTraceStore =
        JsonlTurnTraceStore(file = file, initiallyEnabled = isEnabled())

    companion object {
        const val PREFERENCES_NAME = "friday_settings"
        const val KEY_ENABLED = "turn_trace_capture_enabled"
    }
}
