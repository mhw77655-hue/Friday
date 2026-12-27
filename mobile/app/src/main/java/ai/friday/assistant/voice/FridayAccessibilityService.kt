package ai.friday.assistant.voice

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.Context
import android.content.ComponentName
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.accessibility.AccessibilityEvent
import android.graphics.Rect
import android.media.AudioManager
import android.provider.Settings
import ai.friday.assistant.ScreenBridge
import ai.friday.assistant.android.ActionType
import ai.friday.assistant.android.ControlAction
import ai.friday.assistant.android.MediaSessionControlBackend
import ai.friday.assistant.android.PlatformMediaSessionControlPort
import java.util.concurrent.atomic.AtomicReference
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Phone-wide action bridge for Friday's voice command router.
 *
 * The user explicitly enables this service in Android Accessibility settings.
 * It uses semantic accessibility nodes first and global system actions second;
 * it does not bypass secure windows, permission dialogs or app-level security.
 */
internal fun accessibilityConnectionState(systemEnabled: Boolean, connected: Boolean): String = when {
    connected -> "connected"
    systemEnabled -> "enabled_but_not_bound"
    else -> "disabled"
}

class FridayAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        active.set(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (active.get() === this) active.set(null)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (active.get() === this) active.set(null)
        super.onDestroy()
    }

    fun perform(command: PhoneControlCommand): PhoneControlResult = when (command) {
        PhoneControlCommand.Back -> global(GLOBAL_ACTION_BACK)
        PhoneControlCommand.Home -> global(GLOBAL_ACTION_HOME)
        PhoneControlCommand.Recents -> global(GLOBAL_ACTION_RECENTS)
        PhoneControlCommand.Notifications -> global(GLOBAL_ACTION_NOTIFICATIONS)
        PhoneControlCommand.QuickSettings -> global(GLOBAL_ACTION_QUICK_SETTINGS)
        PhoneControlCommand.OpenSettings -> openSettings()
        PhoneControlCommand.PlayMedia -> media(ActionType.PLAY)
        PhoneControlCommand.PauseMedia -> media(ActionType.PAUSE)
        PhoneControlCommand.NextTrack -> media(ActionType.NEXT_TRACK)
        PhoneControlCommand.PreviousTrack -> media(ActionType.PREV_TRACK)
        PhoneControlCommand.VolumeUp -> adjustVolume(AudioManager.ADJUST_RAISE)
        PhoneControlCommand.VolumeDown -> adjustVolume(AudioManager.ADJUST_LOWER)
        is PhoneControlCommand.SetMediaVolume -> setMediaVolume(command.percent)
        is PhoneControlCommand.SetBrightness -> setBrightness(command.percent)
        PhoneControlCommand.OpenInternetPanel -> openInternetPanel()
        PhoneControlCommand.ScrollForward -> scroll(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        PhoneControlCommand.ScrollBackward -> scroll(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
        is PhoneControlCommand.TapText -> tapText(command.text)
        is PhoneControlCommand.TypeText -> typeText(command.text)
        is PhoneControlCommand.OpenApp -> openApp(command.label)
        is PhoneControlCommand.TabletStatus,
        PhoneControlCommand.TabletCancel,
        is PhoneControlCommand.TabletOpenApp,
        is PhoneControlCommand.TabletTapText,
        is PhoneControlCommand.TabletTypeText,
        is PhoneControlCommand.TabletScroll,
        is PhoneControlCommand.TabletSwipe,
        PhoneControlCommand.TabletBack ->
            PhoneControlResult.Unavailable("Tablet commands must use Friday's paired remote-tablet executor.")
    }

    private fun describeEngineeringWindow(): JSONObject =
        describeEngineeringWindow(rootInActiveWindow)

    private fun describeEngineeringWindow(root: AccessibilityNodeInfo?): JSONObject {
        if (root == null) {
            return JSONObject().put("available", false).put("package", JSONObject.NULL)
                .put("controls", JSONArray()).put("focused_editable_count", 0)
                .put("focused_password_count", 0).put("focused_editable_text_length", -1)
                .put("tree_sha256", "0".repeat(64))
        }
        try {
            val packageName = root.packageName?.toString().orEmpty()
            val controls = JSONArray()
            val canonical = StringBuilder(packageName)
            var visited = 0
            var focusedEditableCount = 0
            var focusedPasswordCount = 0
            var focusedEditableTextLength = -1

            fun visit(node: AccessibilityNodeInfo, depth: Int, path: String, clickableAncestor: Boolean) {
                if (visited >= MAX_ENGINEERING_UI_NODES || depth > MAX_ENGINEERING_UI_DEPTH ||
                    !node.isVisibleToUser
                ) return
                visited++
                val resourceId = node.viewIdResourceName.orEmpty().take(180)
                val className = node.className?.toString().orEmpty().take(120)
                val editable = node.isEditable
                val password = node.isPassword
                val focused = node.isFocused
                val clickable = node.isClickable || clickableAncestor
                val scrollable = node.isScrollable
                val rawText = if (editable || password) "" else node.text?.toString().orEmpty()
                val rawDescription = if (password) "" else node.contentDescription?.toString().orEmpty()
                val labelCandidate = rawDescription.ifBlank { rawText }
                val label = if (clickable &&
                    FridayEngineeringUiPolicy.isSafeControlLabel(labelCandidate, resourceId)
                ) labelCandidate.trim().replace(Regex("\\s+"), " ").take(64) else null
                if (editable && focused) {
                    focusedEditableCount++
                    if (password) focusedPasswordCount++
                    else if (focusedEditableTextLength < 0) focusedEditableTextLength = node.text?.length ?: 0
                }
                if (clickable || editable || scrollable || focused || resourceId.isNotBlank()) {
                    val bounds = Rect()
                    node.getBoundsInScreen(bounds)
                    val record = JSONObject()
                        .put("node_id", path)
                        .put("resource_id", resourceId)
                        .put("class_name", className)
                        .put("label", label ?: JSONObject.NULL)
                        .put("clickable", node.isClickable)
                        .put("editable", editable)
                        .put("focused", focused)
                        .put("scrollable", scrollable)
                        .put("focused_editable_text_length", if (editable && focused) node.text?.length ?: 0 else JSONObject.NULL)
                        .put("bounds", bounds.flattenToString())
                    controls.put(record)
                    canonical.append(record.toString()).append('\n')
                }
                val nextClickableAncestor = clickableAncestor || node.isClickable
                for (index in 0 until node.childCount) {
                    if (visited >= MAX_ENGINEERING_UI_NODES) break
                    val child = node.getChild(index) ?: continue
                    try {
                        visit(child, depth + 1, "$path.$index", nextClickableAncestor)
                    } finally {
                        child.recycle()
                    }
                }
            }

            visit(root, 0, "0", false)
            return JSONObject()
                .put("available", true)
                .put("package", packageName)
                .put("visible_node_count", visited)
                .put("control_count", controls.length())
                .put("focused_editable_count", focusedEditableCount)
                .put("focused_password_count", focusedPasswordCount)
                .put("focused_editable_text_length", focusedEditableTextLength)
                .put("controls", controls)
                .put("tree_sha256", sha256(canonical.toString()))
        } finally {
            root.recycle()
        }
    }

    private fun windowDisplayId(window: AccessibilityWindowInfo): Int =
        runCatching {
            window.javaClass.getMethod("getDisplayId").invoke(window) as Int
        }.getOrDefault(-1)


    private fun findFridayRootForDisplay(displayId: Int): AccessibilityNodeInfo? {
        if (android.os.Build.VERSION.SDK_INT < 33 || displayId <= 0) return null
        val allWindows = windows
        var selectedRoot: AccessibilityNodeInfo? = null
        var selectedIsActive = false
        try {
            allWindows.forEach { window ->
                if (windowDisplayId(window) != displayId) return@forEach
                val candidate = window.root ?: return@forEach
                if (candidate.packageName?.toString() != ai.friday.assistant.BuildConfig.APPLICATION_ID) {
                    candidate.recycle()
                    return@forEach
                }
                if (selectedRoot == null || (!selectedIsActive && window.isActive)) {
                    selectedRoot?.recycle()
                    selectedRoot = candidate
                    selectedIsActive = window.isActive
                } else {
                    candidate.recycle()
                }
            }
            return selectedRoot
        } finally {
            allWindows.forEach { runCatching { it.recycle() } }
        }
    }

    private fun describeEngineeringWindowForDisplay(displayId: Int): JSONObject {
        if (android.os.Build.VERSION.SDK_INT < 33) {
            return JSONObject().put("available", false).put("package", JSONObject.NULL)
                .put("controls", JSONArray()).put("focused_editable_count", 0)
                .put("focused_password_count", 0).put("focused_editable_text_length", -1)
                .put("tree_sha256", "0".repeat(64))
                .put("reason", "accessibility_display_id_requires_android_13")
        }
        return describeEngineeringWindow(findFridayRootForDisplay(displayId))
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** Compare locally without returning or logging the entered text. */
    private fun focusedEditableTextMatches(expectedPackage: String, expectedText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        try {
            if (root.packageName?.toString() != expectedPackage) return false
            var visited = 0
            fun visit(node: AccessibilityNodeInfo, depth: Int): Boolean {
                if (visited >= MAX_ENGINEERING_UI_NODES || depth > MAX_ENGINEERING_UI_DEPTH ||
                    !node.isVisibleToUser
                ) return false
                visited++
                if (node.isEditable && node.isFocused && !node.isPassword &&
                    node.text?.toString() == expectedText
                ) return true
                for (index in 0 until node.childCount) {
                    if (visited >= MAX_ENGINEERING_UI_NODES) break
                    val child = node.getChild(index) ?: continue
                    val matched = try { visit(child, depth + 1) } finally { child.recycle() }
                    if (matched) return true
                }
                return false
            }
            return visit(root, 0)
        } finally {
            root.recycle()
        }
    }

    private fun focusedEditableTextMatchesForDisplay(
        displayId: Int,
        expectedPackage: String,
        expectedText: String
    ): Boolean {
        val root = findFridayRootForDisplay(displayId) ?: return false
        try {
            if (root.packageName?.toString() != expectedPackage) return false
            var visited = 0
            fun visit(node: AccessibilityNodeInfo, depth: Int): Boolean {
                if (visited >= MAX_ENGINEERING_UI_NODES ||
                    depth > MAX_ENGINEERING_UI_DEPTH || !node.isVisibleToUser
                ) return false
                visited++
                if (node.isEditable && node.isFocused && !node.isPassword &&
                    node.text?.toString() == expectedText
                ) return true
                for (index in 0 until node.childCount) {
                    if (visited >= MAX_ENGINEERING_UI_NODES) break
                    val child = node.getChild(index) ?: continue
                    val matched = try { visit(child, depth + 1) } finally { child.recycle() }
                    if (matched) return true
                }
                return false
            }
            return visit(root, 0)
        } finally {
            root.recycle()
        }
    }

    private fun performOnDisplay(displayId: Int, command: PhoneControlCommand): PhoneControlResult {
        val root = findFridayRootForDisplay(displayId)
            ?: return PhoneControlResult.Unavailable("No Friday accessibility window is available on that display.")
        try {
            if (root.packageName?.toString() != ai.friday.assistant.BuildConfig.APPLICATION_ID) {
                return PhoneControlResult.Unavailable("The requested display is not showing Friday.")
            }
            return when (command) {
                is PhoneControlCommand.TapText -> tapTextInRoot(root, command.text)
                is PhoneControlCommand.TypeText -> typeTextInRoot(root, command.text)
                PhoneControlCommand.ScrollForward -> scrollInRoot(root, AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                PhoneControlCommand.ScrollBackward -> scrollInRoot(root, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                else -> PhoneControlResult.Unavailable("This action is not supported on Friday's virtual display.")
            }
        } finally {
            root.recycle()
        }
    }

    private fun tapTextInRoot(root: AccessibilityNodeInfo, text: String): PhoneControlResult {
        val targets = linkedMapOf<String, AccessibilityNodeInfo>()
        val candidates = linkedMapOf<String, PhoneTargetCandidate>()
        try {
            fun clickableTarget(node: AccessibilityNodeInfo): AccessibilityNodeInfo {
                if (node.isClickable) return AccessibilityNodeInfo.obtain(node)
                var ancestor = node.parent
                while (ancestor != null) {
                    if (ancestor.isClickable) {
                        val found = AccessibilityNodeInfo.obtain(ancestor)
                        ancestor.recycle()
                        return found
                    }
                    val parent = ancestor.parent
                    ancestor.recycle()
                    ancestor = parent
                }
                return AccessibilityNodeInfo.obtain(node)
            }

            var visited = 0
            fun visit(node: AccessibilityNodeInfo, depth: Int) {
                if (visited >= MAX_ENGINEERING_UI_NODES || depth > MAX_ENGINEERING_UI_DEPTH ||
                    !node.isVisibleToUser || !node.isEnabled
                ) return
                visited++
                val label = if (node.isEditable || node.isPassword) "" else node.text?.toString().orEmpty()
                val description = node.contentDescription?.toString().orEmpty()
                val resourceId = node.viewIdResourceName.orEmpty()
                val matches = label.equals(text, ignoreCase = true) ||
                    description.equals(text, ignoreCase = true) ||
                    resourceId.equals(text, ignoreCase = true) ||
                    resourceId.endsWith("/" + text, ignoreCase = true)
                if (matches) {
                    val clickable = clickableTarget(node)
                    val bounds = Rect()
                    clickable.getBoundsInScreen(bounds)
                    val key = listOf(
                        clickable.packageName?.toString().orEmpty(),
                        clickable.viewIdResourceName.orEmpty(),
                        bounds.flattenToString(),
                        clickable.className?.toString().orEmpty()
                    ).joinToString("#")
                    if (!targets.containsKey(key)) {
                        targets[key] = clickable
                        candidates[key] = PhoneTargetCandidate(key, label, description, resourceId)
                    } else {
                        clickable.recycle()
                    }
                }
                for (index in 0 until node.childCount) {
                    val child = node.getChild(index) ?: continue
                    try { visit(child, depth + 1) } finally { child.recycle() }
                }
            }

            visit(root, 0)
            return when (val resolution = PhoneTargetResolver.resolve(text, candidates.values.toList())) {
                PhoneTargetResolver.Result.Missing -> PhoneControlResult.NotFound(text)
                is PhoneTargetResolver.Result.Ambiguous -> PhoneControlResult.Ambiguous(text, resolution.count)
                is PhoneTargetResolver.Result.Unique -> {
                    val target = targets[resolution.targetKey]
                    if (target == null) PhoneControlResult.NotFound(text)
                    else if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) PhoneControlResult.Success
                    else PhoneControlResult.Unavailable("The virtual-display control could not be activated.")
                }
            }
        } finally {
            targets.values.forEach { runCatching { it.recycle() } }
        }
    }

    private fun scrollInRoot(root: AccessibilityNodeInfo, action: Int): PhoneControlResult {
        fun findScrollable(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
            if (depth > MAX_ENGINEERING_UI_DEPTH || !node.isVisibleToUser) return null
            if (node.isScrollable && node.isEnabled) return AccessibilityNodeInfo.obtain(node)
            for (index in 0 until node.childCount) {
                val child = node.getChild(index) ?: continue
                val found = try { findScrollable(child, depth + 1) } finally { child.recycle() }
                if (found != null) return found
            }
            return null
        }
        val target = findScrollable(root, 0)
            ?: return PhoneControlResult.Unavailable("No scrollable Friday control was found on the virtual display.")
        return try {
            if (target.performAction(action)) PhoneControlResult.Success
            else PhoneControlResult.Unavailable("The virtual-display scroll action was rejected.")
        } finally {
            target.recycle()
        }
    }

    private fun typeTextInRoot(root: AccessibilityNodeInfo, text: String): PhoneControlResult {
        val focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return PhoneControlResult.Unavailable("No text field is focused on the virtual display.")
        try {
            if (!focus.isEditable || focus.isPassword) {
                return PhoneControlResult.Unavailable("The focused virtual-display field is not an allowed text field.")
            }
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            return if (focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                PhoneControlResult.Success
            } else {
                PhoneControlResult.Unavailable("The focused virtual-display field rejected text input.")
            }
        } finally {
            focus.recycle()
        }
    }

    private fun describeActiveWindow(): String {
        val root = rootInActiveWindow ?: return "No accessible active window."
        val output = StringBuilder()
        output.append("package=").append(root.packageName ?: "unknown").append('\n')
        var visited = 0

        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (visited >= 80 || depth > 12 || !node.isVisibleToUser) return
            visited++
            val text = if (node.isEditable || node.isPassword) "" else node.text?.toString().orEmpty()
            val description = node.contentDescription?.toString().orEmpty()
            val resourceId = node.viewIdResourceName.orEmpty()
            if (text.isNotBlank() || description.isNotBlank() || resourceId.isNotBlank() ||
                node.isClickable || node.isEditable || node.isScrollable || node.isFocused
            ) {
                output.append("node=")
                    .append(listOf(text, description, resourceId).filter { it.isNotBlank() }
                        .joinToString(" | ") { it.replace('\n', ' ').take(90) })
                    .append(";clickable=").append(node.isClickable)
                    .append(";editable=").append(node.isEditable)
                    .append(";focused=").append(node.isFocused)
                    .append(";scrollable=").append(node.isScrollable)
                    .append('\n')
            }
            for (index in 0 until node.childCount) {
                if (visited >= 80) break
                val child = node.getChild(index) ?: continue
                visit(child, depth + 1)
                child.recycle()
            }
        }

        visit(root, 0)
        return output.toString().take(7000).ifBlank { "The active screen exposes no readable controls." }
    }

    private fun openSettings(): PhoneControlResult = runCatching {
        startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        PhoneControlResult.Success
    }.getOrElse { PhoneControlResult.Unavailable("Android Settings could not be opened.") }

    private fun setMediaVolume(percent: Int): PhoneControlResult = runCatching {
        require(percent in 0..100) { "Media volume must be between 0 and 100 percent." }
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        val maximum = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (maximum * percent / 100f).roundToInt().coerceIn(0, maximum)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        val actual = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (actual == target) PhoneControlResult.Success
        else PhoneControlResult.Unavailable("Android did not apply the requested media volume; actual level is $actual of $maximum.")
    }.getOrElse { PhoneControlResult.Unavailable("Media volume could not be changed: ${it.message.orEmpty()}") }

    private fun setBrightness(percent: Int): PhoneControlResult = runCatching {
        require(percent in 1..100) { "Brightness must be between 1 and 100 percent." }
        if (!Settings.System.canWrite(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                .setData(android.net.Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            return@runCatching PhoneControlResult.UserActionRequired("I opened Android's Modify system settings permission for Friday. Grant it, then repeat the brightness request.")
        }
        val mode = Settings.System.getInt(
            contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        )
        if (mode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
            return@runCatching PhoneControlResult.UserActionRequired("Automatic brightness is enabled. Turn it off first if you want me to set a fixed brightness level.")
        }
        val target = (255 * percent / 100f).roundToInt().coerceIn(1, 255)
        val written = Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, target)
        if (!written) return@runCatching PhoneControlResult.Unavailable("Android rejected the brightness setting.")
        val actual = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
        if (actual == target) PhoneControlResult.Success
        else PhoneControlResult.Unavailable("Brightness read-back did not match the requested level.")
    }.getOrElse { PhoneControlResult.Unavailable("Brightness could not be changed: ${it.message.orEmpty()}") }

    private fun openInternetPanel(): PhoneControlResult = runCatching {
        val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        PhoneControlResult.UserActionRequired("I opened Android connectivity settings. Please switch Wi-Fi there; Android does not let ordinary apps toggle it directly.")
    }.getOrElse { PhoneControlResult.Unavailable("Android connectivity settings could not be opened.") }

    private fun adjustVolume(direction: Int): PhoneControlResult = runCatching {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        val after = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (after != before) PhoneControlResult.Success
        else PhoneControlResult.Unavailable("Media volume did not change; it may already be at its limit.")
    }.getOrElse { PhoneControlResult.Unavailable("Android did not allow the volume change.") }

    private fun media(type: ActionType): PhoneControlResult {
        val backend = MediaSessionControlBackend(PlatformMediaSessionControlPort(this))
        val evidence = backend.execute(
            ControlAction(
                id = "voice-${type.name.lowercase()}",
                actionType = type,
                riskTier = ai.friday.assistant.android.RiskTier.LOW
            )
        )
        return if (evidence.isComplete) PhoneControlResult.Success
        else PhoneControlResult.Unavailable("No permitted media session confirmed that action.")
    }

    private fun global(action: Int): PhoneControlResult =
        if (performGlobalAction(action)) PhoneControlResult.Success
        else PhoneControlResult.Unavailable("Android rejected this system action.")

    private fun tapText(text: String): PhoneControlResult {
        val root = rootInActiveWindow
            ?: return PhoneControlResult.Unavailable("No accessible screen is active.")
        val targets = linkedMapOf<String, AccessibilityNodeInfo>()
        val candidates = linkedMapOf<String, PhoneTargetCandidate>()

        fun clickableTarget(node: AccessibilityNodeInfo): AccessibilityNodeInfo {
            if (node.isClickable) return AccessibilityNodeInfo.obtain(node)
            var ancestor = node.parent
            while (ancestor != null) {
                if (ancestor.isClickable) {
                    val found = AccessibilityNodeInfo.obtain(ancestor)
                    ancestor.recycle()
                    return found
                }
                val parent = ancestor.parent
                ancestor.recycle()
                ancestor = parent
            }
            return AccessibilityNodeInfo.obtain(node)
        }

        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 12 || !node.isVisibleToUser || !node.isEnabled) return
            // Never inspect editable/password contents while resolving a target.
            val label = if (node.isEditable || node.isPassword) "" else node.text?.toString().orEmpty()
            val description = node.contentDescription?.toString().orEmpty()
            val resourceId = node.viewIdResourceName.orEmpty()
            val matches = label.equals(text, ignoreCase = true) ||
                description.equals(text, ignoreCase = true) ||
                resourceId.equals(text, ignoreCase = true) ||
                resourceId.endsWith("/$text", ignoreCase = true)
            if (matches) {
                val clickable = clickableTarget(node)
                val bounds = Rect()
                clickable.getBoundsInScreen(bounds)
                val key = listOf(
                    clickable.packageName?.toString().orEmpty(),
                    clickable.viewIdResourceName.orEmpty(),
                    bounds.flattenToString(),
                    clickable.className?.toString().orEmpty()
                ).joinToString("#")
                if (!targets.containsKey(key)) {
                    targets[key] = clickable
                    candidates[key] = PhoneTargetCandidate(key, label, description, resourceId)
                } else {
                    clickable.recycle()
                }
            }
            for (index in 0 until node.childCount) {
                val child = node.getChild(index) ?: continue
                visit(child, depth + 1)
                child.recycle()
            }
        }

        visit(root, 0)
        val resolution = PhoneTargetResolver.resolve(text, candidates.values.toList())
        val result = when (resolution) {
            PhoneTargetResolver.Result.Missing -> PhoneControlResult.NotFound(text)
            is PhoneTargetResolver.Result.Ambiguous ->
                PhoneControlResult.Ambiguous(text, resolution.count)
            is PhoneTargetResolver.Result.Unique -> {
                val target = targets[resolution.targetKey]
                if (target == null) PhoneControlResult.NotFound(text)
                else if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) PhoneControlResult.Success
                else PhoneControlResult.Unavailable("The control could not be activated.")
            }
        }
        targets.values.forEach { it.recycle() }
        return result
    }

    private fun scroll(action: Int): PhoneControlResult {
        val root = rootInActiveWindow ?: return PhoneControlResult.Unavailable("No accessible screen is active.")
        val node = findScrollable(root)
        val ok = node?.performAction(action) == true
        return if (ok) PhoneControlResult.Success else PhoneControlResult.Unavailable("No scrollable control was found.")
    }

    private fun findScrollable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (root.isScrollable && root.isVisibleToUser) return root
        for (i in 0 until root.childCount) {
            val child = root.getChild(i) ?: continue
            val found = findScrollable(child)
            if (found != null) return found
        }
        return null
    }

    private fun typeText(text: String): PhoneControlResult {
        val root = rootInActiveWindow ?: return PhoneControlResult.Unavailable("No accessible screen is active.")
        val focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return PhoneControlResult.Unavailable("No text field is focused.")
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        focus.recycle()
        return if (ok) PhoneControlResult.Success else PhoneControlResult.Unavailable("The focused field rejected text input.")
    }

    private fun openApp(label: String): PhoneControlResult {
        val pm = packageManager
        // Query only launcher activities. The manifest declares this exact
        // MAIN/LAUNCHER intent under <queries>, so Android 11+ package
        // visibility is explicit without requesting QUERY_ALL_PACKAGES.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(launcherIntent, 0).firstOrNull { resolved ->
            pm.getApplicationLabel(resolved.activityInfo.applicationInfo)
                .toString().trim().equals(label.trim(), ignoreCase = true)
        } ?: return PhoneControlResult.NotFound(label)
        val packageName = match.activityInfo.packageName

        // Prefer the explicitly verified Shizuku UserService when it is ready.
        // Its typed launchApp operation checks the resumed activity; ordinary
        // Android launch remains the least-privilege fallback when Shizuku is
        // absent or the shell operation is unsupported on this OEM build.
        val shizukuStartedAt = android.os.SystemClock.elapsedRealtime()
        val shizukuAttempt = runCatching { ScreenBridge.launchApp(packageName) }
        val shizukuResult = shizukuAttempt.getOrNull()
        ai.friday.assistant.diagnostics.PhoneActionDiagnostics.record(
            action = "OpenApp",
            route = "shizuku",
            outcome = when {
                shizukuAttempt.isFailure -> "failed"
                shizukuResult == null -> "unavailable"
                shizukuResult.startsWith("status=verified") -> "success_reported"
                else -> "fallback_attempted"
            },
            durationMs = android.os.SystemClock.elapsedRealtime() - shizukuStartedAt
        )
        if (shizukuResult?.startsWith("status=verified") == true) {
            return PhoneControlResult.Success
        }

        val launch = pm.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            ai.friday.assistant.diagnostics.PhoneActionDiagnostics.record(
                action = "OpenApp",
                route = "android_package_manager",
                outcome = "unavailable",
                durationMs = 0
            )
            return PhoneControlResult.Unavailable(
                "That app has no launch activity. Shizuku result: ${shizukuResult ?: "unavailable"}"
            )
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fallbackStartedAt = android.os.SystemClock.elapsedRealtime()
        return runCatching {
            startActivity(launch)
            ai.friday.assistant.diagnostics.PhoneActionDiagnostics.record(
                action = "OpenApp",
                route = "android_package_manager",
                outcome = "success_reported",
                durationMs = android.os.SystemClock.elapsedRealtime() - fallbackStartedAt
            )
            PhoneControlResult.Success
        }.getOrElse {
            ai.friday.assistant.diagnostics.PhoneActionDiagnostics.record(
                action = "OpenApp",
                route = "android_package_manager",
                outcome = "failed",
                durationMs = android.os.SystemClock.elapsedRealtime() - fallbackStartedAt
            )
            PhoneControlResult.Unavailable(
                "Android could not launch that app. Shizuku result: ${shizukuResult ?: "unavailable"}"
            )
        }
    }

    companion object {
        private const val MAX_ENGINEERING_UI_NODES = 160
        private const val MAX_ENGINEERING_UI_DEPTH = 16
        private val active = AtomicReference<FridayAccessibilityService?>()

        fun execute(command: PhoneControlCommand): PhoneControlResult {
            val startedAt = android.os.SystemClock.elapsedRealtime()
            val service = active.get()
            val result = runCatching {
                service?.perform(command)
                    ?: PhoneControlResult.Unavailable("Enable Friday's accessibility control in Android Settings first.")
            }.getOrElse {
                PhoneControlResult.Unavailable("Action executor raised ${it.javaClass.simpleName}.")
            }
            val outcome = when (result) {
                PhoneControlResult.Success -> "success_reported"
                is PhoneControlResult.NotFound -> "not_found"
                is PhoneControlResult.Ambiguous -> "ambiguous"
                is PhoneControlResult.Unavailable -> "unavailable"
                is PhoneControlResult.UserActionRequired -> "user_action_required"
            }
            ai.friday.assistant.diagnostics.PhoneActionDiagnostics.record(
                action = command.javaClass.simpleName,
                route = if (service == null) "accessibility_unavailable" else "accessibility",
                outcome = outcome,
                durationMs = android.os.SystemClock.elapsedRealtime() - startedAt
            )
            return result
        }

        /** A bounded, redacted semantic tree for Friday's own engineering UI operator. */
        fun engineeringUiSnapshot(): JSONObject =
            active.get()?.describeEngineeringWindow()
                ?: JSONObject().put("available", false).put("package", JSONObject.NULL)
                    .put("controls", JSONArray()).put("focused_editable_count", 0)
                    .put("focused_password_count", 0)
                    .put("focused_editable_text_length", -1).put("tree_sha256", "0".repeat(64))

        fun engineeringUiSnapshotForDisplay(displayId: Int): JSONObject =
            active.get()?.describeEngineeringWindowForDisplay(displayId)
                ?: JSONObject().put("available", false).put("package", JSONObject.NULL)
                    .put("controls", JSONArray()).put("focused_editable_count", 0)
                    .put("focused_password_count", 0)
                    .put("focused_editable_text_length", -1).put("tree_sha256", "0".repeat(64))

        fun focusedEditableTextMatches(expectedPackage: String, expectedText: String): Boolean =
            active.get()?.focusedEditableTextMatches(expectedPackage, expectedText) == true

        fun focusedEditableTextMatchesForDisplay(
            displayId: Int, expectedPackage: String, expectedText: String
        ): Boolean =
            active.get()?.focusedEditableTextMatchesForDisplay(displayId, expectedPackage, expectedText) == true

        fun executeOnDisplay(displayId: Int, command: PhoneControlCommand): PhoneControlResult {
            val service = active.get()
                ?: return PhoneControlResult.Unavailable("Friday Accessibility service is not connected.")
            return runCatching { service.performOnDisplay(displayId, command) }
                .getOrElse { PhoneControlResult.Unavailable("Virtual-display action raised " + it.javaClass.simpleName + ".") }
        }

        fun isEnabled(): Boolean = active.get() != null

        /** Distinguish Android's enabled setting from a service that has actually bound. */
        fun isSystemEnabled(context: Context): Boolean = runCatching {
            val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                ?: return@runCatching false
            val component = ComponentName(context, FridayAccessibilityService::class.java)
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { info ->
                val service = info.resolveInfo?.serviceInfo
                service?.packageName == component.packageName && service.name == component.className
            }
        }.getOrDefault(false)

        fun connectionState(context: Context): String =
            accessibilityConnectionState(isSystemEnabled(context), isEnabled())

        /** A short-lived local-only description; editable/password values are never copied. */
        fun activeScreenSummary(): String =
            active.get()?.describeActiveWindow() ?: "Friday Accessibility service is not connected."
    }
}

