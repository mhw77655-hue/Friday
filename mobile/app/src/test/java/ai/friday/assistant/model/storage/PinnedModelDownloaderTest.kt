package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedModelDownloaderTest {
    @Test
    fun residentDownloadUsesTheImmutableCatalogRevisionAndExactFilename() {
        val asset = OfflineModelCatalog.resident
        val url = PinnedModelDownloader.pinnedModelUrl(asset)
        assertEquals("https", url.scheme)
        assertEquals("huggingface.co", url.host)
        assertEquals(
            "/Qwen/Qwen3-0.6B-GGUF/resolve/8e42d41f70cb6c571f58c3f31bd9287b372d97cc/Qwen3-0.6B-Q4_K_M.gguf",
            url.encodedPath
        )
        assertEquals("true", url.queryParameter("download"))
        assertEquals(396_704_416L, asset.expectedBytes)
        assertEquals(
            "b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e",
            asset.sha256
        )
    }

    @Test
    fun modelRedirectsMustRemainOnTrustedHttpsHosts() {
        assertTrue(PinnedModelDownloader.isTrustedModelHost("huggingface.co"))
        assertTrue(PinnedModelDownloader.isTrustedModelHost("cdn-lfs.huggingface.co"))
        assertTrue(PinnedModelDownloader.isTrustedModelHost("cas-bridge.xethub.hf.co"))
        assertFalse(PinnedModelDownloader.isTrustedModelHost("huggingface.co.attacker.example"))
        assertFalse(PinnedModelDownloader.isTrustedModelHost("example.com"))
    }
}
