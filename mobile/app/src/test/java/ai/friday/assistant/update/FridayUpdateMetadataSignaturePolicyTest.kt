package ai.friday.assistant.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayUpdateMetadataSignaturePolicyTest {
    @Test
    fun rejectsMissingSignatureAsset() {
        assertFalse(FridayUpdateClient.acceptsMetadataSignature(signatureAssetPresent = false, signatureValid = false))
        assertFalse(FridayUpdateClient.acceptsMetadataSignature(signatureAssetPresent = false, signatureValid = true))
    }

    @Test
    fun rejectsInvalidSignature() {
        assertFalse(FridayUpdateClient.acceptsMetadataSignature(signatureAssetPresent = true, signatureValid = false))
    }

    @Test
    fun acceptsOnlyPresentAndValidSignature() {
        assertTrue(FridayUpdateClient.acceptsMetadataSignature(signatureAssetPresent = true, signatureValid = true))
    }
}
