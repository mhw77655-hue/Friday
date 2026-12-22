package ai.friday.assistant.claude

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class ClaudeSkillBundleLibraryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val treeSha = "1".repeat(40)
    private val skillUrl = "https://github.com/anthropics/skills/tree/main/skills/pdf"

    @Before
    fun setUp() {
        File(context.filesDir, "claude-skill-bundles").deleteRecursively()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        File(context.filesDir, "claude-skill-bundles").deleteRecursively()
    }

    @Test
    fun importsWholeBoundedSkillFolderAndPersistsAcrossLibraryInstances() = runBlocking {
        enqueueTree(
            entry("skills/pdf/SKILL.md", 19),
            entry("skills/pdf/references/guide.md", 12),
            entry("skills/pdf/scripts/check.py", 11, mode = "100755"),
            entry("skills/pdf/.env", 8),
            entry("skills/pdf/scripts/linked.sh", 10, mode = "120000")
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("skill instructions\n"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("guide notes\n"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("print('ok')"))

        val first = library().importFromGitHub(skillUrl)
        assertEquals(1, first.optInt("installed_count"))
        val bundle = first.getJSONArray("bundles").getJSONObject(0)
        val id = bundle.getString("id")
        assertEquals(3, bundle.optInt("file_count"))
        assertEquals(2, first.optInt("skipped_file_count"))

        val restarted = ClaudeSkillBundleLibrary(
            context, apiBaseUrl(), rawBaseUrl()
        )
        val listed = restarted.listInstalled()
        assertEquals(1, listed.optInt("count"))
        assertEquals(id, listed.getJSONArray("bundles").getJSONObject(0).optString("id"))

        val files = restarted.listFiles(id).getJSONArray("files")
        assertEquals(3, files.length())
        val read = restarted.readFile(id, "scripts/check.py")
        assertEquals("print('ok')", String(
            Base64.getDecoder().decode(read.getString("content_base64")),
            Charsets.UTF_8
        ))
        assertEquals("IMPORTED_UNTRUSTED_DATA_REVIEW_BEFORE_USE", read.optString("content_trust"))
        assertFalse(read.optBoolean("code_executed", true))
        assertTrue(runCatching { restarted.readFile(id, "../outside.txt") }.exceptionOrNull() is IllegalArgumentException)

        var cursor = 0
        var exportedCount = 0
        while (true) {
            val page = restarted.exportNext(id, cursor)
            exportedCount += page.getJSONArray("files").length()
            val next = page.opt("next_cursor")
            if (next == JSONObject.NULL) break
            cursor = (next as Number).toInt()
        }
        assertEquals(3, exportedCount)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun duplicateImportReusesTheSameVersionWithoutCreatingDuplicateBundles() = runBlocking {
        repeat(2) {
            enqueueTree(entry("skills/pdf/SKILL.md", 19))
            server.enqueue(MockResponse().setResponseCode(200).setBody("skill instructions\n"))
        }
        val first = library().importFromGitHub(skillUrl)
        val second = library().importFromGitHub(skillUrl)
        val firstId = first.getJSONArray("bundles").getJSONObject(0).getString("id")
        val secondId = second.getJSONArray("bundles").getJSONObject(0).getString("id")
        assertEquals(firstId, secondId)
        assertEquals(1, library().listInstalled().optInt("count"))
    }

    @Test
    fun updateActivatesNewVersionOnlyAfterEveryFileIsDownloaded() = runBlocking {
        enqueueTree(entry("skills/pdf/SKILL.md", 19))
        server.enqueue(MockResponse().setResponseCode(200).setBody("skill instructions\n"))
        val first = library().importFromGitHub(skillUrl)
        val id = first.getJSONArray("bundles").getJSONObject(0).getString("id")

        val updatedTreeSha = "2".repeat(40)
        val updateTree = JSONObject()
            .put("truncated", false)
            .put("sha", updatedTreeSha)
            .put("tree", org.json.JSONArray().put(entry("skills/pdf/SKILL.md", 16)))
        server.enqueue(MockResponse().setResponseCode(200).setBody(updateTree.toString()))
        server.enqueue(MockResponse().setResponseCode(200).setBody("updated skill\n"))
        val updated = library().importFromGitHub(skillUrl)
        assertEquals(updatedTreeSha, updated.getJSONArray("bundles").getJSONObject(0).optString("tree_sha"))
        val active = library().readFile(id, "SKILL.md")
        assertEquals("updated skill\n", String(
            Base64.getDecoder().decode(active.getString("content_base64")), Charsets.UTF_8
        ))
        val versions = File(context.filesDir, "claude-skill-bundles/$id/versions")
        assertEquals(1, versions.listFiles().orEmpty().count { it.isDirectory })
    }

    @Test
    fun failedDownloadDoesNotActivatePartialBundleAndTraversalIsRejected() = runBlocking {
        enqueueTree(
            entry("skills/pdf/SKILL.md", 19),
            entry("skills/pdf/scripts/check.py", 10)
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("skill instructions\n"))
        server.enqueue(MockResponse().setResponseCode(404).setBody("not found"))
        val failure = runCatching { library().importFromGitHub(skillUrl) }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals(0, library().listInstalled().optInt("count"))

    }

    @Test
    fun oversizedSkillManifestIsRejectedBeforeAnyBundleBecomesVisible() = runBlocking {
        enqueueTree(entry("skills/pdf/SKILL.md", 32 * 1024 + 1))
        val failure = runCatching { library().importFromGitHub(skillUrl) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals(0, library().listInstalled().optInt("count"))
        assertEquals(1, server.requestCount)
    }

    private fun library() = ClaudeSkillBundleLibrary(context, apiBaseUrl(), rawBaseUrl())

    private fun apiBaseUrl() = server.url("/repos").toString().trimEnd('/')
    private fun rawBaseUrl() = server.url("/raw").toString().trimEnd('/')

    private fun enqueueTree(vararg entries: JSONObject) {
        val tree = JSONObject()
            .put("truncated", false)
            .put("sha", treeSha)
            .put("tree", org.json.JSONArray(entries.toList()))
        server.enqueue(MockResponse().setResponseCode(200).setBody(tree.toString()))
    }

    private fun entry(path: String, size: Int, mode: String = "100644") = JSONObject()
        .put("path", path)
        .put("mode", mode)
        .put("type", "blob")
        .put("size", size)
}
