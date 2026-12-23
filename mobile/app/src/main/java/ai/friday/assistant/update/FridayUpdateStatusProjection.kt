package ai.friday.assistant.update

internal data class FridayUpdateStatusProjectionResult(
    val status: String,
    val isStale: Boolean,
    val reportedVersionCode: Long?
)

/**
 * A persisted update message is historical. When it embeds an "up to date"
 * version, compare it with the package identity Android reports now.
 */
internal object FridayUpdateStatusProjection {
    private val upToDateVersion = Regex(
        """up to date \(version code ([0-9]+)\)""",
        RegexOption.IGNORE_CASE
    )

    fun project(
        lastRecordedStatus: String,
        installedVersionCode: Long?
    ): FridayUpdateStatusProjectionResult {
        val recorded = upToDateVersion.find(lastRecordedStatus)
            ?.groupValues?.getOrNull(1)?.toLongOrNull()
        val stale = recorded != null &&
            installedVersionCode != null &&
            installedVersionCode > 0L &&
            recorded != installedVersionCode
        val status = if (stale) {
            "Stored update check reports version code $recorded, but PackageManager reports installed version code $installedVersionCode. The stored status is stale."
        } else {
            lastRecordedStatus
        }
        return FridayUpdateStatusProjectionResult(status, stale, recorded)
    }
}
