package ai.friday.assistant.integration.antigem

import android.content.Context

/**
 * Stores only the lossy allowlisted summary after the owner explicitly shares it with
 * Builder. The raw AntiGem response is never persisted.
 */
class AntiGemDiagnosticReportStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun saveForBuilder(report: AntiGemDiagnosticReport) {
        val safeEvidence = report.toBuilderEvidence()
        require(safeEvidence.isNotBlank() && safeEvidence.length <= AntiGemDiagnosticReport.MAX_BUILDER_EVIDENCE_CHARS)
        check(preferences.edit()
            .putString(KEY_EVIDENCE, safeEvidence)
            .putLong(KEY_FETCHED_AT, report.fetchedAtEpochMs)
            .commit()) { "Sanitized AntiGem evidence could not be saved for Builder." }
    }

    fun readBuilderEvidence(): String? {
        val fetchedAt = preferences.getLong(KEY_FETCHED_AT, 0L)
        if (!isFreshEvidence(fetchedAt, System.currentTimeMillis())) return null
        return preferences.getString(KEY_EVIDENCE, null)
            ?.takeIf { it.isNotBlank() && it.length <= AntiGemDiagnosticReport.MAX_BUILDER_EVIDENCE_CHARS }
    }

    fun clearBuilderEvidence() {
        check(preferences.edit().remove(KEY_EVIDENCE).remove(KEY_FETCHED_AT).commit()) {
            "Sanitized AntiGem evidence could not be cleared."
        }
    }

    fun isAvailableForBuilder(): Boolean = readBuilderEvidence() != null

    companion object {
        private const val PREFERENCES = "friday_antigem_diagnostic_evidence"
        private const val KEY_EVIDENCE = "sanitized_builder_evidence"
        private const val KEY_FETCHED_AT = "fetched_at_epoch_ms"
        const val MAX_EVIDENCE_AGE_MS = 24L * 60L * 60L * 1_000L

        internal fun isFreshEvidence(fetchedAtEpochMs: Long, nowEpochMs: Long): Boolean {
            val age = nowEpochMs - fetchedAtEpochMs
            return fetchedAtEpochMs > 0L && age in 0L..MAX_EVIDENCE_AGE_MS
        }
    }
}
