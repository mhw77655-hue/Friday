package ai.friday.assistant.runtime

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.impl.foreground.SystemForegroundService
import ai.friday.assistant.update.FridayUpdateForegroundInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkManagerForegroundServiceManifestTest {
    @Test
    fun `merged manifest declares matching WorkManager data sync service and permission`() {
        assumeTrue("Foreground service type contract applies on Android 14+", Build.VERSION.SDK_INT >= 34)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = context.packageManager.getServiceInfo(
            ComponentName(context, SystemForegroundService::class.java),
            PackageManager.ComponentInfoFlags.of(PackageManager.GET_META_DATA.toLong())
        )
        assertTrue(
            "WorkManager service must declare dataSync, not NONE",
            service.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC != 0
        )
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.packageManager.checkPermission(
                Manifest.permission.FOREGROUND_SERVICE_DATA_SYNC,
                context.packageName
            )
        )
    }

    @Test
    fun `update worker foreground info uses declared data sync service type`() {
        assumeTrue("Foreground service type contract applies on Android 14+", Build.VERSION.SDK_INT >= 34)
        val info = FridayUpdateForegroundInfo.create(
            notificationId = 1043,
            notification = android.app.Notification(),
            sdkInt = 34
        )
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, info.foregroundServiceType)
    }

    @Test
    fun `legacy Android keeps the compatible two argument foreground info constructor`() {
        val info = FridayUpdateForegroundInfo.create(
            notificationId = 1043,
            notification = android.app.Notification(),
            sdkInt = 33
        )
        assertEquals(0, info.foregroundServiceType)
    }
}
