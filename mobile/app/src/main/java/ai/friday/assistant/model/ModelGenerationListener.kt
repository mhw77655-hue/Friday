package ai.friday.assistant.model

/** Non-blocking observer for one fire-and-forget model generation. */
interface ModelGenerationListener {
    fun onAttemptStarted(generationId: Long, attempt: Int) {}
    fun onTextDelta(generationId: Long, attempt: Int, text: String) {}
    fun onCompleted(generationId: Long, attempt: Int, fullText: String) {}
    fun onCancelled(generationId: Long, attempt: Int) {}
    fun onFailed(generationId: Long, attempt: Int, message: String) {}
}
