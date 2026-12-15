package ai.friday.assistant

import android.os.Binder
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.view.Surface

/**
 * Narrow Binder contract for Friday's Shizuku UserService.
 * It deliberately exposes typed diagnostics only: never a caller-supplied shell command.
 */
interface IFridayShellService : IInterface {
    fun identity(): String
    fun diagnosticsSnapshot(): String
    fun memoryPressureSnapshot(): String
    fun captureScreenSummary(): String
    fun enableFridayAccessibilityService(allowExistingServices: Boolean): String
    fun initFridayVirtualScreen(ownerToken: IBinder): String
    fun createFridayVirtualDisplay(width: Int, height: Int, densityDpi: Int, surface: Surface): String
    fun releaseFridayVirtualDisplay(displayId: Int): String
    fun launchFridayOnVirtualDisplay(displayId: Int): String
    fun tapFridayVirtualDisplay(displayId: Int, x: Int, y: Int): String
    fun typeFridayVirtualDisplay(displayId: Int, text: String): String
    fun swipeFridayVirtualDisplay(displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int): String
    fun keyFridayVirtualDisplay(displayId: Int, keyCode: Int): String
    fun setDozeWhitelist(enabled: Boolean): String
    fun isDozeWhitelisted(): String
    fun launchApp(packageName: String): String
    fun isPackageForeground(packageName: String): Boolean
    fun listInstalledPackages(includeSystemApps: Boolean): String
    fun probeSystemServices(): String
    fun queryInstalledPackageMetadata(includeSystemApps: Boolean): String
    fun queryAppOps(packageName: String): String
    fun beginApkInstall(expectedSize: Long, expectedSha256: String): String
    fun writeApkInstallChunk(transferId: String, offset: Long, chunk: ByteArray): String
    fun commitApkInstall(transferId: String): String
    fun cancelApkInstall(transferId: String): String
    fun destroy()

    abstract class Stub : Binder(), IFridayShellService {
        init { attachInterface(this, DESCRIPTOR) }

