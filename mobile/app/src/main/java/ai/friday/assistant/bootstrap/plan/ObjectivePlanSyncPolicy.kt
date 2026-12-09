package ai.friday.assistant.bootstrap.plan

/** Pure policy for importing the canonical plan once per installed app revision. */
internal object ObjectivePlanSyncPolicy {

    fun isCurrentPlan(
        existingPlanValid: Boolean,
        metadataMatches: Boolean,
        installedSourceRevision: String?,
        currentSourceRevision: String
    ): Boolean {
        val installed = installedSourceRevision?.trim()?.takeIf { it.isNotEmpty() }
        val current = currentSourceRevision.trim().takeIf { it.isNotEmpty() } ?: "unknown"
        return existingPlanValid && metadataMatches && installed != null && installed == current
    }

    fun shouldSeedBundledPlan(
        existingPlanValid: Boolean,
        metadataMatches: Boolean,
        installedSourceRevision: String?,
        currentSourceRevision: String
    ): Boolean = !isCurrentPlan(
        existingPlanValid = existingPlanValid,
        metadataMatches = metadataMatches,
        installedSourceRevision = installedSourceRevision,
        currentSourceRevision = currentSourceRevision
    )

    fun oneTimeWorkName(baseName: String, sourceRevision: String): String {
        require(baseName.isNotBlank()) { "Plan sync work name must not be blank." }
        val revision = sourceRevision.filter { it.isLetterOrDigit() }
            .take(12)
            .ifBlank { "unknown" }
        return "$baseName-$revision"
    }
}
