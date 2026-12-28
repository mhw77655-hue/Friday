package ai.friday.assistant.claude

import android.content.Context
import ai.friday.assistant.business.BusinessLedgerDatabase
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Hard output budget for Claude MCP reads; large files must be requested in smaller chunks. */
internal object ClaudeMcpPayloadBudget {
    const val MAX_RESPONSE_CHARS = 12 * 1024
    const val MAX_GITHUB_RANGE_LINES = 120

    fun requireLineRange(startLine: Int, endLine: Int) {
        require(startLine in 1..1_000_000 && endLine >= startLine &&
            endLine - startLine + 1 <= MAX_GITHUB_RANGE_LINES) {
            "github_file_range_exceeds_120_lines"
        }
    }

    fun requireResponse(content: String) {
        require(content.length <= MAX_RESPONSE_CHARS) {
            "github_file_response_too_large_use_smaller_line_range"
        }
    }
}

/**
 * Branch-name validation shared by Claude's patch dispatch and its regression tests.
 * Main is a valid PR base: the workflow always applies changes to a separate
 * branch prefixed with claude-patch/ and never pushes to the selected base.
 */
internal object ClaudeGitHubPatchPolicy {
    fun isValidBaseRef(baseRef: String): Boolean =
        baseRef.matches(Regex("^[A-Za-z0-9._/-]{1,120}$")) &&
            baseRef.split("/").none { it.isBlank() || it == "." || it == ".." }
}

/**
 * Generic REST is a repository-scoped escape hatch for reads, not an unrestricted
 * mutation API. Writes are limited to safe issue/comment and owner-granted Actions
 * routes; branches, files, PR creation/closure/merge and releases use typed gates.
 */
internal object ClaudeGitHubApiPolicy {
    fun validate(method: String, endpoint: String, query: JSONObject, workflowWrite: Boolean) {
        require(method in setOf("GET", "POST")) { "github_api_method_not_allowed" }
        require(endpoint.length <= 512 && !endpoint.startsWith("/") &&
            !endpoint.contains('?') && !endpoint.contains('#') && !endpoint.contains('\\') &&
            !endpoint.contains('%') &&
            endpoint.split('/').none { it.isBlank() || it == "." || it == ".." } &&
            endpoint.matches(Regex("^[A-Za-z0-9._~/-]*$"))) {
            "github_api_endpoint_invalid"
        }
        require(query.length() <= 20) { "github_api_query_too_large" }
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
        }
        if (method == "GET") return

        val path = endpoint.lowercase()
        val safeMutation = path == "issues" ||
            path.matches(Regex("^issues/[0-9]+/comments$")) ||
            path.matches(Regex("^pulls/[0-9]+/comments$")) ||
            path.matches(Regex("^actions/workflows/[a-z0-9_.-]+/dispatches$")) ||
            path.matches(Regex("^actions/runs/[0-9]+/(rerun|cancel)$"))
        require(safeMutation) { "github_api_mutation_route_not_allowlisted" }
        require(!path.startsWith("actions/") || workflowWrite) {
            "claude_workflow_edit_permission_denied"
        }
    }
}

/**
 * Claude's repository bridge is deliberately fixed to Friday's repository.
 * The GitHub token is read from Android Keystore-backed storage and is never
 * returned in a tool result, log message, or exception payload.
 */
