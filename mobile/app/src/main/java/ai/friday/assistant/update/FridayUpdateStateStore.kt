package ai.friday.assistant.update

import android.content.Context
import java.io.File
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small local index for a verified APK staged by the background updater.
 * The APK itself remains in Friday's private no-backup directory.
 */
class FridayUpdateStateStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    data class ProgressSnapshot(val phase: String, val percent: Int, val updatedAtEpochMs: Long)

    data class FailedArtifact(
        val release: FridayUpdateClient.Release,
        val apk: File?,
        val failure: String
    )

    /**
     * Keep failed APKs as immutable evidence, but allow a strictly newer signed
     * release to be staged as a forward-recovery candidate. The old failed APK
     * is not the active candidate pointer and is not overwritten.
     */
    fun saveStagedUnlessRecoveryRequired(staged: FridayUpdateClient.Result.Staged): Boolean {
        verifyPendingHealthCheck()
        if (hasPendingHealthCheck()) {
            // A pending or deferred install outcome must be resolved before
            // replacing the candidate whose identity the marker references.
            return false
        }
        val failedArtifacts = loadFailedArtifacts()
        val highestFailedVersion = maxOf(
            prefs.getLong(KEY_HIGHEST_FAILED_VERSION_CODE, -1L),
            failedArtifacts.maxOfOrNull { it.release.versionCode } ?: -1L
        )
        if (hasFailedRecoveryEvidence() && highestFailedVersion <= 0L) return false
        if (highestFailedVersion > 0L && staged.release.versionCode <= highestFailedVersion) {
            return false
        }
        return saveStaged(staged)
    }

    fun saveStaged(staged: FridayUpdateClient.Result.Staged): Boolean {
        val release = staged.release
        if (release.versionCode <= 0L) return false
        val previous = loadStaged()
        val committed = prefs.edit()
            .putLong(KEY_VERSION_CODE, release.versionCode)
            .putString(KEY_VERSION_NAME, release.versionName)
            .putString(KEY_SOURCE_COMMIT, release.sourceCommit)
            .putString(KEY_CERTIFICATE, release.certificateSha256)
            .putString(KEY_APK_SHA, release.apkSha256)
            .putString(KEY_APK_URL, release.apkUrl)
            .putString(KEY_APK_PATH, staged.apk.canonicalPath)
            .putBoolean(KEY_RETRYABLE_STAGED, false)
            .putString(KEY_STATUS, "verified-update-staged")
            .commit()
        val previousPath = previous?.apk?.canonicalPath
        if (committed &&
            previousPath != null &&
            previousPath != staged.apk.canonicalPath &&
            previousPath !in failedArtifactPaths()
        ) {
            previous.apk.delete()
        }
        return committed
    }

    fun loadStaged(): FridayUpdateClient.Result.Staged? {
        val versionCode = prefs.getLong(KEY_VERSION_CODE, -1L)
        val versionName = prefs.getString(KEY_VERSION_NAME, null) ?: return null
        val sourceCommit = prefs.getString(KEY_SOURCE_COMMIT, null) ?: return null
        val certificate = prefs.getString(KEY_CERTIFICATE, null) ?: return null
        val apkSha = prefs.getString(KEY_APK_SHA, null) ?: return null
        val apkUrl = prefs.getString(KEY_APK_URL, null) ?: return null
        val path = prefs.getString(KEY_APK_PATH, null) ?: return null
        if (versionCode <= 0L) return null

        val apk = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
        val expectedDirectory = File(
            appContext.noBackupFilesDir,
            "friday-update-staging"
        ).canonicalFile
        if (apk.parentFile != expectedDirectory || !apk.isFile || apk.length() <= 0L) return null

        return FridayUpdateClient.Result.Staged(
            FridayUpdateClient.Release(
                packageId = appContext.packageName,
                versionCode = versionCode,
                versionName = versionName,
                sourceCommit = sourceCommit,
                certificateSha256 = certificate,
                apkSha256 = apkSha,
                apkUrl = apkUrl
            ),
            apk
        )
    }


    /**
     * Preserve the expected identity across PackageInstaller's process restart.
     * The next main-process launch compares the installed package against this
     * record before declaring the update healthy.
     */
    /** Must commit before handing control to either installer, which can kill this process. */
    fun recordPendingHealthCheck(release: FridayUpdateClient.Release): Boolean {
        if (release.versionCode <= 0L) return false
        val highestFailedVersion = maxOf(
            prefs.getLong(KEY_HIGHEST_FAILED_VERSION_CODE, -1L),
            loadFailedArtifacts().maxOfOrNull { it.release.versionCode } ?: -1L
        )
        if (hasFailedRecoveryEvidence() && highestFailedVersion <= 0L) return false
        if (hasPendingHealthCheck()) return false
        if (highestFailedVersion > 0L && release.versionCode <= highestFailedVersion) return false
        val committed = prefs.edit()
            .putBoolean(KEY_RETRYABLE_STAGED, false)
            .putLong(KEY_PENDING_VERSION_CODE, release.versionCode)
            .putString(KEY_PENDING_VERSION_NAME, release.versionName)
            .putString(KEY_PENDING_SOURCE_COMMIT, release.sourceCommit)
            .putString(KEY_PENDING_CERTIFICATE, release.certificateSha256)
            .putString(KEY_PENDING_APK_SHA, release.apkSha256.uppercase())
            .putString(KEY_STATUS, "Friday update installation is pending; waiting for PackageManager outcome and first-launch verification.")
            .commit()
        if (committed) {
            // The candidate remains staged while PackageManager processes it.
            // Persist progress only after the one-shot install marker commits.
            recordProgress("staged")
        }
        return committed
    }

    /** Reuse a matching pre-commit marker, or create one if Android delivered the callback after process restart. */
    fun ensurePendingHealthCheck(release: FridayUpdateClient.Release): Boolean {
        if (!hasPendingHealthCheck()) return recordPendingHealthCheck(release)
        return prefs.getLong(KEY_PENDING_VERSION_CODE, -1L) == release.versionCode &&
            prefs.getString(KEY_PENDING_VERSION_NAME, null) == release.versionName &&
            prefs.getString(KEY_PENDING_SOURCE_COMMIT, null) == release.sourceCommit &&
            prefs.getString(KEY_PENDING_CERTIFICATE, null).equals(release.certificateSha256, ignoreCase = true) &&
            prefs.getString(KEY_PENDING_APK_SHA, null).equals(release.apkSha256, ignoreCase = true)
    }

    fun clearPendingHealthCheck(retryableStaged: Boolean = false): Boolean {
        val stagedVersion = loadStaged()?.release?.versionCode
        val pendingVersion = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L)
        val keepCandidateRetryable = retryableStaged &&
            stagedVersion != null &&
            (pendingVersion <= 0L || stagedVersion == pendingVersion)
        return prefs.edit()
            .putBoolean(KEY_RETRYABLE_STAGED, keepCandidateRetryable)
            .remove(KEY_PENDING_VERSION_CODE)
            .remove(KEY_PENDING_VERSION_NAME)
            .remove(KEY_PENDING_SOURCE_COMMIT)
            .remove(KEY_PENDING_CERTIFICATE)
            .remove(KEY_PENDING_APK_SHA)
            .commit()
    }

    @Suppress("DEPRECATION")
    fun verifyPendingHealthCheck(): String? {
        val expectedVersion = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L)
        if (expectedVersion <= 0L) return null
        val expectedName = prefs.getString(KEY_PENDING_VERSION_NAME, null)
        val expectedCommit = prefs.getString(KEY_PENDING_SOURCE_COMMIT, null)
        val expectedCertificate = prefs.getString(KEY_PENDING_CERTIFICATE, null)

        val info = runCatching {
            val flags = if (Build.VERSION.SDK_INT >= 28) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.packageManager.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                appContext.packageManager.getPackageInfo(appContext.packageName, flags)
            }
        }.getOrElse { error ->
            val status = "Post-update health check deferred: PackageManager is not ready. " +
                (error.message?.take(120) ?: error.javaClass.simpleName)
            recordProgress("awaiting_health")
            recordStatus(status)
            FridayUpdateNotifications.showProgress(appContext, "Verifying Friday update", status)
            return status
        }

        val actualVersion = if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }

        // A Binder timeout can happen before or after PackageManager commits
        // the package. If the old version is still installed, the candidate was
        // NOT installed; it is not a failed installed release and must remain
        // retryable at the same signed version.
        val versionRelation = classifyPendingUpdateVersion(actualVersion, expectedVersion)
        if (versionRelation == PendingUpdateVersionRelation.NOT_INSTALLED) {
            val candidateRetained = loadStaged()?.release?.versionCode == expectedVersion
            val status = if (candidateRetained) {
                "Update not installed: installed version code $actualVersion is below expected candidate " +
                    "$expectedVersion. The verified APK is retained for retry."
            } else {
                "Update not installed: installed version code $actualVersion is below expected candidate " +
                    "$expectedVersion, but its staged APK is missing. Friday must download the candidate again."
            }
            if (!clearPendingHealthCheck(retryableStaged = candidateRetained)) {
                val deferred = "$status The pending marker could not be cleared; verification will retry."
                recordProgress("awaiting_health")
                recordStatus(deferred)
                FridayUpdateNotifications.showProgress(appContext, "Verifying Friday update", deferred)
                return deferred
            }
            recordProgress(if (candidateRetained) "staged" else "failed")
            recordStatus(status)
            if (candidateRetained) {
                FridayUpdateNotifications.showReady(appContext, expectedName ?: "verified update")
            } else {
                FridayUpdateNotifications.showResult(
                    appContext,
                    false,
                    "The update was not installed and its staged APK is missing. Check for updates to download it again."
                )
            }
            return status
        }

        // A different, newer package superseded this candidate. Do not archive
        // the older candidate as a failed release.
        if (versionRelation == PendingUpdateVersionRelation.SUPERSEDED) {
            val status = "Update candidate superseded: installed version code $actualVersion is newer " +
                "than pending candidate $expectedVersion."
            if (!clearPendingHealthCheck()) {
                val deferred = "$status Pending marker cleanup will retry."
                recordProgress("awaiting_health")
                recordStatus(deferred)
                FridayUpdateNotifications.showProgress(appContext, "Verifying Friday update", deferred)
                return deferred
            }
            if (loadStaged()?.release?.versionCode == expectedVersion) clearStaged()
            recordProgress("current")
            recordStatus(status)
            FridayUpdateNotifications.showResult(appContext, true, status)
            return status
        }

        val problem = runCatching {
            if (info.versionName != expectedName) {
                error("Installed version name does not match the staged release.")
            }
            if (ai.friday.assistant.BuildConfig.SOURCE_REVISION != expectedCommit) {
                error("Installed source revision does not match the staged release commit.")
            }
            val signatures = if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners
            } else {
                info.signatures
            } ?: error("Installed signing identity is unavailable.")
            val signer = signatures.singleOrNull()
                ?: error("Installed package has an unsupported multiple-signer identity.")
            val actualCertificate = MessageDigest.getInstance("SHA-256")
                .digest(signer.toByteArray())
                .joinToString("") { "%02x".format(it) }
                .uppercase()
            val expected = expectedCertificate.orEmpty()
                .filterNot { it == ':' || it.isWhitespace() }
                .uppercase()
            if (actualCertificate != expected) {
                error("Installed signing certificate does not match the verified release.")
            }
            null
        }.getOrElse { it.message?.take(200) ?: "Post-update verification failed." }

        val status = if (problem == null) {
            "Post-update health check passed: Friday " +
                (expectedName ?: "") +
                " is running with the expected version, source revision and signing identity."
        } else {
            "Post-update health check failed: $problem"
        }
        recordStatus(status)
        if (problem == null) {
            // A verified forward-recovery release is healthy: remove its staged
            // bytes, the one-shot marker, and all older failed-release evidence.
            clearStaged()
            clearPendingHealthCheck()
            clearFailedRecoveryEvidence()
            recordProgress("healthy")
            FridayUpdateNotifications.showResult(appContext, true, status)
        } else {
            // Only an installed candidate with the expected version code but
            // wrong identity is a failed release. A missing candidate is retryable.
            preserveFailedPendingHealthCheck(status)
            recordProgress("failed")
            FridayUpdateNotifications.showResult(appContext, false, status)
        }
        return status
    }

    fun recordStatus(status: String) {
        // The caller may immediately read the status after a multi-step
        // verification has cleared related markers. Commit this small,
        // user-visible terminal state synchronously so it cannot be lost
        // behind a later SharedPreferences commit.
        check(prefs.edit().putString(KEY_STATUS, status.take(240)).commit()) {
            "Could not persist Friday update status."
        }
    }

    fun lastStatus(): String = prefs.getString(KEY_STATUS, "No update check has been run.")
        ?: "No update check has been run."

    /** Persist only a closed updater phase and byte-derived percentage for diagnostics. */
    fun recordProgress(phase: String, completedBytes: Long = 0L, totalBytes: Long = 0L) {
        require(phase in PROGRESS_PHASES) { "Unsupported updater progress phase." }
        val percent = if (totalBytes > 0L) {
            ((completedBytes.coerceAtLeast(0L) * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else {
            -1
        }
        prefs.edit()
            .putString(KEY_PROGRESS_PHASE, phase)
            .putInt(KEY_PROGRESS_PERCENT, percent)
            .putLong(KEY_PROGRESS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun progressSnapshot(): ProgressSnapshot? {
        val phase = prefs.getString(KEY_PROGRESS_PHASE, null) ?: return null
        if (phase !in PROGRESS_PHASES) return null
        val updatedAt = prefs.getLong(KEY_PROGRESS_UPDATED_AT, 0L)
        if (updatedAt <= 0L || System.currentTimeMillis() - updatedAt > PROGRESS_MAX_AGE_MS) return null
        return ProgressSnapshot(
            phase = phase,
            percent = prefs.getInt(KEY_PROGRESS_PERCENT, -1).coerceIn(-1, 100),
            updatedAtEpochMs = updatedAt
        )
    }

    /**
     * Privacy-minimised updater state for diagnostics. Never returns the private
     * staging path, APK URL, APK bytes or arbitrary preference contents.
     */
    fun inspectionSnapshot(): JSONObject {
        val staged = loadStaged()
        val progress = progressSnapshot()
        val failedArtifacts = loadFailedArtifacts()
        val stagedJson = JSONObject().put("available", staged != null)
        staged?.let {
            stagedJson
                .put("version_code", it.release.versionCode)
                .put("version_name", it.release.versionName)
                .put("source_commit", it.release.sourceCommit)
                .put("certificate_sha256", it.release.certificateSha256)
                .put("apk_sha256", it.release.apkSha256)
                .put("apk_size_bytes", it.apk.length())
                .put("apk_file_present", it.apk.isFile)
        }
        val progressJson = progress?.let {
            JSONObject()
                .put("phase", it.phase)
                .put("percent", it.percent)
                .put("updated_at_epoch_ms", it.updatedAtEpochMs)
        } ?: JSONObject.NULL
        val pendingVersionCode = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L)
        val pendingJson = JSONObject().put("available", pendingVersionCode > 0L)
        if (pendingVersionCode > 0L) {
            pendingJson
                .put("version_code", pendingVersionCode)
                .put("version_name", prefs.getString(KEY_PENDING_VERSION_NAME, "") ?: "")
                .put("source_commit", prefs.getString(KEY_PENDING_SOURCE_COMMIT, "") ?: "")
                .put("certificate_sha256", prefs.getString(KEY_PENDING_CERTIFICATE, "") ?: "")
                .put("apk_sha256", prefs.getString(KEY_PENDING_APK_SHA, "") ?: "")
        }
        val failedJson = JSONArray()
        failedArtifacts.take(MAX_INSPECTION_FAILED_ARTIFACTS).forEach { failed ->
            failedJson.put(
                JSONObject()
                    .put("version_code", failed.release.versionCode)
                    .put("version_name", failed.release.versionName)
                    .put("source_commit", failed.release.sourceCommit)
                    .put("certificate_sha256", failed.release.certificateSha256)
                    .put("apk_sha256", failed.release.apkSha256)
                    .put("failure", failed.failure.take(200))
                    .put("apk_file_present", failed.apk?.isFile == true)
                    .put("apk_size_bytes", failed.apk?.takeIf { it.isFile }?.length() ?: 0L)
            )
        }
        val recordedStatus = lastStatus()
        val installedIdentity = installedIdentitySnapshot()
        val installedVersionCode = installedIdentity?.optLong("version_code")?.takeIf { it > 0L }
        val statusProjection = FridayUpdateStatusProjection.project(recordedStatus, installedVersionCode)

        return JSONObject()
            .put("status", statusProjection.status.take(240))
            .put("last_recorded_status", recordedStatus.take(240))
            .put("status_is_stale", statusProjection.isStale)
            .put("status_reported_version_code", statusProjection.reportedVersionCode ?: JSONObject.NULL)
            .put("installed_identity", installedIdentity ?: JSONObject.NULL)
            .put("progress", progressJson)
            .put("staged_candidate", stagedJson)
            .put("pending_candidate", pendingJson)
            .put("pending_health_check", hasPendingHealthCheck())
            .put(
                "retryable_staged_candidate",
                prefs.getBoolean(KEY_RETRYABLE_STAGED, false) && staged != null
            )
            .put("failed_recovery_evidence", hasFailedRecoveryEvidence())
            .put("failed_artifacts_count", failedArtifacts.size)
            .put("failed_artifacts_truncated", failedArtifacts.size > MAX_INSPECTION_FAILED_ARTIFACTS)
            .put("failed_artifacts", failedJson)
            .put("staging_is_app_private", true)
    }

    @Suppress("DEPRECATION")
    private fun installedIdentitySnapshot(): JSONObject? = runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            appContext.packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }
        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        JSONObject()
            .put("version_code", versionCode)
            .put("version_name", info.versionName ?: "")
            .put("source_revision", ai.friday.assistant.BuildConfig.SOURCE_REVISION)
    }.getOrNull()

    fun clearProgress() {
        prefs.edit()
            .remove(KEY_PROGRESS_PHASE)
            .remove(KEY_PROGRESS_PERCENT)
            .remove(KEY_PROGRESS_UPDATED_AT)
            .apply()
    }

    /**
     * Routine up-to-date polling may clear an ordinary staged candidate, but
     * must retain all failed-release evidence until a higher signed repair
     * passes its post-install health check.
     */
    fun clearStagedUnlessRecoveryRequired(): Boolean {
        verifyPendingHealthCheck()
        if (hasPendingHealthCheck()) return false
        if (hasRetryableStagedCandidate()) return false
        if (hasFailedRecoveryEvidence()) return false
        return clearStaged()
    }

    fun loadFailedArtifacts(): List<FailedArtifact> {
        val raw = prefs.getString(KEY_FAILED_ARTIFACTS, null) ?: return emptyList()
        val staging = File(appContext.noBackupFilesDir, "friday-update-staging").canonicalFile
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val versionCode = item.optLong("version_code", -1L)
            val versionName = item.optString("version_name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val sourceCommit = item.optString("source_commit").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val certificate = item.optString("certificate_sha256").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val apkSha = item.optString("apk_sha256").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val apkUrl = item.optString("apk_url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (versionCode <= 0L) return@mapNotNull null
            val apkPath = item.optString("apk_path").takeIf { it.isNotBlank() }
            val apk = apkPath?.let { path ->
                runCatching { File(path).canonicalFile }.getOrNull()
                    ?.takeIf { it.parentFile == staging && it.isFile && it.length() > 0L }
            }
            FailedArtifact(
                release = FridayUpdateClient.Release(
                    packageId = appContext.packageName,
                    versionCode = versionCode,
                    versionName = versionName,
                    sourceCommit = sourceCommit,
                    certificateSha256 = certificate,
                    apkSha256 = apkSha,
                    apkUrl = apkUrl
                ),
                apk = apk,
                failure = item.optString("failure", "Post-update health check failed.")
            )
        }
    }

    fun hasFailedRecoveryEvidence(): Boolean =
        !prefs.getString(KEY_FAILED_ARTIFACTS, null).isNullOrBlank() ||
            prefs.getLong(KEY_HIGHEST_FAILED_VERSION_CODE, -1L) > 0L

    fun clearFailedRecoveryEvidence() {
        loadFailedArtifacts().forEach { it.apk?.delete() }
        // If the detailed ledger was damaged, remove orphaned versioned release
        // APKs only after a newer release has passed health verification. Never
        // delete the currently active staged candidate.
        val activePath = loadStaged()?.apk?.canonicalPath
        val staging = File(appContext.noBackupFilesDir, "friday-update-staging")
        staging.listFiles().orEmpty().filter { file ->
            file.isFile &&
                file.name.matches(Regex("friday-[0-9]+\\.apk")) &&
                file.canonicalPath != activePath
        }.forEach { it.delete() }
        prefs.edit()
            .remove(KEY_FAILED_ARTIFACTS)
            .remove(KEY_HIGHEST_FAILED_VERSION_CODE)
            .commit()
    }

    fun hasPendingHealthCheck(): Boolean =
        prefs.getLong(KEY_PENDING_VERSION_CODE, -1L) > 0L

    fun hasRetryableStagedCandidate(): Boolean {
        if (!prefs.getBoolean(KEY_RETRYABLE_STAGED, false)) return false
        if (loadStaged() != null) return true
        prefs.edit().putBoolean(KEY_RETRYABLE_STAGED, false).commit()
        return false
    }

    private fun preserveFailedPendingHealthCheck(failure: String): Boolean {
        val versionCode = prefs.getLong(KEY_PENDING_VERSION_CODE, -1L)
        if (versionCode <= 0L) return false
        val versionName = prefs.getString(KEY_PENDING_VERSION_NAME, null) ?: return false
        val sourceCommit = prefs.getString(KEY_PENDING_SOURCE_COMMIT, null) ?: return false
        val certificate = prefs.getString(KEY_PENDING_CERTIFICATE, null) ?: return false
        val staged = loadStaged()?.takeIf {
            it.release.versionCode == versionCode &&
                it.release.sourceCommit == sourceCommit &&
                it.release.certificateSha256.equals(certificate, ignoreCase = true)
        }
        val array = runCatching {
            JSONArray(prefs.getString(KEY_FAILED_ARTIFACTS, "[]") ?: "[]")
        }.getOrElse { JSONArray() }
        val entry = JSONObject()
            .put("version_code", versionCode)
            .put("version_name", versionName)
            .put("source_commit", sourceCommit)
            .put("certificate_sha256", certificate)
            .put("apk_sha256", staged?.release?.apkSha256 ?: "unknown")
            .put("apk_url", staged?.release?.apkUrl ?: "unknown")
            .put("apk_path", staged?.apk?.canonicalPath ?: "")
            .put("failure", failure.take(240))
        val updated = JSONArray()
        for (index in 0 until array.length()) {
            val existing = array.optJSONObject(index) ?: continue
            if (existing.optLong("version_code") == versionCode &&
                existing.optString("source_commit") == sourceCommit
            ) continue
            updated.put(existing)
        }
        updated.put(entry)
        return prefs.edit()
            .putString(KEY_FAILED_ARTIFACTS, updated.toString())
            .putLong(
                KEY_HIGHEST_FAILED_VERSION_CODE,
                maxOf(prefs.getLong(KEY_HIGHEST_FAILED_VERSION_CODE, -1L), versionCode)
            )
            .remove(KEY_PENDING_VERSION_CODE)
            .remove(KEY_PENDING_VERSION_NAME)
            .remove(KEY_PENDING_SOURCE_COMMIT)
            .remove(KEY_PENDING_CERTIFICATE)
            .commit()
    }

    private fun failedArtifactPaths(): Set<String> =
        loadFailedArtifacts().mapNotNull { it.apk?.canonicalPath }.toSet()

    fun clearStaged(): Boolean {
        val staged = loadStaged()
        val committed = prefs.edit()
            .remove(KEY_VERSION_CODE)
            .remove(KEY_VERSION_NAME)
            .remove(KEY_SOURCE_COMMIT)
            .remove(KEY_CERTIFICATE)
            .remove(KEY_APK_SHA)
            .remove(KEY_APK_URL)
            .remove(KEY_APK_PATH)
            .putBoolean(KEY_RETRYABLE_STAGED, false)
            .commit()
        val stagedPath = staged?.apk?.canonicalPath
        if (committed && staged != null && stagedPath != null && stagedPath !in failedArtifactPaths()) {
            staged.apk.delete()
        }
        return committed
    }

    companion object {
        private const val PREFERENCES = "friday_update_state"
        private const val KEY_VERSION_CODE = "version_code"
        private const val KEY_VERSION_NAME = "version_name"
        private const val KEY_SOURCE_COMMIT = "source_commit"
        private const val KEY_CERTIFICATE = "certificate_sha256"
        private const val KEY_APK_SHA = "apk_sha256"
        private const val KEY_APK_URL = "apk_url"
        private const val KEY_APK_PATH = "apk_path"
        private const val KEY_STATUS = "status"
        private const val KEY_PROGRESS_PHASE = "progress_phase"
        private const val KEY_PROGRESS_PERCENT = "progress_percent"
        private const val KEY_PROGRESS_UPDATED_AT = "progress_updated_at"
        private const val PROGRESS_MAX_AGE_MS = 15 * 60 * 1000L
        private const val MAX_INSPECTION_FAILED_ARTIFACTS = 10
        private val PROGRESS_PHASES = setOf(
            "checking", "downloading", "staged", "transferring", "installing",
            "awaiting_approval", "awaiting_health", "healthy", "failed", "current"
        )
        private const val KEY_PENDING_VERSION_CODE = "pending_version_code"
        private const val KEY_PENDING_VERSION_NAME = "pending_version_name"
        private const val KEY_PENDING_SOURCE_COMMIT = "pending_source_commit"
        private const val KEY_PENDING_CERTIFICATE = "pending_certificate"
        private const val KEY_PENDING_APK_SHA = "pending_apk_sha256"
        private const val KEY_RETRYABLE_STAGED = "retryable_staged_after_not_installed"
        private const val KEY_FAILED_ARTIFACTS = "failed_artifacts_json"
        private const val KEY_HIGHEST_FAILED_VERSION_CODE = "highest_failed_version_code"
    }
}

/** Pure version comparison used by the PackageManager post-install recovery path. */
internal enum class PendingUpdateVersionRelation { NOT_INSTALLED, EXACT, SUPERSEDED }

internal fun classifyPendingUpdateVersion(
    actualVersion: Long,
    expectedVersion: Long
): PendingUpdateVersionRelation {
    require(actualVersion > 0L && expectedVersion > 0L) {
        "Installed and expected Android version codes must be positive."
    }
    return when {
        actualVersion < expectedVersion -> PendingUpdateVersionRelation.NOT_INSTALLED
        actualVersion > expectedVersion -> PendingUpdateVersionRelation.SUPERSEDED
        else -> PendingUpdateVersionRelation.EXACT
    }
}
