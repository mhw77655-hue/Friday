package ai.friday.assistant.claude

import android.content.Context
import ai.friday.assistant.business.BusinessSiteArtifactStore
import ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient
import ai.friday.assistant.livecontrol.FridayLiveControlStore
import android.net.Uri
import android.util.AtomicFile
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import java.io.File
import java.io.InputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Owner grants for Claude are separate from Friday's existing ChatGPT/engineering grants. */
internal class ClaudeCompanionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("claude_companion_permissions", Context.MODE_PRIVATE)

    fun isEnabled() = prefs.getBoolean("enabled", false)
    fun setEnabled(value: Boolean) { check(prefs.edit().putBoolean("enabled", value).commit()) }
    fun isObsidianReadEnabled() = prefs.getBoolean("obsidian_read", false)
    fun setObsidianReadEnabled(value: Boolean) { check(prefs.edit().putBoolean("obsidian_read", value).commit()) }
    fun isObsidianWriteEnabled() = prefs.getBoolean("obsidian_write", false)
    fun setObsidianWriteEnabled(value: Boolean) { check(prefs.edit().putBoolean("obsidian_write", value).commit()) }
    fun isSkillImportEnabled() = prefs.getBoolean("skill_import", false)
    fun setSkillImportEnabled(value: Boolean) { check(prefs.edit().putBoolean("skill_import", value).commit()) }
    fun isBusinessReadEnabled() = prefs.getBoolean("business_read", false)
    fun setBusinessReadEnabled(value: Boolean) { check(prefs.edit().putBoolean("business_read", value).commit()) }
    fun isBusinessWriteEnabled() = prefs.getBoolean("business_write", false)
    fun setBusinessWriteEnabled(value: Boolean) { check(prefs.edit().putBoolean("business_write", value).commit()) }

    fun isGitHubReadEnabled() = prefs.getBoolean("github_read", false)
    fun setGitHubReadEnabled(value: Boolean) { check(prefs.edit().putBoolean("github_read", value).commit()) }
    fun isGitHubWriteEnabled() = prefs.getBoolean("github_write", false)
    fun setGitHubWriteEnabled(value: Boolean) { check(prefs.edit().putBoolean("github_write", value).commit()) }
    fun isGitHubWorkflowWriteEnabled() = prefs.getBoolean("github_workflow_write", false)
    fun setGitHubWorkflowWriteEnabled(value: Boolean) { check(prefs.edit().putBoolean("github_workflow_write", value).commit()) }
    fun approvedGitHubRepositories(): Set<String> =
        (prefs.getStringSet("github_approved_repositories", emptySet()) ?: emptySet()) + GitHubDevelopmentRepositoryClient.REPOSITORY
    fun approveGitHubRepository(repository: String) {
        require(repository.matches(Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}"))) {
            "github_repository_name_invalid"
        }
        val approved = approvedGitHubRepositories().toMutableSet().apply { add(repository) }
        check(prefs.edit().putStringSet("github_approved_repositories", approved).commit())
    }
    fun revokeGitHubRepository(repository: String) {
        require(repository != GitHubDevelopmentRepositoryClient.REPOSITORY) { "github_primary_repository_cannot_be_revoked" }
        val approved = approvedGitHubRepositories().toMutableSet().apply { remove(repository) }
        check(prefs.edit().putStringSet("github_approved_repositories", approved).commit())
    }
    fun isGitHubRepositoryApproved(repository: String): Boolean =
        repository in approvedGitHubRepositories()
    fun recordClaudeCreatedBranch(branch: String) {
        require(branch.startsWith("claude/") || branch.startsWith("friday/candidate/"))
        val branches = prefs.getStringSet("github_claude_created_branches", emptySet())?.toMutableSet() ?: mutableSetOf()
        branches += branch
        check(prefs.edit().putStringSet("github_claude_created_branches", branches).commit()) {
            "github_candidate_provenance_persist_failed"
        }
    }
    fun recordClaudeCreatedPullRequest(pullRequestNumber: Int) {
        require(pullRequestNumber > 0)
        val pulls = prefs.getStringSet("github_claude_created_pulls", emptySet())?.toMutableSet() ?: mutableSetOf()
        pulls += pullRequestNumber.toString()
        check(prefs.edit().putStringSet("github_claude_created_pulls", pulls).commit()) {
            "github_candidate_provenance_persist_failed"
        }
    }
    fun recordClaudeCreatedCandidate(branch: String, pullRequestNumber: Int) {
        require(pullRequestNumber > 0)
        // The candidate branch is definitely created by this operation. The PR
        // may have pre-existed, so do not claim PR ownership without creation evidence.
        recordClaudeCreatedBranch(branch)
    }
    fun isClaudeCreatedBranch(branch: String): Boolean =
        branch in (prefs.getStringSet("github_claude_created_branches", emptySet()) ?: emptySet())
    fun isClaudeCreatedPullRequest(number: Int): Boolean =
        number > 0 && number.toString() in
            (prefs.getStringSet("github_claude_created_pulls", emptySet()) ?: emptySet())
    fun forgetClaudeCreatedBranch(branch: String) {
        val branches = prefs.getStringSet("github_claude_created_branches", emptySet())?.toMutableSet() ?: mutableSetOf()
        branches.remove(branch)
        check(prefs.edit().putStringSet("github_claude_created_branches", branches).commit())
    }
    fun forgetClaudeCreatedPullRequest(number: Int) {
        val pulls = prefs.getStringSet("github_claude_created_pulls", emptySet())?.toMutableSet() ?: mutableSetOf()
        pulls.remove(number.toString())
        check(prefs.edit().putStringSet("github_claude_created_pulls", pulls).commit())
    }
    fun pendingGitHubMerges(): List<PendingGitHubMerge> =
        (prefs.getStringSet("github_pending_merges", emptySet()) ?: emptySet())
            .mapNotNull { raw -> runCatching { PendingGitHubMerge.fromJson(JSONObject(raw)) }.getOrNull() }
            .sortedBy { it.requestedAt }
    fun addPendingGitHubMerge(
        repository: String, number: Int, title: String, baseBranch: String, headSha: String
    ) {
        require(isGitHubRepositoryApproved(repository) && number > 0 &&
            headSha.matches(Regex("^[0-9a-f]{40}$")) && baseBranch.isNotBlank())
        val updated = pendingGitHubMerges().filterNot {
            it.repository == repository && it.number == number
        }.toMutableList()
        updated += PendingGitHubMerge(repository, number, title.take(180), baseBranch, headSha, System.currentTimeMillis())
        val serialized = updated.map { it.toJson().toString() }.toSet()
        check(prefs.edit().putStringSet("github_pending_merges", serialized).commit()) {
            "github_merge_approval_queue_persist_failed"
        }
    }
    fun removePendingGitHubMerge(repository: String, number: Int) {
        val serialized = pendingGitHubMerges().filterNot {
            it.repository == repository && it.number == number
        }.map { it.toJson().toString() }.toSet()
        check(prefs.edit().putStringSet("github_pending_merges", serialized).commit()) {
            "github_merge_approval_queue_persist_failed"
        }
    }
    fun isFridayMemoryReadEnabled() = prefs.getBoolean("friday_memory_read", false)
    fun setFridayMemoryReadEnabled(value: Boolean) { check(prefs.edit().putBoolean("friday_memory_read", value).commit()) }
    fun isFridayMemoryWriteEnabled() = prefs.getBoolean("friday_memory_write", false)
    fun setFridayMemoryWriteEnabled(value: Boolean) { check(prefs.edit().putBoolean("friday_memory_write", value).commit()) }
    fun isFridayUiEnabled() = prefs.getBoolean("friday_ui", false)
    fun setFridayUiEnabled(value: Boolean) { check(prefs.edit().putBoolean("friday_ui", value).commit()) }
    fun isFridayDeviceInspectionEnabled() = prefs.getBoolean("friday_device_inspection", false)
    fun setFridayDeviceInspectionEnabled(value: Boolean) { check(prefs.edit().putBoolean("friday_device_inspection", value).commit()) }
    fun isRemoteTabletEnabled() = prefs.getBoolean("remote_tablet", false)
    fun setRemoteTabletEnabled(value: Boolean) { check(prefs.edit().putBoolean("remote_tablet", value).commit()) }
    fun isFridayModelControlEnabled() = prefs.getBoolean("friday_model_control", false)
    fun setFridayModelControlEnabled(value: Boolean) { check(prefs.edit().putBoolean("friday_model_control", value).commit()) }
    fun isFridayBuilderEnabled() = prefs.getBoolean("friday_builder", false)
    fun setFridayBuilderEnabled(value: Boolean) { check(prefs.edit().putBoolean("friday_builder", value).commit()) }

    fun allows(operation: String, args: JSONObject = JSONObject()): Boolean =
        ClaudeCompanionPolicy.allows(
            ClaudeCompanionGrantSnapshot(
                enabled = isEnabled(),
                obsidianRead = isObsidianReadEnabled(),
                obsidianWrite = isObsidianWriteEnabled(),
                skillImport = isSkillImportEnabled(),
                businessRead = isBusinessReadEnabled(),
                businessWrite = isBusinessWriteEnabled(),
                githubRead = isGitHubReadEnabled(),
                githubWrite = isGitHubWriteEnabled(),
                githubWorkflowWrite = isGitHubWorkflowWriteEnabled(),
                memoryRead = isFridayMemoryReadEnabled(),
                memoryWrite = isFridayMemoryWriteEnabled(),
                fridayUi = isFridayUiEnabled(),
                deviceInspection = isFridayDeviceInspectionEnabled(),
                remoteTablet = isRemoteTabletEnabled(),
                modelControl = isFridayModelControlEnabled(),
                builder = isFridayBuilderEnabled()
            ),
            operation,
            args
        )

    fun vaultTreeUri(): Uri? = prefs.getString("vault_tree_uri", null)?.let(Uri::parse)
    fun saveVaultTreeUri(uri: Uri) { check(prefs.edit().putString("vault_tree_uri", uri.toString()).commit()) }
    fun clearVaultTreeUri() { check(prefs.edit().remove("vault_tree_uri").commit()) }
}

