package ai.friday.assistant.tunnel

/** Shared privacy policy for semantic labels exported from Friday's own UI. */
internal object FridayEngineeringUiPolicy {
    private const val MAX_LABEL_LENGTH = 64
    private const val MAX_LABEL_WORDS = 4
    private val PRIVATE_RESOURCE_ID = Regex(
        "(message|conversation|transcript|chat_bubble|memory|prompt|reply|draft|private|body|content)",
        RegexOption.IGNORE_CASE
    )
    private val PRIVATE_LABEL = Regex(
        "(https?://|www\\.|[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}|\\b(password|passcode|one.?time code|otp|recovery phrase|private key)\\b)",
        RegexOption.IGNORE_CASE
    )

    fun isSafeControlLabel(value: String, resourceId: String): Boolean {
        val label = value.trim().replace(Regex("\\s+"), " ")
        if (label.isBlank() || label.length > MAX_LABEL_LENGTH) return false
        if (label.split(' ').size > MAX_LABEL_WORDS) return false
        if (PRIVATE_RESOURCE_ID.containsMatchIn(resourceId)) return false
        if (PRIVATE_LABEL.containsMatchIn(label)) return false
        if (Regex("[0-9]{5,}").containsMatchIn(label)) return false
        return true
    }
}