internal object ClaudeGitHubOperations {
    suspend fun execute(context: Context, operation: String, args: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val store = ClaudeCompanionStore(context)
            require(store.isEnabled()) { "claude_companion_disabled" }
            require(store.allows(operation, args)) { "claude_permission_denied" }
            val token = GitHubCredentialStore(context).read()
            if (token == null && operation == "claude.github.status") {
                return@withContext JSONObject()
                    .put("repository", "mhw77655-hue/Friday")
                    .put("credential_configured", false)
                    .put("read_access_verified", false)
                    .put("write_access_reported", false)
            }
            val selectedRepository = args.optString("repository", GitHubDevelopmentRepositoryClient.REPOSITORY)
            require(store.isGitHubRepositoryApproved(selectedRepository)) {
                "github_repository_not_owner_approved"
            }
            val client = GitHubDevelopmentRepositoryClient(
                token ?: throw IllegalStateException("github_credential_not_configured"),
                repositoryFullName = selectedRepository
            )

            when (operation) {
                "claude.github.api" -> {
                    require(args.keys().asSequence().all {
                        it in setOf("repository", "method", "endpoint", "query", "body")
                    }) { "github_api_argument_keys_invalid" }
                    val method = args.optString("method")
                    val endpoint = args.optString("endpoint")
                    require(!args.has("query") || args.optJSONObject("query") != null) {
                        "github_api_query_invalid"
                    }
                    val query = args.optJSONObject("query") ?: JSONObject()
                    val body = args.optJSONObject("body")
                    ClaudeGitHubApiPolicy.validate(
                        method = method,
                        endpoint = endpoint,
                        query = query,
                        workflowWrite = store.isGitHubWorkflowWriteEnabled()
                    )
                    if (method == "POST") {
                        require(body != null) { "github_api_post_body_required" }
                    } else {
                        require(!args.has("body")) { "github_api_get_body_not_allowed" }
                    }
                    client.executeRepositoryApi(method, endpoint, query, body)
                }
                "claude.github.status" -> {
                    val metadata = client.readRepositoryMetadata()
                    val verification = runCatching { client.verifyDevelopmentAccess() }
                        .getOrElse { "canonical_plan_read_not_verified" }
                    JSONObject()
                        .put("repository", metadata.optString("full_name", "mhw77655-hue/Friday"))
                        .put("private", metadata.optBoolean("private", false))
                        .put("default_branch", metadata.optString("default_branch", ""))
                        .put("permissions", metadata.optJSONObject("permissions") ?: JSONObject())
                        .put("credential_configured", true)
                        .put("read_access_verified", true)
                        .put("write_access_reported", metadata.optJSONObject("permissions")?.optBoolean("push", false) ?: false)
                        .put("verification", verification)
                }
                "claude.github.tree" -> client.readRepositoryTree(
                    ref = args.optString("ref", "main"),
                    path = args.optString("path", ""),
                    limit = args.optInt("limit", 80).coerceIn(1, 80),
                    page = args.optInt("page", 1).coerceIn(1, 10_000)
                )
                "claude.github.read_file" -> {
                    val path = args.optString("path")
                    require(path.isNotBlank()) { "github_path_required" }
                    val ref = args.optString("ref", "main")
                    val hasStart = args.has("start_line")
                    val hasEnd = args.has("end_line")
                    require(hasStart == hasEnd) { "github_file_range_invalid" }
                    if (hasStart) {
                        val startLine = args.optInt("start_line", -1)
                        val endLine = args.optInt("end_line", -1)
                        ClaudeMcpPayloadBudget.requireLineRange(startLine, endLine)
                        val range = client.readSourceFileRange(
                            path = path,
                            ref = ref,
                            startLine = startLine,
                            endLine = endLine
                        )
                        ClaudeMcpPayloadBudget.requireResponse(range.optString("content"))
                        range.put("path", path).put("ref", ref)
                    } else {
                        val source = client.readSourceFile(path, ref)
                        ClaudeMcpPayloadBudget.requireResponse(source)
                        JSONObject().put("path", path).put("ref", ref).put("content", source)
                    }
                }
                "claude.github.inventory" -> client.readRepositoryInventory(
                    resource = args.optString("resource"),
                    page = args.optInt("page", 1),
                    perPage = args.optInt("per_page", 20),
                    number = args.optInt("number", 0),
                    runId = args.optLong("run_id", 0L),
                    state = args.optString("state", "all"),
                    headSha = args.optString("head_sha", ""),
                    status = args.optString("status", ""),
                    sha = args.optString("sha", "")
                )
                "claude.github.read_commit" -> {
                    val sha = args.optString("sha")
                    require(sha.matches(Regex("[0-9a-f]{40}"))) { "github_commit_sha_invalid" }
                    val diff = client.readCommitDiff(sha)
                    JSONObject()
                        .put("sha", sha)
                        .put("truncated", diff.length > MAX_TEXT_RESPONSE_CHARS)
                        .put("diff", diff.take(MAX_TEXT_RESPONSE_CHARS))
                }
                "claude.github.issues.list" -> JSONObject()
                    .put("issues", client.listRepositoryIssues(
                        state = args.optString("state", "open"),
                        limit = args.optInt("limit", 10).coerceIn(1, 20)
                    ))
                "claude.github.issues.read" -> JSONObject()
                    .put("issue", client.readRepositoryIssue(args.optInt("number", -1)))
                "claude.github.pulls.list" -> JSONObject()
                    .put("pull_requests", client.listRepositoryPullRequests(
                        state = args.optString("state", "open"),
                        limit = args.optInt("limit", 20).coerceIn(1, 30)
                    ))
                "claude.github.pulls.read" -> JSONObject()
                    .put("pull_request", client.readRepositoryPullRequest(args.optInt("number", -1)))
                "claude.github.actions.runs" -> JSONObject()
                    .put("workflow_runs", client.listRepositoryWorkflowRuns(
                        headSha = args.optString("head_sha", ""),
                        status = args.optString("status", ""),
                        limit = args.optInt("limit", 10).coerceIn(1, 20)
                    ))
                "claude.github.actions.jobs" -> JSONObject()
                    .put("jobs", client.readRepositoryWorkflowJobs(args.optLong("run_id", -1L)))
                "claude.github.actions.logs" -> client.readRepositoryWorkflowJobLogs(args.optLong("job_id", -1L))
                "claude.github.candidate.copy_file" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all {
                        it in setOf("repository", "source_repository", "source_ref", "source_path",
                            "path", "task_id", "title", "body", "base_branch", "allow_workflow_changes")
                    }) { "command_argument_keys_invalid" }
                    val sourceRepository = args.optString("source_repository")
                    require(store.isGitHubRepositoryApproved(sourceRepository)) {
                        "github_source_repository_not_owner_approved"
                    }
                    val workflowWrite = args.optBoolean("allow_workflow_changes", false)
                    require(!workflowWrite || store.isGitHubWorkflowWriteEnabled()) {
                        "claude_workflow_edit_permission_denied"
                    }
                    val result = client.copyFileToCandidate(
                        args.optString("task_id"), args.optString("title"), args.optString("body"),
                        sourceRepository, args.optString("source_ref", "main"),
                        args.optString("source_path"), args.optString("path"),
                        args.optString("base_branch", "main"), workflowWrite
                    )
                    store.recordClaudeCreatedCandidate(result.branch, result.number)
                    JSONObject().put("copied", true).put("source_repository", sourceRepository)
                        .put("source_ref", args.optString("source_ref", "main"))
                        .put("source_path", args.optString("source_path"))
                        .put("destination_path", args.optString("path"))
                        .put("branch", result.branch).put("commit_sha", result.commitSha)
                        .put("pull_request_number", result.number).put("pull_request_url", result.url)
                }
                "claude.github.candidate.save_url" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all {
                        it in setOf("repository", "url", "path", "task_id", "title", "body",
                            "base_branch", "allow_workflow_changes")
                    }) { "command_argument_keys_invalid" }
                    val workflowWrite = args.optBoolean("allow_workflow_changes", false)
                    require(!workflowWrite || store.isGitHubWorkflowWriteEnabled()) {
                        "claude_workflow_edit_permission_denied"
                    }
                    val result = client.savePublicUrlToCandidate(
                        args.optString("task_id"), args.optString("title"), args.optString("body"),
                        args.optString("url"), args.optString("path"),
                        args.optString("base_branch", "main"), workflowWrite
                    )
                    store.recordClaudeCreatedCandidate(result.branch, result.number)
                    JSONObject().put("saved", true).put("source_url", args.optString("url"))
                        .put("destination_path", args.optString("path"))
                        .put("branch", result.branch).put("commit_sha", result.commitSha)
                        .put("pull_request_number", result.number).put("pull_request_url", result.url)
                }
                "claude.github.branches.create" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "branch", "base_ref") }) {
                        "command_argument_keys_invalid"
                    }
                    val branchName = args.optString("branch")
                    val baseRef = args.optString("base_ref", "main")
                    val sha = client.createBranch(branchName, baseRef)
                    store.recordClaudeCreatedBranch(branchName)
                    JSONObject().put("created", true).put("branch", branchName)
                        .put("base_ref", baseRef).put("base_commit_sha", sha)
                }
                "claude.github.issues.create" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "title", "body") }) {
                        "command_argument_keys_invalid"
                    }
                    val issue = client.createIssue(args.optString("title"), args.optString("body"))
                    JSONObject().put("created", true).put("url", issue.first).put("number", issue.second)
                }
                "claude.github.issues.comment" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "number", "body") }) {
                        "command_argument_keys_invalid"
                    }
                    val url = client.commentIssue(args.optInt("number", -1), args.optString("body"))
                    JSONObject().put("commented", true).put("url", url)
                }
                "claude.github.pulls.create" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "title", "body", "head", "base") }) {
                        "command_argument_keys_invalid"
                    }
                    val pr = client.createPullRequestFromBranches(
                        args.optString("title"), args.optString("body"),
                        args.optString("head"), args.optString("base", "main")
                    )
                    if (pr.created) store.recordClaudeCreatedPullRequest(pr.number)
                    JSONObject().put("created", pr.created).put("url", pr.url).put("number", pr.number)
                }
                "claude.github.branches.delete" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "branch") }) {
                        "command_argument_keys_invalid"
                    }
                    val branchName = args.optString("branch")
                    require(store.isClaudeCreatedBranch(branchName)) {
                        "github_branch_not_created_by_claude"
                    }
                    client.deleteAgentBranch(branchName)
                    store.forgetClaudeCreatedBranch(branchName)
                    JSONObject().put("deleted", true).put("branch", branchName)
                }
                "claude.github.pulls.merge.request" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "number") }) {
                        "command_argument_keys_invalid"
                    }
                    val number = args.optInt("number", -1)
                    val merge = client.getPullRequestMergeContext(number)
                    require(merge.state == "open" && !merge.merged) { "github_pull_request_not_open" }
                    require(merge.mergeable != false) { "github_pull_request_not_mergeable" }
                    store.addPendingGitHubMerge(
                        selectedRepository, number, merge.title, merge.baseBranch, merge.headSha
                    )
                    JSONObject().put("approval_required", true).put("approval_surface", "Friday > Claude Companion")
                        .put("pull_request_number", number).put("title", merge.title)
                        .put("base_branch", merge.baseBranch).put("expected_head_sha", merge.headSha)
                        .put("merged", false)
                }
                "claude.github.pulls.close" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "number") }) {
                        "command_argument_keys_invalid"
                    }
                    val number = args.optInt("number", -1)
                    require(store.isClaudeCreatedPullRequest(number)) {
                        "github_pull_request_not_created_by_claude"
                    }
                    client.closePullRequest(number)
                    store.forgetClaudeCreatedPullRequest(number)
                    JSONObject().put("closed", true).put("number", number)
                }
                "claude.github.pulls.comment" -> {
                    require(store.isGitHubWriteEnabled()) { "github_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "number", "body") }) {
                        "command_argument_keys_invalid"
                    }
                    val url = client.commentPullRequest(args.optInt("number", -1), args.optString("body"))
                    JSONObject().put("commented", true).put("url", url)
                }
                "claude.github.actions.rerun" -> {
                    require(store.isGitHubWriteEnabled()) { "github_actions_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "run_id") }) {
                        "command_argument_keys_invalid"
                    }
                    JSONObject().put("rerun_requested", client.rerunFailedWorkflowRun(args.optLong("run_id", -1L)))
                }
                "claude.github.actions.dispatch_build" -> {
                    require(store.isGitHubWriteEnabled()) { "github_actions_write_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "ref") }) {
                        "command_argument_keys_invalid"
                    }
                    JSONObject().put("dispatched", client.dispatchBuildWorkflow(args.optString("ref")))
                        .put("workflow", "build.yml").put("ref", args.optString("ref"))
                }
                "claude.github.share.list" -> {
                    require(store.isBusinessReadEnabled()) { "claude_business_read_permission_denied" }
                    require(args.keys().asSequence().all { it in setOf("repository", "limit") }) {
                        "command_argument_keys_invalid"
                    }
                    val db = BusinessLedgerDatabase(context)
                    try {
                        val items = db.listInbox(args.optInt("limit", 50).coerceIn(1, 100))
                        JSONObject().put("count", items.size).put("items", org.json.JSONArray().apply {
                            items.forEach { item ->
                                val file = item.mediaPath?.let(::File)
                                put(JSONObject().put("id", item.id).put("kind", item.kind)
                                    .put("mime_type", item.mimeType ?: JSONObject.NULL)
                                    .put("bytes", file?.takeIf { it.isFile }?.length() ?: item.body.toByteArray(Charsets.UTF_8).size)
                                    .put("sha256", item.sha256 ?: JSONObject.NULL)
                                    .put("status", item.status).put("created_at_epoch_ms", item.createdAt)
                                    .put("commit_ready", item.kind == "TEXT" || (file?.isFile == true)))
                            }
                        })
                    } finally { db.close() }
                }
                "claude.github.share.commit" -> {
                    require(store.isBusinessReadEnabled() && store.isGitHubWriteEnabled()) {
                        "claude_shared_item_commit_permission_denied"
                    }
                    require(args.keys().asSequence().all {
                        it in setOf("repository", "inbox_id", "path", "task_id", "title", "body", "base_branch", "allow_workflow_changes")
                    }) { "command_argument_keys_invalid" }
                    val inboxId = args.optLong("inbox_id", -1L)
                    require(inboxId > 0L) { "business_inbox_id_invalid" }
                    val db = BusinessLedgerDatabase(context)
                    try {
                        val item = db.getInboxItem(inboxId) ?: throw IllegalArgumentException("business_inbox_item_not_found")
                        val destination = args.optString("path")
                        require(destination.isNotBlank()) { "github_shared_destination_path_required" }
                        val taskId = args.optString("task_id")
                        val title = args.optString("title")
                        val body = args.optString("body")
                        val base = args.optString("base_branch", "main")
                        val workflowWrite = args.optBoolean("allow_workflow_changes", false)
                        require(!workflowWrite || store.isGitHubWorkflowWriteEnabled()) {
                            "claude_workflow_edit_permission_denied"
                        }
                        val result = if (item.kind == "TEXT") {
                            client.publishCandidate(
                                taskId, title, body, mapOf(destination to item.body),
                                base, workflowWrite
                            )
                        } else {
                            require(item.kind in setOf("IMAGE", "FILE")) { "business_inbox_item_not_a_file" }
                            val root = File(context.filesDir, "business-media").canonicalFile
                            val file = item.mediaPath?.let(::File)
                                ?: throw IllegalArgumentException("business_inbox_media_missing")
                            val canonical = file.canonicalFile
                            require(canonical.parentFile == root && canonical.isFile &&
                                canonical.length() in 1..(1024L * 1024L)) {
                                "business_inbox_media_path_or_size_invalid"
                            }
                            val digest = MessageDigest.getInstance("SHA-256")
                            canonical.inputStream().use { input ->
                                val buffer = ByteArray(32 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    digest.update(buffer, 0, count)
                                }
                            }
                            val actual = digest.digest().joinToString("") { "%02x".format(it) }
                            require(actual == item.sha256) { "business_inbox_media_digest_mismatch" }
                            client.publishCandidateBinaryFiles(
                                taskId, title, body, mapOf(destination to canonical.readBytes()),
                                base, workflowWrite
                            )
                        }
                        store.recordClaudeCreatedCandidate(result.branch, result.number)
                        JSONObject().put("committed", true).put("inbox_id", inboxId)
                            .put("path", destination).put("branch", result.branch)
                            .put("commit_sha", result.commitSha).put("pull_request_number", result.number)
                            .put("pull_request_url", result.url).put("merged", false)
                    } finally { db.close() }
                }
                "claude.github.candidate.create" -> {
                    if (args.has("patch_base64")) {
                        val allowed = setOf(
                            "task_id", "title", "body", "base_ref", "target_branch",
                            "patch_base64", "repository"
                        )
                        require(args.keys().asSequence().all { it in allowed }) {
                            "command_argument_keys_invalid"
                        }
                        require(store.isGitHubReadEnabled() && store.isGitHubWriteEnabled() &&
                            store.isGitHubWorkflowWriteEnabled()) {
                            "claude_workflow_edit_permission_denied"
                        }
                        val taskId = args.optString("task_id")
                        val title = args.optString("title")
                        val body = args.optString("body")
                        require(taskId.matches(Regex("^[A-Za-z0-9._-]{8,80}$")) &&
                            title.isNotBlank() && title.length <= 160 &&
                            body.isNotBlank() && body.length <= 8_000) {
                            "github_patch_task_metadata_invalid"
                        }
                        val baseRef = args.optString("base_ref")
                        val targetBranch = args.optString("target_branch")
                        val patchBase64 = args.optString("patch_base64")
                        val patchBytes = runCatching { Base64.getDecoder().decode(patchBase64) }.getOrNull()
                            ?: throw IllegalArgumentException("github_patch_base64_invalid")
                        require(ClaudeGitHubPatchPolicy.isValidBaseRef(baseRef)) {
                            "github_patch_base_ref_invalid"
                        }
                        require(targetBranch.matches(Regex("^claude-patch/[a-z0-9][a-z0-9-]{2,50}$"))) {
                            "github_patch_target_branch_invalid"
                        }
                        require(patchBytes.isNotEmpty() && patchBytes.size <= 32 * 1024 &&
                            Base64.getEncoder().encodeToString(patchBytes) == patchBase64) {
                            "github_patch_size_or_encoding_invalid"
                        }
                        client.dispatchOwnerReviewedPatch(
                            taskId = taskId,
                            title = title,
                            body = body,
                            baseRef = baseRef,
                            targetBranch = targetBranch,
                            patchBase64 = patchBase64
                        )
                    } else {
                        val allowed = setOf(
                            "task_id", "title", "body", "changes", "edits", "base_branch", "allow_workflow_changes", "repository"
                        )
                        require(args.keys().asSequence().all { it in allowed }) {
                            "command_argument_keys_invalid"
                        }
                        val taskId = args.optString("task_id")
                        val title = args.optString("title")
                        val body = args.optString("body")
                        val baseBranch = args.optString("base_branch", "main")
                        val allowWorkflowChanges = args.optBoolean("allow_workflow_changes", false)
                        require(!allowWorkflowChanges || store.isGitHubWorkflowWriteEnabled()) {
                            "claude_workflow_edit_permission_denied"
                        }
                        if (args.has("edits")) {
                            require(!args.has("changes")) { "github_candidate_choose_edits_or_changes" }
                            val editsJson = args.optJSONArray("edits")
                                ?: throw IllegalArgumentException("github_candidate_edits_required")
                            require(editsJson.length() in 1..100) { "github_candidate_edit_count_invalid" }
                            var instructionBytes = 0
                            val edits = (0 until editsJson.length()).map { index ->
                                val item = editsJson.optJSONObject(index)
                                    ?: throw IllegalArgumentException("github_candidate_edit_invalid")
                                require(item.keys().asSequence().all {
                                    it in setOf("operation", "path", "find", "replacement", "content", "new_path")
                                }) { "github_candidate_edit_keys_invalid" }
                                val edit = GitHubDevelopmentRepositoryClient.FileEdit(
                                    operation = item.optString("operation"),
                                    path = item.optString("path"),
                                    find = item.optString("find"),
                                    replacement = item.optString("replacement"),
                                    content = item.optString("content"),
                                    newPath = item.optString("new_path")
                                )
                                instructionBytes += listOf(edit.path, edit.find, edit.replacement, edit.content, edit.newPath)
                                    .sumOf { it.toByteArray(Charsets.UTF_8).size }
                                require(instructionBytes <= MAX_EDIT_INSTRUCTION_BYTES) {
                                    "github_candidate_edit_instructions_too_large"
                                }
                                edit
                            }
                            val result = client.publishCandidateEdits(
                                taskId, title, body, edits, baseBranch, allowWorkflowChanges
                            )
                            store.recordClaudeCreatedCandidate(result.branch, result.number)
                            JSONObject().put("branch", result.branch).put("commit_sha", result.commitSha)
                                .put("pull_request_number", result.number).put("pull_request_url", result.url)
                                .put("merged", false).put("release_published", false)
                        } else {
                            val changesJson = args.optJSONObject("changes")
                                ?: throw IllegalArgumentException("github_candidate_changes_required")
                            require(changesJson.length() in 1..100) { "github_candidate_file_count_invalid" }
                        val changes = linkedMapOf<String, String>()
                        var totalBytes = 0
                        val keys = changesJson.keys()
                        while (keys.hasNext()) {
                            val filePath = keys.next()
                            val source = changesJson.optString(filePath)
                            val bytes = source.toByteArray(Charsets.UTF_8).size
                            require(source.isNotEmpty() && bytes <= MAX_CANDIDATE_FILE_BYTES) {
                                "github_candidate_file_size_invalid"
                            }
                            totalBytes += bytes
                            require(totalBytes <= MAX_CANDIDATE_TOTAL_BYTES) {
                                "github_candidate_total_size_invalid"
                            }
                            changes[filePath] = source
                        }
                        val result = client.publishCandidate(
                            taskId = taskId, title = title, body = body, changes = changes,
                            baseBranch = baseBranch, allowWorkflowChanges = allowWorkflowChanges
                        )
                        store.recordClaudeCreatedCandidate(result.branch, result.number)
                        JSONObject()
                            .put("branch", result.branch)
                            .put("commit_sha", result.commitSha)
                            .put("pull_request_number", result.number)
                            .put("pull_request_url", result.url)
                            .put("merged", false)
                            .put("release_published", false)
                        }
                    }
                }
                else -> throw IllegalArgumentException("claude_github_operation_not_supported")
            }
        }

    private const val MAX_FILE_RESPONSE_CHARS = 12 * 1024
    private const val MAX_TEXT_RESPONSE_CHARS = 12 * 1024
    private const val MAX_CANDIDATE_FILE_BYTES = 1024 * 1024
    private const val MAX_CANDIDATE_TOTAL_BYTES = 5 * 1024 * 1024
    private const val MAX_EDIT_INSTRUCTION_BYTES = 24 * 1024
}