internal data class PendingGitHubMerge(
    val repository: String,
    val number: Int,
    val title: String,
    val baseBranch: String,
    val headSha: String,
    val requestedAt: Long
) {
    fun toJson() = JSONObject().put("repository", repository).put("number", number)
        .put("title", title).put("base_branch", baseBranch).put("head_sha", headSha)
        .put("requested_at", requestedAt)

    companion object {
        fun fromJson(value: JSONObject) = PendingGitHubMerge(
            repository = value.getString("repository"),
            number = value.getInt("number"),
            title = value.optString("title"),
            baseBranch = value.getString("base_branch"),
            headSha = value.getString("head_sha"),
            requestedAt = value.optLong("requested_at")
        )
    }
}

internal data class ClaudeCompanionGrantSnapshot(
    val enabled: Boolean = false,
    val obsidianRead: Boolean = false,
    val obsidianWrite: Boolean = false,
    val skillImport: Boolean = false,
    val businessRead: Boolean = false,
    val businessWrite: Boolean = false,
    val githubRead: Boolean = false,
    val githubWrite: Boolean = false,
    val githubWorkflowWrite: Boolean = false,
    val memoryRead: Boolean = false,
    val memoryWrite: Boolean = false,
    val fridayUi: Boolean = false,
    val deviceInspection: Boolean = false,
    val remoteTablet: Boolean = false,
    val modelControl: Boolean = false,
    val builder: Boolean = false
)

internal object ClaudeCompanionPolicy {
    fun allows(
        grants: ClaudeCompanionGrantSnapshot,
        operation: String,
        args: JSONObject = JSONObject()
    ): Boolean {
        if (!grants.enabled) return false
        return when (operation) {
            "claude.obsidian.status", "claude.skills.list", "claude.skills.read" -> true
            "claude.obsidian.list", "claude.obsidian.search", "claude.obsidian.read" -> grants.obsidianRead
            "claude.obsidian.create", "claude.obsidian.update" -> grants.obsidianWrite
            "claude.skills.import", "claude.skills.bundle.import" -> grants.skillImport
            "claude.skills.bundle.list_files", "claude.skills.bundle.read_file",
            "claude.skills.bundle.export" -> true
            "claude.business.snapshot",
            "claude.business.site_file.list", "claude.business.site_file.read",
            "claude.business.site.preview", "claude.business.site.export" -> grants.businessRead
            "claude.business.lead.create", "claude.business.site.create", "claude.business.site.create_draft",
            "claude.business.message.create_draft", "claude.business.followup.schedule",
            "claude.business.payment.record_pending", "claude.business.site_content.create_draft",
            "claude.business.site_file.write", "claude.business.site_file.attach_inbox_media",
            "claude.business.site_file.delete" -> grants.businessWrite
            "claude.github.status", "claude.github.tree", "claude.github.read_file",
            "claude.github.read_commit", "claude.github.inventory",
            "claude.github.issues.list", "claude.github.issues.read",
            "claude.github.pulls.list", "claude.github.pulls.read", "claude.github.actions.runs",
            "claude.github.actions.jobs", "claude.github.actions.logs" -> grants.githubRead
            "claude.github.api" -> when (args.optString("method")) {
                "GET" -> grants.githubRead
                "POST" -> grants.githubRead && grants.githubWrite &&
                    (!args.optString("endpoint").startsWith("actions/") || grants.githubWorkflowWrite)
                else -> false
            }
            "claude.github.share.list" -> grants.githubRead && grants.businessRead
            "claude.github.share.commit" -> grants.githubRead && grants.githubWrite && grants.businessRead
            "claude.github.branches.create", "claude.github.branches.delete", "claude.github.issues.create",
            "claude.github.issues.comment", "claude.github.pulls.create",
            "claude.github.pulls.comment", "claude.github.pulls.close",
            "claude.github.pulls.merge.request", "claude.github.actions.rerun",
            "claude.github.actions.dispatch_build", "claude.github.candidate.copy_file",
            "claude.github.candidate.save_url" -> grants.githubRead && grants.githubWrite
            "claude.github.candidate.create" -> {
                val requiresWorkflowGrant = args.has("patch_base64") ||
                    args.optBoolean("allow_workflow_changes", false)
                grants.githubRead && grants.githubWrite &&
                    (!requiresWorkflowGrant || grants.githubWorkflowWrite)
            }
            "claude.friday.memory.query", "claude.friday.memory.history" -> grants.memoryRead
            "claude.friday.memory.add_fact" -> grants.memoryWrite
            "claude.friday.ui.snapshot" -> grants.fridayUi
            "claude.friday.ui.act" -> if (
                args.optString("action") == "remote_tablet_status" ||
                args.optString("action") == "remote_tablet_batch"
            ) grants.remoteTablet else grants.fridayUi
            "claude.friday.device.packages.scan", "claude.friday.device.packages.page",
            "claude.friday.runtime.refresh_inventory" -> grants.deviceInspection
            "claude.friday.remote_tablet.status", "claude.friday.remote_tablet.batch" -> grants.remoteTablet
            "claude.friday.models.set_active_provider", "claude.friday.models.load_model",
            "claude.friday.models.unload_model", "claude.friday.models.refresh_health" -> grants.modelControl
            "claude.friday.builder.kick" -> grants.builder
            else -> operation.startsWith("claude.friday.")
        }
    }
}

