package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedModelDownloaderPolicyTest {
    @Test
    fun trustsOnlyHuggingFaceHttpsAssetHostsAndTheirCdnDomains() {
        assertTrue(isTrustedHuggingFaceModelHost("huggingface.co"))
        assertTrue(isTrustedHuggingFaceModelHost("cdn-lfs.huggingface.co"))
        assertTrue(isTrustedHuggingFaceModelHost("cdn-lfs-us-1.huggingface.co"))
        assertTrue(isTrustedHuggingFaceModelHost("cas-bridge.xethub.hf.co"))
        assertFalse(isTrustedHuggingFaceModelHost("evil-huggingface.co"))
        assertFalse(isTrustedHuggingFaceModelHost("huggingface.co.attacker.example"))
        assertFalse(isTrustedHuggingFaceModelHost("attacker.hf.co.example"))
        assertFalse(isTrustedHuggingFaceModelHost("example.com"))
    }

    @Test
    fun constructsImmutableHttpsUrlFromPinnedCatalogFields() {
        val revision = "a".repeat(40)
        val url = pinnedHuggingFaceModelUrl(asset(revision = revision))
        assertEquals(
            "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/$revision/Qwen3-0.6B-Q4_K_M.gguf",
            url.toString()
        )
        assertEquals("https", url.protocol)
        assertEquals("huggingface.co", url.host)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMutableModelRevision() {
        pinnedHuggingFaceModelUrl(asset(revision = "main"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPathTraversalInModelFilename() {
        pinnedHuggingFaceModelUrl(asset(filename = "../model.gguf"))
    }

    private fun asset(
        revision: String = "a".repeat(40),
        filename: String = "Qwen3-0.6B-Q4_K_M.gguf"
    ) = OfflineModelAsset(
        id = "qwen3-0.6b-test",
        displayName = "Qwen3 0.6B test",
        repository = "Qwen/Qwen3-0.6B-GGUF",
        revision = revision,
        filename = filename,
        license = "Apache-2.0",
        description = "Test fixture",
        expectedMinimumBytes = 8L,
        expectedBytes = 8L,
        resident = true,
        sha256 = "0".repeat(64)
    )
}
