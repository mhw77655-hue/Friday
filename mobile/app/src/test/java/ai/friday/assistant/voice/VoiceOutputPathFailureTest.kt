package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceOutputPathFailureTest {
    @Test
    fun habitatFailureWithLegacyFallbackIsPersistedAsDegradedEvidence() {
        val report = createVoiceOutputFailureReport(
            "Voice habitat returned no synthesized audio.",
            fallbackUsed = true
        )

        assertEquals("TTS", report.subsystem)
        assertEquals("speak_fallback", report.operation)
        assertEquals(ai.friday.assistant.failure.FailureSeverity.DEGRADED, report.severity)
        assertEquals(ai.friday.assistant.failure.RecoveryAction.FALLBACK, report.recoveryAction)
        assertEquals("voice-habitat", report.dependency)
    }

    @Test
    fun outputFailureWithoutSafeFallbackIsPersistedAsError() {
        val report = createVoiceOutputFailureReport(
            "AudioTrack playback failed.",
            fallbackUsed = false
        )

        assertEquals("TTS", report.subsystem)
        assertEquals("speak", report.operation)
        assertEquals(ai.friday.assistant.failure.FailureSeverity.ERROR, report.severity)
        assertEquals(ai.friday.assistant.failure.RecoveryAction.RETRY, report.recoveryAction)
    }

    @Test
    fun failureCauseIsBoundedAndControlCharactersAreRemoved() {
        val report = createVoiceOutputFailureReport(
            "AudioTrack failed\n" + "x".repeat(400),
            fallbackUsed = false
        )

        assertTrue(report.cause.orEmpty().length <= 240)
        assertEquals(-1, report.cause.orEmpty().indexOf('\n'))
    }
    @Test
    fun fatalVmErrorsArePropagatedInsteadOfConvertedToVoiceFallbacks() {
        assertTrue(shouldPropagateVoiceOutputError(OutOfMemoryError("test")))
        assertTrue(shouldPropagateVoiceOutputError(StackOverflowError("test")))
        assertTrue(shouldPropagateVoiceOutputError(ThreadDeath()))
        assertEquals(false, shouldPropagateVoiceOutputError(IllegalStateException("recoverable")))
    }

    @Test
    fun playbackMustReachAllFramesUnlessUtteranceWasInterrupted() {
        assertEquals(true, audioTrackPlaybackCompleted(100, 100, utteranceStillCurrent = true))
        assertEquals(false, audioTrackPlaybackCompleted(100, 72, utteranceStillCurrent = true))
        assertEquals(true, audioTrackPlaybackCompleted(100, 0, utteranceStillCurrent = false))
        assertEquals(false, audioTrackPlaybackCompleted(0, 0, utteranceStillCurrent = true))
    }

    @Test
    fun isolatedSynthesisFailureCreatesSafeCentralFailureEvidence() {
        val report = createVoiceHabitatSynthesisFailureReport("sherpa-arabic")
        assertEquals("VOICE_SYNTH", report.subsystem)
        assertEquals("synthesize", report.operation)
        assertEquals(ai.friday.assistant.failure.FailureCategory.TTS, report.category)
        assertEquals(ai.friday.assistant.failure.RecoveryAction.RETRY, report.recoveryAction)
        assertEquals("sherpa-arabic", report.cause)
        assertEquals("voice-habitat", report.dependency)
        assertTrue(report.message.contains("validated audio"))
    }

    @Test
    fun isolatedRecognitionFailureDoesNotPersistProviderErrorText() {
        val report = createVoiceHabitatRecognitionFailureReport("moonshine")
        assertEquals("VOICE_ASR", report.subsystem)
        assertEquals("recognize", report.operation)
        assertEquals(ai.friday.assistant.failure.FailureCategory.MODEL, report.category)
        assertEquals("moonshine", report.cause)
        assertTrue(!report.message.contains("private transcript"))
    }


    @Test
    fun successfulSystemFallbackIsRecordedAsDegradedRecovery() {
        val report = createVoiceHabitatFallbackReport("sherpa-arabic")
        assertEquals("VOICE_SYNTH", report.subsystem)
        assertEquals("synthesize_fallback", report.operation)
        assertEquals(ai.friday.assistant.failure.FailureSeverity.DEGRADED, report.severity)
        assertEquals(ai.friday.assistant.failure.RecoveryAction.FALLBACK, report.recoveryAction)
        assertEquals("sherpa-arabic", report.cause)
        assertTrue(report.message.contains("offline system TTS fallback"))
    }


}
