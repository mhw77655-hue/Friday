package ai.friday.assistant.voice

import android.content.Context

/** Owner-controlled selection between the simple Android recognizer and the retained local stack. */
object VoiceInputSettings {
    private const val PREFS = "friday_voice_input"
    private const val KEY_ADVANCED_LOCAL = "advanced_local_voice"

    fun isAdvancedLocalEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ADVANCED_LOCAL, false)

    fun setAdvancedLocalEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ADVANCED_LOCAL, enabled)
            .apply()
    }
}
