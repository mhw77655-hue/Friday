package ai.friday.assistant.model.storage

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedModelDownloaderPolicyTest {
    @Test
    fun trustsOnlyExactGitHubReleaseAndAssetCdnHosts() {
        assertTrue(isTrustedGitHubModelHost("github.com"))
        assertTrue(isTrustedGitHubModelHost("api.github.com"))
        assertTrue(isTrustedGitHubModelHost("release-assets.githubusercontent.com"))
        assertTrue(isTrustedGitHubModelHost("objects.githubusercontent.com"))
        assertFalse(isTrustedGitHubModelHost("evil.github.com"))
        assertFalse(isTrustedGitHubModelHost("github.com.attacker.example"))
        assertFalse(isTrustedGitHubModelHost("githubusercontent.com"))
        assertFalse(isTrustedGitHubModelHost("release-assets.githubusercontent.com.attacker.example"))
        assertFalse(isTrustedGitHubModelHost("huggingface.co"))
        assertFalse(isTrustedGitHubModelHost("example.com"))
    }

    @Test
    fun constructsImmutableGitHubReleaseUrlFromPinnedCatalogFields() {
        val url = pinnedGitHubReleaseAssetUrl(asset())
        assertEquals(
            "https://github.com/wuliao00/PriceLens/releases/download/model-qwen3-0.6b-q4km-v1/Qwen3-0.6B-Q4_K_M.gguf",
            url.toString()
        )
        assertEquals("https", url.protocol)
        assertEquals("github.com", url.host)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMutableModelRevision() {
        pinnedGitHubReleaseAssetUrl(asset(revision = "main"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPathTraversalInModelFilename() {
        pinnedGitHubReleaseAssetUrl(asset(filename = "../model.gguf"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingGitHubReleaseAssetId() {
        pinnedGitHubReleaseAssetUrl(asset().copy(githubReleaseAssetId = null))
    }

    @Test
    fun acceptsOnlyReleaseMetadataThatMatchesThePinnedCommitAndAsset() {
        val asset = asset()
        val (tagRef, release) = metadata(asset)
        validateGitHubReleaseMetadata(asset, asset.expectedBytes!!, tagRef, release)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMovedGitHubReleaseTag() {
        val asset = asset()
        val (tagRef, release) = metadata(asset)
        tagRef.getJSONObject("object").put("sha", "b".repeat(40))
        validateGitHubReleaseMetadata(asset, asset.expectedBytes!!, tagRef, release)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongReleaseAssetDigest() {
        val asset = asset()
        val (tagRef, release) = metadata(asset)
        release.getJSONArray("assets").getJSONObject(0).put("digest", "sha256:" + "0".repeat(64))
        validateGitHubReleaseMetadata(asset, asset.expectedBytes!!, tagRef, release)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongReleaseAssetSize() {
        val asset = asset()
        val (tagRef, release) = metadata(asset, size = asset.expectedBytes!! - 1L)
        validateGitHubReleaseMetadata(asset, asset.expectedBytes!!, tagRef, release)
    }

    private fun metadata(
        asset: OfflineModelAsset,
        size: Long = asset.expectedBytes!!
    ): Pair<JSONObject, JSONObject> {
        val tag = requireNotNull(asset.githubReleaseTag)
        val tagRef = JSONObject()
            .put("ref", "refs/tags/$tag")
            .put(
                "object",
                JSONObject()
                    .put("type", "commit")
                    .put("sha", asset.revision)
            )
        val release = JSONObject()
            .put("tag_name", tag)
            .put(
                "assets",
                JSONArray().put(
                    JSONObject()
                        .put("id", asset.githubReleaseAssetId)
                        .put("name", asset.filename)
                        .put("size", size)
                        .put("state", "uploaded")
                        .put("digest", "sha256:${asset.sha256}")
                )
            )
        return tagRef to release
    }

    private fun asset(
        revision: String = "4404b5006ee8120e5fefb53d8a6895d04d014692",
        filename: String = "Qwen3-0.6B-Q4_K_M.gguf"
    ) = OfflineModelAsset(
        id = "qwen3-0.6b-test",
        displayName = "Qwen3 0.6B test",
        repository = "wuliao00/PriceLens",
        revision = revision,
        filename = filename,
        license = "Apache-2.0",
        description = "Test fixture",
        expectedMinimumBytes = 8L,
        expectedBytes = 396_705_472L,
        resident = true,
        sha256 = "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a",
        githubReleaseTag = "model-qwen3-0.6b-q4km-v1",
        githubReleaseAssetId = 609661144L
    )
}