internal object ClaudeVaultPathPolicy {
    fun segments(path: String, allowRoot: Boolean = false): List<String> {
        val value = path.trim()
        if (value.isEmpty()) {
            require(allowRoot) { "obsidian_path_required" }
            return emptyList()
        }
        require(!value.startsWith("/") && !value.endsWith("/") && '\\' !in value) {
            "obsidian_path_invalid"
        }
        val parts = value.split('/')
        require(parts.size <= 12 && parts.all { part ->
            part.isNotBlank() && part != "." && part != ".." &&
                !part.startsWith(".") && part.length <= 120 &&
                part.none { character -> character.isISOControl() || character == ':' }
        }) { "obsidian_path_invalid" }
        return parts
    }

    fun markdownPath(path: String): List<String> =
        segments(path).also { parts ->
            require(parts.last().endsWith(".md", ignoreCase = true)) { "obsidian_markdown_only" }
        }
}

/** Per-provider authorization for one owner-selected vault location. */
internal data class ObsidianVaultAccess(
    val connectionEnabled: Boolean,
    val readEnabled: Boolean,
    val writeEnabled: Boolean
)

/** SAF-backed access stays inside the exact vault tree selected by the owner. */
internal object ClaudeObsidianVault {
    private const val MAX_NOTE_BYTES = 20 * 1024
    private const val MAX_WRITE_BYTES = 16 * 1024
    private const val MAX_SEARCH_FILES = 200
    private const val MAX_SEARCH_BYTES = 8 * 1024 * 1024

    fun status(context: Context, access: ObsidianVaultAccess): JSONObject {
        val app = context.applicationContext
        val uri = ClaudeCompanionStore(app).vaultTreeUri()
        val persisted = uri?.let { value ->
            app.contentResolver.persistedUriPermissions.filter { it.uri == value }
        }.orEmpty()
        val root = uri?.let { DocumentFile.fromTreeUri(app, it) }
        return JSONObject()
            .put("configured", root?.isDirectory == true && persisted.any { it.isReadPermission })
            .put("vault_name", root?.name ?: JSONObject.NULL)
            .put("read_permission_persisted", persisted.any { it.isReadPermission })
            .put("write_permission_persisted", persisted.any { it.isWritePermission })
            .put("connection_enabled", access.connectionEnabled)
            .put("read_consent", access.readEnabled)
            .put("write_consent", access.writeEnabled)
            .put("scope", "selected_vault_markdown_notes_only")
            .put("obsidian_config_files_exposed", false)
    }

    fun list(context: Context, path: String, limit: Int, access: ObsidianVaultAccess): JSONObject {
        require(limit in 1..50) { "obsidian_limit_invalid" }
        val directory = resolveDirectory(requireReadRoot(context, access), ClaudeVaultPathPolicy.segments(path, true))
        val base = path.trim().trimEnd('/')
        val visible = directory.listFiles().filter { isVisible(it.name) &&
            (it.isDirectory || it.name.orEmpty().endsWith(".md", true))
        }.sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name.orEmpty().lowercase() })
        val items = visible.take(limit)
        return JSONObject().put("path", base).put("count", items.size)
            .put("truncated", visible.size > items.size)
            .put("entries", JSONArray().apply {
                items.forEach { item ->
                    val name = item.name ?: return@forEach
                    put(JSONObject()
                        .put("name", name)
                        .put("path", if (base.isEmpty()) name else base + "/" + name)
                        .put("type", if (item.isDirectory) "directory" else "markdown")
                        .put("size_bytes", if (item.isFile) item.length().coerceAtLeast(0L) else JSONObject.NULL))
                }
            })
    }

    fun search(context: Context, query: String, path: String, limit: Int, access: ObsidianVaultAccess): JSONObject {
        val needle = query.trim()
        require(needle.length in 1..120 && limit in 1..20) { "obsidian_search_arguments_invalid" }
        val start = resolveDirectory(requireReadRoot(context, access), ClaudeVaultPathPolicy.segments(path, true))
        val queue = ArrayDeque<Triple<DocumentFile, String, Int>>()
        queue.add(Triple(start, path.trim().trimEnd('/'), 0))
        val matches = JSONArray()
        var filesScanned = 0
        var bytesScanned = 0
        while (queue.isNotEmpty() && filesScanned < MAX_SEARCH_FILES &&
            bytesScanned < MAX_SEARCH_BYTES && matches.length() < limit
        ) {
            val (directory, relative, depth) = queue.removeFirst()
            if (depth > 8) continue
            for (child in directory.listFiles().filter { isVisible(it.name) }
                .sortedBy { it.name.orEmpty().lowercase() }) {
                if (matches.length() >= limit || filesScanned >= MAX_SEARCH_FILES ||
                    bytesScanned >= MAX_SEARCH_BYTES
                ) break
                val name = child.name ?: continue
                val childPath = if (relative.isEmpty()) name else relative + "/" + name
                if (child.isDirectory) {
                    queue.add(Triple(child, childPath, depth + 1))
                } else if (child.isFile && name.endsWith(".md", true)) {
                    filesScanned++
                    val budget = (MAX_SEARCH_BYTES - bytesScanned).coerceAtMost(MAX_NOTE_BYTES)
                    val bytes = readDocument(context, child, budget)
                    bytesScanned += bytes.size
                    val line = String(bytes, Charsets.UTF_8).lineSequence()
                        .firstOrNull { it.contains(needle, ignoreCase = true) }
                    if (line != null) matches.put(JSONObject()
                        .put("path", childPath).put("snippet", line.trim().take(240)))
                }
            }
        }
        return JSONObject().put("query", needle).put("matches", matches)
            .put("files_scanned", filesScanned).put("bytes_scanned", bytesScanned)
            .put("truncated", queue.isNotEmpty() || filesScanned >= MAX_SEARCH_FILES || bytesScanned >= MAX_SEARCH_BYTES)
    }

    fun read(
        context: Context,
        path: String,
        access: ObsidianVaultAccess,
        maxBytes: Int = MAX_NOTE_BYTES
    ): JSONObject {
        require(maxBytes in 1..MAX_NOTE_BYTES) { "obsidian_read_limit_invalid" }
        val parts = ClaudeVaultPathPolicy.markdownPath(path)
        val file = resolveFile(requireReadRoot(context, access), parts)
        require(file.isFile) { "obsidian_note_not_found" }
        val bytes = readDocument(context, file, maxBytes)
        return JSONObject().put("path", parts.joinToString("/"))
            .put("content", String(bytes, Charsets.UTF_8))
            .put("truncated", file.length() > bytes.size || bytes.size == maxBytes)
            .put("size_bytes_read", bytes.size)
    }

    fun create(context: Context, path: String, content: String, access: ObsidianVaultAccess) =
        write(context, path, content, true, access)
    fun update(context: Context, path: String, content: String, access: ObsidianVaultAccess) =
        write(context, path, content, false, access)

    private fun write(
        context: Context,
        path: String,
        content: String,
        createOnly: Boolean,
        access: ObsidianVaultAccess
    ): JSONObject {
        val app = context.applicationContext
        val data = content.toByteArray(Charsets.UTF_8)
        require(data.isNotEmpty() && data.size <= MAX_WRITE_BYTES) { "obsidian_content_invalid" }
        val parts = ClaudeVaultPathPolicy.markdownPath(path)
        val parent = resolveDirectory(requireWriteRoot(app, access), parts.dropLast(1), create = true)
        val name = parts.last()
        val matches = parent.listFiles().filter { it.name == name }
        require(matches.size <= 1) { "obsidian_duplicate_name" }
        val existing = matches.singleOrNull()
        if (createOnly) require(existing == null) { "obsidian_note_already_exists" }
        else require(existing?.isFile == true) { "obsidian_note_not_found" }
        val target = existing ?: parent.createFile("text/markdown", name)
            ?: throw IllegalStateException("obsidian_create_failed")
        val stream = app.contentResolver.openOutputStream(target.uri, "wt")
            ?: throw IllegalStateException("obsidian_write_unavailable")
        stream.use { it.write(data); it.flush() }
        return JSONObject().put("path", parts.joinToString("/")).put("written", true)
            .put("operation", if (createOnly) "created" else "updated").put("bytes_written", data.size)
    }

    private fun requireReadRoot(context: Context, access: ObsidianVaultAccess): DocumentFile {
        val app = context.applicationContext
        require(access.connectionEnabled) { "obsidian_actor_connection_disabled" }
        require(access.readEnabled) { "obsidian_read_consent_required" }
        val uri = ClaudeCompanionStore(app).vaultTreeUri()
            ?: throw IllegalStateException("obsidian_vault_not_selected")
        require(app.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }) {
            "obsidian_read_permission_missing"
        }
        return requireNotNull(DocumentFile.fromTreeUri(app, uri)).also {
            require(it.isDirectory) { "obsidian_vault_unavailable" }
        }
    }

    private fun requireWriteRoot(context: Context, access: ObsidianVaultAccess): DocumentFile {
        val app = context.applicationContext
        require(access.connectionEnabled) { "obsidian_actor_connection_disabled" }
        require(access.readEnabled && access.writeEnabled) { "obsidian_write_consent_required" }
        val uri = ClaudeCompanionStore(app).vaultTreeUri()
            ?: throw IllegalStateException("obsidian_vault_not_selected")
        require(app.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }) {
            "obsidian_write_permission_missing"
        }
        return requireNotNull(DocumentFile.fromTreeUri(app, uri)).also {
            require(it.isDirectory) { "obsidian_vault_unavailable" }
        }
    }

    private fun resolveDirectory(root: DocumentFile, parts: List<String>, create: Boolean = false): DocumentFile {
        var current = root
        parts.forEach { part ->
            val matches = current.listFiles().filter { it.name == part }
            require(matches.size <= 1) { "obsidian_duplicate_name" }
            val found = matches.singleOrNull()
            current = if (found == null && create) {
                current.createDirectory(part) ?: throw IllegalStateException("obsidian_create_directory_failed")
            } else requireNotNull(found) { "obsidian_directory_not_found" }
            require(current.isDirectory) { "obsidian_path_not_directory" }
        }
        return current
    }

    private fun resolveFile(root: DocumentFile, parts: List<String>): DocumentFile {
        val parent = resolveDirectory(root, parts.dropLast(1))
        val matches = parent.listFiles().filter { it.name == parts.last() }
        require(matches.size <= 1) { "obsidian_duplicate_name" }
        return requireNotNull(matches.singleOrNull()) { "obsidian_note_not_found" }
    }

    private fun isVisible(name: String?): Boolean =
        !name.isNullOrBlank() && !name.startsWith(".") && name != "."

    private fun readDocument(context: Context, document: DocumentFile, maximum: Int): ByteArray {
        require(maximum > 0) { "obsidian_search_budget_exhausted" }
        val input = context.contentResolver.openInputStream(document.uri)
            ?: throw IllegalStateException("obsidian_read_unavailable")
        return input.use { readAtMost(it, maximum) }
    }

    private fun readAtMost(input: InputStream, maximum: Int): ByteArray {
        val output = ByteArrayOutputStream(minOf(maximum, 16 * 1024))
        val buffer = ByteArray(8 * 1024)
        var remaining = maximum
        while (remaining > 0) {
            val count = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (count < 0) break
            output.write(buffer, 0, count)
            remaining -= count
        }
        return output.toByteArray()
    }
}

