package ai.friday.assistant.github.reporting

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.ZipInputStream
import java.util.concurrent.TimeUnit

/**
 * Narrow GitHub engineering client. It publishes isolated candidate PRs and
 * dispatches only Friday's fixed REA workflows; it cannot merge, publish a
 * release, or access signing keys.
 */
class GitHubDevelopmentRepositoryClient(
    private val token: String,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build(),
    apiRootOverride: String? = null,
    private val repositoryFullName: String = REPOSITORY
) {
    private val apiRoot: String = apiRootOverride ?: "https://api.github.com/repos/" + repositoryFullName
    private val repositoryOwner: String = repositoryFullName.substringBefore('/').also {
        require(repositoryFullName.matches(Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}"))) {
            "GitHub repository must be an approved owner/name pair."
        }
    }
    private val repositoryName: String = repositoryFullName.substringAfter('/')
    init {
        require(GitHubCredentialStore.isPlausibleToken(token)) {
            "GitHub development credential is not configured."
        }
    }

    data class CandidatePullRequest(
        val branch: String,
        val commitSha: String,
        val url: String,
        val number: Int
    )

    data class PullRequestResult(val url: String, val number: Int, val created: Boolean)
    data class PullRequestMergeContext(
        val number: Int,
        val title: String,
        val state: String,
        val merged: Boolean,
        val baseBranch: String,
        val headSha: String,
        val mergeable: Boolean?
    )

    data class FileEdit(
        val operation: String,
        val path: String,
        val find: String = "",
        val replacement: String = "",
        val content: String = "",
        val newPath: String = ""
    )

    fun copyFileToCandidate(
        taskId: String,
        title: String,
        body: String,
        sourceRepository: String,
        sourceRef: String,
        sourcePath: String,
        destinationPath: String,
        baseBranch: String = "main",
        allowWorkflowChanges: Boolean = false
    ): CandidatePullRequest {
        require(sourceRepository.matches(Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}"))) {
            "github_source_repository_invalid"
        }
        validatePath(sourcePath)
        require(!isSensitiveRepositoryPath(sourcePath)) { "github_source_path_sensitive" }
        val sourceApiRoot = if (sourceRepository.equals(repositoryFullName, ignoreCase = true)) apiRoot else null
        val source = GitHubDevelopmentRepositoryClient(
            token, http, sourceApiRoot, sourceRepository
        )
        val bytes = source.getFileBytes(sourcePath, sourceRef)
            ?: throw IOException("GitHub source file was not found: " + sourcePath)
        require(bytes.isNotEmpty() && bytes.size <= MAX_FILE_BYTES) {
            "github_copy_source_exceeds_one_mib"
        }
        return publishCandidateBinaryFiles(
            taskId, title, body, mapOf(destinationPath to bytes), baseBranch, allowWorkflowChanges
        )
    }

    fun savePublicUrlToCandidate(
        taskId: String,
        title: String,
        body: String,
        url: String,
        destinationPath: String,
        baseBranch: String = "main",
        allowWorkflowChanges: Boolean = false
    ): CandidatePullRequest {
        validatePath(destinationPath)
        require(!isSensitiveRepositoryPath(destinationPath)) { "github_destination_path_sensitive" }
        val bytes = downloadPublicHttpsFile(url)
        return publishCandidateBinaryFiles(
            taskId, title, body, mapOf(destinationPath to bytes), baseBranch, allowWorkflowChanges
        )
    }

    private fun getFileBytes(path: String, ref: String): ByteArray? {
        validatePath(path)
        val response = request(apiRoot + "/contents/" + encodePath(path) + "?ref=" + encode(ref), "GET", null)
        response.use {
            if (it.code == 404) return null
            if (!it.isSuccessful) throw IOException(apiError(it.code, "read copy source"))
            val json = JSONObject(it.body?.string().orEmpty())
            require(json.optString("encoding") == "base64") { "github_source_encoding_unsupported" }
            val bytes = runCatching {
                Base64.getDecoder().decode(json.optString("content").replace("\\n", "").replace("\\r", ""))
            }.getOrElse { throw IOException("GitHub source file could not be decoded.") }
            require(bytes.size <= MAX_FILE_BYTES) { "github_copy_source_exceeds_one_mib" }
            return bytes
        }
    }

    private fun downloadPublicHttpsFile(value: String): ByteArray {
        val initial = runCatching { java.net.URI(value) }.getOrElse {
            throw IllegalArgumentException("github_download_url_invalid")
        }
        require(initial.scheme.equals("https", ignoreCase = true) &&
            !initial.host.isNullOrBlank() && initial.userInfo == null &&
            initial.rawQuery == null && initial.rawFragment == null && initial.port in setOf(-1, 443)) {
            "github_download_url_must_be_public_https_without_credentials_or_query"
        }
        var current = initial
        repeat(4) { attempt ->
            val requestHost = current.host
            val pinnedAddresses = requirePublicHost(requestHost)
            val client = http.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .dns(object : okhttp3.Dns {
                    override fun lookup(hostname: String): List<java.net.InetAddress> {
                        if (hostname.equals(requestHost, ignoreCase = true)) return pinnedAddresses
                        throw java.net.UnknownHostException("Unvalidated redirect host")
                    }
                })
                .build()
            val request = Request.Builder().url(current.toString()).get()
                .header("User-Agent", "Friday-Android-Development").build()
            val response = client.newCall(request).execute()
            response.use {
                if (it.code in 300..399) {
                    require(attempt < 3) { "github_download_redirect_limit" }
                    val location = it.header("Location") ?: throw IOException("github_download_redirect_missing_location")
                    current = current.resolve(location)
                        ?: throw IOException("github_download_redirect_invalid")
                    require(current.scheme.equals("https", ignoreCase = true) &&
                        current.userInfo == null && current.rawQuery == null &&
                        current.rawFragment == null && current.port in setOf(-1, 443)) {
                        "github_download_redirect_not_public_https"
                    }
                    return@repeat
                }
                if (!it.isSuccessful) throw IOException("github_download_http_" + it.code)
                val body = it.body ?: throw IOException("github_download_body_missing")
                require(body.contentLength() in -1L..MAX_FILE_BYTES.toLong()) {
                    "github_download_exceeds_one_mib"
                }
                val output = java.io.ByteArrayOutputStream()
                body.byteStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_FILE_BYTES) { "github_download_exceeds_one_mib" }
                        output.write(buffer, 0, count)
                    }
                }
                val bytes = output.toByteArray()
                require(bytes.isNotEmpty()) { "github_download_empty" }
                return bytes
            }
        }
        throw IOException("github_download_redirect_limit")
    }

    private fun requirePublicHost(host: String): List<java.net.InetAddress> {
        require(host.isNotBlank() && !host.equals("localhost", true) &&
            !host.endsWith(".localhost", true) && !host.endsWith(".local", true)) {
            "github_download_private_host_blocked"
        }
        val addresses = runCatching { java.net.InetAddress.getAllByName(host).toList() }
            .getOrElse { throw IOException("github_download_dns_failed") }
        require(addresses.isNotEmpty() && addresses.all { address ->
            val raw = address.address
            !address.isAnyLocalAddress && !address.isLoopbackAddress &&
                !address.isLinkLocalAddress && !address.isSiteLocalAddress &&
                !address.isMulticastAddress &&
                !(raw.size == 16 && (raw[0].toInt() and 0xfe) == 0xfc) &&
                !(raw.size == 4 && (raw[0].toInt() and 0xff) == 100 &&
                    (raw[1].toInt() and 0xff) in 64..127)
        }) { "github_download_private_host_blocked" }
        return addresses
    }

    fun createBranch(branchName: String, baseRef: String = "main"): String {
        validateAgentBranchName(branchName)
        require(baseRef.matches(Regex("[A-Za-z0-9._/-]{1,120}")) &&
            baseRef.split("/").none { it.isBlank() || it == "." || it == ".." }) {
            "github_base_ref_invalid"
        }
        val sha = getRef(baseRef)
        createRef(branchName, sha)
        return sha
    }

    fun createIssue(title: String, body: String): Pair<String, Int> {
        require(title.isNotBlank() && title.length <= 180 && body.isNotBlank() && body.length <= 20_000)
        require(!SECRET_PATTERN.containsMatchIn(title + "\\n" + body)) { "github_issue_content_looks_sensitive" }
        val issue = postJson(apiRoot + "/issues", JSONObject().put("title", title).put("body", body), "create issue")
        val url = issue.optString("html_url")
        val number = issue.optInt("number", -1)
        require(url.startsWith("https://github.com/") && number > 0) { "github_issue_metadata_invalid" }
        return url to number
    }

    fun commentIssue(number: Int, body: String): String {
        require(number > 0 && body.isNotBlank() && body.length <= 8_000)
        require(!SECRET_PATTERN.containsMatchIn(body)) { "github_comment_content_looks_sensitive" }
        val comment = postJson(apiRoot + "/issues/" + number + "/comments",
            JSONObject().put("body", body), "comment on issue")
        return comment.optString("html_url").takeIf { it.startsWith("https://github.com/") }
            ?: throw IOException("GitHub returned incomplete issue-comment metadata.")
    }

    fun createPullRequestFromBranches(
        title: String, body: String, head: String, base: String = "main"
    ): PullRequestResult {
        validateAgentBranchName(head)
        require(base.matches(Regex("[A-Za-z0-9._/-]{1,120}")) &&
            base.split("/").none { it.isBlank() || it == "." || it == ".." } && head != base) {
            "github_pull_request_branch_invalid"
        }
        require(title.isNotBlank() && title.length <= 180 && body.isNotBlank() && body.length <= 20_000)
        require(!SECRET_PATTERN.containsMatchIn(title + "\\n" + body)) { "github_pull_request_content_looks_sensitive" }
        val existing = findExistingPullRequest(head, base)
        if (existing != null) return PullRequestResult(existing.first, existing.second, false)
        val created = createPullRequest(title, body, head, base)
        return PullRequestResult(created.first, created.second, true)
    }

    fun getPullRequestMergeContext(number: Int): PullRequestMergeContext {
        require(number > 0)
        val json = getJson(apiRoot + "/pulls/" + number)
        val headSha = json.optJSONObject("head")?.optString("sha").orEmpty()
        val baseBranch = json.optJSONObject("base")?.optString("ref").orEmpty()
        require(headSha.matches(Regex("^[0-9a-f]{40}$")) && baseBranch.isNotBlank()) {
            "github_pull_request_merge_context_invalid"
        }
        return PullRequestMergeContext(
            number = number,
            title = json.optString("title"),
            state = json.optString("state"),
            merged = json.optBoolean("merged"),
            baseBranch = baseBranch,
            headSha = headSha,
            mergeable = if (json.isNull("mergeable")) null else json.optBoolean("mergeable")
        )
    }

    fun mergePullRequest(number: Int, expectedHeadSha: String): Boolean {
        require(number > 0 && expectedHeadSha.matches(Regex("^[0-9a-f]{40}$")))
        val response = request(
            apiRoot + "/pulls/" + number + "/merge",
            "PUT",
            JSONObject().put("sha", expectedHeadSha).put("merge_method", "squash").toString()
        )
        response.use { result ->
            if (!result.isSuccessful) throw IOException(apiError(result.code, "merge approved pull request"))
            val json = JSONObject(result.body?.string().orEmpty())
            require(json.optBoolean("merged")) { "github_pull_request_merge_not_confirmed" }
            return true
        }
    }

    fun closePullRequest(number: Int) {
        require(number > 0)
        val response = request(
            apiRoot + "/pulls/" + number,
            "PATCH",
            JSONObject().put("state", "closed").toString()
        )
        response.use { result ->
            if (result.isSuccessful) return
            throw IOException(apiError(result.code, "close Claude-created pull request"))
        }
    }

    fun deleteAgentBranch(branchName: String) {
        validateAgentBranchName(branchName)
        val response = request(
            apiRoot + "/git/refs/heads/" + encodePath(branchName),
            "DELETE",
            null
        )
        response.use { result ->
            if (result.code == 204 || result.code == 404) return
            throw IOException(apiError(result.code, "delete Claude-created branch"))
        }
    }

    fun commentPullRequest(number: Int, body: String): String = commentIssue(number, body)

    fun rerunFailedWorkflowRun(runId: Long): Boolean {
        require(runId > 0L)
        val response = request(apiRoot + "/actions/runs/" + runId + "/rerun-failed-jobs", "POST", "{}")
        response.use { result ->
            if (result.code == 201 || result.code == 202 || result.code == 204) return true
            throw IOException(apiError(result.code, "re-run failed workflow jobs"))
        }
    }

    fun dispatchBuildWorkflow(ref: String): Boolean {
        validateAgentBranchName(ref)
        val response = request(
            apiRoot + "/actions/workflows/build.yml/dispatches",
            "POST",
            JSONObject().put("ref", ref).toString()
        )
        response.use { result ->
            if (result.code == 204) return true
            throw IOException(apiError(result.code, "dispatch candidate build workflow"))
        }
    }

    private fun validateAgentBranchName(value: String) {
        require(value.length in 3..120 &&
            (value.startsWith("claude/") || value.startsWith("friday/candidate/")) &&
            value.split("/").none { it.isBlank() || it == "." || it == ".." } &&
            !value.contains("@{") && !value.endsWith(".lock")) {
            "github_agent_branch_name_invalid"
        }
    }

    fun verifyDevelopmentAccess(baseBranch: String = "main"): String {
        val head = getRef(baseBranch)
        val plan = getFile(".ralph/FRIDAY_DELIVERY_PLAN.md", baseBranch)
        require(plan.isNotBlank()) { "Canonical plan read returned empty content." }
        return "Repository and canonical-plan read access verified at " + baseBranch + " (" + head.take(12) + "). " +
            "This check performed no write action and does not prove Builder permissions. Builder requires Contents, Pull requests, Issues and Actions read/write plus Commit statuses read; Metadata read is automatic. Candidate CI is inspected through Actions workflow runs, not the unsupported Checks API. Workflow dispatch is validated only when an authorized workflow is dispatched."
    }

    data class AgentTaskIssue(
        val number: Int,
        val title: String,
        val url: String,
        val state: String
    )

    data class AgentTaskComment(
        val id: Long,
        val authorLogin: String,
        val body: String,
        val createdAt: String,
        val url: String?
    )

    /**
     * Recover a branch that was created before an Android process died. The
     * exact existing commit is reused; no candidate code is regenerated.
     */
    fun recoverExistingCandidate(
        taskId: String,
        title: String,
        recoveryBody: String,
        baseBranch: String = "main"
    ): CandidatePullRequest? {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "Task id is malformed." }
        val branch = "friday/candidate/" + taskId.lowercase()
            .replace(Regex("[^a-z0-9._/-]"), "-")
        val commit = runCatching { getRef(branch) }.getOrNull() ?: return null
        val pr = findExistingPullRequest(branch, baseBranch)
            ?: createPullRequest(title, recoveryBody, branch, baseBranch)
        return CandidatePullRequest(branch, commit, pr.first, pr.second)
    }

    /**
     * Dispatch Friday's fixed owner-reviewed patch workflow. The workflow itself
     * validates the unified patch, confines paths and opens a PR; this method
     * never writes repository contents directly and never executes patch text.
     */
    fun dispatchOwnerReviewedPatch(
        taskId: String,
        title: String,
        body: String,
        baseRef: String,
        targetBranch: String,
        patchBase64: String
    ): JSONObject {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) { "Task id is malformed." }
        require(title.isNotBlank() && title.length <= 160) { "Pull request title is invalid." }
        require(body.isNotBlank() && body.length <= 8_000) { "Pull request body is invalid." }
        require(baseRef.matches(Regex("[A-Za-z0-9._/-]{1,120}")) &&
            baseRef.split("/").none { it.isBlank() || it == "." || it == ".." }
        ) { "Patch base must be an existing branch." }
        require(targetBranch.matches(Regex("claude-patch/[a-z0-9][a-z0-9-]{2,50}"))) {
            "Patch target branch name is invalid."
        }
        val patch = runCatching { Base64.getDecoder().decode(patchBase64) }.getOrNull()
            ?: throw IllegalArgumentException("Patch must be valid base64.")
        require(patch.isNotEmpty() && patch.size <= 32 * 1024 &&
            Base64.getEncoder().encodeToString(patch) == patchBase64
        ) { "Decoded patch must be between 1 byte and 32 KiB." }
        val inputs = JSONObject()
            .put("task_id", taskId)
            .put("pull_request_title", title)
            .put("pull_request_body", body)
            .put("base_ref", baseRef)
            .put("target_branch", targetBranch)
            .put("patch_base64", patchBase64)
        val payload = JSONObject().put("ref", "main").put("inputs", inputs)
        val response = request(
            apiRoot + "/actions/workflows/apply-owner-patch.yml/dispatches",
            "POST",
            payload.toString()
        )
        response.use {
            if (it.code != 204) throw IOException(apiError(it.code, "dispatch owner-reviewed patch workflow"))
        }
        return JSONObject()
            .put("status", "dispatch_accepted")
            .put("workflow", "apply-owner-patch.yml")
            .put("base_ref", baseRef)
            .put("target_branch", targetBranch)
            .put("decoded_patch_bytes", patch.size)
            .put("patch_content_returned", false)
            .put("execution_performed", false)
    }

    /** Publish a bounded candidate. Never writes directly to main and never merges. */
    fun publishCandidate(
        taskId: String,
        title: String,
        body: String,
        changes: Map<String, String>,
        baseBranch: String = "main",
        allowWorkflowChanges: Boolean = false,
        deletions: Set<String> = emptySet()
    ): CandidatePullRequest {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "Task id is malformed." }
        require(title.isNotBlank() && title.length <= 180) { "Candidate title is invalid." }
        require(body.isNotBlank() && body.length <= 20_000) { "Candidate evidence body is invalid." }
        require(!SECRET_PATTERN.containsMatchIn(title + "\n" + body)) {
            "Candidate metadata was blocked because it resembles a credential."
        }
        validateChanges(changes, allowWorkflowChanges, deletions)
        val candidateBranch = "friday/candidate/" + taskId.lowercase()
            .replace(Regex("[^a-z0-9._/-]"), "-")

        // Continue from the current candidate branch head when it already exists.
        // This is a fast-forward commit; it never silently drops a new change set.
        val existingCommit = runCatching { getRef(candidateBranch) }.getOrNull()
        val baseCommit = existingCommit ?: getRef(baseBranch)
        val baseTree = getCommitTree(baseCommit)
        val entries = JSONArray()
        changes.toSortedMap().forEach { (path, source) ->
            entries.put(
                JSONObject()
                    .put("path", path)
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", createBlob(source))
            )
        }
        deletions.sorted().forEach { path ->
            entries.put(JSONObject().put("path", path).put("mode", "100644")
                .put("type", "blob").put("sha", JSONObject.NULL))
        }
        val tree = createTree(baseTree, entries)
        val commit = createCommit("Friday candidate: " + title, tree, baseCommit)
        if (existingCommit == null) {
            createRef(candidateBranch, commit)
        } else {
            updateRef(candidateBranch, commit, existingCommit)
        }
        val pr = findExistingPullRequest(candidateBranch, baseBranch)
            ?: createPullRequest(title, body, candidateBranch, baseBranch)
        return CandidatePullRequest(candidateBranch, commit, pr.first, pr.second)
    }

    /** Commit owner-shared binary assets without routing their bytes through Claude. */
    fun publishCandidateBinaryFiles(
        taskId: String,
        title: String,
        body: String,
        files: Map<String, ByteArray>,
        baseBranch: String = "main",
        allowWorkflowChanges: Boolean = false
    ): CandidatePullRequest {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "Task id is malformed." }
        require(title.isNotBlank() && title.length <= 180 && body.isNotBlank() && body.length <= 20_000)
        require(!SECRET_PATTERN.containsMatchIn(title + "\\n" + body)) {
            "Candidate metadata was blocked because it resembles a credential."
        }
        require(baseBranch.matches(Regex("[A-Za-z0-9._/-]{1,120}")) &&
            baseBranch.split("/").none { it.isBlank() || it == "." || it == ".." }) {
            "Candidate base branch is invalid."
        }
        require(files.isNotEmpty() && files.size <= MAX_FILES) { "Candidate binary file count is invalid." }
        var total = 0
        files.forEach { (path, bytes) ->
            validatePath(path)
            require(allowWorkflowChanges || !path.startsWith(".github/workflows/")) {
                "Workflow changes require the owner's explicit workflow-write grant."
            }
            require(!isSensitiveRepositoryPath(path)) { "This publisher cannot change signing or secret files." }
            require(bytes.isNotEmpty() && bytes.size <= MAX_FILE_BYTES) { "Candidate binary file exceeds the 1 MiB limit: " + path }
            total += bytes.size
            require(total <= MAX_TOTAL_BYTES) { "Candidate exceeds the 5 MiB aggregate limit." }
        }
        val candidateBranch = "friday/candidate/" + taskId.lowercase()
            .replace(Regex("[^a-z0-9._/-]"), "-")
        val existingCommit = runCatching { getRef(candidateBranch) }.getOrNull()
        val baseCommit = existingCommit ?: getRef(baseBranch)
        val entries = JSONArray()
        files.toSortedMap().forEach { (path, bytes) ->
            entries.put(JSONObject().put("path", path).put("mode", "100644")
                .put("type", "blob").put("sha", createBlob(bytes)))
        }
        val tree = createTree(getCommitTree(baseCommit), entries)
        val commit = createCommit("Friday candidate: " + title, tree, baseCommit)
        if (existingCommit == null) createRef(candidateBranch, commit)
        else updateRef(candidateBranch, commit, existingCommit)
        val pr = findExistingPullRequest(candidateBranch, baseBranch)
            ?: createPullRequest(title, body, candidateBranch, baseBranch)
        return CandidatePullRequest(candidateBranch, commit, pr.first, pr.second)
    }

    /**
     * Apply small, reference-based edits against the current branch contents.
     * Claude sends only edit instructions and snippets; Friday fetches and
     * transforms the source file locally, then commits the resulting blobs.
     */
    fun publishCandidateEdits(
        taskId: String,
        title: String,
        body: String,
        edits: List<FileEdit>,
        baseBranch: String = "main",
        allowWorkflowChanges: Boolean = false
    ): CandidatePullRequest {
        require(edits.isNotEmpty() && edits.size <= MAX_FILES) { "Candidate edit count is invalid." }
        val candidateBranch = "friday/candidate/" + taskId.lowercase()
            .replace(Regex("[^a-z0-9._/-]"), "-")
        val sourceRef = if (runCatching { getRef(candidateBranch) }.isSuccess) candidateBranch else baseBranch
        val changes = linkedMapOf<String, String>()
        val deletions = linkedSetOf<String>()
        edits.forEach { edit ->
            validatePath(edit.path)
            val current = when {
                edit.path in changes -> changes[edit.path]
                edit.path in deletions -> null
                else -> getFileIfExists(edit.path, sourceRef)
            }
            when (edit.operation) {
                "replace" -> {
                    require(current != null) { "github_edit_source_missing:" + edit.path }
                    require(edit.find.isNotEmpty()) { "github_edit_find_required" }
                    val matches = current.windowed(edit.find.length).count { it == edit.find }
                    require(matches == 1) { "github_edit_expected_one_match:" + edit.path }
                    changes[edit.path] = current.replaceFirst(edit.find, edit.replacement)
                    deletions.remove(edit.path)
                }
                "append" -> {
                    require(current != null) { "github_edit_source_missing:" + edit.path }
                    changes[edit.path] = current + edit.content
                    deletions.remove(edit.path)
                }
                "create" -> {
                    require(current == null) { "github_edit_target_already_exists:" + edit.path }
                    require(edit.content.isNotEmpty()) { "github_edit_content_required" }
                    changes[edit.path] = edit.content
                    deletions.remove(edit.path)
                }
                "rename" -> {
                    require(current != null && edit.newPath.isNotBlank()) { "github_edit_rename_source_missing" }
                    validatePath(edit.newPath)
                    val destination = if (edit.newPath in changes) changes[edit.newPath]
                        else if (edit.newPath in deletions) null else getFileIfExists(edit.newPath, sourceRef)
                    require(destination == null) { "github_edit_rename_destination_exists:" + edit.newPath }
                    changes[edit.newPath] = current
                    deletions += edit.path
                    changes.remove(edit.path)
                }
                "delete" -> {
                    require(current != null) { "github_edit_delete_source_missing" }
                    deletions += edit.path
                    changes.remove(edit.path)
                }
                else -> throw IllegalArgumentException("github_edit_operation_unsupported")
            }
        }
        return publishCandidate(
            taskId, title, body, changes, baseBranch, allowWorkflowChanges, deletions
        )
    }

    /**
     * Find the durable GitHub issue for one Friday task. The task marker is
     * stable across retries, so a process crash after remote creation does not
     * create a second logical task on the next attempt.
     */
    fun findAgentTaskIssue(taskId: String): AgentTaskIssue? {
        validateTaskId(taskId)
        val marker = taskIssueMarker(taskId)
        for (page in 1..MAX_TASK_SEARCH_PAGES) {
            val issues = getArray(
                "$apiRoot/issues?state=all&per_page=100&page=$page",
                "read Friday task issues"
            )
            if (issues.length() == 0) break
            for (index in 0 until issues.length()) {
                val issue = issues.optJSONObject(index) ?: continue
                if (issue.has("pull_request")) continue
                if (!issue.optString("body").contains(marker)) continue
                if (!issue.optString("title").startsWith("[Friday Task $taskId] ")) continue
                val author = issue.optJSONObject("user")?.optString("login").orEmpty()
                if (!author.equals(repositoryOwner, ignoreCase = true)) continue
                val number = issue.optInt("number", -1)
                val url = issue.optString("html_url")
                if (number > 0 && url.startsWith("https://github.com/")) {
                    return AgentTaskIssue(
                        number = number,
                        title = issue.optString("title"),
                        url = url,
                        state = issue.optString("state")
                    )
                }
            }
        }
        return null
    }

    /**
     * Create one durable task thread, or recover the existing issue for the
     * same task ID. The caller supplies only an already-reviewed bounded task
     * envelope; this method never reads chat history or device data itself.
     */
    fun createOrFindAgentTaskIssue(
        taskId: String,
        title: String,
        body: String
    ): AgentTaskIssue {
        validateTaskId(taskId)
        require(title.isNotBlank() && title.length <= 160) { "Friday task title is invalid." }
        require(body.isNotBlank() && body.length <= MAX_AGENT_TASK_BODY_CHARS) {
            "Friday task envelope is empty or exceeds its size limit."
        }
        require(!SECRET_PATTERN.containsMatchIn(title + "\n" + body)) {
            "Friday task envelope was blocked because it resembles a credential."
        }
        findAgentTaskIssue(taskId)?.let { return it }
        val issueBody = taskIssueMarker(taskId) + "\n\n" + body
        val created = postJson(
            apiRoot + "/issues",
            JSONObject()
                .put("title", "[Friday Task " + taskId + "] " + title)
                .put("body", issueBody),
            "create Friday task issue"
        )
        val number = created.optInt("number", -1)
        val url = created.optString("html_url")
        val author = created.optJSONObject("user")?.optString("login").orEmpty()
        if (number <= 0 || !url.startsWith("https://github.com/") ||
            !author.equals(repositoryOwner, ignoreCase = true)
        ) {
            throw IOException("GitHub accepted a Friday task but returned incomplete issue metadata.")
        }
        return AgentTaskIssue(
            number = number,
            title = created.optString("title"),
            url = url,
            state = created.optString("state", "open")
        )
    }

    /** Read the bounded append-only message stream for a known task issue. */
    fun readAgentTaskComments(issueNumber: Int): List<AgentTaskComment> {
        require(issueNumber > 0) { "Friday task issue number is invalid." }
        val comments = getArray(
            "$apiRoot/issues/$issueNumber/comments?per_page=100",
            "read Friday task comments"
        )
        return (0 until comments.length()).mapNotNull { index ->
            val comment = comments.optJSONObject(index) ?: return@mapNotNull null
            val id = comment.optLong("id", -1L)
            val author = comment.optJSONObject("user")?.optString("login").orEmpty()
            val body = comment.optString("body")
            if (id <= 0L || author.isBlank() || body.length > MAX_AGENT_TASK_COMMENT_CHARS) {
                return@mapNotNull null
            }
            AgentTaskComment(
                id = id,
                authorLogin = author,
                body = body,
                createdAt = comment.optString("created_at"),
                url = comment.optString("html_url").takeIf { it.startsWith("https://github.com/") }
            )
        }
    }

    /**
     * Append a typed task message. Sequence and task identity are visible in a
     * stable marker so Friday can deduplicate after a process restart.
     */
    fun postAgentTaskComment(
        issueNumber: Int,
        taskId: String,
        sequence: Long,
        messageBody: String
    ): AgentTaskComment {
        require(issueNumber > 0) { "Friday task issue number is invalid." }
        validateTaskId(taskId)
        require(sequence >= 0L) { "Friday task message sequence is invalid." }
        require(messageBody.isNotBlank() && messageBody.length <= MAX_AGENT_TASK_COMMENT_CHARS - 180) {
            "Friday task message is empty or too large."
        }
        require(!SECRET_PATTERN.containsMatchIn(messageBody)) {
            "Friday task message was blocked because it resembles a credential."
        }
        val marker = "<!-- friday-agent-message:v1:$taskId:$sequence -->"
        val created = postJson(
            "$apiRoot/issues/$issueNumber/comments",
            JSONObject().put("body", marker + "\n\n" + messageBody),
            "post Friday task message"
        )
        val id = created.optLong("id", -1L)
        val author = created.optJSONObject("user")?.optString("login").orEmpty()
        if (id <= 0L || author.isBlank()) {
            throw IOException("GitHub accepted a Friday task message but returned incomplete comment metadata.")
        }
        return AgentTaskComment(
            id = id,
            authorLogin = author,
            body = created.optString("body"),
            createdAt = created.optString("created_at"),
            url = created.optString("html_url").takeIf { it.startsWith("https://github.com/") }
        )
    }

    private fun validateTaskId(taskId: String) {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) {
            "Friday task ID must contain 8–80 safe characters."
        }
    }

    private fun taskIssueMarker(taskId: String) = "<!-- friday-task:v1:$taskId -->"

    /** External public Seats may see source only after this live visibility check. */
    fun isRepositoryPublic(): Boolean = !getJson(apiRoot).optBoolean("private", true)

    /** Fail closed before any candidate content is sent to a public advisory Seat. */
    fun validateExternalShareableCandidate(changes: Map<String, String>) {
        require(isRepositoryPublic()) { "Repository is private; candidate source cannot be shared externally." }
        validateChanges(changes)
    }

    /** Read a bounded commit diff for independent review; never executes candidate code. */
    fun readCommitDiff(commitSha: String): String {
        require(commitSha.matches(Regex("[0-9a-f]{40}"))) { "Candidate commit SHA is invalid." }
        val response = http.newCall(
            requestBuilder(apiRoot + "/commits/" + commitSha)
                .header("Accept", "application/vnd.github.v3.diff")
                .build()
        ).execute()
        response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, "read candidate diff"))
            val diff = it.body?.string().orEmpty()
            require(diff.isNotBlank() && diff.length <= MAX_REVIEW_DIFF_CHARS) {
                "Candidate diff is empty or exceeds the independent-review budget."
            }
            return diff
        }
    }

    data class ReaInvestigationRun(
        val id: Long,
        val title: String,
        val status: String,
        val conclusion: String?,
        val url: String,
        val headSha: String
    )

    /**
     * Start the pinned REA investigation workflow. This is deliberately limited
     * to the repository-owned workflow file; the caller cannot dispatch arbitrary
     * workflow IDs or supply shell commands/targets.
     */
    fun dispatchReaInvestigation(investigationId: String, ref: String = "main"): Long? {
        require(investigationId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) {
            "REA investigation id is malformed."
        }
        require(ref == "main") { "REA investigations may only run from the protected main ref." }
        val payload = JSONObject()
            .put("ref", ref)
            .put("inputs", JSONObject().put("investigation_id", investigationId))
        val response = request(
            apiRoot + "/actions/workflows/rea-investigation.yml/dispatches",
            "POST",
            payload.toString()
        )
        response.use {
            // GitHub's current REST contract returns 200 + workflow_run_id;
            // older API-version behavior returned 204. Accept both so a
            // successful dispatch is never misreported as a failed request.
            if (it.code == 204) return null
            if (it.code == 200) {
                val body = runCatching { JSONObject(it.body?.string().orEmpty()) }
                    .getOrElse { throw IOException("GitHub accepted the REA dispatch but returned invalid run metadata.") }
                val runId = body.optLong("workflow_run_id", -1L)
                if (runId > 0L) return runId
                throw IOException("GitHub accepted the REA dispatch but omitted its workflow run id.")
            }
            throw IOException(apiError(it.code, "dispatch the REA investigation workflow"))
        }
    }

    /** Find the exact workflow run associated with a Friday-generated investigation id. */
    fun findReaInvestigationRun(investigationId: String): ReaInvestigationRun? {
        require(investigationId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) {
            "REA investigation id is malformed."
        }
        val json = getJson(
            apiRoot + "/actions/workflows/rea-investigation.yml/runs?branch=main&event=workflow_dispatch&per_page=50"
        )
        val runs = json.optJSONArray("workflow_runs") ?: JSONArray()
        val expectedTitle = "Friday REA investigation " + investigationId
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            val title = run.optString("display_title").ifBlank { run.optString("name") }
            if (title != expectedTitle && !title.endsWith(investigationId)) continue
            val id = run.optLong("id", -1L)
            val url = run.optString("html_url")
            if (id <= 0L || !url.startsWith("https://github.com/")) continue
            return ReaInvestigationRun(
                id = id,
                title = title,
                status = run.optString("status", "unknown"),
                conclusion = run.optString("conclusion").takeIf { value -> value.isNotBlank() && value != "null" },
                url = url,
                headSha = run.optString("head_sha")
            )
        }
        return null
    }

    /**
     * Download only the investigation summary from the run's evidence ZIP.
     * ZIP paths are never extracted to disk; size limits and exact entry matching
     * prevent path traversal and unbounded decompression.
     */
    fun downloadReaInvestigationSummary(runId: Long): String {
        require(runId > 0L) { "REA workflow run id is invalid." }
        val json = getJson(apiRoot + "/actions/runs/" + runId + "/artifacts?per_page=100")
        val artifacts = json.optJSONArray("artifacts") ?: JSONArray()
        val expectedName = "friday-rea-android-evidence-" + runId
        var artifactId = -1L
        for (index in 0 until artifacts.length()) {
            val artifact = artifacts.optJSONObject(index) ?: continue
            if (artifact.optString("name") == expectedName && !artifact.optBoolean("expired", true)) {
                artifactId = artifact.optLong("id", -1L)
                break
            }
        }
        require(artifactId > 0L) { "The completed REA run has no available evidence artifact." }
        val response = request(apiRoot + "/actions/artifacts/" + artifactId + "/zip", "GET", null)
        val archive = response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, "download REA evidence"))
            val body = it.body ?: throw IOException("GitHub returned an empty REA evidence archive.")
            val contentLength = body.contentLength()
            require(contentLength < 0L || contentLength <= MAX_REA_ARCHIVE_BYTES.toLong()) {
                "REA evidence archive exceeds the download limit."
            }
            body.byteStream().use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_REA_ARCHIVE_BYTES) {
                        "REA evidence archive exceeds the download limit."
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            var totalUncompressed = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                if (entry.name == "investigation-summary.json") {
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(4_096)
                    var summaryBytes = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        summaryBytes += count
                        totalUncompressed += count
                        require(summaryBytes <= MAX_REA_SUMMARY_BYTES) {
                            "REA investigation summary exceeds the size limit."
                        }
                        require(totalUncompressed <= MAX_REA_UNCOMPRESSED_BYTES) {
                            "REA evidence archive exceeds the uncompressed size limit."
                        }
                        output.write(buffer, 0, count)
                    }
                    val summary = output.toString(StandardCharsets.UTF_8.name())
                    val parsed = runCatching { JSONObject(summary) }
                        .getOrElse { throw IOException("REA evidence summary is not valid JSON.") }
                    require(parsed.optInt("schema_version", -1) == 1) {
                        "REA evidence summary schema is unsupported."
                    }
                    return summary
                }

                // Drain non-summary entries with a total decompression cap. A
                // ZipInputStream otherwise drains skipped entries on nextEntry.
                val skipBuffer = ByteArray(8_192)
                while (true) {
                    val count = zip.read(skipBuffer)
                    if (count < 0) break
                    totalUncompressed += count
                    require(totalUncompressed <= MAX_REA_UNCOMPRESSED_BYTES) {
                        "REA evidence archive exceeds the uncompressed size limit."
                    }
                }
                zip.closeEntry()
            }
        }
        throw IOException("REA evidence archive did not contain investigation-summary.json.")
    }

    /** Dispatch the reviewed Neomas public-site investigation through Friday's pinned REA workflow. */
    fun dispatchNeomasInvestigation(
        investigationId: String,
        targetUrl: String = "https://neomas.app/",
        ref: String = "main"
    ): Long? {
        require(investigationId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) {
            "REA investigation id is malformed."
        }
        require(ref == "main") { "REA investigations may only run from the protected main ref." }
        validateNeomasTargetUrl(targetUrl)
        val payload = JSONObject()
            .put("ref", ref)
            .put("inputs", JSONObject()
                .put("investigation_id", investigationId)
                .put("target_url", targetUrl))
        val response = request(
            apiRoot + "/actions/workflows/rea-neomas-investigation.yml/dispatches",
            "POST",
            payload.toString()
        )
        response.use {
            if (it.code == 204) return null
            if (it.code == 200) {
                val body = runCatching { JSONObject(it.body?.string().orEmpty()) }
                    .getOrElse { throw IOException("GitHub accepted the Neomas REA dispatch but returned invalid run metadata.") }
                val runId = body.optLong("workflow_run_id", -1L)
                if (runId > 0L) return runId
                throw IOException("GitHub accepted the Neomas REA dispatch but omitted its workflow run id.")
            }
            throw IOException(apiError(it.code, "dispatch the Neomas REA investigation"))
        }
    }

    /** Read one already-persisted REA run by its exact GitHub Actions run id. */
    fun getReaWorkflowRun(runId: Long, expectedWorkflowFile: String): ReaInvestigationRun? {
        require(runId > 0L) { "REA workflow run id is invalid." }
        require(expectedWorkflowFile in setOf(
            ".github/workflows/rea-investigation.yml",
            ".github/workflows/rea-neomas-investigation.yml"
        )) { "REA workflow path is not allowlisted." }
        val run = getJson(apiRoot + "/actions/runs/" + runId)
        val returnedId = run.optLong("id", -1L)
        val url = run.optString("html_url")
        val path = run.optString("path")
        val headSha = run.optString("head_sha")
        if (returnedId != runId ||
            !path.startsWith(expectedWorkflowFile) ||
            !url.startsWith("https://github.com/$repositoryOwner/$repositoryName/actions/runs/") ||
            !headSha.matches(Regex("[a-fA-F0-9]{40}"))
        ) return null
        return ReaInvestigationRun(
            id = returnedId,
            title = run.optString("display_title").ifBlank { run.optString("name") },
            status = run.optString("status", "unknown"),
            conclusion = run.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
            url = url,
            headSha = headSha
        )
    }

    /** Find only the workflow run whose generated run-name contains this investigation id. */
    fun findNeomasInvestigationRun(investigationId: String): ReaInvestigationRun? {
        require(investigationId.matches(Regex("[A-Za-z0-9._-]{8,80}"))) {
            "REA investigation id is malformed."
        }
        val json = getJson(
            apiRoot + "/actions/workflows/rea-neomas-investigation.yml/runs?branch=main&event=workflow_dispatch&per_page=50"
        )
        val runs = json.optJSONArray("workflow_runs") ?: JSONArray()
        val expectedTitle = "Friday REA Neomas investigation " + investigationId
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            val title = run.optString("display_title").ifBlank { run.optString("name") }
            if (title != expectedTitle && !title.endsWith(investigationId)) continue
            val id = run.optLong("id", -1L)
            val url = run.optString("html_url")
            if (id <= 0L || !url.startsWith("https://github.com/")) continue
            return ReaInvestigationRun(
                id = id,
                title = title,
                status = run.optString("status", "unknown"),
                conclusion = run.optString("conclusion").takeIf { value -> value.isNotBlank() && value != "null" },
                url = url,
                headSha = run.optString("head_sha")
            )
        }
        return null
    }

    /**
     * Download only the Friday-native assimilation packet from the Neomas run.
     * ZIP entries are streamed in memory, matched exactly, and bounded before
     * the packet's trust and provenance contract is accepted.
     */
    fun downloadNeomasAssimilationPacket(runId: Long): String {
        require(runId > 0L) { "Neomas REA workflow run id is invalid." }
        val json = getJson(apiRoot + "/actions/runs/" + runId + "/artifacts?per_page=100")
        val artifacts = json.optJSONArray("artifacts") ?: JSONArray()
        var artifactId = -1L
        for (index in 0 until artifacts.length()) {
            val artifact = artifacts.optJSONObject(index) ?: continue
            if (artifact.optString("name") == NEOMAS_REA_ARTIFACT_NAME &&
                !artifact.optBoolean("expired", true)
            ) {
                artifactId = artifact.optLong("id", -1L)
                break
            }
        }
        require(artifactId > 0L) { "The completed Neomas REA run has no available evidence artifact." }

        val response = request(apiRoot + "/actions/artifacts/" + artifactId + "/zip", "GET", null)
        val archive = response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, "download Neomas REA evidence"))
            val body = it.body ?: throw IOException("GitHub returned an empty Neomas REA evidence archive.")
            val contentLength = body.contentLength()
            require(contentLength < 0L || contentLength <= MAX_REA_ARCHIVE_BYTES.toLong()) {
                "Neomas REA evidence archive exceeds the download limit."
            }
            body.byteStream().use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_REA_ARCHIVE_BYTES) {
                        "Neomas REA evidence archive exceeds the download limit."
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }

        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            var totalUncompressed = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                if (entry.name == NEOMAS_REA_PACKET_ENTRY) {
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8_192)
                    var packetBytes = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        packetBytes += count
                        totalUncompressed += count
                        require(packetBytes <= MAX_REA_PACKET_BYTES) {
                            "Neomas assimilation packet exceeds the local ingestion limit."
                        }
                        require(totalUncompressed <= MAX_REA_UNCOMPRESSED_BYTES) {
                            "Neomas REA archive exceeds the uncompressed size limit."
                        }
                        output.write(buffer, 0, count)
                    }
                    val packet = output.toString(StandardCharsets.UTF_8.name())
                    ReaAssimilationPacketStore.validatePacket(packet)
                    return packet
                }

                val skipBuffer = ByteArray(8_192)
                while (true) {
                    val count = zip.read(skipBuffer)
                    if (count < 0) break
                    totalUncompressed += count
                    require(totalUncompressed <= MAX_REA_UNCOMPRESSED_BYTES) {
                        "Neomas REA archive exceeds the uncompressed size limit."
                    }
                }
                zip.closeEntry()
            }
        }
        throw IOException("Neomas REA evidence archive did not contain " + NEOMAS_REA_PACKET_ENTRY + ".")
    }

    private fun validateNeomasTargetUrl(value: String) {
        val uri = runCatching { URI(value) }
            .getOrElse { throw IllegalArgumentException("Neomas target URL is malformed.", it) }
        require(uri.scheme == "https" && uri.host in setOf("neomas.app", "www.neomas.app") &&
            uri.userInfo == null && uri.port == -1 && uri.query == null && uri.fragment == null
        ) { "Only the public Neomas HTTPS origin is currently enabled for this workflow." }
    }

    data class OpenCodeBuilderRun(
        val id: Long,
        val title: String,
        val status: String,
        val conclusion: String?,
        val url: String,
        val headSha: String
    )

    data class CandidateSandboxRun(
        val id: Long,
        val title: String,
        val status: String,
        val conclusion: String?,
        val url: String,
        val headSha: String
    )

    /**
     * Dispatch the isolated OpenCode coding worker for one already-authorized
     * public, low-risk Builder task. The agent job receives no repository write
     * credential; publication is performed by a separate workflow job.
     */
    fun dispatchOpenCodeBuilder(
        taskId: String,
        goal: String,
        instructions: String,
        acceptanceCriteria: String
    ): Long? {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "OpenCode task id is malformed." }
        require(goal.isNotBlank() && goal.length <= 1_000) { "OpenCode task goal is invalid." }
        require(instructions.isNotBlank() && instructions.length <= 4_000) { "OpenCode task instructions are invalid." }
        require(acceptanceCriteria.isNotBlank() && acceptanceCriteria.length <= 6_000) {
            "OpenCode acceptance criteria are empty or too large."
        }
        require(!SECRET_PATTERN.containsMatchIn(goal + "\n" + instructions + "\n" + acceptanceCriteria)) {
            "OpenCode task envelope resembles a credential; no remote worker was dispatched."
        }
        findOpenCodeBuilderRun(taskId)?.let { return it.id }

        // Use a narrowly-scoped Contents API commit as the durable queue signal.
        // The agent workflow is triggered only by a new builder-requests/*.json
        // file on main. This avoids requiring Actions:write on the handset.
        val taskPath = "builder-requests/" + taskId + ".json"
        val taskUrl = apiRoot + "/contents/" + encodePath(taskPath)
        val taskDocument = JSONObject()
            .put("goal", goal)
            .put("instructions", instructions)
            .put("acceptance_criteria", acceptanceCriteria)
            .toString(2) + "\n"
        if (existingOpenCodeTaskRequestMatches(taskUrl, taskDocument)) return null

        val payload = JSONObject()
            .put("message", "Friday OpenCode task " + taskId)
            .put(
                "content",
                Base64.getEncoder().encodeToString(taskDocument.toByteArray(StandardCharsets.UTF_8))
            )
            .put("branch", "main")
        val response = request(taskUrl, "PUT", payload.toString())
        response.use {
            when (it.code) {
                200, 201 -> return null
                // A concurrent/replayed create is safe only when the immutable
                // task envelope already at this ID is byte-for-byte identical.
                409, 422 -> if (existingOpenCodeTaskRequestMatches(taskUrl, taskDocument)) return null
                else -> Unit
            }
            throw IOException(apiError(it.code, "enqueue the isolated OpenCode Builder task"))
        }
    }

    private fun existingOpenCodeTaskRequestMatches(taskUrl: String, expectedContent: String): Boolean {
        val response = request(taskUrl, "GET", null)
        response.use {
            if (it.code == 404) return false
            if (!it.isSuccessful) {
                throw IOException(apiError(it.code, "inspect the existing OpenCode task request"))
            }
            val body = runCatching { JSONObject(it.body?.string().orEmpty()) }
                .getOrElse { throw IOException("GitHub returned an unreadable OpenCode task request.") }
            val encoded = body.optString("content").replace("\n", "")
            val existing = runCatching {
                String(Base64.getMimeDecoder().decode(encoded), StandardCharsets.UTF_8)
            }.getOrElse { throw IOException("GitHub returned invalid task request encoding.") }
            if (existing != expectedContent) {
                throw IOException("The OpenCode task identifier already exists with a different immutable request.")
            }
            return true
        }
    }

    /** Dispatch only Friday's fixed, secret-free Android candidate sandbox. */
    fun dispatchCandidateSandbox(
        taskId: String,
        candidateSha: String,
        ciFailed: Boolean = false,
        testProfile: String = "android-debug"
    ): Long? {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "Sandbox task id is malformed." }
        require(candidateSha.matches(Regex("[0-9a-f]{40}"))) { "Sandbox candidate SHA is invalid." }
        require(testProfile in setOf("android-debug", "android-instrumented")) {
            "Only the fixed Android debug or instrumented sandbox profiles are permitted."
        }
        val payload = JSONObject()
            .put("ref", "main")
            .put("inputs", JSONObject()
                .put("task_id", taskId)
                .put("candidate_sha", candidateSha)
                .put("ci_failed", ciFailed)
                .put("test_profile", testProfile))
        val response = request(
            apiRoot + "/actions/workflows/candidate-sandbox.yml/dispatches",
            "POST",
            payload.toString()
        )
        response.use {
            if (it.code == 204) return null
            if (it.code == 200) {
                val body = runCatching { JSONObject(it.body?.string().orEmpty()) }
                    .getOrElse { throw IOException("GitHub accepted the sandbox dispatch but returned invalid run metadata.") }
                val runId = body.optLong("workflow_run_id", -1L)
                if (runId > 0L) return runId
                throw IOException("GitHub accepted the sandbox dispatch but omitted its workflow run id.")
            }
            throw IOException(apiError(it.code, "dispatch the isolated candidate sandbox"))
        }
    }

    /**
     * Run the emulator profile only when the exact failed workflow evidence identifies
     * an instrumentation/emulator lane. JVM, lint, build and unknown failures remain
     * on the debug profile; this never turns arbitrary check text into a workflow input.
     */
    fun selectCandidateSandboxProfile(checkDetails: List<String>): String {
        val instrumentedFailure = checkDetails.any { detail ->
            val value = detail.lowercase()
            val failedEvidence = value.startsWith("failed-job:") || value.startsWith("failed-step:")
            val failedConclusion = value.endsWith(":failure") ||
                value.endsWith(":timed_out") || value.endsWith(":action_required")
            val instrumentedSurface = listOf(
                "instrument", "emulator", "virtual phone", "phone twin", "disposable android phone"
            ).any(value::contains)
            failedEvidence && failedConclusion && instrumentedSurface
        }
        return if (instrumentedFailure) "android-instrumented" else "android-debug"
    }

    /** Read the exact run returned by a workflow trigger before list indexing catches up. */
    fun findOpenCodeBuilderRunById(runId: Long, taskId: String): OpenCodeBuilderRun? {
        require(runId > 0L) { "OpenCode workflow run ID is invalid." }
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "OpenCode task id is malformed." }
        val run = getJson(apiRoot + "/actions/runs/" + runId)
        val title = run.optString("display_title").ifBlank { run.optString("name") }
        if (title != "Friday OpenCode task " + taskId) return null
        val url = run.optString("html_url")
        if (!url.startsWith("https://github.com/")) return null
        return OpenCodeBuilderRun(
            id = run.optLong("id", -1L).takeIf { it > 0L } ?: return null,
            title = title,
            status = run.optString("status", "unknown"),
            conclusion = run.optString("conclusion").takeIf { value ->
                value.isNotBlank() && value != "null"
            },
            url = url,
            headSha = run.optString("head_sha")
        )
    }

    /** Find the durable workflow run for a stable Friday OpenCode task ID. */
    fun findOpenCodeBuilderRun(taskId: String): OpenCodeBuilderRun? {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "OpenCode task id is malformed." }
        val json = getJson(
            apiRoot + "/actions/workflows/opencode-builder.yml/runs?branch=main&per_page=100"
        )
        val runs = json.optJSONArray("workflow_runs") ?: JSONArray()
        val expectedTitle = "Friday OpenCode task " + taskId
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            val title = run.optString("display_title").ifBlank { run.optString("name") }
            if (title != expectedTitle) continue
            val id = run.optLong("id", -1L)
            val url = run.optString("html_url")
            if (id <= 0L || !url.startsWith("https://github.com/")) continue
            return OpenCodeBuilderRun(
                id = id,
                title = title,
                status = run.optString("status", "unknown"),
                conclusion = run.optString("conclusion").takeIf { value ->
                    value.isNotBlank() && value != "null"
                },
                url = url,
                headSha = run.optString("head_sha")
            )
        }
        return null
    }

    /** Match only the run-name generated from Friday's task identifier. */
    fun findCandidateSandboxRun(taskId: String): CandidateSandboxRun? {
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "Sandbox task id is malformed." }
        val json = getJson(
            apiRoot + "/actions/workflows/candidate-sandbox.yml/runs?branch=main&event=workflow_dispatch&per_page=50"
        )
        val runs = json.optJSONArray("workflow_runs") ?: JSONArray()
        val expectedTitle = "Friday sandbox task " + taskId
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            val title = run.optString("display_title").ifBlank { run.optString("name") }
            if (title != expectedTitle) continue
            val id = run.optLong("id", -1L)
            val url = run.optString("html_url")
            if (id <= 0L || !url.startsWith("https://github.com/")) continue
            return CandidateSandboxRun(
                id = id,
                title = title,
                status = run.optString("status", "unknown"),
                conclusion = run.optString("conclusion").takeIf { value -> value.isNotBlank() && value != "null" },
                url = url,
                headSha = run.optString("head_sha")
            )
        }
        return null
    }

    /** Retrieve the machine-readable PR receipt from the exact OpenCode workflow run. */
    fun downloadOpenCodeBuilderSummary(runId: Long, taskId: String): String {
        require(runId > 0L) { "OpenCode workflow run id is invalid." }
        require(taskId.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "OpenCode task id is malformed." }
        val json = getJson(apiRoot + "/actions/runs/" + runId + "/artifacts?per_page=100")
        val artifacts = json.optJSONArray("artifacts") ?: JSONArray()
        val expectedName = "friday-opencode-builder-" + runId
        var artifactId = -1L
        for (index in 0 until artifacts.length()) {
            val artifact = artifacts.optJSONObject(index) ?: continue
            if (artifact.optString("name") == expectedName && !artifact.optBoolean("expired", true)) {
                artifactId = artifact.optLong("id", -1L)
                break
            }
        }
        require(artifactId > 0L) { "Completed OpenCode run has no available candidate receipt." }
        val response = request(apiRoot + "/actions/artifacts/" + artifactId + "/zip", "GET", null)
        val archive = response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, "download OpenCode candidate receipt"))
            val body = it.body ?: throw IOException("GitHub returned an empty OpenCode candidate receipt.")
            val contentLength = body.contentLength()
            require(contentLength < 0L || contentLength <= 2L * 1024L * 1024L) {
                "OpenCode candidate receipt archive exceeds the download limit."
            }
            body.byteStream().use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(4_096)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 2 * 1024 * 1024) { "OpenCode candidate receipt archive exceeds the download limit." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name == "summary.json") {
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(2_048)
                    var total = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 64 * 1024) { "OpenCode candidate receipt exceeds the size limit." }
                        output.write(buffer, 0, count)
                    }
                    val summary = output.toString(StandardCharsets.UTF_8.name())
                    val parsed = runCatching { JSONObject(summary) }
                        .getOrElse { throw IOException("OpenCode candidate receipt is not valid JSON.") }
                    require(parsed.optInt("schema_version", -1) == 1 &&
                        parsed.optString("task_id") == taskId &&
                        parsed.optInt("pr_number") > 0 &&
                        parsed.optString("url").startsWith("https://github.com/") &&
                        parsed.optString("branch").startsWith("friday/opencode/") &&
                        parsed.optString("commit_sha").matches(Regex("[0-9a-f]{40}")) &&
                        parsed.optInt("files") in 1..12
                    ) { "OpenCode candidate receipt failed its task, PR, branch or revision checks." }
                    return summary
                }
                zip.closeEntry()
            }
        }
        throw IOException("OpenCode candidate artifact did not contain the exact root summary.json entry.")
    }

    /** Retrieve the exact root summary JSON from the sandbox run's bounded evidence artifact. */
    fun downloadCandidateSandboxSummary(runId: Long): String {
        require(runId > 0L) { "Sandbox workflow run id is invalid." }
        val json = getJson(apiRoot + "/actions/runs/" + runId + "/artifacts?per_page=100")
        val artifacts = json.optJSONArray("artifacts") ?: JSONArray()
        val expectedName = "friday-candidate-sandbox-" + runId
        var artifactId = -1L
        for (index in 0 until artifacts.length()) {
            val artifact = artifacts.optJSONObject(index) ?: continue
            if (artifact.optString("name") == expectedName && !artifact.optBoolean("expired", true)) {
                artifactId = artifact.optLong("id", -1L)
                break
            }
        }
        require(artifactId > 0L) { "Completed sandbox run has no available evidence artifact." }
        val response = request(apiRoot + "/actions/artifacts/" + artifactId + "/zip", "GET", null)
        val archive = response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, "download candidate sandbox evidence"))
            val body = it.body ?: throw IOException("GitHub returned an empty sandbox evidence archive.")
            val contentLength = body.contentLength()
            require(contentLength < 0L || contentLength <= MAX_REA_ARCHIVE_BYTES.toLong()) {
                "Sandbox evidence archive exceeds the download limit."
            }
            body.byteStream().use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_REA_ARCHIVE_BYTES) { "Sandbox evidence archive exceeds the download limit." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name == "summary.json") {
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(4_096)
                    var total = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_REA_SUMMARY_BYTES) { "Sandbox summary exceeds the size limit." }
                        output.write(buffer, 0, count)
                    }
                    val summary = output.toString(StandardCharsets.UTF_8.name())
                    val parsed = runCatching { JSONObject(summary) }
                        .getOrElse { throw IOException("Sandbox summary is not valid JSON.") }
                    require(parsed.optInt("schema_version", -1) == 1) {
                        "Sandbox evidence schema is unsupported."
                    }
                    return summary
                }
                zip.closeEntry()
            }
        }
        throw IOException("Sandbox artifact did not contain the exact root summary.json entry.")
    }

    data class CandidateChecks(
        val state: String,
        val total: Int,
        val completed: Int,
        val failed: Int,
        val details: List<String>
    )

    /** Read-only CI status inspection for a candidate commit. */
    fun inspectCandidateChecks(commitSha: String): CandidateChecks {
        require(commitSha.matches(Regex("[0-9a-f]{40}"))) { "Candidate commit SHA is invalid." }
        // Fine-grained PATs do not support the Checks API. Read the
        // repository's Actions workflow runs for this commit instead; this
        // uses the Actions: read permission already required for dispatch.
        val workflowRuns = getJson(apiRoot + "/actions/runs?head_sha=" + commitSha + "&per_page=100")
        val runs = workflowRuns.optJSONArray("workflow_runs") ?: JSONArray()
        val details = mutableListOf<String>()
        var completed = 0
        var failed = 0
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            val name = run.optString("name", "unnamed-check").take(120)
            val status = run.optString("status")
            val conclusion = run.optString("conclusion")
            details += "$name:$status:$conclusion"
            if (status == "completed") {
                completed++
                if (conclusion !in setOf("success", "neutral", "skipped")) {
                    failed++
                    // Only failed workflow runs need job-level detail. This is
                    // bounded, read-only Actions metadata used to choose the
                    // fixed verification profile; no job command is executed.
                    val runId = run.optLong("id", -1L)
                    if (runId > 0L && details.size < 100) {
                        val jobs = runCatching {
                            getJson(apiRoot + "/actions/runs/" + runId + "/jobs?per_page=100")
                                .optJSONArray("jobs")
                        }.getOrNull()
                        if (jobs == null) {
                            details += "failed-job-evidence-unavailable:$name"
                        } else {
                            for (jobIndex in 0 until jobs.length()) {
                                if (details.size >= 100) break
                                val job = jobs.optJSONObject(jobIndex) ?: continue
                                val jobConclusion = job.optString("conclusion")
                                if (jobConclusion in setOf("success", "neutral", "skipped")) continue
                                val jobName = job.optString("name", "unnamed-job").take(120)
                                details += "failed-job:$jobName:$jobConclusion"
                                val steps = job.optJSONArray("steps") ?: JSONArray()
                                for (stepIndex in 0 until steps.length()) {
                                    if (details.size >= 100) break
                                    val step = steps.optJSONObject(stepIndex) ?: continue
                                    val stepConclusion = step.optString("conclusion")
                                    if (stepConclusion !in setOf("failure", "timed_out", "action_required")) continue
                                    details += "failed-step:" +
                                        step.optString("name", "unnamed-step").take(120) +
                                        ":$stepConclusion"
                                }
                            }
                        }
                    }
                }
            }
        }
        val combined = getJson(apiRoot + "/commits/" + commitSha + "/status")
        val combinedState = combined.optString("state", "pending")
        val pendingStatuses = combined.optJSONArray("statuses") ?: JSONArray()
        val total = runs.length()
        val state = when {
            failed > 0 || combinedState == "failure" || combinedState == "error" -> "FAILURE"
            total > 0 && completed == total && combinedState == "success" -> "SUCCESS"
            // GitHub reports "pending" when there are no legacy commit
            // statuses as well as when one or more status contexts are still
            // pending. Only the empty-status case may rely solely on completed
            // Check Runs; never promote a genuinely pending context to green.
            total > 0 && completed == total && combinedState == "pending" && pendingStatuses.length() == 0 -> "SUCCESS"
            else -> "PENDING"
        }
        return CandidateChecks(state, total, completed, failed, details)
    }

    /** Read safe repository metadata without returning credential or owner-private fields. */
    fun readRepositoryMetadata(): JSONObject {
        val json = getJson(apiRoot)
        val permissions = json.optJSONObject("permissions") ?: JSONObject()
        val license = json.optJSONObject("license") ?: JSONObject()
        val topics = JSONArray()
        val sourceTopics = json.optJSONArray("topics") ?: JSONArray()
        for (index in 0 until minOf(sourceTopics.length(), 30)) {
            topics.put(sourceTopics.optString(index).take(80))
        }
        return JSONObject()
            .put("full_name", json.optString("full_name", REPOSITORY))
            .put("private", json.optBoolean("private", true))
            .put("visibility", json.optString("visibility", "unknown").take(20))
            .put("default_branch", json.optString("default_branch", "").take(120))
            .put("size_kb", json.optLong("size", -1L))
            .put("language", json.optString("language", "").take(80))
            .put("license", JSONObject()
                .put("key", license.optString("key", "").take(80))
                .put("name", license.optString("name", "").take(120))
                .put("spdx_id", license.optString("spdx_id", "").take(80))
                .put("url", license.optString("url", "").take(500)))
            .put("archived", json.optBoolean("archived"))
            .put("disabled", json.optBoolean("disabled"))
            .put("fork", json.optBoolean("fork"))
            .put("open_issues_count", json.optInt("open_issues_count", -1))
            .put("stargazers_count", json.optInt("stargazers_count", -1))
            .put("watchers_count", json.optInt("watchers_count", -1))
            .put("subscribers_count", json.optInt("subscribers_count", -1))
            .put("created_at", json.optString("created_at", "").take(40))
            .put("updated_at", json.optString("updated_at", "").take(40))
            .put("pushed_at", json.optString("pushed_at", "").take(40))
            .put("topics", topics)
            .put("permissions", JSONObject()
                .put("pull", permissions.optBoolean("pull", false))
                .put("push", permissions.optBoolean("push", false))
                .put("admin", permissions.optBoolean("admin", false)))
    }

    /** Bounded recursive tree listing. Paths are repository-relative and remain untrusted content. */
    fun readRepositoryTree(ref: String = "main", path: String = "", limit: Int = 80, page: Int = 1): JSONObject {
        require(ref.matches(Regex("[A-Za-z0-9._/-]{1,120}")) &&
            ref.split('/').none { it.isBlank() || it == "." || it == ".." }) {
            "GitHub ref is invalid."
        }
        require(limit in 1..80 && page in 1..10_000) { "GitHub tree page is invalid." }
        if (path.isNotBlank()) validatePath(path)
        val json = getJson(apiRoot + "/git/trees/" + encode(ref) + "?recursive=1")
        val source = json.optJSONArray("tree") ?: JSONArray()
        val matching = mutableListOf<JSONObject>()
        val prefix = path.trimEnd('/').let { if (it.isBlank()) "" else "$it/" }
        for (index in 0 until source.length()) {
            val entry = source.optJSONObject(index) ?: continue
            val entryPath = entry.optString("path")
            if (prefix.isNotEmpty() && entryPath != path && !entryPath.startsWith(prefix)) continue
            matching += entry
        }
        val start = (page - 1) * limit
        val entries = JSONArray()
        for (index in start until minOf(matching.size, start + limit)) {
            val entry = matching[index]
            val item = JSONObject()
                .put("path", entry.optString("path").take(500))
                .put("type", entry.optString("type").take(20))
                .put("sha", entry.optString("sha").take(40))
            if (entry.has("size")) item.put("size", entry.optLong("size", -1L))
            entries.put(item)
        }
        val hasMore = start + entries.length() < matching.size
        return JSONObject()
            .put("ref", ref)
            .put("path", path)
            .put("page", page)
            .put("per_page", limit)
            .put("total_count", matching.size)
            .put("tree_truncated", json.optBoolean("truncated"))
            .put("has_more", hasMore)
            .put("truncated", json.optBoolean("truncated") || hasMore)
            .put("count", entries.length())
            .put("entries", entries)
    }

    fun listRepositoryIssues(state: String = "open", limit: Int = 20): JSONArray {
        require(state in setOf("open", "closed", "all") && limit in 1..20) {
            "GitHub issue query is invalid."
        }
        val source = getArray(apiRoot + "/issues?state=" + encode(state) + "&per_page=" + limit)
        val result = JSONArray()
        for (index in 0 until source.length()) {
            val issue = source.optJSONObject(index) ?: continue
            if (issue.has("pull_request")) continue
            result.put(JSONObject()
                .put("number", issue.optInt("number"))
                .put("title", issue.optString("title").take(180))
                .put("state", issue.optString("state").take(20))
                .put("html_url", issue.optString("html_url").take(500))
                .put("updated_at", issue.optString("updated_at").take(40))
                .put("body", issue.optString("body").take(1000)))
        }
        return result
    }

    fun readRepositoryIssue(number: Int): JSONObject {
        require(number in 1..2_000_000) { "GitHub issue number is invalid." }
        val issue = getJson(apiRoot + "/issues/" + number)
        return JSONObject()
            .put("number", issue.optInt("number"))
            .put("title", issue.optString("title").take(180))
            .put("state", issue.optString("state").take(20))
            .put("html_url", issue.optString("html_url").take(500))
            .put("updated_at", issue.optString("updated_at").take(40))
            .put("body", issue.optString("body").take(12_000))
            .put("is_pull_request", issue.has("pull_request"))
    }

    fun listRepositoryPullRequests(state: String = "open", limit: Int = 30): JSONArray {
        require(state in setOf("open", "closed", "all") && limit in 1..50) {
            "GitHub pull request query is invalid."
        }
        val source = getArray(apiRoot + "/pulls?state=" + encode(state) + "&per_page=" + limit)
        val result = JSONArray()
        for (index in 0 until source.length()) {
            val pr = source.optJSONObject(index) ?: continue
            result.put(JSONObject()
                .put("number", pr.optInt("number"))
                .put("title", pr.optString("title").take(180))
                .put("state", pr.optString("state").take(20))
                .put("draft", pr.optBoolean("draft"))
                .put("html_url", pr.optString("html_url").take(500))
                .put("head_sha", pr.optJSONObject("head")?.optString("sha").orEmpty().take(40))
                .put("base_ref", pr.optJSONObject("base")?.optString("ref").orEmpty().take(120))
                .put("updated_at", pr.optString("updated_at").take(40)))
        }
        return result
    }

    fun readRepositoryPullRequest(number: Int): JSONObject {
        require(number in 1..2_000_000) { "GitHub pull request number is invalid." }
        val pr = getJson(apiRoot + "/pulls/" + number)
        return JSONObject()
            .put("number", pr.optInt("number"))
            .put("title", pr.optString("title").take(180))
            .put("state", pr.optString("state").take(20))
            .put("draft", pr.optBoolean("draft"))
            .put("merged", pr.optBoolean("merged"))
            .put("html_url", pr.optString("html_url").take(500))
            .put("body", pr.optString("body").take(12_000))
            .put("head_sha", pr.optJSONObject("head")?.optString("sha").orEmpty().take(40))
            .put("head_ref", pr.optJSONObject("head")?.optString("ref").orEmpty().take(120))
            .put("base_ref", pr.optJSONObject("base")?.optString("ref").orEmpty().take(120))
            .put("updated_at", pr.optString("updated_at").take(40))
    }

    fun listRepositoryWorkflowRuns(headSha: String = "", status: String = "", limit: Int = 20): JSONArray {
        require((headSha.isBlank() || headSha.matches(Regex("[0-9a-f]{40}"))) &&
            (status.isBlank() || status in setOf("queued", "in_progress", "completed")) &&
            limit in 1..50) { "GitHub Actions query is invalid." }
        val query = mutableListOf("per_page=$limit")
        if (headSha.isNotBlank()) query += "head_sha=" + encode(headSha)
        if (status.isNotBlank()) query += "status=" + encode(status)
        val json = getJson(apiRoot + "/actions/runs?" + query.joinToString("&"))
        val source = json.optJSONArray("workflow_runs") ?: JSONArray()
        val result = JSONArray()
        for (index in 0 until source.length()) {
            val run = source.optJSONObject(index) ?: continue
            result.put(JSONObject()
                .put("id", run.optLong("id"))
                .put("name", run.optString("name").take(160))
                .put("status", run.optString("status").take(30))
                .put("conclusion", run.optString("conclusion").take(30))
                .put("head_sha", run.optString("head_sha").take(40))
                .put("html_url", run.optString("html_url").take(500))
                .put("created_at", run.optString("created_at").take(40))
                .put("updated_at", run.optString("updated_at").take(40)))
        }
        return result
    }

    fun readSourceFileRange(path: String, ref: String, startLine: Int, endLine: Int): JSONObject {
        require(startLine in 1..1_000_000 && endLine in startLine..1_000_000 &&
            endLine - startLine < 500) { "GitHub source line range is invalid." }
        val source = getFile(path, ref)
        val lines = source.split('\n')
        val actualEnd = minOf(endLine, lines.size)
        val selected = if (startLine > lines.size) "" else
            lines.subList(startLine - 1, actualEnd).joinToString("\n")
        require(selected.length <= 48 * 1024) { "GitHub source range exceeds the bounded response size." }
        return JSONObject()
            .put("start_line", startLine)
            .put("end_line", if (startLine > lines.size) lines.size else actualEnd)
            .put("total_lines", lines.size)
            .put("has_more", actualEnd < lines.size)
            .put("content", selected)
    }

    fun readRepositoryInventory(
        resource: String,
        page: Int = 1,
        perPage: Int = 20,
        number: Int = 0,
        runId: Long = 0L,
        state: String = "all",
        headSha: String = "",
        status: String = "",
        sha: String = ""
    ): JSONObject {
        val supported = setOf(
            "branches", "issues", "pulls", "issue_comments", "pull_reviews",
            "pull_review_comments", "releases", "workflows", "workflow_runs",
            "artifacts", "run_artifacts", "pull_files", "pull_commits", "commit_comments", "commits"
        )
        require(resource in supported && page in 1..10_000 && perPage in 1..20) {
            "GitHub inventory query is invalid."
        }
        require(state in setOf("open", "closed", "all")) { "GitHub inventory state is invalid." }
        require(headSha.isBlank() || headSha.matches(Regex("[0-9a-f]{40}"))) {
            "GitHub inventory head SHA is invalid."
        }
        require(status.isBlank() || status in setOf("queued", "in_progress", "completed")) {
            "GitHub inventory status is invalid."
        }
        if (resource in setOf("issue_comments", "pull_reviews", "pull_review_comments", "pull_files", "pull_commits")) {
            require(number in 1..2_000_000) { "GitHub inventory number is invalid." }
        }
        if (resource == "run_artifacts") require(runId > 0L) { "GitHub inventory run id is invalid." }
        if (resource == "commit_comments") require(sha.matches(Regex("[0-9a-f]{40}"))) {
            "GitHub inventory commit SHA is invalid."
        }

        val query = "per_page=$perPage&page=$page"
        val url = when (resource) {
            "branches" -> "$apiRoot/branches?$query"
            "issues" -> "$apiRoot/issues?state=${encode(state)}&$query"
            "pulls" -> "$apiRoot/pulls?state=${encode(state)}&$query"
            "issue_comments" -> "$apiRoot/issues/$number/comments?$query"
            "pull_reviews" -> "$apiRoot/pulls/$number/reviews?$query"
            "pull_review_comments" -> "$apiRoot/pulls/$number/comments?$query"
            "releases" -> "$apiRoot/releases?$query"
            "workflows" -> "$apiRoot/actions/workflows?$query"
            "workflow_runs" -> "$apiRoot/actions/runs?$query" +
                (if (headSha.isBlank()) "" else "&head_sha=${encode(headSha)}") +
                (if (status.isBlank()) "" else "&status=${encode(status)}")
            "artifacts" -> "$apiRoot/actions/artifacts?$query"
            "run_artifacts" -> "$apiRoot/actions/runs/$runId/artifacts?$query"
            "pull_files" -> "$apiRoot/pulls/$number/files?$query"
            "pull_commits" -> "$apiRoot/pulls/$number/commits?$query"
            "commit_comments" -> "$apiRoot/commits/$sha/comments?$query"
            "commits" -> "$apiRoot/commits?$query"
            else -> throw IllegalArgumentException("GitHub inventory resource is unsupported.")
        }
        val root = when (resource) {
            "workflows", "workflow_runs", "artifacts", "run_artifacts" -> getJson(url)
            else -> null
        }
        val arrayKey = when (resource) {
            "workflows" -> "workflows"
            "workflow_runs" -> "workflow_runs"
            "artifacts", "run_artifacts" -> "artifacts"
            else -> ""
        }
        val source = if (root != null) root.optJSONArray(arrayKey) ?: JSONArray()
            else getArray(url, "read repository inventory")
        val items = JSONArray()
        for (index in 0 until minOf(source.length(), perPage)) {
            val raw = source.optJSONObject(index) ?: continue
            if (resource == "issues" && raw.has("pull_request")) continue
            val item = JSONObject()
            when (resource) {
                "branches" -> {
                    val commit = raw.optJSONObject("commit") ?: JSONObject()
                    item.put("name", raw.optString("name").take(200))
                        .put("protected", raw.optBoolean("protected"))
                        .put("commit_sha", commit.optString("sha").take(40))
                        .put("commit_url", commit.optString("url").take(500))
                }
                "issues" -> {
                    item.put("number", raw.optInt("number"))
                        .put("title", safeRepositoryText(raw.optString("title"), 180))
                        .put("state", raw.optString("state").take(20))
                        .put("html_url", raw.optString("html_url").take(500))
                        .put("created_at", raw.optString("created_at").take(40))
                        .put("updated_at", raw.optString("updated_at").take(40))
                        .put("comments", raw.optInt("comments"))
                        .put("body", safeRepositoryText(raw.optString("body"), 2000))
                    val labels = JSONArray()
                    val sourceLabels = raw.optJSONArray("labels") ?: JSONArray()
                    for (labelIndex in 0 until sourceLabels.length()) {
                        labels.put(sourceLabels.optJSONObject(labelIndex)?.optString("name")?.take(80) ?: continue)
                    }
                    item.put("labels", labels)
                }
                "pulls" -> {
                    val head = raw.optJSONObject("head") ?: JSONObject()
                    val base = raw.optJSONObject("base") ?: JSONObject()
                    item.put("number", raw.optInt("number"))
                        .put("title", safeRepositoryText(raw.optString("title"), 180))
                        .put("state", raw.optString("state").take(20))
                        .put("draft", raw.optBoolean("draft"))
                        .put("merged", raw.optBoolean("merged"))
                        .put("merged_at", raw.optString("merged_at").take(40))
                        .put("html_url", raw.optString("html_url").take(500))
                        .put("head_sha", head.optString("sha").take(40))
                        .put("head_ref", head.optString("ref").take(120))
                        .put("base_ref", base.optString("ref").take(120))
                        .put("updated_at", raw.optString("updated_at").take(40))
                        .put("comments", raw.optInt("comments"))
                        .put("review_comments", raw.optInt("review_comments"))
                }
                "issue_comments", "pull_reviews", "pull_review_comments", "commit_comments" -> {
                    val user = raw.optJSONObject("user") ?: JSONObject()
                    item.put("id", raw.optLong("id"))
                        .put("user", user.optString("login").take(100))
                        .put("body", safeRepositoryText(raw.optString("body"), 1000))
                        .put("state", raw.optString("state").take(30))
                        .put("created_at", raw.optString("created_at").take(40))
                        .put("updated_at", raw.optString("updated_at").take(40))
                        .put("submitted_at", raw.optString("submitted_at").take(40))
                        .put("html_url", raw.optString("html_url").take(500))
                        .put("path", raw.optString("path").take(500))
                        .put("line", raw.optInt("line", -1))
                        .put("original_line", raw.optInt("original_line", -1))
                        .put("position", raw.optInt("position", -1))
                        .put("commit_id", raw.optString("commit_id").take(40))
                }
                "releases" -> {
                    item.put("id", raw.optLong("id"))
                        .put("tag_name", raw.optString("tag_name").take(120))
                        .put("name", safeRepositoryText(raw.optString("name"), 180))
                        .put("draft", raw.optBoolean("draft"))
                        .put("prerelease", raw.optBoolean("prerelease"))
                        .put("published_at", raw.optString("published_at").take(40))
                        .put("html_url", raw.optString("html_url").take(500))
                    val assets = JSONArray()
                    val sourceAssets = raw.optJSONArray("assets") ?: JSONArray()
                    for (assetIndex in 0 until sourceAssets.length()) {
                        val asset = sourceAssets.optJSONObject(assetIndex) ?: continue
                        assets.put(JSONObject()
                            .put("id", asset.optLong("id"))
                            .put("name", asset.optString("name").take(180))
                            .put("size_in_bytes", asset.optLong("size"))
                            .put("state", asset.optString("state").take(30))
                            .put("download_count", asset.optLong("download_count")))
                    }
                    item.put("assets", assets)
                }
                "workflows" -> item.put("id", raw.optLong("id"))
                    .put("name", raw.optString("name").take(180))
                    .put("path", raw.optString("path").take(500))
                    .put("state", raw.optString("state").take(40))
                    .put("created_at", raw.optString("created_at").take(40))
                    .put("updated_at", raw.optString("updated_at").take(40))
                "workflow_runs" -> item.put("id", raw.optLong("id"))
                    .put("name", raw.optString("name").take(180))
                    .put("display_title", safeRepositoryText(raw.optString("display_title"), 180))
                    .put("event", raw.optString("event").take(40))
                    .put("status", raw.optString("status").take(30))
                    .put("conclusion", raw.optString("conclusion").take(30))
                    .put("head_branch", raw.optString("head_branch").take(180))
                    .put("head_sha", raw.optString("head_sha").take(40))
                    .put("workflow_id", raw.optLong("workflow_id"))
                    .put("run_number", raw.optLong("run_number"))
                    .put("run_attempt", raw.optLong("run_attempt"))
                    .put("created_at", raw.optString("created_at").take(40))
                    .put("updated_at", raw.optString("updated_at").take(40))
                    .put("html_url", raw.optString("html_url").take(500))
                "artifacts", "run_artifacts" -> {
                    val workflowRun = raw.optJSONObject("workflow_run") ?: JSONObject()
                    item.put("id", raw.optLong("id"))
                        .put("name", raw.optString("name").take(180))
                        .put("size_in_bytes", raw.optLong("size_in_bytes"))
                        .put("expired", raw.optBoolean("expired"))
                        .put("created_at", raw.optString("created_at").take(40))
                        .put("expires_at", raw.optString("expires_at").take(40))
                        .put("workflow_run_id", workflowRun.optLong("id"))
                        .put("head_branch", workflowRun.optString("head_branch").take(180))
                        .put("head_sha", workflowRun.optString("head_sha").take(40))
                }
                "pull_files" -> item.put("filename", raw.optString("filename").take(500))
                    .put("status", raw.optString("status").take(30))
                    .put("additions", raw.optInt("additions"))
                    .put("deletions", raw.optInt("deletions"))
                    .put("changes", raw.optInt("changes"))
                    .put("patch", safeRepositoryText(raw.optString("patch"), 2000))
                "pull_commits", "commits" -> {
                    val commit = raw.optJSONObject("commit") ?: JSONObject()
                    val commitAuthor = commit.optJSONObject("author") ?: JSONObject()
                    val commitCommitter = commit.optJSONObject("committer") ?: JSONObject()
                    val githubAuthor = raw.optJSONObject("author") ?: JSONObject()
                    val parents = raw.optJSONArray("parents") ?: JSONArray()
                    val parentShas = JSONArray()
                    for (parentIndex in 0 until minOf(parents.length(), 2)) {
                        parentShas.put(parents.optJSONObject(parentIndex)?.optString("sha")?.take(40) ?: "")
                    }
                    item.put("sha", raw.optString("sha").take(40))
                        .put("message", safeRepositoryText(commit.optString("message"), 2000))
                        .put("author", githubAuthor.optString("login").take(100))
                        .put("author_name", commitAuthor.optString("name").take(100))
                        .put("author_date", commitAuthor.optString("date").take(40))
                        .put("committer_date", commitCommitter.optString("date").take(40))
                        .put("parent_count", parents.length())
                        .put("parents", parentShas)
                        .put("html_url", raw.optString("html_url").take(500))
                }
            }
            items.put(item)
        }
        val totalCount = root?.optInt("total_count", -1) ?: -1
        val hasMore = if (totalCount >= 0) page * perPage < totalCount else source.length() >= perPage
        return JSONObject()
            .put("resource", resource)
            .put("page", page)
            .put("per_page", perPage)
            .put("total_count", if (totalCount >= 0) totalCount else JSONObject.NULL)
            .put("has_more", hasMore)
            .put("items", items)
    }

    private fun safeRepositoryText(value: String, limit: Int): String =
        SECRET_PATTERN.replace(value.take(limit), "[REDACTED]")

    fun readRepositoryWorkflowJobs(runId: Long): JSONArray {
        require(runId in 1..Long.MAX_VALUE) { "GitHub Actions run id is invalid." }
        val json = getJson(apiRoot + "/actions/runs/" + runId + "/jobs?per_page=8")
        val source = json.optJSONArray("jobs") ?: JSONArray()
        val result = JSONArray()
        for (index in 0 until minOf(source.length(), 8)) {
            val job = source.optJSONObject(index) ?: continue
            val steps = JSONArray()
            val sourceSteps = job.optJSONArray("steps") ?: JSONArray()
            for (stepIndex in 0 until minOf(sourceSteps.length(), 12)) {
                val step = sourceSteps.optJSONObject(stepIndex) ?: continue
                steps.put(JSONObject()
                    .put("name", step.optString("name").take(160))
                    .put("status", step.optString("status").take(30))
                    .put("conclusion", step.optString("conclusion").take(30)))
            }
            result.put(JSONObject()
                .put("id", job.optLong("id"))
                .put("name", job.optString("name").take(160))
                .put("status", job.optString("status").take(30))
                .put("conclusion", job.optString("conclusion").take(30))
                .put("html_url", job.optString("html_url").take(500))
                .put("steps", steps))
        }
        return result
    }

    fun readRepositoryWorkflowJobLogs(jobId: Long): JSONObject {
        require(jobId > 0) { "GitHub Actions job id is invalid." }
        val response = request(apiRoot + "/actions/jobs/" + jobId + "/logs", "GET", null)
        response.use { result ->
            if (!result.isSuccessful) throw IOException(apiError(result.code, "read workflow job logs"))
            val bytes = result.body?.bytes() ?: ByteArray(0)
            require(bytes.size <= 4 * 1024 * 1024) { "GitHub workflow log archive exceeds the bounded download size." }
            val zip = ZipInputStream(ByteArrayInputStream(bytes))
            val output = ByteArrayOutputStream()
            var total = 0
            var entry = zip.nextEntry
            while (entry != null) {
                output.write(("\\n===== " + entry.name.take(180) + " =====\\n").toByteArray(StandardCharsets.UTF_8))
                val buffer = ByteArray(8192)
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > 512 * 1024) throw IOException("GitHub workflow logs exceed the bounded extraction size.")
                    output.write(buffer, 0, count)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
            val raw = output.toString("UTF-8").takeLast(48 * 1024)
            val redacted = SECRET_PATTERN.replace(raw, "[REDACTED]")
            return JSONObject()
                .put("job_id", jobId)
                .put("truncated", raw.length >= 48 * 1024 || total >= 512 * 1024)
                .put("logs", redacted)
        }
    }

    private fun getRef(branch: String): String {
        val json = getJson(apiRoot + "/git/ref/heads/" + encodePath(branch))
        return validSha(json.optJSONObject("object")?.optString("sha").orEmpty(), "branch")
    }

    private fun getCommitTree(commitSha: String): String {
        val json = getJson(apiRoot + "/git/commits/" + commitSha)
        return validSha(json.optJSONObject("tree")?.optString("sha").orEmpty(), "base tree")
    }

    /** Read a bounded repository source file for Friday's local Builder context. */
    fun readSourceFile(path: String, ref: String = "main"): String = getFile(path, ref)

    private fun getFile(path: String, ref: String): String =
        getFileIfExists(path, ref) ?: throw IOException("GitHub source file was not found: " + path)

    private fun getFileIfExists(path: String, ref: String): String? {
        validatePath(path)
        val url = apiRoot + "/contents/" + encodePath(path) + "?ref=" + encode(ref)
        val response = request(url, "GET", null)
        response.use {
            if (it.code == 404) return null
            if (!it.isSuccessful) throw IOException(apiError(it.code, "read source file"))
            val json = runCatching { JSONObject(it.body?.string().orEmpty()) }
                .getOrElse { throw IOException("GitHub returned an unreadable source file.") }
            require(json.optString("encoding") == "base64") {
                "GitHub did not return a base64 file payload."
            }
            val encoded = json.optString("content").replace("\\n", "")
            val bytes = runCatching {
                Base64.getDecoder().decode(encoded.replace("\n", "").replace("\r", ""))
            }.getOrElse { throw IOException("GitHub returned an unreadable source file.") }
            require(bytes.size <= MAX_FILE_BYTES) {
                "GitHub source file exceeds the 1 MiB edit limit: " + path
            }
            return String(bytes, StandardCharsets.UTF_8)
        }
    }

    private fun createBlob(content: String): String {
        val json = postJson(
            apiRoot + "/git/blobs",
            JSONObject().put("content", content).put("encoding", "utf-8")
        )
        return validSha(json.optString("sha"), "blob")
    }

    private fun createBlob(bytes: ByteArray): String {
        val json = postJson(
            apiRoot + "/git/blobs",
            JSONObject().put("content", Base64.getEncoder().encodeToString(bytes)).put("encoding", "base64")
        )
        return validSha(json.optString("sha"), "blob")
    }

    private fun createTree(baseTree: String, entries: JSONArray): String {
        val json = postJson(
            apiRoot + "/git/trees",
            JSONObject().put("base_tree", baseTree).put("tree", entries)
        )
        return validSha(json.optString("sha"), "tree")
    }

    private fun createCommit(message: String, tree: String, parent: String): String {
        val json = postJson(
            apiRoot + "/git/commits",
            JSONObject()
                .put("message", message)
                .put("tree", tree)
                .put("parents", JSONArray().put(parent))
        )
        return validSha(json.optString("sha"), "commit")
    }

    private fun createRef(branch: String, sha: String) {
        val response = request(
            apiRoot + "/git/refs",
            "POST",
            JSONObject().put("ref", "refs/heads/" + branch).put("sha", sha).toString()
        )
        response.use { result ->
            if (result.isSuccessful) return
            if (result.code == 422) {
                val existing = runCatching { getRef(branch) }.getOrNull()
                if (existing == sha) return
                throw IOException("Candidate branch already exists with different content; refusing to overwrite it.")
            }
            throw IOException(apiError(result.code, "create candidate branch"))
        }
    }

    private fun updateRef(branch: String, sha: String, expectedSha: String) {
        val response = request(
            apiRoot + "/git/refs/heads/" + encodePath(branch),
            "PATCH",
            JSONObject().put("sha", sha).put("force", false).toString()
        )
        response.use { result ->
            if (result.isSuccessful) return
            if (result.code == 422 || result.code == 409) {
                val current = runCatching { getRef(branch) }.getOrNull()
                if (current == sha) return
                if (current != expectedSha) {
                    throw IOException("Candidate branch moved concurrently; refusing to overwrite newer work.")
                }
            }
            throw IOException(apiError(result.code, "advance candidate branch"))
        }
    }

    private fun createPullRequest(
        title: String,
        body: String,
        head: String,
        base: String
    ): Pair<String, Int> {
        val payload = JSONObject().put("title", title).put("body", body)
            .put("head", repositoryOwner + ":" + head).put("base", base)
        val response = request(apiRoot + "/pulls", "POST", payload.toString())
        response.use { result ->
            val text = result.body?.string().orEmpty()
            if (result.isSuccessful) {
                val pr = JSONObject(text)
                val url = pr.optString("html_url")
                val number = pr.optInt("number", -1)
                if (url.startsWith("https://github.com/") && number > 0) return url to number
                throw IOException("GitHub opened a PR but returned incomplete metadata.")
            }
            if (result.code == 422) {
                findExistingPullRequest(head, base)?.let { return it }
            }
            throw IOException(apiError(result.code, "open candidate pull request"))
        }
    }

    private fun findExistingPullRequest(head: String, base: String): Pair<String, Int>? {
        val query = apiRoot + "/pulls?state=open&base=" + encode(base) +
            "&head=" + encode(repositoryOwner + ":" + head)
        val json = getArray(query)
        for (index in 0 until json.length()) {
            val pr = json.optJSONObject(index) ?: continue
            val url = pr.optString("html_url")
            val number = pr.optInt("number", -1)
            if (url.startsWith("https://github.com/") && number > 0) return url to number
        }
        return null
    }

    private fun getJson(url: String): JSONObject {
        val response = request(url, "GET", null)
        response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, "read repository data"))
            return runCatching { JSONObject(it.body?.string().orEmpty()) }
                .getOrElse { throw IOException("GitHub returned an unreadable JSON response.") }
        }
    }

    private fun getArray(url: String, operation: String = "read pull requests"): JSONArray {
        val response = request(url, "GET", null)
        response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, operation))
            return runCatching { JSONArray(it.body?.string().orEmpty()) }
                .getOrElse { throw IOException("GitHub returned an unreadable pull-request list.") }
        }
    }

    private fun postJson(
        url: String,
        payload: JSONObject,
        operation: String = "write candidate data"
    ): JSONObject {
        val response = request(url, "POST", payload.toString())
        response.use {
            if (!it.isSuccessful) throw IOException(apiError(it.code, operation))
            return runCatching { JSONObject(it.body?.string().orEmpty()) }
                .getOrElse { throw IOException("GitHub returned an unreadable write response.") }
        }
    }

    /**
     * Bounded repository-scoped REST bridge. The endpoint is always relative to
     * this already owner-approved repository; absolute and cross-repository URLs
     * are impossible, and the credential is never returned in a result.
     */
    fun executeRepositoryApi(
        method: String,
        endpoint: String,
        query: JSONObject = JSONObject(),
        body: JSONObject? = null
    ): JSONObject {
        require(method in setOf("GET", "POST")) { "github_api_method_not_allowed" }
        require(endpoint.length <= 512 && !endpoint.startsWith("/") &&
            !endpoint.contains('?') && !endpoint.contains('#') && !endpoint.contains('\\') &&
            !endpoint.contains('%') &&
            endpoint.split('/').none { it.isBlank() || it == "." || it == ".." } &&
            endpoint.matches(Regex("^[A-Za-z0-9._~/-]*$"))) {
            "github_api_endpoint_invalid"
        }
        require(query.length() <= 20) { "github_api_query_too_large" }
        val parameters = mutableListOf<String>()
        val keys = query.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            require(key.matches(Regex("^[A-Za-z][A-Za-z0-9_-]{0,63}$"))) {
                "github_api_query_key_invalid"
            }
            val value = query.opt(key)
            require((value is String || value is Number || value is Boolean) &&
                value.toString().length <= 500) {
                "github_api_query_value_invalid"
            }
            parameters += "${encode(key)}=${encode(value.toString())}"
        }
        val url = apiRoot.trimEnd('/') +
            (if (endpoint.isEmpty()) "" else "/$endpoint") +
            (if (parameters.isEmpty()) "" else "?" + parameters.joinToString("&"))
        val bodyText = body?.toString()
        require((bodyText?.toByteArray(StandardCharsets.UTF_8)?.size ?: 0) <= 128 * 1024) {
            "github_api_body_too_large"
        }
        val response = request(url, method, bodyText)
        response.use {
            // Enforce the response cap while streaming. Checking after
            // ResponseBody.string() would already have allocated an unbounded
            // repository-controlled response in memory.
            val maxResponseBytes = 256 * 1024
            val responseText = it.body?.byteStream()?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer, 0, minOf(buffer.size, maxResponseBytes + 1 - total))
                    if (read < 0) break
                    total += read
                    require(total <= maxResponseBytes) { "github_api_response_too_large" }
                    output.write(buffer, 0, read)
                }
                String(output.toByteArray(), StandardCharsets.UTF_8)
            }.orEmpty()
            val parsedObject = runCatching { JSONObject(responseText) }.getOrNull()
            val parsedArray = runCatching { JSONArray(responseText) }.getOrNull()
            val parsed = parsedObject ?: parsedArray
            return JSONObject()
                .put("http_status", it.code)
                .put("success", it.isSuccessful)
                .put("endpoint", endpoint)
                .put("method", method)
                .put("body", parsed ?: responseText.take(32 * 1024))
                .put("truncated", parsed == null && responseText.length > 32 * 1024)
                .put("credential_exposed", false)
        }
    }

    private fun request(url: String, method: String, body: String?) =
        http.newCall(
            requestBuilder(url).method(method, body?.toRequestBody(JSON_MEDIA_TYPE)).build()
        ).execute()

    private fun requestBuilder(url: String): Request.Builder = Request.Builder()
        .url(url)
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer " + token)
        .header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "Friday-Android-Development")

    private fun validateChanges(
        changes: Map<String, String>,
        allowWorkflowChanges: Boolean = false,
        deletions: Set<String> = emptySet()
    ) {
        require((changes.isNotEmpty() || deletions.isNotEmpty()) &&
            changes.size + deletions.size <= MAX_FILES) {
            "A candidate must contain between 1 and " + MAX_FILES + " changed files."
        }
        var totalBytes = 0
        (changes.keys + deletions).forEach { path ->
            validatePath(path)
            require(allowWorkflowChanges || !path.startsWith(".github/workflows/")) {
                "Workflow changes require the owner's explicit workflow-write grant."
            }
            require(!path.split('/').any { it.startsWith(".env", ignoreCase = true) } &&
                !path.contains("keystore", ignoreCase = true) &&
                !path.contains("secret", ignoreCase = true) &&
                !path.contains("credential", ignoreCase = true) &&
                !path.contains("signing", ignoreCase = true) &&
                !path.endsWith(".jks", ignoreCase = true) &&
                !path.endsWith(".p12", ignoreCase = true) &&
                !path.endsWith(".pem", ignoreCase = true) &&
                !path.endsWith(".key", ignoreCase = true) &&
                !path.endsWith(".p8", ignoreCase = true)
            ) { "This publisher cannot change signing or secret files." }
        }
        changes.forEach { (path, source) ->
            require(source.toByteArray(StandardCharsets.UTF_8).size <= MAX_FILE_BYTES) { "Candidate file exceeds the 1 MiB limit: " + path }
            require(!SECRET_PATTERN.containsMatchIn(source)) {
                "Candidate source was blocked because it resembles a credential."
            }
            totalBytes += source.toByteArray(StandardCharsets.UTF_8).size
        }
        require(totalBytes <= MAX_TOTAL_BYTES) { "Candidate exceeds the total patch size limit." }
    }

    private fun isSensitiveRepositoryPath(path: String): Boolean =
        path.split('/').any { it.startsWith(".env", ignoreCase = true) } ||
            listOf("keystore", "secret", "credential", "signing").any { path.contains(it, ignoreCase = true) } ||
            listOf(".jks", ".p12", ".pem", ".key", ".p8").any { path.endsWith(it, ignoreCase = true) }

    private fun validatePath(path: String) {
        require(path.isNotBlank() && !path.startsWith("/") &&
            path.split('/').none { it.isBlank() || it == "." || it == ".." } &&
            !path.contains('\\')
        ) { "Candidate contains an unsafe repository path." }
    }

    private fun validSha(value: String, kind: String): String =
        value.takeIf { it.matches(Regex("[0-9a-f]{40}")) }
            ?: throw IOException("GitHub returned an invalid " + kind + " SHA.")

    private fun encodePath(path: String): String =
        path.split('/').joinToString("/") { encode(it) }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun apiError(code: Int, operation: String): String = when (code) {
        401 -> "GitHub rejected Friday's credential while trying to " + operation + "."
        403 -> "GitHub denied permission to " + operation + ". Check the fine-grained token's repository and permission scopes."
        404 -> "The repository or requested source was not found, or the token cannot access it."
        409 -> "GitHub detected a repository conflict while trying to " + operation + "."
        422 -> "GitHub rejected the candidate request while trying to " + operation + "."
        429 -> "GitHub rate-limited Friday; the operation can be retried later."
        else -> "GitHub could not " + operation + " (HTTP " + code + ")."
    }

    companion object {
        const val REPOSITORY = "mhw77655-hue/Friday"
        private const val API_ROOT = "https://api.github.com/repos/" + REPOSITORY
        private const val MAX_FILES = 100
        private const val MAX_TASK_SEARCH_PAGES = 3
        private const val MAX_AGENT_TASK_BODY_CHARS = 18_000
        private const val MAX_AGENT_TASK_COMMENT_CHARS = 12_000
        private const val MAX_FILE_BYTES = 1024 * 1024
        private const val MAX_TOTAL_BYTES = 5 * 1024 * 1024
        private const val MAX_REVIEW_DIFF_CHARS = 256_000
        private const val MAX_REA_ARCHIVE_BYTES = 20 * 1024 * 1024
        private const val MAX_REA_SUMMARY_BYTES = 2 * 1024 * 1024
        private const val MAX_REA_UNCOMPRESSED_BYTES = 50 * 1024 * 1024
        private const val MAX_REA_PACKET_BYTES = 16 * 1024 * 1024
        private const val NEOMAS_REA_ARTIFACT_NAME = "friday-rea-neomas"
        private const val NEOMAS_REA_PACKET_ENTRY = "neomas-friday-assimilation.json"
        private val SECRET_PATTERN = Regex(
            "(?i)(github_pat_[A-Za-z0-9_]{20,}|gh[pousr]_[A-Za-z0-9]{20,}|sk-(?:proj-)?[A-Za-z0-9_-]{20,}|AIza[0-9A-Za-z_-]{30,}|xox[baprs]-[A-Za-z0-9-]{20,}|bearer\\s+[A-Za-z0-9._-]{20,}|-----BEGIN [A-Z ]*PRIVATE KEY-----)"
        )
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
