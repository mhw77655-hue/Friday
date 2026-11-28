package ai.friday.assistant.android

import ai.friday.assistant.ScreenBridge

/**
 * Production [ControlBackend] for the screen-scape summary action, backed by
 * the REAL [ScreenBridge] (Shizuku shell service). This is the first real
 * member of the android capability adapter stack.
 *
 * [available] reports true only when the Shizuku shell service is actually
 * bound, so the [DeviceControlRouter] chain skips it on devices without
 * Shizuku rather than failing.
 *
 * The backend id is the exact chain-rung key [DeviceControlRouter.ORDER]
 * sorts by ("shizuku"), because this backend IS the Shizuku rung of the
 * fallback chain. A backend id that is not a member of [DeviceControlRouter.ORDER]
 * sorts to index -1 and would be tried BEFORE every ordered rung, silently
 * destroying the official-api -> intent -> media-session -> accessibility ->
 * shizuku -> adb order.
 *
 * [execute] dispatches a real screen capture through [ScreenBridge] and
 * reports the last captured screen text as [VerificationEvidence]: a non-empty
 * capture is [VerificationStage.VERIFIED]; if no text has landed yet the
 * attempt is [VerificationStage.NOT_ATTEMPTED] (never fire-and-assume).
 */
class ScreenBridgeControlBackend : ControlBackend {

    override val id: String = "shizuku"

    override fun available(): Boolean =
        ScreenBridge.status.value.startsWith("bound · verified Shizuku uid=")

    override fun execute(action: ControlAction): VerificationEvidence {
        return when (action.actionType) {
            ActionType.SCREENSCAPE_SUMMARY -> {
                screenCaptureEvidence(ScreenBridge.captureScreenSummary())
            }
            ActionType.LAUNCH_APP -> {
                val packageName = action.packageName
                if (packageName.isNullOrBlank()) {
                    return VerificationEvidence(VerificationStage.NOT_ATTEMPTED, id, "package name is required")
                }
                val result = ScreenBridge.launchApp(packageName)
                    ?: return VerificationEvidence(VerificationStage.NOT_ATTEMPTED, id, "Shizuku service is not bound")
                if (result.startsWith("status=verified")) {
                    VerificationEvidence(VerificationStage.VERIFIED, id, result.take(200))
                } else {
                    VerificationEvidence(VerificationStage.NOT_ATTEMPTED, id, result.take(200))
                }
            }
            else -> VerificationEvidence(VerificationStage.NOT_ATTEMPTED, id, "unsupported action ${action.actionType}")
        }
    }
}

/**
 * A screen capture is verified only when the bridge returns at least one
 * parsed semantic node. Structural-only summaries and parser errors are not
 * evidence that Friday actually saw screen content.
 */
internal fun screenCaptureEvidence(text: String): VerificationEvidence {
    val hasSemanticNode = text.lineSequence().any { it.startsWith("node=") }
    return if (hasSemanticNode) {
        VerificationEvidence(VerificationStage.VERIFIED, "shizuku", text.take(200))
    } else {
        val detail = when {
            text.startsWith("parse failed:") ->
                "UserService returned a structural-only summary; screen content was not available"
            text.startsWith("read failed:") ->
                "screen hierarchy could not be read"
            text == "not bound" ->
                "Shizuku UserService is not bound"
            else ->
                "no parsed screen content was captured"
        }
        VerificationEvidence(VerificationStage.NOT_ATTEMPTED, "shizuku", detail)
    }
}
