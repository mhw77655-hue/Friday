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

/** Chooses the requested voice path at the start of each recognition session. */
class SelectableSpeechRecognizerPort(
    private val isAdvancedEnabled: () -> Boolean,
    private val simple: SpeechRecognizerPort,
    private val advanced: SpeechRecognizerPort
) : SpeechRecognizerPort {
    @Volatile private var active: SpeechRecognizerPort = simple

    private fun selected(): SpeechRecognizerPort =
        if (isAdvancedEnabled()) advanced else simple

    override val requiresExclusiveMicrophone: Boolean
        get() = active.requiresExclusiveMicrophone

    override fun isRecognitionAvailable(): Boolean = selected().isRecognitionAvailable()
    override fun availabilityMessage(): String? = selected().availabilityMessage()
    override fun lastFailureMessage(): String? = active.lastFailureMessage()
    override fun lastFallbackWarningMessage(): String? = active.lastFallbackWarningMessage()

    override fun recognize(locale: java.util.Locale, onPartial: (String?) -> Unit, onResult: (String?) -> Unit) {
        active.cancel()
        active = selected()
        active.recognize(locale, onPartial, onResult)
    }

    override fun cancel() {
        // Never touch the legacy capture stack while the simple system path is active.
        active.cancel()
    }
}
