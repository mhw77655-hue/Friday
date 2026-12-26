package ai.friday.assistant.remoteadb

/**
 * Builds a bounded, shell-quoted Android input command sequence.
 *
 * All chunks are sent in one ADB shell service. Splitting a long text into
 * separate adb.shell() calls needlessly creates one ADB stream and remote
 * process per chunk. Android's input command interprets "%s" as a space, so
 * literal "%s" pairs are emitted as adjacent percent and s input operations.
 */
internal object RemoteAdbInputTextEncoder {
    const val MAX_TEXT_CHARS = 20_000

    fun commands(text: String): List<String> {
        require(text.isNotEmpty() && text.length <= MAX_TEXT_CHARS) {
            "remote_adb_type_text_invalid"
        }
        val flattened = text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\n', ' ')
            .replace('\t', ' ')

        val commands = ArrayList<String>()
        var cursor = 0
        while (cursor < flattened.length) {
            val marker = flattened.indexOf("%s", cursor)
            val end = if (marker < 0) flattened.length else marker
            if (end > cursor) {
                val encoded = flattened.substring(cursor, end).replace(" ", "%s")
                commands += "input text ${shellQuote(encoded)}"
            }
            if (marker < 0) break
            commands += "input text '%'"
            commands += "input text 's'"
            cursor = marker + 2
        }
        require(commands.isNotEmpty()) { "remote_adb_type_text_invalid" }
        return commands
    }

    fun shellCommand(text: String): String = commands(text).joinToString(" && ")

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}
