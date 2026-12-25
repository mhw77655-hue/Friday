package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
import ai.friday.assistant.symbiosis.HostResourceState
import ai.friday.assistant.symbiosis.ModelWorkingSetEstimate
import ai.friday.assistant.symbiosis.NanoSymbioticPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class FridayEngineeringCommandBridgeModelStatusTest {
    @Test
    fun cachedUnavailableResidentHandleIsNotReportedAsLoaded() {
        val result = FridayEngineeringCommandBridge.summarizeInAppModelTiers(
            residentLoaded = false,
            reasoningLoaded = false,
            voiceLoaded = false,
            visionLoaded = false,
            residentHandleCached = true
        )

        assertFalse(result.getBoolean("resident_loaded"))
        assertTrue(result.getBoolean("resident_handle_cached"))
        assertEquals("backend_handle_loaded_and_available", result.getString("loaded_semantics"))
    }

    @Test
    fun importedInventorySeparatesRegistryEntriesFromPresentSizeMatchedFiles() {
        val result = summarizeImportedModelInventoryCounts(
            registeredCount = 3,
            presentSizeMatchedCount = 1,
            installedCatalogCount = 2
        )

        assertEquals(3, result.getInt("registered_count"))
        assertEquals(1, result.getInt("present_size_matched_count"))
        assertEquals(1, result.getInt("imported_gguf_file_count"))
        assertEquals(2, result.getInt("installed_catalog_gguf_count"))
        assertEquals(3, result.getInt("installed_gguf_count"))
        assertEquals(
            "catalogue_plus_imported_private_vault_files_verified_by_path_and_size",
            result.getString("installed_gguf_count_semantics")
        )
        assertEquals(
            "registry_entries_including_missing_or_size_mismatched_files",
            result.getString("registered_count_semantics")
        )
        assertEquals(
            "private_vault_regular_files_with_matching_size_only_not_checksum_verified",
            result.getString("present_size_matched_count_semantics")
        )
    }

    @Test
    fun importedInventoryCountsAreBoundedAndCannotExceedRegistryEntries() {
        val negative = summarizeImportedModelInventoryCounts(-2, -5)
        assertEquals(0, negative.getInt("registered_count"))
        assertEquals(0, negative.getInt("present_size_matched_count"))

        val overreported = summarizeImportedModelInventoryCounts(2, 7, -4)
        assertEquals(2, overreported.getInt("registered_count"))
        assertEquals(2, overreported.getInt("present_size_matched_count"))
        assertEquals(0, overreported.getInt("installed_catalog_gguf_count"))
        assertEquals(2, overreported.getInt("installed_gguf_count"))
    }

    @Test
    fun modelPreflightExposesNativeQwen3KvCacheReservation() {
        val mib = 1024L * 1024L
        val bytesPerToken = 229_376L
        val profile = GgufRuntimeMemoryProfile(
            directWeightBytes = 600L * mib,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 12L * mib,
            unknownTensorCount = 0,
            contextBytesPerToken = bytesPerToken
        )
        val workingSet = ModelWorkingSetEstimate(
            modelFileBytes = 639_446_688L,
            directWeightBytes = profile.directWeightBytes,
            convertedWeightBytes = profile.convertedWeightBytes,
            auxiliaryBytes = profile.auxiliaryBytes,
            complete = profile.hasCompleteEstimate,
            fileBackedWeightBytes = profile.fileBackedWeightBytes,
            contextBytesPerToken = bytesPerToken
        )
        val host = HostResourceState(
            availableMemoryMb = 4_096,
            cpuLoadPercent = 20.0,
            thermalLevel = 0,
            batteryPercent = 80,
            isCharging = false,
            availableStorageMb = 4_096,
            totalMemoryMb = 7_397,
            memoryThresholdMb = 432
        )
        val admission = NanoSymbioticPolicy().admitModel(host, workingSet, requestedContextTokens = 512)

        val json = FridayEngineeringCommandBridge.modelMemoryPreflightJson(
            profile,
            admission,
            requestedContextTokens = 512
        )

        assertEquals("admitted", json.getString("status"))
        assertEquals(0L, json.getLong("file_backed_weight_mb"))
        assertFalse(json.getBoolean("file_backed_layout_verified"))
        assertEquals(
            "no_verified_native_layout_proof_all_weight_bytes_remain_anonymous",
            json.getString("file_backed_accounting_semantics")
        )
        assertTrue(json.isNull("native_artifact_sha256_prefix"))
        assertEquals(612L, json.getLong("anonymous_resident_mb"))
        assertEquals(612L, json.getLong("estimated_resident_mb"))
        assertEquals(612L, json.getLong("total_weight_working_set_mb"))
        assertEquals(229_376L, json.getLong("context_bytes_per_token"))
        assertEquals(112L, json.getLong("estimated_context_memory_mb"))
        assertEquals(2_772L, json.getLong("required_memory_mb"))
    }

    @Test
    fun verifiedNativeAsmbinCreditsOnlyThePinnedMappedMatrixSubset() {
        val mib = 1024L * 1024L
        val pinned = ai.friday.assistant.model.storage.OfflineModelCatalog.resident
        val artifactFile = java.io.File.createTempFile("friday-native-proof", ".asmbin")
        try {
            java.io.RandomAccessFile(artifactFile, "rw").use { it.setLength(pinned.nativeArtifactBytes!!) }
            val profile = GgufRuntimeMemoryProfile(
                directWeightBytes = 600L * mib,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 12L * mib,
                unknownTensorCount = 0,
                contextBytesPerToken = 229_376L
            )
            val proof = ai.friday.assistant.model.storage.VerifiedNativeModelArtifact(
                assetId = pinned.id,
                file = artifactFile,
                sha256 = pinned.nativeArtifactSha256!!,
                bytes = pinned.nativeArtifactBytes!!,
                sourceSha256 = pinned.sha256!!,
                mappedWeightBytes = profile.directWeightBytes
            )
            val mapped = profile.withVerifiedNativeAsmbin(proof)
            val workingSet = ModelWorkingSetEstimate(
                modelFileBytes = pinned.expectedBytes!!,
                directWeightBytes = mapped.directWeightBytes,
                convertedWeightBytes = mapped.convertedWeightBytes,
                auxiliaryBytes = mapped.auxiliaryBytes,
                complete = mapped.hasCompleteEstimate,
                fileBackedWeightBytes = mapped.fileBackedWeightBytes,
                nativeArtifactProof = mapped.nativeArtifactProof,
                contextBytesPerToken = mapped.contextBytesPerToken
            )
            val host = HostResourceState(
                availableMemoryMb = 4_096,
                cpuLoadPercent = 20.0,
                thermalLevel = 0,
                batteryPercent = 80,
                isCharging = false,
                availableStorageMb = 4_096,
                totalMemoryMb = 7_397,
                memoryThresholdMb = 432
            )
            val admission = NanoSymbioticPolicy().admitModel(host, workingSet, requestedContextTokens = 512)
            val json = FridayEngineeringCommandBridge.modelMemoryPreflightJson(
                mapped,
                admission,
                requestedContextTokens = 512
            )

            assertTrue(json.getBoolean("file_backed_layout_verified"))
            assertEquals(600L, json.getLong("file_backed_weight_mb"))
            assertEquals(12L, json.getLong("anonymous_resident_mb"))
            assertEquals("6b81346b8285", json.getString("native_artifact_sha256_prefix"))
            assertEquals(
                "pinned_native_asmbin_digest_verified_and_selected_by_production_loader",
                json.getString("file_backed_accounting_semantics")
            )
        } finally {
            artifactFile.delete()
        }
    }

    @Test
    fun availableResidentModelIsReportedAsLoaded() {
        val result = FridayEngineeringCommandBridge.summarizeInAppModelTiers(
            residentLoaded = true,
            reasoningLoaded = false,
            voiceLoaded = false,
            visionLoaded = false,
            residentHandleCached = true
        )

        assertTrue(result.getBoolean("resident_loaded"))
        assertTrue(result.getBoolean("resident_handle_cached"))
    }
}
