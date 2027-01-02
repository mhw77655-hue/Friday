package ai.friday.assistant.remoteadb

/** Owner-approved package scope for the paired tablet. System security surfaces stay blocked. */
internal object RemoteAdbAppScopePolicy {
    const val DEFAULT_PACKAGE = "com.android.chrome"
    const val TERMUX_PACKAGE = "com.termux"
    private val PACKAGE_PATTERN = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    private val BLOCKED_PACKAGES = setOf(
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller"
    )

    fun validate(packageName: String): String {
        val value = packageName.trim()
        require(value.length in 3..255 && PACKAGE_PATTERN.matches(value)) {
            "remote_adb_package_name_invalid"
        }
        require(value !in BLOCKED_PACKAGES) { "remote_adb_system_security_package_blocked" }
        return value
    }

    fun isAllowed(packageName: String, approvedPackages: Set<String>): Boolean =
        packageName in approvedPackages && packageName !in BLOCKED_PACKAGES
}