/**
 * Provider-neutral Obsidian gateway. The selected SAF vault URI is shared,
 * but each provider's read/write consent remains independent.
 */
internal object SharedObsidianVaultOperations {
    suspend fun execute(
        context: Context,
        actor: String,
        operation: String,
        args: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        require(actor == "CHATGPT" || actor == "ANTIGRAVITY" || actor == "GEMINI") { "obsidian_actor_invalid" }
        val store = FridayLiveControlStore(context)
        val access = when (actor) {
            "ANTIGRAVITY" -> ObsidianVaultAccess(
                connectionEnabled = store.isEnabled(),
                readEnabled = store.isAntigravityVaultReadEnabled(),
                writeEnabled = store.isAntigravityVaultWriteEnabled()
            )
            "GEMINI" -> ObsidianVaultAccess(
                connectionEnabled = store.isEnabled(),
                readEnabled = store.isGeminiVaultReadEnabled(),
                writeEnabled = store.isGeminiVaultWriteEnabled()
            )
            else -> ObsidianVaultAccess(
                connectionEnabled = store.isEnabled(),
                readEnabled = store.isSharedVaultReadEnabled(),
                writeEnabled = store.isSharedVaultWriteEnabled()
            )
        }
        fun only(vararg allowed: String) {
            val accepted = allowed.toSet()
            require(args.keys().asSequence().all { it in accepted }) { "obsidian_argument_keys_invalid" }
        }
        fun text(key: String, maximum: Int, required: Boolean = true): String {
            val value = args.opt(key)
            if (value == null || value == JSONObject.NULL) {
                require(!required) { "obsidian_${key}_required" }
                return ""
            }
            require(value is String && value.length <= maximum && (!required || value.isNotBlank())) {
                "obsidian_${key}_invalid"
            }
            return value
        }
        fun integer(key: String, default: Int, minimum: Int, maximum: Int): Int {
            val value = if (args.has(key)) args.opt(key) else default
            require(value is Number && value.toDouble() % 1.0 == 0.0 &&
                value.toInt() in minimum..maximum) { "obsidian_${key}_invalid" }
            return (value as Number).toInt()
        }
        when (operation) {
            "vault.status" -> {
                only()
                require(access.connectionEnabled) { "obsidian_actor_connection_disabled" }
                require(access.readEnabled) { "obsidian_read_consent_required" }
                ClaudeObsidianVault.status(context, access)
            }
            "vault.list" -> {
                only("path", "limit")
                ClaudeObsidianVault.list(
                    context,
                    text("path", 500, required = false),
                    integer("limit", 20, 1, 50),
                    access
                )
            }
            "vault.search" -> {
                only("query", "path", "limit")
                ClaudeObsidianVault.search(
                    context,
                    text("query", 120),
                    text("path", 500, required = false),
                    integer("limit", 10, 1, 20),
                    access
                )
            }
            "vault.read" -> {
                only("path")
                ClaudeObsidianVault.read(context, text("path", 500), access, maxBytes = 16 * 1024)
            }
            "vault.create", "vault.update" -> {
                only("path", "content")
                require(access.writeEnabled) { "obsidian_write_consent_required" }
                val path = text("path", 500)
                val content = text("content", 16 * 1024)
                if (operation == "vault.create") ClaudeObsidianVault.create(context, path, content, access)
                else ClaudeObsidianVault.update(context, path, content, access)
            }
            else -> throw IllegalArgumentException("obsidian_operation_not_allowlisted")
        }
    }
}

internal data class ClaudeGitHubRepository(val owner: String, val repository: String)

/** branch == null means the repository's default branch; path == null means the whole repository or branch. */
internal data class ClaudeGitHubSkillSource(
    val repository: ClaudeGitHubRepository,
    val branch: String?,
    val path: String?,
    val isFile: Boolean
)

internal object ClaudeSkillImportPolicy {
    private val OWNER = Regex("^[A-Za-z0-9_.-]{1,39}$")
    private val REPOSITORY = Regex("^[A-Za-z0-9_.-]{1,100}$")
    private val BRANCH = Regex("^[A-Za-z0-9._-]{1,80}$")
    private val SEGMENT = Regex("^[A-Za-z0-9_][A-Za-z0-9_.-]{0,119}$")

