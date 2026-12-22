package ai.friday.assistant.business

import android.content.Context

/**
 * Explicit package allowlist for notification capture. Disabled by default.
 * Only package names observed by Friday's existing notification listener can
 * be enabled. Captured content is kept in the local business inbox for review.
 */
class BusinessNotificationCaptureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME, Context.MODE_PRIVATE
    )

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun recordObservedPackage(packageName: String) {
        if (packageName.isBlank() || packageName.length > 200) return
        val next = (observedPackages().filterNot { it == packageName } + packageName).takeLast(MAX_OBSERVED_PACKAGES)
        prefs.edit().putStringSet(KEY_OBSERVED, next.toSet()).apply()
    }

    fun observedPackages(): Set<String> =
        prefs.getStringSet(KEY_OBSERVED, emptySet())?.toSet().orEmpty()

    fun allowedPackages(): Set<String> =
        prefs.getStringSet(KEY_ALLOWED, emptySet())?.toSet().orEmpty()

    fun isPackageAllowed(packageName: String): Boolean =
        packageName in allowedPackages()

    fun setPackageAllowed(packageName: String, allowed: Boolean) {
        require(packageName.isNotBlank() && packageName.length <= 200)
        val next = allowedPackages().toMutableSet()
        if (allowed) next += packageName else next -= packageName
        prefs.edit().putStringSet(KEY_ALLOWED, next).apply()
    }

    companion object {
        private const val PREFS_NAME = "friday_business_notification_capture"
        private const val KEY_ENABLED = "capture_enabled"
        private const val KEY_OBSERVED = "observed_packages"
        private const val KEY_ALLOWED = "allowed_packages"
        private const val MAX_OBSERVED_PACKAGES = 100
    }
}
