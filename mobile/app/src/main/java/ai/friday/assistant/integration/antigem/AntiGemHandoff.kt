package ai.friday.assistant.integration.antigem

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Explicit user-mediated handoff into AntiGem's own chat UI; no agent is silently started. */
object AntiGemHandoff {
    const val PACKAGE_NAME = "ai.antigem"

    fun open(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE_NAME)
            ?: throw ActivityNotFoundException("AntiGem is not installed on this phone.")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
    }

    fun sendTask(context: Context, task: String) {
        val clean = task.trim()
        require(clean.isNotEmpty() && clean.length <= 12_000) {
            "Task must contain 1–12,000 characters."
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, clean)
            setPackage(PACKAGE_NAME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            throw ActivityNotFoundException("AntiGem cannot receive shared text. Open or update AntiGem first.")
        }
    }
}