    fun isSafeBranch(value: String): Boolean = BRANCH.matches(value)

    /**
     * Accepts https://github.com/owner/repo, .../tree/<branch>[/<folder>] and
     * .../blob/<branch>/<folder>/SKILL.md. Branch names that contain a slash are not supported.
     */
    fun parseSource(input: String): ClaudeGitHubSkillSource {
        val uri = runCatching { URI(input.trim()) }.getOrNull()
            ?: throw IllegalArgumentException("skill_github_url_invalid")
        require(uri.scheme.equals("https", true) && uri.host.equals("github.com", true) &&
            uri.port == -1 && uri.rawUserInfo == null &&
            uri.rawQuery == null && uri.rawFragment == null
        ) { "skill_github_url_invalid" }
        val parts = (uri.rawPath ?: "").trim('/').split('/')
        require(parts.size >= 2 && parts.none { it.isEmpty() || it == "." || it == ".." } &&
            parts[0].matches(OWNER)
        ) { "skill_github_url_invalid" }
        if (parts.size == 2) {
            val repository = parts[1].removeSuffix(".git")
            require(repository.matches(REPOSITORY)) { "skill_github_repository_url_required" }
            return ClaudeGitHubSkillSource(ClaudeGitHubRepository(parts[0], repository), null, null, false)
        }
        require(parts[1].matches(REPOSITORY) && parts.size >= 4 &&
            (parts[2] == "tree" || parts[2] == "blob")
        ) { "skill_github_url_unsupported" }
        require(parts[3].matches(BRANCH)) { "skill_github_branch_unsupported" }
        val rest = parts.drop(4)
        require(rest.size <= 11 && rest.all { it.matches(SEGMENT) } &&
            rest.joinToString("/").length <= 400
        ) { "skill_github_path_invalid" }
        val isFile = parts[2] == "blob"
        if (isFile) require(rest.isNotEmpty() && rest.last() == "SKILL.md") {
            "skill_github_blob_must_be_skill_md"
        }
        return ClaudeGitHubSkillSource(
            ClaudeGitHubRepository(parts[0], parts[1]), parts[3],
            rest.joinToString("/").ifEmpty { null }, isFile
        )
    }

    fun skillName(path: String, repository: String): String =
        path.removeSuffix("SKILL.md").trimEnd('/').substringAfterLast('/').ifBlank { repository }

    fun parseRepositoryUrl(input: String): ClaudeGitHubRepository {
        val uri = runCatching { URI(input.trim()) }.getOrNull()
            ?: throw IllegalArgumentException("skill_github_url_invalid")
        require(uri.scheme.equals("https", true) && uri.host.equals("github.com", true) &&
            uri.rawQuery == null && uri.rawFragment == null
        ) { "skill_github_url_invalid" }
        val parts = uri.path.trim('/').removeSuffix(".git").split('/')
        require(parts.size == 2 &&
            parts[0].matches(Regex("^[A-Za-z0-9_.-]{1,39}$")) &&
            parts[1].matches(Regex("^[A-Za-z0-9_.-]{1,100}$")) &&
            parts.none { it == "." || it == ".." }
        ) { "skill_github_repository_url_required" }
        return ClaudeGitHubRepository(parts[0], parts[1])
    }

    fun safeSkillPath(path: String): Boolean {
        val parts = path.split('/')
        return path.length <= 400 && '\\' !in path && parts.size in 1..12 &&
            parts.last() == "SKILL.md" &&
            parts.all { it.isNotBlank() && it != "." && it != ".." &&
                !it.startsWith(".") && it.none { character -> character.isISOControl() } }
    }

    fun stableId(owner: String, repository: String, path: String, branch: String): String {
        val input = "$owner/$repository@$branch:$path"
        return MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(24)
    }
}

/** Imports SKILL.md instruction files only. No repository code, binaries, hooks or MCP server is executed. */
internal class ClaudeSkillLibrary(context: Context) {
    private val app = context.applicationContext
    private val root = File(app.filesDir, "claude-skills")
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()

    suspend fun importFromGitHub(url: String): JSONObject = withContext(Dispatchers.IO) {
        val source = ClaudeSkillImportPolicy.parseSource(url)
        val repo = source.repository
        val api = "https://api.github.com/repos/" + repo.owner + "/" + repo.repository
        val branch = source.branch ?: defaultBranch(api)
        val preloaded = LinkedHashMap<String, String>()
        var treeSha = ""
        var skippedCount = 0
        val paths: List<String>
        if (source.isFile) {
            paths = listOf(requireNotNull(source.path) { "skill_github_path_invalid" })
        } else {
            // A folder link to one skill needs no repository tree: try its SKILL.md directly first.
            val folderSkill = source.path?.let { it + "/" + SKILL }
            val folderBody = folderSkill
                ?.takeIf { ClaudeSkillImportPolicy.safeSkillPath(it) }
                ?.let { getRawOrNull(rawUrl(repo, branch, it)) }
            if (folderSkill != null && folderBody != null) {
                preloaded[folderSkill] = folderBody
                paths = listOf(folderSkill)
            } else {
                val tree = JSONObject(getText(api + "/git/trees/" + branch + "?recursive=1", 5 * 1024 * 1024))
                require(!tree.optBoolean("truncated", true)) { "skill_repository_tree_truncated" }
                treeSha = tree.optString("sha")
                val prefix = source.path?.let { it + "/" }
                val entries = tree.optJSONArray("tree") ?: JSONArray()
                val all = buildList {
                    for (index in 0 until entries.length()) {
                        val item = entries.optJSONObject(index) ?: continue
                        val path = item.optString("path")
                        if (item.optString("type") == "blob" &&
                            item.optLong("size", Long.MAX_VALUE) in 1..MAX_SKILL_BYTES.toLong() &&
                            (prefix == null || path.startsWith(prefix)) &&
                            ClaudeSkillImportPolicy.safeSkillPath(path)
                        ) add(path)
                    }
                }.sorted()
                skippedCount = (all.size - MAX_SKILLS_PER_IMPORT).coerceAtLeast(0)
                paths = all.take(MAX_SKILLS_PER_IMPORT)
            }
        }
        require(paths.isNotEmpty()) { "skill_repository_contains_no_compatible_skill_md" }
        val installed = JSONArray()
        paths.forEach { path ->
            val body = preloaded[path] ?: getText(rawUrl(repo, branch, path), MAX_SKILL_BYTES)
            require(body.isNotBlank()) { "skill_content_empty" }
            val id = ClaudeSkillImportPolicy.stableId(repo.owner, repo.repository, path, branch)
            val name = ClaudeSkillImportPolicy.skillName(path, repo.repository)
            saveSkill(id, name, repo, path, branch, treeSha, body)
            installed.put(JSONObject().put("id", id).put("name", name)
                .put("repository", repo.owner + "/" + repo.repository).put("path", path))
        }
        JSONObject().put("installed_count", installed.length()).put("skills", installed)
            .put("branch", branch).put("skipped_count", skippedCount)
            .put("code_executed", false)
            .put("import_scope", "SKILL.md only; repository code, binaries and hooks are not installed")
    }

