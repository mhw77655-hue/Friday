package ai.friday.assistant.claude

import android.content.Context
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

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
                        val range = client.readSourceFileRange(
                            path = path,
                            ref = ref,
                            startLine = args.optInt("start_line", -1),
                            endLine = args.optInt("end_line", -1)
                        )
                        range.put("path", path).put("ref", ref)
                    } else {
                        val source = client.readSourceFile(path, ref)
                        require(source.length <= MAX_FILE_RESPONSE_CHARS) { "github_file_response_too_large" }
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

    private const val MAX_FILE_RESPONSE_CHARS = 48 * 1024
    private const val MAX_TEXT_RESPONSE_CHARS = 48 * 1024
    private const val MAX_CANDIDATE_FILE_BYTES = 1024 * 1024
    private const val MAX_CANDIDATE_TOTAL_BYTES = 5 * 1024 * 1024
    private const val MAX_EDIT_INSTRUCTION_BYTES = 24 * 1024
}
