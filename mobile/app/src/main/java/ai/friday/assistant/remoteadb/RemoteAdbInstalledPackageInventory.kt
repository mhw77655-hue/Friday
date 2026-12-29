package ai.friday.assistant.remoteadb

/**
 * Strict parser for the output of the fixed command `pm list packages -3`.
 * This returns package identifiers only: no app data, permissions, files or
 * system packages are enumerated by this operation.
 */
internal object RemoteAdbInstalledPackageInventory {
    const val MAX_OUTPUT_CHARS = 128 * 1024
    const val MAX_PACKAGES = 500

    fun parse(output: String): List<String> {
        require(output.length <= MAX_OUTPUT_CHARS) { "remote_adb_package_inventory_output_too_large" }
        val packages = sortedSetOf<String>()
        output.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            require(line.startsWith("package:")) { "remote_adb_package_inventory_output_invalid" }
            val packageName = line.removePrefix("package:")
            val safe = RemoteAdbAppScopePolicy.validate(packageName)
            require(packages.add(safe)) { "remote_adb_package_inventory_duplicate" }
            require(packages.size <= MAX_PACKAGES) { "remote_adb_package_inventory_limit_exceeded" }
        }
        return packages.toList()
    }
}
