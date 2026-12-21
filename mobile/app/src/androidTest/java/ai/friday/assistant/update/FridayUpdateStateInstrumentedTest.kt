package ai.friday.assistant.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assume.assumeTrue
import org.json.JSONArray
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class FridayUpdateStateInstrumentedTest {
    @Test
    fun verifiedStagedUpdateSurvivesStateStoreRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "instrumented-update.apk").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val release = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = 42L,
            versionName = "1.0.42",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/friday.apk"
        )

        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(release, apk))
            val restored = FridayUpdateStateStore(context).loadStaged()
            assertNotNull("Staged update metadata must survive store recreation.", restored)
            assertEquals(42L, restored!!.release.versionCode)
            assertEquals("1.0.42", restored.release.versionName)
            assertEquals(apk.canonicalPath, restored.apk.canonicalPath)
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
        }
        assertFalse("Clearing staged state also removes the staged APK.", apk.exists())
    }

    @Test
    fun updaterInspectionSnapshotExposesBoundedMetadataWithoutPrivatePathsOrUrls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        store.clearProgress()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "inspection-candidate.apk").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val release = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = 4242L,
            versionName = "1.0.4242",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/private-candidate.apk"
        )
        try {
            assertTrue(store.saveStaged(FridayUpdateClient.Result.Staged(release, apk)))
            store.recordProgress("staged")
            store.recordStatus("Inspection candidate staged.")
            val snapshot = store.inspectionSnapshot()
            val candidate = snapshot.getJSONObject("staged_candidate")
            assertEquals("Inspection candidate staged.", snapshot.getString("status"))
            assertTrue(candidate.getBoolean("available"))
            assertEquals(4242L, candidate.getLong("version_code"))
            assertEquals("1.0.4242", candidate.getString("version_name"))
            assertEquals("a".repeat(40), candidate.getString("source_commit"))
            assertEquals(4L, candidate.getLong("apk_size_bytes"))
            assertTrue(candidate.getBoolean("apk_file_present"))
            assertEquals("staged", snapshot.getJSONObject("progress").getString("phase"))
            assertFalse(snapshot.getBoolean("pending_health_check"))
            assertFalse(snapshot.getBoolean("failed_recovery_evidence"))
            assertTrue(snapshot.getBoolean("staging_is_app_private"))
            assertFalse(candidate.has("apk_path"))
            assertFalse(candidate.has("apk_url"))
            assertFalse(snapshot.toString().contains(apk.canonicalPath))
            assertFalse(snapshot.toString().contains(release.apkUrl))

            assertTrue(store.recordPendingHealthCheck(release))
            val pendingSnapshot = store.inspectionSnapshot()
            assertTrue(pendingSnapshot.getBoolean("pending_health_check"))
            assertTrue(pendingSnapshot.getJSONObject("pending_candidate").getBoolean("available"))
            assertEquals(4242L, pendingSnapshot.getJSONObject("pending_candidate").getLong("version_code"))
            assertFalse(pendingSnapshot.toString().contains(apk.canonicalPath))
            assertFalse(pendingSnapshot.toString().contains(release.apkUrl))
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
            store.clearProgress()
        }
    }

    @Test
    fun installerRejectsApkOutsidePrivateStagingDirectory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outside = File(context.cacheDir, "untrusted-friday.apk").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6))
        }
        val staged = FridayUpdateClient.Result.Staged(
            FridayUpdateClient.Release(
                packageId = context.packageName,
                versionCode = 43L,
                versionName = "1.0.43",
                sourceCommit = "b".repeat(40),
                certificateSha256 = "C".repeat(64),
                apkSha256 = "d".repeat(64),
                apkUrl = "https://example.invalid/friday.apk"
            ),
            outside
        )
        try {
            val result = FridayPackageInstaller(context).install(staged)
            assertTrue(
                "Only Friday's private staged artifact may reach PackageInstaller.",
                result is FridayPackageInstaller.Result.Rejected
            )
        } finally {
            outside.delete()
        }
    }
    @Test
    fun releaseAssetResolverAcceptsGitHubDisplayLabelAndRequiresHttps() {
        val assets = JSONArray().put(
            org.json.JSONObject()
                .put("name", "app-release.apk")
                .put("label", "friday.apk")
                .put("browser_download_url", "https://github.com/example/friday.apk")
        )
        assertEquals(
            "https://github.com/example/friday.apk",
            FridayUpdateClient.findReleaseAssetUrl(assets, "friday.apk")
        )

        val insecure = JSONArray().put(
            org.json.JSONObject()
                .put("name", "friday.apk")
                .put("browser_download_url", "http://example.invalid/friday.apk")
        )
        assertEquals(null, FridayUpdateClient.findReleaseAssetUrl(insecure, "friday.apk"))
    }

    @Test
    fun failedNativePostInstallVerificationArchivesEvidenceForForwardRecovery() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "failed-native-update.apk").apply {
            writeBytes(byteArrayOf(1, 3, 3, 7))
        }
        val deliberatelyWrongRelease = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode,
            versionName = "deliberately-wrong-version",
            sourceCommit = "d".repeat(40),
            certificateSha256 = "E".repeat(64),
            apkSha256 = "f".repeat(64),
            apkUrl = "https://example.invalid/friday.apk"
        )
        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(deliberatelyWrongRelease, apk))

            val first = completeNativeInstallVerification(store)

            assertTrue(first.contains("Post-update health check failed"))
            assertTrue(
                "The failed APK must be preserved as immutable recovery evidence.",
                FridayUpdateStateStore(context).loadFailedArtifacts().any {
                    it.apk?.canonicalPath == apk.canonicalPath
                }
            )
            assertTrue(
                "A failed release must remain on disk after first-launch verification.",
                apk.exists()
            )
            assertTrue(
                "A later up-to-date poll must not erase failed-release evidence.",
                !store.clearStagedUnlessRecoveryRequired()
            )
            assertTrue(
                "Routine cleanup must not delete the failed APK.",
                apk.exists()
            )
            assertTrue(
                "The failure outcome remains durable after the one-shot pending marker is archived.",
                store.lastStatus().startsWith("Post-update health check failed:")
            )
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
        }
    }

    @Test
    fun pendingMarkerWithOldInstalledVersionRetainsCandidateForSameVersionRetry() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "ambiguous-not-installed-candidate.apk").apply {
            writeBytes(byteArrayOf(4, 4, 7, 1))
        }
        val release = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode + 1L,
            versionName = "1.0.pending",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/pending.apk"
        )
        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(release, apk))
            assertTrue(store.recordPendingHealthCheck(release))

            val status = store.verifyPendingHealthCheck()

            assertTrue(status.orEmpty().startsWith("Update not installed:"))
            assertFalse("Not-installed is not a failed installed release.", store.hasFailedRecoveryEvidence())
            assertTrue("The retryable-candidate state is persisted independently of UI status text.", store.hasRetryableStagedCandidate())
            assertNotNull("The verified candidate remains available for retry.", store.loadStaged())
            assertTrue("The staged APK remains on disk.", apk.exists())
            assertFalse("Routine up-to-date cleanup cannot erase a not-installed retry candidate.", store.clearStagedUnlessRecoveryRequired())
            assertTrue("The staged APK remains on disk after routine cleanup.", apk.exists())
            assertTrue("The one-shot ambiguous marker is cleared.", store.verifyPendingHealthCheck() == null)
            assertTrue("A deliberate retry may create a new marker for the same signed version.", store.recordPendingHealthCheck(release))
            assertFalse("Starting a new attempt clears the retryable-after-not-installed flag.", store.hasRetryableStagedCandidate())
            assertEquals("staged", store.progressSnapshot()?.phase)
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
        }
    }

    @Test
    fun stagedCandidatePointerIsCommittedBeforeOldApkIsDeleted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val firstApk = File(staging, "first-durable-candidate.apk").apply { writeBytes(byteArrayOf(1, 1, 1)) }
        val secondApk = File(staging, "second-durable-candidate.apk").apply { writeBytes(byteArrayOf(2, 2, 2)) }
        val first = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = 9001L,
            versionName = "1.0.9001",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "b".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/first.apk"
        )
        val second = first.copy(
            versionCode = 9002L,
            versionName = "1.0.9002",
            apkUrl = "https://example.invalid/second.apk"
        )
        try {
            assertTrue(store.saveStaged(FridayUpdateClient.Result.Staged(first, firstApk)))
            assertTrue(firstApk.exists())
            assertTrue(store.saveStaged(FridayUpdateClient.Result.Staged(second, secondApk)))
            assertEquals(9002L, store.loadStaged()?.release?.versionCode)
            assertFalse("Old bytes are deleted only after the new pointer commits.", firstApk.exists())
            assertTrue(secondApk.exists())
            assertTrue(store.clearStaged())
            assertFalse(secondApk.exists())
        } finally {
            firstApk.delete()
            secondApk.delete()
            store.clearStaged()
        }
    }

    @Test
    fun ensurePendingHealthCheckIsIdempotentOnlyForTheSameReleaseIdentity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val expected = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode,
            versionName = info.versionName ?: "installed",
            sourceCommit = ai.friday.assistant.BuildConfig.SOURCE_REVISION,
            certificateSha256 = "A".repeat(64),
            apkSha256 = "b".repeat(64),
            apkUrl = "https://example.invalid/installed.apk"
        )
        val different = expected.copy(versionName = "different-release")
        val differentApk = expected.copy(apkSha256 = "d".repeat(64))
        try {
            assertTrue(store.recordPendingHealthCheck(expected))
            assertTrue(store.ensurePendingHealthCheck(expected))
            assertFalse("A callback for another release must not consume this marker.", store.ensurePendingHealthCheck(different))
            assertFalse("A different APK digest cannot consume the same version marker.", store.ensurePendingHealthCheck(differentApk))
        } finally {
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
        }
    }

    @Test
    fun secondInstallCannotOverwriteUnresolvedPendingMarker() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        fun release(version: Long, name: String) = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = version,
            versionName = name,
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/$name.apk"
        )
        val first = release(info.longVersionCode + 1L, "first-pending")
        val second = release(info.longVersionCode + 2L, "second-pending")
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "first-pending.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(first, apk))
            assertTrue(store.recordPendingHealthCheck(first))
            assertFalse("A second install cannot replace an unresolved commit marker.", store.recordPendingHealthCheck(second))
            val outcome = store.verifyPendingHealthCheck()
            assertTrue(outcome.orEmpty().contains(first.versionCode.toString()))
            assertTrue("The first candidate remains staged.", store.loadStaged()?.release?.versionCode == first.versionCode)
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
        }
    }

    @Test
    fun newerInstalledVersionSupersedesOlderPendingCandidate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        // CI's normal debug APK intentionally uses Android's seed versionCode=1.
        // A valid older positive version does not exist in that configuration.
        assumeTrue("Superseded-version integration needs a non-seed build version.", info.longVersionCode > 1L)
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "superseded-candidate.apk").apply { writeBytes(byteArrayOf(8, 8, 8)) }
        val release = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode - 1L,
            versionName = "older-candidate",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/older.apk"
        )
        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(release, apk))
            assertTrue(store.recordPendingHealthCheck(release))
            val status = store.verifyPendingHealthCheck()
            assertTrue(status.orEmpty().startsWith("Update candidate superseded:"))
            assertFalse(store.hasFailedRecoveryEvidence())
            assertFalse(store.hasRetryableStagedCandidate())
            assertEquals(null, store.loadStaged())
            assertFalse("Superseded staged bytes are removed.", apk.exists())
            assertEquals("current", store.progressSnapshot()?.phase)
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
            apk.delete()
        }
    }

    @Test
    fun newerReleaseCanStageWithoutReplacingFailedRecoveryEvidence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val failedApk = File(staging, "failed-recovery-update.apk").apply {
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val sameVersionApk = File(staging, "same-version-candidate.apk").apply {
            writeBytes(byteArrayOf(7, 7, 7))
        }
        val newerApk = File(staging, "newer-candidate.apk").apply {
            writeBytes(byteArrayOf(4, 5, 6))
        }
        val failedRelease = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode,
            versionName = "failed-update",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/failed.apk"
        )
        val newerRelease = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode + 2L,
            versionName = "newer-candidate",
            sourceCommit = "d".repeat(40),
            certificateSha256 = "E".repeat(64),
            apkSha256 = "f".repeat(64),
            apkUrl = "https://example.invalid/newer.apk"
        )
        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(failedRelease, failedApk))
            assertTrue(store.recordPendingHealthCheck(failedRelease))

            // The helper archives the failed APK. The same failed version is
            // rejected, while a strictly newer signed release may recover.
            val sameVersionRelease = failedRelease.copy(apkUrl = "https://example.invalid/retry.apk")
            assertFalse(
                "The same failed release must not be offered repeatedly as its own repair.",
                store.saveStagedUnlessRecoveryRequired(
                    FridayUpdateClient.Result.Staged(sameVersionRelease, sameVersionApk)
                )
            )
            sameVersionApk.delete()
            assertFalse(
                "The failed version cannot be recorded for another install attempt.",
                store.recordPendingHealthCheck(failedRelease)
            )
            val accepted = store.saveStagedUnlessRecoveryRequired(
                FridayUpdateClient.Result.Staged(newerRelease, newerApk)
            )

            assertTrue(
                "A strictly newer signed release must be stageable as forward recovery.",
                accepted
            )
            assertEquals(
                "The newer release becomes the active install candidate.",
                newerApk.canonicalPath,
                store.loadStaged()?.apk?.canonicalPath
            )
            assertTrue(
                "The original failed APK remains separately available as evidence.",
                store.loadFailedArtifacts().any { it.apk?.canonicalPath == failedApk.canonicalPath }
            )
            assertTrue("The original failed APK must remain on disk.", failedApk.exists())
            assertTrue("The newer recovery candidate must remain on disk.", newerApk.exists())
            assertTrue(
                "The previous failed-release record remains until the repair passes health verification.",
                store.hasFailedRecoveryEvidence()
            )
            assertTrue(
                "The higher-version recovery candidate can enter its own post-install health-check cycle.",
                store.recordPendingHealthCheck(newerRelease)
            )
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
            newerApk.delete()
            sameVersionApk.delete()
        }
    }

    @Test
    fun nativeInstallerRejectionClearsOnlyPendingMarkerAndKeepsCandidateForRetry() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val apk = File(staging, "installer-rejected-candidate.apk").apply {
            writeBytes(byteArrayOf(5, 5, 5))
        }
        val release = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode + 1L,
            versionName = "installer-rejected-candidate",
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/rejected.apk"
        )
        try {
            store.saveStaged(FridayUpdateClient.Result.Staged(release, apk))
            assertTrue(store.recordPendingHealthCheck(release))

            val message = completeNativeInstallRejection(store, "Android rejected the Friday update.")

            assertEquals("Android rejected the Friday update.", message)
            assertEquals(message, store.lastStatus())
            assertEquals(
                "An installer rejection is not a post-install health failure.",
                null,
                store.verifyPendingHealthCheck()
            )
            assertNotNull("The verified candidate remains available for retry.", store.loadStaged())
            assertTrue("The staged candidate remains on disk.", apk.exists())
            assertFalse("No failed-release evidence is created for a rejected install.", store.hasFailedRecoveryEvidence())
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
        }
    }

    @Test
    fun damagedFailureLedgerStillBlocksTheFailedVersionButAllowsANewerRepair() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            )
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        val failedVersion = info.longVersionCode + 1L
        val prefs = context.getSharedPreferences("friday_update_state", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("failed_artifacts_json", "{damaged")
            .putLong("highest_failed_version_code", failedVersion)
            .commit()
        val staging = File(context.noBackupFilesDir, "friday-update-staging").apply { mkdirs() }
        val sameVersionApk = File(staging, "damaged-ledger-same-version.apk").apply {
            writeBytes(byteArrayOf(1, 1, 1))
        }
        val newerApk = File(staging, "damaged-ledger-newer.apk").apply {
            writeBytes(byteArrayOf(2, 2, 2))
        }
        fun release(version: Long, name: String) = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = version,
            versionName = name,
            sourceCommit = "a".repeat(40),
            certificateSha256 = "B".repeat(64),
            apkSha256 = "c".repeat(64),
            apkUrl = "https://example.invalid/$name.apk"
        )
        try {
            assertTrue(
                "A damaged but non-empty failed-release ledger must fail closed.",
                store.hasFailedRecoveryEvidence()
            )
            assertFalse(
                "A damaged ledger must still block retrying the failed version.",
                store.saveStagedUnlessRecoveryRequired(
                    FridayUpdateClient.Result.Staged(release(failedVersion, "failed"), sameVersionApk)
                )
            )
            assertTrue(
                "A higher-version signed repair may still be staged despite damaged detailed evidence.",
                store.saveStagedUnlessRecoveryRequired(
                    FridayUpdateClient.Result.Staged(release(failedVersion + 1L, "repair"), newerApk)
                )
            )
            assertEquals(newerApk.canonicalPath, store.loadStaged()?.apk?.canonicalPath)
        } finally {
            store.clearStaged()
            store.clearPendingHealthCheck()
            store.clearFailedRecoveryEvidence()
            sameVersionApk.delete()
            newerApk.delete()
        }
    }

    @Test
    fun postInstallHealthCheckConfirmsCurrentVersionSourceAndSigner() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val flags = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(flags.toLong())
        )
        val signer = info.signingInfo!!.apkContentsSigners.single()
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(signer.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .uppercase()
        val release = FridayUpdateClient.Release(
            packageId = context.packageName,
            versionCode = info.longVersionCode,
            versionName = info.versionName!!,
            sourceCommit = ai.friday.assistant.BuildConfig.SOURCE_REVISION,
            certificateSha256 = fingerprint,
            apkSha256 = "0".repeat(64),
            apkUrl = "https://example.invalid/friday.apk"
        )
        val store = FridayUpdateStateStore(context)
        store.clearStaged()
        store.clearPendingHealthCheck()
        store.clearFailedRecoveryEvidence()
        store.recordPendingHealthCheck(release)

        val status = store.verifyPendingHealthCheck()

        assertTrue(status.orEmpty().contains("Post-update health check passed"))
        assertTrue(store.lastStatus().contains("Post-update health check passed"))
        assertFalse("A healthy release leaves no failed-recovery evidence.", store.hasFailedRecoveryEvidence())
    }

}