        override fun asBinder(): IBinder = this

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                INTERFACE_TRANSACTION -> {
                    reply?.writeString(DESCRIPTOR)
                    return true
                }
                TRANSACTION_IDENTITY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = identity()
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_DIAGNOSTICS -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = diagnosticsSnapshot()
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_MEMORY_PRESSURE_SNAPSHOT -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = memoryPressureSnapshot()
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_CAPTURE_SCREEN -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = captureScreenSummary()
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_ENABLE_FRIDAY_ACCESSIBILITY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val allowExistingServices = data.readInt() != 0
                    val result = enableFridayAccessibilityService(allowExistingServices)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_INIT_FRIDAY_VIRTUAL_SCREEN -> {
                    data.enforceInterface(DESCRIPTOR)
                    val ownerToken = data.readStrongBinder()
                    val result = ownerToken?.let(::initFridayVirtualScreen)
                        ?: "status=rejected; reason=owner_token_missing"
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_CREATE_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val width = data.readInt()
                    val height = data.readInt()
                    val density = data.readInt()
                    val surface = Surface.CREATOR.createFromParcel(data)
                    val result = createFridayVirtualDisplay(width, height, density, surface)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_RELEASE_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = releaseFridayVirtualDisplay(data.readInt())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_LAUNCH_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = launchFridayOnVirtualDisplay(data.readInt())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_TAP_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val displayId = data.readInt()
                    val x = data.readInt()
                    val y = data.readInt()
                    val result = tapFridayVirtualDisplay(displayId, x, y)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_TYPE_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val displayId = data.readInt()
                    val text = data.readString().orEmpty()
                    val result = typeFridayVirtualDisplay(displayId, text)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_SWIPE_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val displayId = data.readInt()
                    val x1 = data.readInt(); val y1 = data.readInt()
                    val x2 = data.readInt(); val y2 = data.readInt()
                    val duration = data.readInt()
                    val result = swipeFridayVirtualDisplay(displayId, x1, y1, x2, y2, duration)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_KEY_FRIDAY_VIRTUAL_DISPLAY -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = keyFridayVirtualDisplay(data.readInt(), data.readInt())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_DOZE_WHITELIST -> {
                    data.enforceInterface(DESCRIPTOR)
                    val enabled = data.readInt() != 0
                    val result = setDozeWhitelist(enabled)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_LAUNCH_APP -> {
                    data.enforceInterface(DESCRIPTOR)
                    val packageName = data.readString().orEmpty()
                    val result = launchApp(packageName)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_LIST_INSTALLED_PACKAGES -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = listInstalledPackages(data.readInt() != 0)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_PROBE_SYSTEM_SERVICES -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = probeSystemServices()
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_QUERY_INSTALLED_PACKAGE_METADATA -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = queryInstalledPackageMetadata(data.readInt() != 0)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_QUERY_APP_OPS -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = queryAppOps(data.readString().orEmpty())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_IS_PACKAGE_FOREGROUND -> {
                    data.enforceInterface(DESCRIPTOR)
                    val packageName = data.readString().orEmpty()
                    val result = isPackageForeground(packageName)
                    reply?.writeNoException()
                    reply?.writeInt(if (result) 1 else 0)
                    return true
                }
                TRANSACTION_DOZE_WHITELIST_STATE -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = isDozeWhitelisted()
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_BEGIN_APK_INSTALL -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = beginApkInstall(data.readLong(), data.readString().orEmpty())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_WRITE_APK_CHUNK -> {
                    data.enforceInterface(DESCRIPTOR)
                    val transferId = data.readString().orEmpty()
                    val offset = data.readLong()
                    val chunk = data.createByteArray() ?: ByteArray(0)
                    val result = writeApkInstallChunk(transferId, offset, chunk)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_COMMIT_APK_INSTALL -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = commitApkInstall(data.readString().orEmpty())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                TRANSACTION_CANCEL_APK_INSTALL -> {
                    data.enforceInterface(DESCRIPTOR)
                    val result = cancelApkInstall(data.readString().orEmpty())
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
                // Shizuku UserService destruction transaction for a hand-written Binder contract.
                SHIZUKU_DESTROY_TRANSACTION -> {
                    destroy()
                    return true
                }
            }
            return super.onTransact(code, data, reply, flags)
        }

        companion object {
            const val DESCRIPTOR = "ai.friday.assistant.IFridayShellService"
            const val TRANSACTION_IDENTITY = IBinder.FIRST_CALL_TRANSACTION
            const val TRANSACTION_DIAGNOSTICS = IBinder.FIRST_CALL_TRANSACTION + 1
            const val TRANSACTION_MEMORY_PRESSURE_SNAPSHOT = IBinder.FIRST_CALL_TRANSACTION + 15
            const val TRANSACTION_CAPTURE_SCREEN = IBinder.FIRST_CALL_TRANSACTION + 2
            const val TRANSACTION_ENABLE_FRIDAY_ACCESSIBILITY = IBinder.FIRST_CALL_TRANSACTION + 16
            const val TRANSACTION_INIT_FRIDAY_VIRTUAL_SCREEN = IBinder.FIRST_CALL_TRANSACTION + 24
            const val TRANSACTION_CREATE_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 17
            const val TRANSACTION_RELEASE_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 18
            const val TRANSACTION_LAUNCH_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 19
            const val TRANSACTION_TAP_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 20
            const val TRANSACTION_TYPE_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 21
            const val TRANSACTION_SWIPE_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 22
            const val TRANSACTION_KEY_FRIDAY_VIRTUAL_DISPLAY = IBinder.FIRST_CALL_TRANSACTION + 23
            const val TRANSACTION_DOZE_WHITELIST = IBinder.FIRST_CALL_TRANSACTION + 3
            const val TRANSACTION_LAUNCH_APP = IBinder.FIRST_CALL_TRANSACTION + 4
            const val TRANSACTION_IS_PACKAGE_FOREGROUND = IBinder.FIRST_CALL_TRANSACTION + 10
            const val TRANSACTION_LIST_INSTALLED_PACKAGES = IBinder.FIRST_CALL_TRANSACTION + 11
            const val TRANSACTION_PROBE_SYSTEM_SERVICES = IBinder.FIRST_CALL_TRANSACTION + 12
            const val TRANSACTION_QUERY_INSTALLED_PACKAGE_METADATA = IBinder.FIRST_CALL_TRANSACTION + 13
            const val TRANSACTION_QUERY_APP_OPS = IBinder.FIRST_CALL_TRANSACTION + 14
            const val TRANSACTION_DOZE_WHITELIST_STATE = IBinder.FIRST_CALL_TRANSACTION + 5
            const val TRANSACTION_BEGIN_APK_INSTALL = IBinder.FIRST_CALL_TRANSACTION + 6
            const val TRANSACTION_WRITE_APK_CHUNK = IBinder.FIRST_CALL_TRANSACTION + 7
            const val TRANSACTION_COMMIT_APK_INSTALL = IBinder.FIRST_CALL_TRANSACTION + 8
            const val TRANSACTION_CANCEL_APK_INSTALL = IBinder.FIRST_CALL_TRANSACTION + 9
            const val SHIZUKU_DESTROY_TRANSACTION = 16777115

            @JvmStatic
            fun asInterface(binder: IBinder?): IFridayShellService? {
                if (binder == null) return null
                val local = binder.queryLocalInterface(DESCRIPTOR)
                return if (local is IFridayShellService) local else Proxy(binder)
            }
        }
    }

    class Proxy(private val remote: IBinder) : IFridayShellService {
        override fun asBinder(): IBinder = remote

        override fun identity(): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                remote.transact(Stub.TRANSACTION_IDENTITY, data, reply, 0)
                reply.readException()
                reply.readString() ?: ""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun memoryPressureSnapshot(): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                val handled = remote.transact(Stub.TRANSACTION_MEMORY_PRESSURE_SNAPSHOT, data, reply, 0)
                if (!handled) return """{"schema":1,"status":"unsupported"}"""
                reply.readException()
                reply.readString() ?: """{"schema":1,"status":"unverified"}"""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun diagnosticsSnapshot(): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                remote.transact(Stub.TRANSACTION_DIAGNOSTICS, data, reply, 0)
                reply.readException()
                reply.readString() ?: "{}"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun captureScreenSummary(): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                remote.transact(Stub.TRANSACTION_CAPTURE_SCREEN, data, reply, 0)
                reply.readException()
                reply.readString() ?: ""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun enableFridayAccessibilityService(allowExistingServices: Boolean): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeInt(if (allowExistingServices) 1 else 0)
                remote.transact(Stub.TRANSACTION_ENABLE_FRIDAY_ACCESSIBILITY, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=unverified"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun initFridayVirtualScreen(ownerToken: IBinder): String =
            transactString(Stub.TRANSACTION_INIT_FRIDAY_VIRTUAL_SCREEN) {
                it.writeStrongBinder(ownerToken)
            }

        override fun createFridayVirtualDisplay(width: Int, height: Int, densityDpi: Int, surface: Surface): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeInt(width)
                data.writeInt(height)
                data.writeInt(densityDpi)
                surface.writeToParcel(data, 0)
                remote.transact(Stub.TRANSACTION_CREATE_FRIDAY_VIRTUAL_DISPLAY, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=unverified"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun releaseFridayVirtualDisplay(displayId: Int): String =
            transactString(Stub.TRANSACTION_RELEASE_FRIDAY_VIRTUAL_DISPLAY) { it.writeInt(displayId) }

        override fun launchFridayOnVirtualDisplay(displayId: Int): String =
            transactString(Stub.TRANSACTION_LAUNCH_FRIDAY_VIRTUAL_DISPLAY) { it.writeInt(displayId) }

        override fun tapFridayVirtualDisplay(displayId: Int, x: Int, y: Int): String =
            transactString(Stub.TRANSACTION_TAP_FRIDAY_VIRTUAL_DISPLAY) {
                it.writeInt(displayId); it.writeInt(x); it.writeInt(y)
            }

        private fun transactString(code: Int, write: (Parcel) -> Unit): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                write(data)
                remote.transact(code, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=unverified"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun swipeFridayVirtualDisplay(
            displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int
        ): String = transactString(Stub.TRANSACTION_SWIPE_FRIDAY_VIRTUAL_DISPLAY) {
            it.writeInt(displayId); it.writeInt(x1); it.writeInt(y1)
            it.writeInt(x2); it.writeInt(y2); it.writeInt(durationMs)
        }

        override fun keyFridayVirtualDisplay(displayId: Int, keyCode: Int): String =
            transactString(Stub.TRANSACTION_KEY_FRIDAY_VIRTUAL_DISPLAY) {
                it.writeInt(displayId); it.writeInt(keyCode)
            }

        override fun typeFridayVirtualDisplay(displayId: Int, text: String): String =
            transactString(Stub.TRANSACTION_TYPE_FRIDAY_VIRTUAL_DISPLAY) {
                it.writeInt(displayId); it.writeString(text)
            }

        override fun setDozeWhitelist(enabled: Boolean): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeInt(if (enabled) 1 else 0)
                remote.transact(Stub.TRANSACTION_DOZE_WHITELIST, data, reply, 0)
                reply.readException()
                reply.readString() ?: "Doze whitelist result unavailable."
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun launchApp(packageName: String): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(packageName)
                remote.transact(Stub.TRANSACTION_LAUNCH_APP, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=unverified"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
        override fun probeSystemServices(): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                val handled = remote.transact(Stub.TRANSACTION_PROBE_SYSTEM_SERVICES, data, reply, 0)
                if (!handled) return """{"status":"unsupported","evidence_scope":"binder_reachability_only","services":[]}"""
                reply.readException()
                reply.readString() ?: """{"status":"unverified","evidence_scope":"binder_reachability_only","services":[]}"""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun queryInstalledPackageMetadata(includeSystemApps: Boolean): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeInt(if (includeSystemApps) 1 else 0)
                val handled = remote.transact(Stub.TRANSACTION_QUERY_INSTALLED_PACKAGE_METADATA, data, reply, 0)
                if (!handled) return """{"status":"unsupported","backend":"ipackage_manager_binder","packages":[],"metadata":[]}"""
                reply.readException()
                reply.readString() ?: """{"status":"unverified","backend":"ipackage_manager_binder","packages":[],"metadata":[]}"""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun queryAppOps(packageName: String): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(packageName)
                val handled = remote.transact(Stub.TRANSACTION_QUERY_APP_OPS, data, reply, 0)
                if (!handled) return """{"status":"unsupported","ops":[]}"""
                reply.readException()
                reply.readString() ?: """{"status":"unverified","ops":[]}"""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun isPackageForeground(packageName: String): Boolean {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(packageName)
                val handled = remote.transact(Stub.TRANSACTION_IS_PACKAGE_FOREGROUND, data, reply, 0)
                if (!handled) return false
                reply.readException()
                reply.readInt() != 0
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun listInstalledPackages(includeSystemApps: Boolean): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeInt(if (includeSystemApps) 1 else 0)
                val handled = remote.transact(Stub.TRANSACTION_LIST_INSTALLED_PACKAGES, data, reply, 0)
                if (!handled) return """{"status":"unsupported","packages":[]}"""
                reply.readException()
                reply.readString() ?: """{"status":"unverified","packages":[]}"""
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun isDozeWhitelisted(): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                remote.transact(Stub.TRANSACTION_DOZE_WHITELIST_STATE, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=unverified"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun beginApkInstall(expectedSize: Long, expectedSha256: String): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeLong(expectedSize)
                data.writeString(expectedSha256)
                remote.transact(Stub.TRANSACTION_BEGIN_APK_INSTALL, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=error; reason=empty-begin-response"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun writeApkInstallChunk(transferId: String, offset: Long, chunk: ByteArray): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(transferId)
                data.writeLong(offset)
                data.writeByteArray(chunk)
                remote.transact(Stub.TRANSACTION_WRITE_APK_CHUNK, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=error; reason=empty-chunk-response"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun commitApkInstall(transferId: String): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(transferId)
                remote.transact(Stub.TRANSACTION_COMMIT_APK_INSTALL, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=error; reason=empty-commit-response"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun cancelApkInstall(transferId: String): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            return try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(transferId)
                remote.transact(Stub.TRANSACTION_CANCEL_APK_INSTALL, data, reply, 0)
                reply.readException()
                reply.readString() ?: "status=error; reason=empty-cancel-response"
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun destroy() {
            val data = Parcel.obtain()
            try {
                remote.transact(Stub.SHIZUKU_DESTROY_TRANSACTION, data, null, IBinder.FLAG_ONEWAY)
            } finally {
                data.recycle()
            }
        }
    }
}