    fun listInstalled(): JSONObject {
        val items = root.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.matches(Regex("^[a-f0-9]{24}$")) }
            .mapNotNull { directory -> runCatching {
                JSONObject(File(directory, META).readText(Charsets.UTF_8))
            }.getOrNull() }.sortedBy { it.optString("name").lowercase() }
        return JSONObject().put("count", items.size).put("skills", JSONArray(items))
            .put("code_execution_available", false)
    }

    fun read(id: String): JSONObject {
        require(id.matches(Regex("^[a-f0-9]{24}$"))) { "skill_id_invalid" }
        val directory = File(root, id)
        require(directory.canonicalFile.parentFile == root.canonicalFile && directory.isDirectory) {
            "skill_not_found"
        }
        val metadata = JSONObject(File(directory, META).readText(Charsets.UTF_8))
        val skillFile = File(directory, SKILL)
        require(skillFile.isFile && skillFile.canonicalFile.parentFile == directory.canonicalFile &&
            skillFile.length() in 1..MAX_SKILL_BYTES.toLong()) { "skill_file_invalid" }
        return JSONObject().put("metadata", metadata).put("content", skillFile.readText(Charsets.UTF_8))
            .put("content_trust", "IMPORTED_UNTRUSTED_INSTRUCTIONS_REVIEW_BEFORE_USE")
            .put("code_executed", false)
    }

    private fun saveSkill(
        id: String, name: String, repo: ClaudeGitHubRepository, path: String,
        branch: String, treeSha: String, content: String
    ) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= MAX_SKILL_BYTES) { "skill_size_invalid" }
        root.mkdirs()
        val directory = File(root, id)
        require(directory.canonicalFile.parentFile == root.canonicalFile) { "skill_path_invalid" }
        require(directory.mkdirs() || directory.isDirectory) { "skill_storage_unavailable" }
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val metadata = JSONObject().put("id", id).put("name", name.take(120))
            .put("repository", repo.owner + "/" + repo.repository).put("path", path)
            .put("branch", branch).put("tree_sha", treeSha).put("sha256", digest)
            .put("imported_at_epoch_ms", System.currentTimeMillis()).put("format", "SKILL.md")
        writeAtomic(File(directory, SKILL), content)
        writeAtomic(File(directory, META), metadata.toString())
    }

    private fun writeAtomic(file: File, content: String) {
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try {
            output.write(content.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
    }

    private fun rawUrl(repo: ClaudeGitHubRepository, branch: String, path: String): String =
        "https://raw.githubusercontent.com/" + repo.owner + "/" + repo.repository + "/" + branch +
            "/" + Uri.encode(path, "/")

    private fun getRawOrNull(url: String): String? = try {
        getText(url, MAX_SKILL_BYTES)
    } catch (failure: IllegalStateException) {
        if (failure.message == "github_repository_or_skill_not_found") null else throw failure
    }

    private fun defaultBranch(api: String): String {
        val info = JSONObject(getText(api, 512 * 1024))
        require(!info.optBoolean("private", true)) { "skill_private_repository_not_supported" }
        val branch = info.optString("default_branch")
        require(ClaudeSkillImportPolicy.isSafeBranch(branch)) { "skill_default_branch_unsupported" }
        return branch
    }

    private fun getText(url: String, maximum: Int): String {
        val request = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Friday-Claude-Companion").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException(
                when (response.code) {
                    403 -> "github_rate_limited_or_access_denied"
                    404 -> "github_repository_or_skill_not_found"
                    else -> "github_http_" + response.code
                }
            )
            val body = requireNotNull(response.body) { "github_response_empty" }
            if (body.contentLength() > maximum) throw IllegalArgumentException("github_response_too_large")
            val bytes = body.byteStream().use { readAtMost(it, maximum + 1) }
            require(bytes.isNotEmpty() && bytes.size <= maximum) { "github_response_too_large_or_empty" }
            return String(bytes, Charsets.UTF_8)
        }
    }

    private fun readAtMost(input: InputStream, maximum: Int): ByteArray {
        val output = ByteArrayOutputStream(minOf(maximum, 32 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (total < maximum) {
            val count = input.read(buffer, 0, minOf(buffer.size, maximum - total))
            if (count < 0) break
            output.write(buffer, 0, count)
            total += count
        }
        return output.toByteArray()
    }

    companion object {
        private const val MAX_SKILL_BYTES = 24 * 1024
        private const val MAX_SKILLS_PER_IMPORT = 10
        private const val SKILL = "SKILL.md"
        private const val META = "metadata.json"
    }
}

internal object ClaudeCompanionOperations {
    suspend fun execute(context: Context, operation: String, args: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            when (operation) {
                "claude.obsidian.status" -> {
                    requireOnlyKeys(args, emptySet())
                    require(ClaudeCompanionStore(context).isEnabled()) { "claude_companion_disabled" }
                    ClaudeObsidianVault.status(context, obsidianAccess(context))
                }
                "claude.obsidian.list" -> {
                    requireRead(context)
                    requireOnlyKeys(args, setOf("path", "limit"))
                    ClaudeObsidianVault.list(context, optionalString(args, "path", 500) ?: "",
                        optionalInt(args, "limit", 20, 1, 50), obsidianAccess(context))
                }
                "claude.obsidian.search" -> {
                    requireRead(context)
                    requireOnlyKeys(args, setOf("query", "path", "limit"))
                    ClaudeObsidianVault.search(context, requiredString(args, "query", 120),
                        optionalString(args, "path", 500) ?: "", optionalInt(args, "limit", 10, 1, 20),
                        obsidianAccess(context))
                }
                "claude.obsidian.read" -> {
                    requireRead(context)
                    requireOnlyKeys(args, setOf("path"))
                    ClaudeObsidianVault.read(context, requiredString(args, "path", 500), obsidianAccess(context))
                }
                "claude.obsidian.create", "claude.obsidian.update" -> {
                    requireWrite(context)
                    requireOnlyKeys(args, setOf("path", "content"))
                    val path = requiredString(args, "path", 500)
                    val content = requiredString(args, "content", 64 * 1024)
                    if (operation.endsWith(".create")) ClaudeObsidianVault.create(context, path, content, obsidianAccess(context))
                    else ClaudeObsidianVault.update(context, path, content, obsidianAccess(context))
                }
                "claude.skills.list" -> {
                    requireEnabled(context)
                    requireOnlyKeys(args, emptySet())
                    val legacy = ClaudeSkillLibrary(context).listInstalled()
                    val bundles = ClaudeSkillBundleLibrary(context).listInstalled()
                    legacy.put("bundle_count", bundles.optInt("count"))
                        .put("bundles", bundles.optJSONArray("bundles") ?: JSONArray())
                }
                "claude.skills.read" -> {
                    requireEnabled(context)
                    requireOnlyKeys(args, setOf("skill_id"))
                    ClaudeSkillLibrary(context).read(requiredString(args, "skill_id", 24))
                }
                "claude.skills.import" -> {
                    val store = ClaudeCompanionStore(context)
                    require(store.isEnabled()) { "claude_companion_disabled" }
                    require(store.isSkillImportEnabled()) { "skill_import_consent_required" }
                    requireOnlyKeys(args, setOf("repository_url"))
                    ClaudeSkillLibrary(context).importFromGitHub(requiredString(args, "repository_url", 500))
                }
                "claude.skills.bundle.import" -> {
                    val store = ClaudeCompanionStore(context)
                    require(store.isEnabled()) { "claude_companion_disabled" }
                    require(store.isSkillImportEnabled()) { "skill_import_consent_required" }
                    requireOnlyKeys(args, setOf("repository_url"))
                    ClaudeSkillBundleLibrary(context).importFromGitHub(
                        requiredString(args, "repository_url", 500)
                    )
                }
                "claude.skills.bundle.list_files" -> {
                    requireEnabled(context)
                    requireOnlyKeys(args, setOf("bundle_id"))
                    ClaudeSkillBundleLibrary(context).listFiles(
                        requiredString(args, "bundle_id", 24)
                    )
                }
                "claude.skills.bundle.read_file" -> {
                    requireEnabled(context)
                    requireOnlyKeys(args, setOf("bundle_id", "path"))
                    ClaudeSkillBundleLibrary(context).readFile(
                        requiredString(args, "bundle_id", 24),
                        requiredString(args, "path", 400)
                    )
                }
                "claude.skills.bundle.export" -> {
                    requireEnabled(context)
                    requireOnlyKeys(args, setOf("bundle_id", "cursor"))
                    ClaudeSkillBundleLibrary(context).exportNext(
                        requiredString(args, "bundle_id", 24),
                        optionalInt(args, "cursor", 0, 0, 64)
                    )
                }
                "claude.business.snapshot" -> {
                    requireBusinessRead(context)
                    requireOnlyKeys(args, emptySet())
                    businessSnapshot(context)
                }
                "claude.business.lead.create" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("name", "phone", "email", "notes"))
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.createLead(
                            requiredString(args, "name", 160),
                            optionalString(args, "phone", 64) ?: "",
                            optionalString(args, "email", 254) ?: "",
                            optionalString(args, "notes", 8_000) ?: ""
                        )
                        JSONObject().put("created", true).put("lead_id", id).put("stage", "LEAD")
                    } finally { db.close() }
                }
                "claude.business.site.create_draft" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("lead_id", "title"))
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.createDraftSite(
                            requiredLong(args, "lead_id"),
                            requiredString(args, "title", 120)
                        )
                        JSONObject().put("created", true).put("site_id", id)
                            .put("status", "DRAFT").put("public_url", JSONObject.NULL)
                    } finally { db.close() }
                }
                "claude.business.site.create" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("lead_id", "title", "url", "platform"))
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.createSite(
                            requiredLong(args, "lead_id"),
                            requiredString(args, "title", 120),
                            requiredString(args, "url", 2_048),
                            optionalString(args, "platform", 20) ?: "CUSTOM"
                        )
                        JSONObject().put("created", true).put("site_id", id)
                    } finally { db.close() }
                }
                "claude.business.message.create_draft" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("lead_id", "channel", "recipient", "body"))
                    val leadId = optionalLong(args, "lead_id")
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.createMessageDraft(
                            leadId,
                            requiredString(args, "channel", 24).uppercase(),
                            requiredString(args, "recipient", 254),
                            requiredString(args, "body", 16_384)
                        )
                        JSONObject().put("created", true).put("draft_id", id).put("status", "DRAFT")
                    } finally { db.close() }
                }
                "claude.business.followup.schedule" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("lead_id", "due_at_epoch_ms", "note"))
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.scheduleFollowUp(
                            requiredLong(args, "lead_id"),
                            requiredLong(args, "due_at_epoch_ms"),
                            optionalString(args, "note", 1_000) ?: ""
                        )
                        ai.friday.assistant.business.BusinessFollowUpScheduler.schedule(context)
                        JSONObject().put("created", true).put("followup_id", id).put("status", "OPEN")
                    } finally { db.close() }
                }
                "claude.business.payment.record_pending" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("lead_id", "amount_minor", "currency", "provider", "reference", "source_inbox_id", "notes"))
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.createPayment(
                            optionalLong(args, "lead_id"),
                            requiredLong(args, "amount_minor"),
                            optionalString(args, "currency", 3)?.uppercase() ?: "EGP",
                            optionalString(args, "provider", 100) ?: "",
                            optionalString(args, "reference", 160) ?: "",
                            optionalLong(args, "source_inbox_id"),
                            optionalString(args, "notes", 2_000) ?: ""
                        )
                        JSONObject().put("created", true).put("payment_id", id).put("status", "PENDING")
                    } finally { db.close() }
                }
                "claude.business.site_content.create_draft" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("site_id", "inbox_item_id", "caption"))
                    val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
                    try {
                        val id = db.createSiteContentDraft(
                            requiredLong(args, "site_id"),
                            requiredLong(args, "inbox_item_id"),
                            optionalString(args, "caption", 2_000) ?: ""
                        )
                        JSONObject().put("created", true).put("draft_id", id).put("status", "NEEDS_OWNER_PUBLISH")
                    } finally { db.close() }
                }
                "claude.business.site_file.write" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("site_id", "path", "mime_type", "content"))
                    val content = requiredString(args, "content", 16 * 1024)
                    require(content.toByteArray(Charsets.UTF_8).size <= 24 * 1024) {
                        "business_site_mcp_text_payload_too_large"
                    }
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        val artifact = store.writeTextFile(
                            requiredLong(args, "site_id"),
                            requiredString(args, "path", 180),
                            requiredString(args, "mime_type", 64),
                            content
                        )
                        JSONObject().put("written", true).put("path", artifact.relativePath)
                            .put("mime_type", artifact.mimeType).put("bytes", artifact.bytes)
                            .put("sha256", artifact.sha256)
                    } finally { store.close() }
                }
                "claude.business.site_file.list" -> {
                    requireBusinessRead(context)
                    requireOnlyKeys(args, setOf("site_id"))
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        val files = store.listFiles(requiredLong(args, "site_id"))
                        JSONObject().put("site_id", requiredLong(args, "site_id"))
                            .put("count", files.size)
                            .put("files", JSONArray().apply {
                                files.forEach { artifact ->
                                    put(JSONObject().put("path", artifact.relativePath)
                                        .put("mime_type", artifact.mimeType).put("bytes", artifact.bytes)
                                        .put("sha256", artifact.sha256).put("updated_at_epoch_ms", artifact.updatedAt))
                                }
                            })
                    } finally { store.close() }
                }
                "claude.business.site_file.read" -> {
                    requireBusinessRead(context)
                    requireOnlyKeys(args, setOf("site_id", "path"))
                    val siteId = requiredLong(args, "site_id")
                    val path = requiredString(args, "path", 180)
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        val content = store.readTextFile(siteId, path)
                        require(content.toByteArray(Charsets.UTF_8).size <= 24 * 1024) {
                            "business_site_mcp_text_response_too_large"
                        }
                        val artifact = store.listFiles(siteId).firstOrNull { it.relativePath == path }
                            ?: throw IllegalArgumentException("business_site_artifact_not_found")
                        JSONObject().put("site_id", siteId).put("path", path)
                            .put("mime_type", artifact.mimeType).put("sha256", artifact.sha256)
                            .put("content", content)
                    } finally { store.close() }
                }
                "claude.business.site_file.attach_inbox_media" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("site_id", "inbox_item_id", "path"))
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        val artifact = store.copyInboxMedia(
                            requiredLong(args, "site_id"),
                            requiredLong(args, "inbox_item_id"),
                            requiredString(args, "path", 180)
                        )
                        JSONObject().put("attached", true).put("path", artifact.relativePath)
                            .put("mime_type", artifact.mimeType).put("bytes", artifact.bytes)
                            .put("sha256", artifact.sha256)
                    } finally { store.close() }
                }
                "claude.business.site_file.delete" -> {
                    requireBusinessWrite(context)
                    requireOnlyKeys(args, setOf("site_id", "path"))
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        JSONObject().put("deleted", store.deleteFile(
                            requiredLong(args, "site_id"),
                            requiredString(args, "path", 180)
                        ))
                    } finally { store.close() }
                }
                "claude.business.site.preview" -> {
                    requireBusinessRead(context)
                    requireOnlyKeys(args, setOf("site_id"))
                    val siteId = requiredLong(args, "site_id")
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        val files = store.listFiles(siteId)
                        val index = files.firstOrNull { it.relativePath == "index.html" }
                        JSONObject().put("site_id", siteId).put("preview_ready", store.hasPreview(siteId))
                            .put("file_count", files.size).put("total_bytes", files.sumOf { it.bytes })
                            .put("index_html_sha256", index?.sha256 ?: JSONObject.NULL)
                            .put("preview_location", "Friday Business Workspace > Sites > Preview draft")
                    } finally { store.close() }
                }
                "claude.business.site.export" -> {
                    requireBusinessRead(context)
                    requireOnlyKeys(args, setOf("site_id"))
                    val store = BusinessSiteArtifactStore(context)
                    try {
                        val export = store.exportZip(requiredLong(args, "site_id"))
                        JSONObject().put("export_ready", true).put("file_name", export.fileName)
                            .put("bytes", export.bytes).put("sha256", export.sha256)
                            .put("owner_action", "Use Friday Business Workspace > Sites > Export ZIP to save/share the package.")
                    } finally { store.close() }
                }
                else -> throw IllegalArgumentException("claude_operation_not_supported")
            }
        }

    private fun obsidianAccess(context: Context): ObsidianVaultAccess {
        val store = ClaudeCompanionStore(context)
        return ObsidianVaultAccess(
            connectionEnabled = store.isEnabled(),
            readEnabled = store.isObsidianReadEnabled(),
            writeEnabled = store.isObsidianWriteEnabled()
        )
    }

    private fun requireBusinessRead(context: Context) {
        val store = ClaudeCompanionStore(context)
        require(store.isEnabled()) { "claude_companion_disabled" }
        require(store.isBusinessReadEnabled()) { "business_read_consent_required" }
    }
    private fun requireBusinessWrite(context: Context) {
        val store = ClaudeCompanionStore(context)
        require(store.isEnabled()) { "claude_companion_disabled" }
        require(store.isBusinessWriteEnabled()) { "business_write_consent_required" }
    }
    private fun businessSnapshot(context: Context): JSONObject {
        val db = ai.friday.assistant.business.BusinessLedgerDatabase(context)
        try {
            val leads = JSONArray().apply { db.listLeads().take(10).forEach { lead ->
                val authorization = db.getContactAuthorization(lead.id)
                put(JSONObject().put("id", lead.id).put("name", lead.name).put("phone", lead.phone)
                    .put("email", lead.email).put("stage", lead.stage).put("notes", lead.notes.take(300))
                    .put("contact_authorized_channels", JSONArray(authorization?.channels?.sorted() ?: emptyList<String>()))
                    .put("contact_authorization_owner_confirmed", authorization?.ownerConfirmed == true)
                    .put("contact_sender_identity", authorization?.senderIdentity ?: "")
                    .put("contact_sender_address", authorization?.senderAddress ?: "")
                    .put("contact_marketing_purpose", authorization?.marketingPurpose ?: "")
                    .put("contact_opt_out_mechanism", authorization?.optOutMechanism ?: "")
                    .put("next_follow_up_at", lead.nextFollowUpAt ?: JSONObject.NULL))
            } }
            val sites = JSONArray().apply { db.listSites().take(10).forEach { site ->
                put(JSONObject().put("id", site.id).put("lead_id", site.leadId).put("title", site.title)
                    .put("url", site.url.take(512)).put("platform", site.platform).put("status", site.status))
            } }
            val inbox = JSONArray().apply { db.listInbox(5).forEach { item ->
                put(JSONObject().put("id", item.id).put("kind", item.kind).put("body", item.body.take(512))
                    .put("mime_type", item.mimeType ?: JSONObject.NULL).put("source_package", item.sourcePackage ?: JSONObject.NULL)
                    .put("sha256", item.sha256 ?: JSONObject.NULL).put("possible_payment", item.possiblePayment)
                    .put("status", item.status).put("lead_id", item.leadId ?: JSONObject.NULL))
            } }
            val drafts = JSONArray().apply { db.listMessageDrafts(5).forEach { draft ->
                put(JSONObject().put("id", draft.id).put("lead_id", draft.leadId ?: JSONObject.NULL)
                    .put("channel", draft.channel).put("recipient", draft.recipient).put("body", draft.body.take(512))
                    .put("status", draft.status).put("contact_allowed", draft.contactAllowed))
            } }
            val payments = JSONArray().apply { db.listPayments(10).forEach { payment ->
                put(JSONObject().put("id", payment.id).put("lead_id", payment.leadId ?: JSONObject.NULL)
                    .put("amount_minor", payment.amountMinor).put("currency", payment.currency)
                    .put("provider", payment.provider).put("reference", payment.reference)
                    .put("status", payment.status).put("notes", payment.notes.take(300)))
            } }
            val followups = JSONArray().apply { db.listFollowUps(10).forEach { follow ->
                put(JSONObject().put("id", follow.id).put("lead_id", follow.leadId).put("lead_name", follow.leadName)
                    .put("due_at_epoch_ms", follow.dueAt).put("note", follow.note.take(300)).put("status", follow.status))
            } }
            val contentDrafts = JSONArray().apply { db.listSiteContentDrafts().take(10).forEach { draft ->
                put(JSONObject().put("id", draft.id).put("site_id", draft.siteId).put("inbox_item_id", draft.inboxItemId)
                    .put("caption", draft.caption.take(300)).put("status", draft.status))
            } }
            return JSONObject().put("schema", "friday-business-snapshot-v1")
                .put("leads", leads).put("sites", sites).put("inbox", inbox)
                .put("message_drafts", drafts).put("payments", payments)
                .put("followups", followups).put("site_content_drafts", contentDrafts)
                .put("external_sending", "owner_only").put("payment_confirmation", "owner_only")
                .put("site_publishing", "owner_only")
                .put("snapshot_limits", JSONObject().put("leads", 10).put("sites", 10).put("inbox", 5)
                    .put("message_drafts", 5).put("payments", 10).put("followups", 10).put("site_content_drafts", 10)
                    .put("site_url_chars", 512).put("notes_chars", 300).put("inbox_body_chars", 512).put("draft_body_chars", 512))
        } finally { db.close() }
    }
    private fun requiredLong(args: JSONObject, key: String): Long {
        val value = args.opt(key)
        require(value is Number && value.toLong() > 0L && value.toDouble() == value.toLong().toDouble()) {
            "command_argument_invalid"
        }
        return value.toLong()
    }
    private fun optionalLong(args: JSONObject, key: String): Long? {
        if (!args.has(key) || args.isNull(key)) return null
        return requiredLong(args, key)
    }
    private fun requireEnabled(context: Context) {
        require(ClaudeCompanionStore(context).isEnabled()) { "claude_companion_disabled" }
    }
    private fun requireRead(context: Context) {
        val store = ClaudeCompanionStore(context)
        require(store.isEnabled()) { "claude_companion_disabled" }
        require(store.isObsidianReadEnabled()) { "obsidian_read_consent_required" }
    }
    private fun requireWrite(context: Context) {
        val store = ClaudeCompanionStore(context)
        require(store.isEnabled()) { "claude_companion_disabled" }
        require(store.isObsidianWriteEnabled()) { "obsidian_write_consent_required" }
    }
    private fun requireOnlyKeys(args: JSONObject, allowed: Set<String>) {
        require(args.keys().asSequence().all { it in allowed }) { "command_argument_keys_invalid" }
    }
    private fun requiredString(args: JSONObject, key: String, maximum: Int): String =
        (args.opt(key) as? String)?.trim()?.also {
            require(it.isNotEmpty() && it.length <= maximum) { "command_argument_invalid" }
        } ?: throw IllegalArgumentException("command_argument_invalid")
    private fun optionalString(args: JSONObject, key: String, maximum: Int): String? {
        if (!args.has(key)) return null
        return (args.opt(key) as? String)?.trim()?.also {
            require(it.length <= maximum) { "command_argument_invalid" }
        } ?: throw IllegalArgumentException("command_argument_invalid")
    }
    private fun optionalInt(args: JSONObject, key: String, default: Int, minimum: Int, maximum: Int): Int {
        if (!args.has(key)) return default
        val value = args.opt(key)
        require(value is Number && value.toLong().toDouble() == value.toDouble() &&
            value.toInt() in minimum..maximum) { "command_argument_invalid" }
        return value.toInt()
    }
}
