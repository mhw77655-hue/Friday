package ai.friday.assistant.diagnostics

import android.content.Context
import java.util.UUID

/** Stores only non-secret pairing metadata; private identity material stays in Android Keystore. */
class FridayInspectionRelayStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "friday_live_inspection",
        Context.MODE_PRIVATE
    )

    init {
        // Existing paired installs must not inherit an old always-on setting.
        // Apply this migration once, then require a fresh affirmative opt-in.
        if (preferences.getInt(KEY_PRIVACY_DEFAULT_VERSION, 0) < 2) {
            preferences.edit()
                .putBoolean(KEY_ENABLED, false)
                .putLong(KEY_CONSENTED_AT, 0L)
                .putLong(KEY_ENABLED_UNTIL, 0L)
                .putBoolean(KEY_TASK_INTAKE_ENABLED, false)
                .putInt(KEY_PRIVACY_DEFAULT_VERSION, 2)
                .putString(KEY_STATUS, "External inspection paused by privacy update")
                .apply()
        }
    }

    fun serverUrl(): String? = preferences.getString(KEY_SERVER_URL, null)
    fun deviceId(): String = preferences.getString(KEY_DEVICE_ID, null)
        ?: UUID.randomUUID().toString().also { preferences.edit().putString(KEY_DEVICE_ID, it).apply() }
    fun isEnrolled(): Boolean = preferences.getBoolean(KEY_ENROLLED, false)
    fun isTaskIntakeEnabled(): Boolean = isEnabled() && preferences.getBoolean(KEY_TASK_INTAKE_ENABLED, false)
    fun isEnabled(): Boolean {
        val enabled = preferences.getBoolean(KEY_ENABLED, false)
        val expiresAt = preferences.getLong(KEY_ENABLED_UNTIL, 0L)
        if (!enabled) return false
        if (expiresAt <= System.currentTimeMillis()) {
            preferences.edit()
                .putBoolean(KEY_ENABLED, false)
                .putLong(KEY_ENABLED_UNTIL, 0L)
                .putLong(KEY_CONSENTED_AT, 0L)
                .putBoolean(KEY_TASK_INTAKE_ENABLED, false)
                .putString(KEY_STATUS, "Inspection session expired; external sharing is off")
                .apply()
            return false
        }
        return true
    }
    fun remainingSessionMs(): Long =
        if (isEnabled()) (preferences.getLong(KEY_ENABLED_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)
        else 0L

    /**
     * Renew the short inspection lease only while an unexpired owner opt-in is
     * still active. This never creates consent, changes its timestamp, or
     * changes the separately granted task-intake permission.
     */
    fun renewSession(): Boolean {
        if (!isEnrolled() || !isEnabled()) return false
        preferences.edit()
            .putLong(KEY_ENABLED_UNTIL, System.currentTimeMillis() + SESSION_DURATION_MS)
            .apply()
        return true
    }

    fun status(): String = preferences.getString(KEY_STATUS, "Not paired") ?: "Not paired"

    fun saveEnrollment(serverUrl: String) {
        preferences.edit()
            .putString(KEY_SERVER_URL, serverUrl)
            .putBoolean(KEY_ENROLLED, true)
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_TASK_INTAKE_ENABLED, false)
            .putLong(KEY_CONSENTED_AT, 0L)
            .putLong(KEY_ENABLED_UNTIL, 0L)
            .putString(KEY_STATUS, "Paired; external inspection is off")
            .apply()
    }

    fun setEnabled(enabled: Boolean) {
        val allowed = enabled && isEnrolled()
        preferences.edit()
            .putBoolean(KEY_ENABLED, allowed)
            .putBoolean(KEY_TASK_INTAKE_ENABLED, false)
            .putLong(KEY_CONSENTED_AT, if (allowed) System.currentTimeMillis() else 0L)
            .putLong(KEY_ENABLED_UNTIL, if (allowed) System.currentTimeMillis() + SESSION_DURATION_MS else 0L)
            .putString(KEY_STATUS, if (allowed) "Inspection session enabled by owner (15-minute renewable lease)" else "Inspection paused")
            .apply()
    }

    /** Separate, default-OFF permission for receiving bounded proposals into the local inbox. */
    fun setTaskIntakeEnabled(enabled: Boolean) {
        val allowed = enabled && isEnabled() && isEnrolled()
        preferences.edit().putBoolean(KEY_TASK_INTAKE_ENABLED, allowed).apply()
    }

    fun setStatus(status: String) {
        preferences.edit().putString(KEY_STATUS, status.take(120)).apply()
    }

    fun clearEnrollment() {
        preferences.edit()
            .remove(KEY_SERVER_URL)
            .remove(KEY_DEVICE_ID)
            .putBoolean(KEY_ENROLLED, false)
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_TASK_INTAKE_ENABLED, false)
            .putLong(KEY_ENABLED_UNTIL, 0L)
            .putLong(KEY_CONSENTED_AT, 0L)
            .putString(KEY_STATUS, "Access revoked on this phone")
            .apply()
    }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_ENROLLED = "enrolled"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_TASK_INTAKE_ENABLED = "task_intake_enabled"
        private const val KEY_STATUS = "status"
        private const val KEY_CONSENTED_AT = "consented_at_epoch_ms"
        private const val KEY_PRIVACY_DEFAULT_VERSION = "privacy_default_version"
        private const val KEY_ENABLED_UNTIL = "enabled_until_epoch_ms"
        private const val SESSION_DURATION_MS = 15L * 60L * 1000L
    }
}
