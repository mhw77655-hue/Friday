package ai.friday.assistant.livecontrol

import android.content.Context
internal class FridayEngineeringUiScopeStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    init {
        if (!preferences.getBoolean(KEY_INITIALIZED, false)) {
            @Suppress("DEPRECATION")
            val installedDefaults = DEFAULT_APPROVED_PACKAGES.filter { packageName ->
                runCatching { appContext.packageManager.getApplicationInfo(packageName, 0) }.isSuccess
            }.toSet()
            check(preferences.edit()
                .putStringSet(KEY_APPROVED, installedDefaults)
                .putBoolean(KEY_INITIALIZED, true)
                .commit()) { "ui_default_package_approval_persist_failed" }
        }
    }

    fun approvedPackages(): Set<String> =
        (preferences.getStringSet(KEY_APPROVED, emptySet()) ?: emptySet()) + appContext.packageName

    fun isApproved(packageName: String): Boolean = packageName in approvedPackages()

    @Suppress("DEPRECATION")
    fun approve(packageName: String) {
        require(packageName.matches(PACKAGE_NAME)) { "ui_package_name_invalid" }
        require(packageName != appContext.packageName) { "ui_primary_package_already_approved" }
        appContext.packageManager.getApplicationInfo(packageName, 0)
        val updated = approvedPackages().toMutableSet().apply { add(packageName) }
        check(preferences.edit().putStringSet(KEY_APPROVED, updated).commit()) {
            "ui_package_approval_persist_failed"
        }
    }

    fun revoke(packageName: String) {
        require(packageName != appContext.packageName) { "ui_primary_package_cannot_be_revoked" }
        val updated = approvedPackages().toMutableSet().apply { remove(packageName) }
        check(preferences.edit().putStringSet(KEY_APPROVED, updated).commit()) {
            "ui_package_revocation_persist_failed"
        }
    }

    companion object {
        private const val PREFERENCES = "friday_engineering_ui_scope"
        private const val KEY_APPROVED = "approved_packages"
        private const val KEY_INITIALIZED = "defaults_initialized"
        private val DEFAULT_APPROVED_PACKAGES = setOf(
            "com.android.chrome",
            "com.google.android.apps.nbu.files",
            "com.google.android.documentsui"
        )
        private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    }
}
