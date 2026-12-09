package ai.friday.assistant.ui.preferences

import android.content.Context

/** Shared persistence for Friday's response-style instruction. */
object FridayPersonaPreferences {
    private const val PREFS_NAME = "friday_settings"
    private const val KEY_PERSONA = "persona_text"

    fun read(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PERSONA, "")
            .orEmpty()

    fun save(context: Context, value: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PERSONA, value)
            .apply()
    }
}
