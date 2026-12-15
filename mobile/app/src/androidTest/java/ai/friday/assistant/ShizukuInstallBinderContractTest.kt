package ai.friday.assistant

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import android.os.Binder
import android.os.Parcel
import org.junit.Test

/** Verifies the typed APK-transfer Binder wire contract without requiring Shizuku on the emulator. */
class ShizukuInstallBinderContractTest {
    @Test
    fun apkTransferMethodsMarshalBoundedArgumentsAndReceipts() {
        val expectedChunk = ByteArray(32) { it.toByte() }
        var observedSize = -1L
        var observedDigest = ""
        var observedId = ""
        var observedOffset = -1L
        var observedBytes = ByteArray(0)
        var observedForegroundPackage = ""
        val service = object : IFridayShellService.Stub() {
            override fun identity() = "uid=2000;pid=1"
            override fun diagnosticsSnapshot() = "{}"
            override fun memoryPressureSnapshot() = """{"schema":1,"status":"observed","uid":2000,"sdk":35,"meminfo":"MemTotal: 8000000 kB","memoryPressure":"some avg10=0.10","vmstat":"oom_kill 0","capturedAt":1}"""
            override fun captureScreenSummary() = ""
            override fun initFridayVirtualScreen(ownerToken: android.os.IBinder) = "status=verified; owner_uid=10276"
            override fun enableFridayAccessibilityService(allowExistingServices: Boolean) =
                "status=verified; allow_existing_services=$allowExistingServices"
            override fun createFridayVirtualDisplay(width: Int, height: Int, densityDpi: Int, surface: android.view.Surface) =
                "status=verified; display_id=3"
            override fun releaseFridayVirtualDisplay(displayId: Int) = "status=verified; display_id=$displayId"
            override fun launchFridayOnVirtualDisplay(displayId: Int) = "status=requested; display_id=$displayId"
            override fun tapFridayVirtualDisplay(displayId: Int, x: Int, y: Int) =
                "status=dispatched; display_id=$displayId; x=$x; y=$y"
            override fun typeFridayVirtualDisplay(displayId: Int, text: String) =
                "status=dispatched; display_id=$displayId; text=$text"
            override fun swipeFridayVirtualDisplay(
                displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int
            ) = "status=dispatched; display_id=$displayId; duration_ms=$durationMs"
            override fun keyFridayVirtualDisplay(displayId: Int, keyCode: Int) =
                "status=dispatched; display_id=$displayId; key_code=$keyCode"
            override fun setDozeWhitelist(enabled: Boolean) = "status=verified"
            override fun isDozeWhitelisted() = "status=verified; enabled=false"
            override fun launchApp(packageName: String) = "status=verified"
            override fun listInstalledPackages(includeSystemApps: Boolean): String =
                if (includeSystemApps) """{"status":"verified","scope":"all-installed-packages","count":2,"truncated":false,"packages":["ai.friday.assistant","com.android.settings"]}"""
                else """{"status":"verified","scope":"third-party-packages","count":1,"truncated":false,"packages":["ai.friday.assistant"]}"""
            override fun probeSystemServices(): String =
                """{"status":"observed","evidence_scope":"binder_reachability_only","services":[{"name":"package","state":"reachable"}]}"""
            override fun queryInstalledPackageMetadata(includeSystemApps: Boolean): String =
                """{"status":"verified","backend":"ipackage_manager_binder","evidence_scope":"installed_package_metadata","uid":2000,"count":1,"packages":["ai.friday.assistant"],"metadata":[{"package_name":"ai.friday.assistant","version_code":747,"system_app":false,"enabled":true}]}"""
            override fun queryAppOps(packageName: String): String =
                """{"status":"verified","backend":"appops_command","evidence_scope":"package_appops_modes","uid":2000,"package":"$packageName","count":1,"truncated":false,"ops":[{"operation":"POST_NOTIFICATION","mode":"allow"}]}"""
            override fun isPackageForeground(packageName: String): Boolean {
                observedForegroundPackage = packageName
                return packageName == "com.example.app"
            }
            override fun beginApkInstall(expectedSize: Long, expectedSha256: String): String {
                observedSize = expectedSize
                observedDigest = expectedSha256
                return "status=ready; transfer_id=0123456789abcdef0123456789abcdef"
            }
            override fun writeApkInstallChunk(transferId: String, offset: Long, chunk: ByteArray): String {
                observedId = transferId
                observedOffset = offset
                observedBytes = chunk
                return "status=accepted; bytes_written=${offset + chunk.size}"
            }
            override fun commitApkInstall(transferId: String) = "status=installed; package=ai.friday.assistant; uid=2000"
            override fun cancelApkInstall(transferId: String) = "status=cancelled; deleted=true"
            override fun destroy() = Unit
        }

        // Force the Proxy path so this test exercises Parcel encoding/decoding,
        // not only the local-interface shortcut.
        val client = IFridayShellService.Proxy(service.asBinder())
        assertEquals(true, client.isPackageForeground("com.example.app"))
        assertEquals("com.example.app", observedForegroundPackage)
        assertEquals(
            "status=verified; owner_uid=10276",
            client.initFridayVirtualScreen(android.os.Binder())
        )
        assertEquals(
            "status=verified; allow_existing_services=true",
            client.enableFridayAccessibilityService(true)
        )
        assertEquals("status=verified; display_id=3", client.releaseFridayVirtualDisplay(3))
        assertEquals("status=requested; display_id=3", client.launchFridayOnVirtualDisplay(3))
        assertEquals("status=dispatched; display_id=3; x=12; y=34", client.tapFridayVirtualDisplay(3, 12, 34))
        assertEquals("status=dispatched; display_id=3; text=Friday", client.typeFridayVirtualDisplay(3, "Friday"))
        assertEquals(
            "status=dispatched; display_id=3; duration_ms=450",
            client.swipeFridayVirtualDisplay(3, 1, 2, 3, 4, 450)
        )
        assertEquals(
            "status=dispatched; display_id=3; key_code=66",
            client.keyFridayVirtualDisplay(3, 66)
        )
        val packageInventory = client.listInstalledPackages(includeSystemApps = false)
        assertTrue(packageInventory.contains("\"status\":\"verified\""))
        assertTrue(packageInventory.contains("ai.friday.assistant"))

        val systemServices = client.probeSystemServices()
        assertTrue(systemServices.contains("\"evidence_scope\":\"binder_reachability_only\""))
        assertTrue(systemServices.contains("\"name\":\"package\""))

        val packageMetadata = client.queryInstalledPackageMetadata(includeSystemApps = false)
        assertTrue(packageMetadata.contains("\"backend\":\"ipackage_manager_binder\""))
        assertTrue(packageMetadata.contains("ai.friday.assistant"))

        val memory = client.memoryPressureSnapshot()
        assertTrue(memory.contains("\"status\":\"observed\""))
        assertTrue(memory.contains("MemTotal"))

        val appOps = client.queryAppOps("com.example.app")
        assertTrue(appOps.contains("\"backend\":\"appops_command\""))
        assertTrue(appOps.contains("POST_NOTIFICATION"))

        assertEquals(
            "status=ready; transfer_id=0123456789abcdef0123456789abcdef",
            client.beginApkInstall(123456L, "A".repeat(64))
        )
        assertEquals(123456L, observedSize)
        assertEquals("A".repeat(64), observedDigest)

        assertEquals(
            "status=accepted; bytes_written=64",
            client.writeApkInstallChunk("0123456789abcdef0123456789abcdef", 32L, expectedChunk)
        )
        assertEquals("0123456789abcdef0123456789abcdef", observedId)
        assertEquals(32L, observedOffset)
        assertArrayEquals(expectedChunk, observedBytes)

        assertEquals(
            "status=installed; package=ai.friday.assistant; uid=2000",
            client.commitApkInstall("0123456789abcdef0123456789abcdef")
        )
        assertEquals(
            "status=cancelled; deleted=true",
            client.cancelApkInstall("0123456789abcdef0123456789abcdef")
        )
    }
    @Test
    fun unsupportedForegroundTransactionFailsClosed() {
        val unsupportedBinder = object : Binder() {
            override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean = false
        }
        assertFalse(IFridayShellService.Proxy(unsupportedBinder).isPackageForeground("com.example.app"))
    }
}
