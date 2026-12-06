package ai.friday.assistant.model.asm

/** Stable per-model workload key used by Nano's inference outcome learner. */
internal fun modelInferenceOutcomeKey(modelId: String): String = "model_inference:$modelId"

/** User-facing and stored reason when Nano refuses a local inference turn. */
internal fun modelAdmissionPauseDetail(reason: String): String =
    "Paused to protect your phone. $reason"

internal fun modelAdmissionPauseMessage(reason: String): String =
    "I paused local inference to protect your phone. $reason"
