package ai.friday.assistant.remoteadb

import ai.friday.assistant.cognitive.capability.CapabilityFabric
import ai.friday.assistant.cognitive.capability.CapabilityRegistry
import ai.friday.assistant.cognitive.capability.RiskLevel
import ai.friday.assistant.cognitive.immune.ImmuneSystem
import ai.friday.assistant.failure.FailureSurface
import ai.friday.assistant.cognitive.execution.ActionRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteTabletCapabilityTest {
    private class FakeBackend : RemoteTabletBackend {
        var currentStatus = RemoteAdbConnectionStatus(
            connected = true,
            hostIdentityPaired = true,
            screenWidth = 1280,
            screenHeight = 800
        )
        var packages = listOf(RemoteAdbAppScopePolicy.DEFAULT_PACKAGE)
        var snapshot = RemoteAdbUiSnapshot(
            packageName = RemoteAdbAppScopePolicy.DEFAULT_PACKAGE,
            treeSha256 = "tree-1",
            visibleText = setOf("Settings")
        )
        var batchResult = RemoteAdbBatchResult(
            status = "completed",
            completedSteps = 1,
            failedStepIndex = null,
            receipts = listOf(
                RemoteAdbStepReceipt(
                    index = 0,
                    action = "tap_label",
                    status = "completed",
                    packageName = RemoteAdbAppScopePolicy.DEFAULT_PACKAGE,
                    treeSha256 = "tree-1",
                    screenshotBase64 = "must-not-leak"
                )
            )
        )
        var executedSteps: List<RemoteAdbStep> = emptyList()
        var executeCalls = 0
        var termuxEnabled = false
        var approved = setOf(RemoteAdbAppScopePolicy.DEFAULT_PACKAGE)

        override fun status(): RemoteAdbConnectionStatus = currentStatus
        override fun approvedPackages(): Set<String> = approved
        override fun termuxCommandExecutionEnabled(): Boolean = termuxEnabled
        override suspend fun listInstalledPackages(): List<String> = packages
        override suspend fun executeBatch(steps: List<RemoteAdbStep>): RemoteAdbBatchResult {
            executeCalls++
            executedSteps = steps
            return batchResult
        }
        override suspend fun observeCurrentUi(): RemoteAdbUiSnapshot = snapshot
    }

    private fun request(action: String, context: Map<String, String> = emptyMap()) =
        ActionRequest(
            planId = "tablet-plan",
            stepId = "tablet-step",
            action = action,
            context = context
        )

    @Test
    fun capabilityRegistersAllOperationsInTheSharedFabric() {
        val failureSurface = FailureSurface()
        val fabric = CapabilityFabric(ImmuneSystem(failureSurface))
        val capability = RemoteTabletCapability { FakeBackend() }

        val registered = fabric.register(capability)

        assertTrue(registered is CapabilityRegistry.RegisterResult.Ok)
        RemoteTabletCapability.OPERATIONS.forEach { operation ->
            val matches = fabric.registry.lookupByOperation(operation)
            assertEquals(1, matches.size)
            assertEquals("android.remote_tablet", matches.single().descriptor.id)
        }
    }

    @Test
    fun descriptorExposesOnlyTheExistingTypedTabletOperations() {
        val capability = RemoteTabletCapability { FakeBackend() }

        assertEquals("android.remote_tablet", capability.descriptor.id)
        assertEquals(
            setOf("remote_tablet.status", "remote_tablet.packages", "remote_tablet.batch"),
            capability.descriptor.supportedOperations
        )
        assertEquals(RiskLevel.HIGH, capability.descriptor.riskLevel)
    }

    @Test
    fun disconnectedTabletReturnsStatusButBlocksPackageAndBatchAccess() = runBlocking {
        val backend = FakeBackend().apply {
            currentStatus = currentStatus.copy(connected = false, hostIdentityPaired = false)
        }
        val capability = RemoteTabletCapability { backend }

        val status = capability.invoke(request("remote_tablet.status"))
        val packages = capability.invoke(request("remote_tablet.packages"))
        val batch = capability.invoke(
            request("remote_tablet.batch", mapOf("arg:steps" to """[{"kind":"snapshot"}]"""))
        )

        assertTrue(status.success)
        assertEquals("false", status.output["connected"])
        assertFalse(packages.success)
        assertFalse(batch.success)
        assertEquals(0, backend.executeCalls)
    }

    @Test
    fun statusReportsThePairedDeviceAndIsIndependentlyVerified() = runBlocking {
        val backend = FakeBackend()
        val capability = RemoteTabletCapability { backend }
        val request = request("remote_tablet.status")

        val result = capability.invoke(request)

        assertTrue(result.success)
        assertEquals("galaxy-tab-a7", result.output["device_id"])
        assertEquals("true", result.output["connected"])
        assertEquals("false", result.output["termux_app_approved"])
        assertEquals("false", result.output["termux_command_execution_enabled"])
        assertTrue(capability.verifyPostcondition(request, result))
    }

    @Test
    fun packageInventoryIsReReadBeforePostconditionIsAccepted() = runBlocking {
        val backend = FakeBackend()
        val capability = RemoteTabletCapability { backend }
        val request = request("remote_tablet.packages")

        val result = capability.invoke(request)
        assertTrue(result.success)
        assertEquals("1", result.output["package_count"])
        assertTrue(capability.verifyPostcondition(request, result))

        backend.packages = backend.packages + "com.example.changed"
        assertFalse(capability.verifyPostcondition(request, result))
    }

    @Test
    fun batchUsesStrictTypedParserAndReturnsCompactReceipts() = runBlocking {
        val backend = FakeBackend()
        val capability = RemoteTabletCapability { backend }
        val request = request(
            "remote_tablet.batch",
            mapOf("arg:steps" to """[{"kind":"tap_label","label":"Settings","expected_visible_text_after":"Settings"}]""")
        )

        val result = capability.invoke(request)

        assertTrue(result.success)
        assertEquals(1, backend.executeCalls)
        assertEquals(RemoteAdbStep.TapLabel("Settings", "Settings"), backend.executedSteps.single())
        assertNotNull(result.output["receipts_json"])
        assertTrue(result.output["ui_snapshot_json"].orEmpty().contains("Settings"))
        assertFalse(result.output.values.any { it.contains("must-not-leak") })
        assertTrue(capability.verifyPostcondition(request, result))
    }

    @Test
    fun termuxSubmitIsRejectedUntilBothTermuxScopeAndSeparateGrantAreEnabled() = runBlocking {
        val backend = FakeBackend()
        val capability = RemoteTabletCapability { backend }
        val request = request(
            "remote_tablet.batch",
            mapOf("arg:steps" to """[{"kind":"termux_type","text":"friday-builder task test"},{"kind":"termux_submit"}]""")
        )

        val denied = capability.invoke(request)
        assertFalse(denied.success)
        assertEquals(0, backend.executeCalls)

        backend.termuxEnabled = true
        backend.approved = backend.approved + RemoteAdbAppScopePolicy.TERMUX_PACKAGE
        backend.snapshot = backend.snapshot.copy(packageName = RemoteAdbAppScopePolicy.TERMUX_PACKAGE)
        backend.batchResult = RemoteAdbBatchResult(
            status = "completed",
            completedSteps = 2,
            failedStepIndex = null,
            receipts = listOf(
                RemoteAdbStepReceipt(
                    index = 0,
                    action = "termux_type",
                    status = "typed_unverified",
                    packageName = RemoteAdbAppScopePolicy.TERMUX_PACKAGE,
                    treeSha256 = "tree-1"
                ),
                RemoteAdbStepReceipt(
                    index = 1,
                    action = "termux_submit",
                    status = "submitted_unverified",
                    packageName = RemoteAdbAppScopePolicy.TERMUX_PACKAGE,
                    treeSha256 = "tree-1"
                )
            )
        )
        val allowed = capability.invoke(request)
        assertTrue(allowed.success)
        assertEquals(1, backend.executeCalls)
    }

    @Test
    fun malformedOrUnboundedBatchNeverReachesAdbExecutor() = runBlocking {
        val backend = FakeBackend()
        val capability = RemoteTabletCapability { backend }
        val malformed = capability.invoke(
            request("remote_tablet.batch", mapOf("arg:steps" to """[{"kind":"shell","command":"id"}]"""))
        )
        val tooMany = capability.invoke(
            request(
                "remote_tablet.batch",
                mapOf("arg:steps" to (1..13).joinToString(prefix = "[", postfix = "]") { """{"kind":"snapshot"}""" })
            )
        )

        assertFalse(malformed.success)
        assertFalse(tooMany.success)
        assertEquals(0, backend.executeCalls)
    }

    @Test
    fun batchPostconditionRequiresFreshMatchingTreeAndApprovedPackage() = runBlocking {
        val backend = FakeBackend()
        val capability = RemoteTabletCapability { backend }
        val request = request(
            "remote_tablet.batch",
            mapOf("arg:steps" to """[{"kind":"snapshot"}]""")
        )
        val result = capability.invoke(request)

        assertTrue(result.success)
        assertTrue(capability.verifyPostcondition(request, result))

        backend.snapshot = backend.snapshot.copy(treeSha256 = "tree-changed")
        assertFalse(capability.verifyPostcondition(request, result))

        backend.snapshot = backend.snapshot.copy(
            treeSha256 = "tree-1",
            packageName = "com.unauthorized.app"
        )
        assertFalse(capability.verifyPostcondition(request, result))

        backend.snapshot = backend.snapshot.copy(packageName = RemoteAdbAppScopePolicy.DEFAULT_PACKAGE)
        backend.currentStatus = backend.currentStatus.copy(deviceId = "different-tablet")
        assertFalse(capability.verifyPostcondition(request, result))
    }

    @Test
    fun batchFailureIsNeverReportedAsSuccessfulExecution() = runBlocking {
        val backend = FakeBackend().apply {
            batchResult = RemoteAdbBatchResult(
                status = "failed",
                completedSteps = 0,
                failedStepIndex = 0,
                receipts = listOf(RemoteAdbStepReceipt(0, "tap_label", "failed", failureCode = "remote_adb_app_not_owner_approved"))
            )
        }
        val capability = RemoteTabletCapability { backend }
        val request = request(
            "remote_tablet.batch",
            mapOf("arg:steps" to """[{"kind":"tap_label","label":"Settings"}]""")
        )

        val result = capability.invoke(request)

        assertFalse(result.success)
        assertFalse(capability.verifyPostcondition(request, result))
    }
}