sealed interface PhoneControlCommand {
    data object Back : PhoneControlCommand
    data object Home : PhoneControlCommand
    data object Recents : PhoneControlCommand
    data object Notifications : PhoneControlCommand
    data object QuickSettings : PhoneControlCommand
    data object OpenSettings : PhoneControlCommand
    data object PlayMedia : PhoneControlCommand
    data object PauseMedia : PhoneControlCommand
    data object NextTrack : PhoneControlCommand
    data object PreviousTrack : PhoneControlCommand
    data object VolumeUp : PhoneControlCommand
    data object VolumeDown : PhoneControlCommand
    data class SetMediaVolume(val percent: Int) : PhoneControlCommand
    data class SetBrightness(val percent: Int) : PhoneControlCommand
    data object OpenInternetPanel : PhoneControlCommand
    data object ScrollForward : PhoneControlCommand
    data object ScrollBackward : PhoneControlCommand
    data class TapText(val text: String) : PhoneControlCommand
    data class TypeText(val text: String) : PhoneControlCommand
    data class OpenApp(val label: String) : PhoneControlCommand
    data object TabletStatus : PhoneControlCommand
    data object TabletCancel : PhoneControlCommand
    data class TabletOpenApp(val packageName: String) : PhoneControlCommand
    data class TabletTapText(val text: String) : PhoneControlCommand
    data class TabletTypeText(val text: String) : PhoneControlCommand
    data class TabletScroll(val direction: String) : PhoneControlCommand
    data class TabletSwipe(val direction: String) : PhoneControlCommand
    data object TabletBack : PhoneControlCommand
}

sealed interface PhoneControlResult {
    data object Success : PhoneControlResult
    data class NotFound(val target: String) : PhoneControlResult
    data class Ambiguous(val target: String, val matches: Int) : PhoneControlResult
    data class Unavailable(val reason: String) : PhoneControlResult
    data class UserActionRequired(val reason: String) : PhoneControlResult
}

