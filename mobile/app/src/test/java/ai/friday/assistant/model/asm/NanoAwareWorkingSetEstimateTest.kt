package ai.friday.assistant.model.asm

import ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
import ai.friday.assistant.symbiosis.ModelWorkingSetEstimate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanoAwareWorkingSetEstimateTest {
    @Test
    fun preservesDirectConvertedAndAuxiliaryTensorAllocations() {
        val profile = GgufRuntimeMemoryProfile(
            directWeightBytes = 128L * 1024L * 1024L,
            convertedWeightBytes = 256L * 1024L * 1024L,
            auxiliaryBytes = 16L * 1024L * 1024L,
            unknownTensorCount = 0,
            contextBytesPerToken = 229_376L
        )

        val estimate = modelWorkingSetEstimate(
            fileBytes = 300L * 1024L * 1024L,
            profile = profile
        )

        assertEquals(300L * 1024L * 1024L, estimate.modelFileBytes)
        assertEquals(profile.directWeightBytes, estimate.directWeightBytes)
        assertEquals(0L, profile.fileBackedWeightBytes)
        assertEquals(0L, estimate.fileBackedWeightBytes)
        assertEquals(profile.convertedWeightBytes, estimate.convertedWeightBytes)
        assertEquals(profile.auxiliaryBytes, estimate.auxiliaryBytes)
        assertEquals(229_376L, estimate.contextBytesPerToken)
        assertTrue(estimate.complete)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFileBackedBytesWithoutVerifierBackedNativeLayoutProof() {
        modelWorkingSetEstimate(
            fileBytes = 300L * 1024L * 1024L,
            profile = GgufRuntimeMemoryProfile(
                directWeightBytes = 128L * 1024L * 1024L,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 0L,
                unknownTensorCount = 0,
                fileBackedWeightBytes = 64L * 1024L * 1024L,
                contextBytesPerToken = 229_376L
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun directWorkingSetConstructionCannotForgeFileBackedProof() {
        ModelWorkingSetEstimate(
            modelFileBytes = 128L,
            directWeightBytes = 64L,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 0L,
            complete = true,
            fileBackedWeightBytes = 64L,
            contextBytesPerToken = 8L
        )
    }

    @Test
    fun missingContextGeometryMakesOtherwiseKnownTensorSizesIncomplete() {
        val profile = GgufRuntimeMemoryProfile(
            directWeightBytes = 128L * 1024L * 1024L,
            convertedWeightBytes = 0L,
            auxiliaryBytes = 0L,
            unknownTensorCount = 0
        )
        assertFalse(profile.hasCompleteEstimate)
        val estimate = modelWorkingSetEstimate(
            fileBytes = 300L * 1024L * 1024L,
            profile = profile
        )
        assertFalse(estimate.complete)
        assertEquals(null, estimate.contextBytesPerToken)
    }

    @Test
    fun incompleteTensorProfileRemainsIneligibleForAdmission() {
        val estimate = modelWorkingSetEstimate(
            fileBytes = 300L * 1024L * 1024L,
            profile = GgufRuntimeMemoryProfile(
                directWeightBytes = 128L * 1024L * 1024L,
                convertedWeightBytes = 0L,
                auxiliaryBytes = 0L,
                unknownTensorCount = 1
            )
        )

        assertFalse(estimate.complete)
        assertEquals(null, estimate.contextBytesPerToken)
    }
}
