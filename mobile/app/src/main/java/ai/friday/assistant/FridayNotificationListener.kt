package ai.friday.assistant

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import ai.friday.assistant.business.BusinessLedgerDatabase
import ai.friday.assistant.business.BusinessNotificationCaptureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Phase 0/Chapter 4: first signal requiring a runtime permission grant
 * (Settings > Notification access), not a manifest-only permission.
 * Proves the Body Interface can read a permissioned signal, before
 * attempting Shizuku (Accessibility) or voice/STT.
 *
 * NotificationBridge is a process-wide singleton because Android controls
 * the lifecycle of NotificationListenerService itself — it is not created
 * via ViewModelProvider, so DiagnosticsViewModel cannot hold a reference
 * to it directly. This is the standard, necessary pattern for this signal.
 */
object NotificationBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _lastNotificationSummary = MutableStateFlow("none yet")
    val lastNotificationSummary: StateFlow<String> = _lastNotificationSummary.asStateFlow()

    private val _notificationCount = MutableStateFlow(0)
    val notificationCount: StateFlow<Int> = _notificationCount.asStateFlow()

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    fun recordNotification(packageName: String) {
        _notificationCount.value = _notificationCount.value + 1
        _lastNotificationSummary.value = "from $packageName"
    }
}

class FridayNotificationListener : NotificationListenerService() {
    private val captureScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationBridge.setConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationBridge.setConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)
        val packageName = sbn.packageName
        NotificationBridge.recordNotification(packageName)
        if (packageName == packageNameForSelf()) return

        val capture = BusinessNotificationCaptureStore(this)
        capture.recordObservedPackage(packageName)
        if (!capture.isEnabled() || !capture.isPackageAllowed(packageName)) return

        val notification = sbn.notification ?: return
        if (notification.visibility == Notification.VISIBILITY_SECRET) return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().take(500)
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val text = (bigText.ifBlank {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        }).take(4_000)
        if (title.isBlank() && text.isBlank()) return

        captureScope.launch {
            runCatching {
                val database = BusinessLedgerDatabase(applicationContext)
                try {
                    database.addNotificationInbox(
                        sourcePackage = packageName,
                        title = title,
                        text = text
                    )
                } finally {
                    database.close()
                }
            }
        }
    }

    override fun onDestroy() {
        captureScope.cancel()
        super.onDestroy()
    }

    private fun packageNameForSelf(): String = applicationContext.packageName
}
