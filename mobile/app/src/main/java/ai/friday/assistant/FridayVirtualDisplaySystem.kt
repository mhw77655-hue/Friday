package ai.friday.assistant

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.input.InputManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import androidx.annotation.RequiresApi
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/**
 * Shell-process Android display/input adapter.
 *
 * This deliberately contains only fixed operations. It never accepts a command,
 * component, package, or service name from the remote caller.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi", "BlockedPrivateApi")
internal class FridayVirtualDisplaySystem {
    data class CreatedDisplay(
        val display: VirtualDisplay,
        val id: Int,
        val flags: Int,
        val trusted: Boolean,
        val imeHidden: Boolean
    )

    data class Task(
        val taskId: Int,
        val displayId: Int,
        val packageName: String,
        val activityName: String,
        val visible: Boolean
    )

    companion object {
        const val FLAG_SUPPORTS_TOUCH = 1 shl 6
        const val FLAG_ROTATES_WITH_CONTENT = 1 shl 7
        const val FLAG_DESTROY_CONTENT_ON_REMOVAL = 1 shl 8
        const val FLAG_TRUSTED = 1 shl 10
        const val FLAG_OWN_DISPLAY_GROUP = 1 shl 11
        const val FLAG_ALWAYS_UNLOCKED = 1 shl 12
        const val FLAG_TOUCH_FEEDBACK_DISABLED = 1 shl 13
        const val FLAG_OWN_FOCUS = 1 shl 14
        const val FLAG_STEAL_TOP_FOCUS_DISABLED = 1 shl 16

        private const val SHELL_PACKAGE = "com.android.shell"
        private const val FRIDAY_PACKAGE = "ai.friday.assistant"
        private const val FRIDAY_ACTIVITY = "ai.friday.assistant.MainActivity"
        private const val IME_POLICY_HIDE = 2
        private const val INJECT_WAIT_FOR_FINISH = 1
        private const val USER_CURRENT = -2
        private const val DISPLAY_TRUSTED_FLAG = 1 shl 7
    }

    private val shellContext: Context by lazy { makeShellContext() }
    private val displayManager: DisplayManager by lazy {
        val constructor = DisplayManager::class.java
            .getDeclaredConstructor(Context::class.java)
            .apply { isAccessible = true }
        constructor.newInstance(shellContext) as DisplayManager
    }
    private val inputManager: InputManager by lazy {
        shellContext.getSystemService(Context.INPUT_SERVICE) as InputManager
    }
    private val activityManager: Any by lazy {
        systemServiceInterface(Context.ACTIVITY_SERVICE, "android.app.IActivityManager")
    }
    private val activityTaskManager: Any by lazy {
        systemServiceInterface("activity_task", "android.app.IActivityTaskManager")
    }
    private val windowManager: Any by lazy {
        systemServiceInterface(Context.WINDOW_SERVICE, "android.view.IWindowManager")
    }
    private val injectEventMethod: Method by lazy {
        InputManager::class.java.getMethod(
            "injectInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType
        )
    }
    private val setEventDisplayMethod: Method by lazy {
        InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
    }
    private val startActivityAsUserMethod: Method by lazy {
        val appThread = Class.forName("android.app.IApplicationThread")
        val profiler = Class.forName("android.app.ProfilerInfo")
        val intType = Int::class.javaPrimitiveType
        activityManager.javaClass.getMethod(
            "startActivityAsUser",
            appThread,
            String::class.java,
            Intent::class.java,
            String::class.java,
            IBinder::class.java,
            String::class.java,
            intType,
            intType,
            profiler,
            Bundle::class.java,
            intType
        )
    }

    fun createDisplay(width: Int, height: Int, densityDpi: Int, surface: Surface): CreatedDisplay {
        require(Process.myUid() == 0 || Process.myUid() == 2000) { "untrusted_helper_uid" }
        require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) { "virtual_screen_requires_android_11" }
        require(surface.isValid) { "virtual_screen_surface_invalid" }

        val trustedFlags = buildDisplayFlags(Build.VERSION.SDK_INT, trusted = true)
        val display = try {
            displayManager.createVirtualDisplay(
                "Friday Agent Workspace", width, height, densityDpi, surface, trustedFlags
            )
        } catch (failure: SecurityException) {
            if (Build.VERSION.SDK_INT >= 33) throw failure
            displayManager.createVirtualDisplay(
                "Friday Agent Workspace",
                width,
                height,
                densityDpi,
                surface,
                buildDisplayFlags(Build.VERSION.SDK_INT, trusted = false)
            )
        } ?: throw IllegalStateException("android_refused_virtual_display")

        try {
            val id = display.display.displayId
            require(id > 0) { "android_returned_default_display" }
            require(display.display.flags and Display.FLAG_PRIVATE == 0) {
                "android_created_private_virtual_display"
            }
            require(display.display.flags and Display.FLAG_PRESENTATION != 0) {
                "android_omitted_presentation_display_flag"
            }
            val trusted = runCatching {
                display.display.javaClass.getMethod("isTrusted").invoke(display.display) as Boolean
            }.getOrElse { display.display.flags and DISPLAY_TRUSTED_FLAG != 0 }
            CreatedDisplay(
                display = display,
                id = id,
                flags = if (trusted) trustedFlags else buildDisplayFlags(Build.VERSION.SDK_INT, trusted = false),
                trusted = trusted,
                imeHidden = hideIme(id)
            )
        } catch (failure: Throwable) {
            runCatching { display.release() }
            throw failure
        }
    }

    fun hideIme(displayId: Int): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        return runCatching {
            windowManager.javaClass.getMethod(
                "setDisplayImePolicy",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            ).invoke(windowManager, displayId, IME_POLICY_HIDE)
            true
        }.getOrDefault(false)
    }

    fun launchFriday(displayId: Int): String {
        require(displayId > 0) { "virtual_screen_display_invalid" }
        val existing = tasks().firstOrNull { it.packageName == FRIDAY_PACKAGE }
        if (existing != null && existing.displayId == displayId) {
            return "status=verified; display_id=" + displayId + "; task_id=" + existing.taskId
        }

        var launchResult: Int? = null
        val moved = existing != null && existing.displayId >= 0 && moveTask(existing.taskId, displayId)
        if (!moved) {
            val intent = Intent().setClassName(FRIDAY_PACKAGE, FRIDAY_ACTIVITY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
            launchResult = startActivityOnDisplay(intent, displayId)
            require(launchResult >= 0) { "friday_activity_launch_rejected_" + launchResult }
        }

        val deadline = SystemClock.elapsedRealtime() + 4_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            val task = tasks().firstOrNull { it.packageName == FRIDAY_PACKAGE }
            if (task?.displayId == displayId) {
                return "status=verified; display_id=" + displayId +
                    "; task_id=" + task.taskId +
                    "; launch_result=" + (launchResult?.toString() ?: "moved_existing_task")
            }
            if (task != null && task.displayId >= 0 && task.displayId != displayId) {
                moveTask(task.taskId, displayId)
            }
            Thread.sleep(100L)
        }
        return "status=unverified; reason=friday_task_not_on_virtual_display; display_id=" + displayId
    }

    @Suppress("DEPRECATION")
    fun tasks(): List<Task> {
        val manager = shellContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val displayField = runCatching {
            Class.forName("android.app.TaskInfo").getField("displayId")
        }.getOrNull()
        val visibleField = runCatching {
            Class.forName("android.app.TaskInfo").getDeclaredField("isVisible").apply { isAccessible = true }
        }.getOrNull()

        return manager.getRunningTasks(100).map { running ->
            val top = running.topActivity ?: running.baseActivity
            Task(
                taskId = running.id,
                displayId = displayField?.let { runCatching { it.getInt(running) }.getOrNull() } ?: -1,
                packageName = top?.packageName ?: running.baseActivity?.packageName.orEmpty(),
                activityName = top?.className.orEmpty(),
                visible = visibleField?.let { runCatching { it.getBoolean(running) }.getOrNull() } ?: true
            )
        }
    }

    fun moveTask(taskId: Int, displayId: Int): Boolean {
        if (taskId < 0 || displayId <= 0) return false
        val methodName = if (Build.VERSION.SDK_INT >= 31) "moveRootTaskToDisplay" else "moveStackToDisplay"
        return runCatching {
            activityTaskManager.javaClass.getMethod(
                methodName,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            ).invoke(activityTaskManager, taskId, displayId)
            true
        }.getOrDefault(false)
    }

    fun tap(displayId: Int, x: Int, y: Int): Boolean {
        val downTime = SystemClock.uptimeMillis()
        val down = injectMotion(displayId, MotionEvent.ACTION_DOWN, x.toFloat(), y.toFloat(), downTime)
        Thread.sleep(55L)
        val up = injectMotion(displayId, MotionEvent.ACTION_UP, x.toFloat(), y.toFloat(), downTime)
        return down && up
    }

    fun swipe(
        displayId: Int,
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        durationMs: Int
    ): Boolean {
        val duration = durationMs.coerceIn(100, 2_000)
        val downTime = SystemClock.uptimeMillis()
        var accepted = injectMotion(displayId, MotionEvent.ACTION_DOWN, x1.toFloat(), y1.toFloat(), downTime)
        if (x1 == x2 && y1 == y2) {
            Thread.sleep(duration.toLong())
        } else {
            val steps = (duration / 16).coerceIn(2, 120)
            for (step in 1..steps) {
                Thread.sleep((duration / steps).toLong())
                val fraction = step.toFloat() / steps
                val x = x1 + (x2 - x1) * fraction
                val y = y1 + (y2 - y1) * fraction
                accepted = injectMotion(displayId, MotionEvent.ACTION_MOVE, x, y, downTime) && accepted
            }
        }
        val up = injectMotion(displayId, MotionEvent.ACTION_UP, x2.toFloat(), y2.toFloat(), downTime)
        return accepted && up
    }

    fun key(displayId: Int, keyCode: Int, longPress: Boolean = false): Boolean {
        val downTime = SystemClock.uptimeMillis()
        fun event(action: Int, repeat: Int, extraFlags: Int = 0) = KeyEvent(
            downTime,
            SystemClock.uptimeMillis(),
            action,
            keyCode,
            repeat,
            0,
            KeyCharacterMap.VIRTUAL_KEYBOARD,
            0,
            KeyEvent.FLAG_FROM_SYSTEM or extraFlags,
            InputDevice.SOURCE_KEYBOARD
        )
        var accepted = injectKey(displayId, event(KeyEvent.ACTION_DOWN, 0))
        if (longPress) {
            Thread.sleep(500L)
            accepted = injectKey(displayId, event(KeyEvent.ACTION_DOWN, 1, KeyEvent.FLAG_LONG_PRESS)) && accepted
        }
        accepted = injectKey(displayId, event(KeyEvent.ACTION_UP, 0)) && accepted
        return accepted
    }

    fun typeText(displayId: Int, text: String): Boolean {
        require(text.isNotEmpty() && text.length <= 200 && text.all { it.code in 0x20..0x7e }) {
            "virtual_screen_text_out_of_range_or_unsupported"
        }
        val events = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray())
            ?: return false
        var accepted = true
        events.forEach { event ->
            accepted = injectKey(displayId, event) && accepted
            event.recycle()
        }
        return accepted
    }

    private fun injectMotion(
        displayId: Int,
        action: Int,
        x: Float,
        y: Float,
        downTime: Long
    ): Boolean {
        val properties = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        })
        val coordinates = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            pressure = if (action == MotionEvent.ACTION_UP) 0f else 1f
            size = 1f
        })
        val event = MotionEvent.obtain(
            downTime,
            SystemClock.uptimeMillis(),
            action,
            1,
            properties,
            coordinates,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0
        )
        return try {
            inject(event, displayId)
        } finally {
            event.recycle()
        }
    }

    private fun injectKey(displayId: Int, event: KeyEvent): Boolean = try {
        inject(event, displayId)
    } finally {
        event.recycle()
    }

    private fun inject(event: InputEvent, displayId: Int): Boolean {
        setEventDisplayMethod.invoke(event, displayId)
        return try {
            injectEventMethod.invoke(inputManager, event, INJECT_WAIT_FOR_FINISH) as Boolean
        } catch (failure: InvocationTargetException) {
            throw IllegalStateException(failure.cause?.message ?: "input_event_injection_failed")
        }
    }

    private fun startActivityOnDisplay(intent: Intent, displayId: Int): Int {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(displayId).toBundle()
        return try {
            startActivityAsUserMethod.invoke(
                activityManager,
                null,
                SHELL_PACKAGE,
                intent,
                null,
                null,
                null,
                0,
                0,
                null,
                options,
                USER_CURRENT
            ) as Int
        } catch (failure: InvocationTargetException) {
            throw IllegalStateException(failure.cause?.message ?: "activity_launch_failed")
        }
    }

    private fun systemServiceInterface(serviceName: String, interfaceName: String): Any {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, serviceName) as? IBinder
            ?: throw IllegalStateException("system_service_missing_" + serviceName)
        val stub = Class.forName(interfaceName + "\$Stub")
        return stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
            ?: throw IllegalStateException("system_service_interface_missing_" + serviceName)
    }

    private fun makeShellContext(): Context {
        val threadClass = Class.forName("android.app.ActivityThread")
        val thread = threadClass.getMethod("currentActivityThread").invoke(null)
            ?: throw IllegalStateException("shell_activity_thread_unavailable")
        val base = threadClass.getMethod("getSystemContext").invoke(thread) as Context
        return if (Build.VERSION.SDK_INT >= 31) ShellContextApi31(base) else ShellContext(base)
    }

    private open class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName(): String = SHELL_PACKAGE
        override fun getOpPackageName(): String = SHELL_PACKAGE
        override fun getApplicationContext(): Context = this

        override fun getSystemService(name: String): Any? {
            val service = super.getSystemService(name) ?: return null
            if (name == Context.ACTIVITY_SERVICE) {
                runCatching {
                    service.javaClass.getDeclaredField("mContext").apply { isAccessible = true }.set(service, this)
                }
            }
            return service
        }
    }

    @RequiresApi(31)
    private class ShellContextApi31(base: Context) : ShellContext(base) {
        override fun getAttributionSource(): AttributionSource {
            val builder = AttributionSource.Builder(Process.myUid())
            if (Process.myUid() == 2000) builder.setPackageName(SHELL_PACKAGE)
            return builder.build()
        }
    }

    private fun buildDisplayFlags(sdk: Int, trusted: Boolean): Int {
        var flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
            FLAG_SUPPORTS_TOUCH or
            FLAG_ROTATES_WITH_CONTENT or
            FLAG_DESTROY_CONTENT_ON_REMOVAL

        if (trusted) flags = flags or FLAG_TRUSTED
        if (sdk >= 31) flags = flags or FLAG_OWN_DISPLAY_GROUP
        if (sdk >= 33) flags = flags or FLAG_ALWAYS_UNLOCKED or FLAG_TOUCH_FEEDBACK_DISABLED
        if (sdk >= 34) flags = flags or FLAG_OWN_FOCUS
        if (sdk >= 35 && trusted) flags = flags or FLAG_STEAL_TOP_FOCUS_DISABLED
        return flags
    }
}
