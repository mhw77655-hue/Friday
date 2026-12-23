package ai.friday.assistant.voice

/**
 * Friday's on-device phone-action decision organ.
 *
 * Only recognized, reversible, low-risk commands execute immediately. Every
 * ambiguous, consequential, private-data or higher-risk action requires a
 * fresh owner confirmation. No remote judge, account, key or network is used.
 */
class FridayPhoneDecisionTool {
    enum class Verdict { EXECUTE, CONFIRM, REJECT, UNAVAILABLE }
    enum class Source { FRIDAY_LOCAL_POLICY }

    data class Result(
        val verdict: Verdict,
        val source: Source,
        val confidence: Double,
        val explanation: String
    )

    suspend fun judge(
        utterance: String,
        command: PhoneControlCommand
    ): Result {
        val directlyParsedCommand = PhoneCommandInterpreter.parse(utterance)
        if (directlyParsedCommand != command) {
            return Result(
                Verdict.CONFIRM,
                Source.FRIDAY_LOCAL_POLICY,
                1.0,
                "The proposed action does not match a direct, unambiguous command in the original utterance. Explicit confirmation is required."
            )
        }
        val risk = PhoneCommandInterpreter.risk(command)
        val requiresConfirmation = PhoneCommandInterpreter.requiresExplicitConfirmation(command)
        return if (!requiresConfirmation && risk == "low") {
            Result(
                Verdict.EXECUTE,
                Source.FRIDAY_LOCAL_POLICY,
                1.0,
                "This recognized, reversible low-risk action is allowed by Friday's local policy."
            )
        } else {
            Result(
                Verdict.CONFIRM,
                Source.FRIDAY_LOCAL_POLICY,
                1.0,
                "This action is consequential or not covered by the low-risk allowlist. Explicit confirmation is required."
            )
        }
    }
}
