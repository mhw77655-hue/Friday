package ai.friday.assistant.tunnel

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/** Checks with the runtime credential first; admin authorization is needed only for a real change. */
internal object FridayOpenAITunnelAssociation {
    data class Result(
        val organizationIds: List<String>,
        val workspaceIds: List<String>,
        val changed: Boolean
    )

    fun ensureAssociated(
        tunnelId: String,
        organizationId: String,
        workspaceId: String,
        runtimeApiKey: String,
        adminApiKey: String
    ): Result = ensureAssociatedAt(
        "https://api.openai.com", tunnelId, organizationId, workspaceId, runtimeApiKey, adminApiKey
    )

    internal fun ensureAssociatedAt(
        baseUrl: String,
        tunnelId: String,
        organizationId: String,
        workspaceId: String,
        runtimeApiKey: String,
        adminApiKey: String
    ): Result {
        val parsedBaseUrl = URL(baseUrl)
        require(
            (parsedBaseUrl.protocol == "https" && parsedBaseUrl.host == "api.openai.com") ||
                (parsedBaseUrl.protocol == "http" && parsedBaseUrl.host == "127.0.0.1")
        ) { "The OpenAI tunnel control-plane URL is invalid." }
        require(Regex("^tunnel_([a-z0-9]{4}_)?[a-z0-9]{32}$").matches(tunnelId)) {
            "The OpenAI tunnel ID is malformed."
        }
        require(Regex("^org-[A-Za-z0-9_-]{8,120}$").matches(organizationId)) {
            "The OpenAI Platform organization ID is malformed."
        }
        require(workspaceId.isBlank() || Regex("^[A-Za-z0-9_-]{4,256}$").matches(workspaceId)) {
            "The ChatGPT workspace ID is malformed."
        }
        require(runtimeApiKey.length in 16..512) {
            "The saved runtime API key is unavailable. Re-save the tunnel credentials in Friday."
        }

        // OpenAI documents GET tunnel metadata as readable with the runtime key.
        // Avoid asking for an admin key when the required associations already exist.
        val current = request(baseUrl, "GET", tunnelId, organizationId, runtimeApiKey, null)
        val organizations = readIds(current.optJSONArray("organization_ids"))
        val workspaces = readIds(current.optJSONArray("workspace_ids"))
        // When the tunnel already has exactly one workspace association, use it.
        // This avoids asking the owner to hunt for an opaque workspace ID.
        val effectiveWorkspaceId = workspaceId.ifBlank {
            workspaces.singleOrNull() ?: throw IllegalStateException(
                if (workspaces.isEmpty()) {
                    "OpenAI reports no ChatGPT workspace associated with this tunnel. Add the Personal workspace in Platform → Tunnels, then retry; Friday cannot safely guess its ID."
                } else {
                    "This tunnel has multiple workspace associations. Enter the intended Personal ChatGPT workspace ID so Friday does not grant access to the wrong workspace."
                }
            )
        }
        val updatedOrganizations = (organizations + organizationId).distinct()
        val updatedWorkspaces = (workspaces + effectiveWorkspaceId).distinct()
        val changed = updatedOrganizations != organizations || updatedWorkspaces != workspaces

        if (changed) {
            require(adminApiKey.length in 16..512) {
                "This tunnel needs an association change. Enter a one-time Admin API key with Tunnels Read + Manage."
            }
            val body = JSONObject()
                .put("organization_ids", JSONArray(updatedOrganizations))
                .put("workspace_ids", JSONArray(updatedWorkspaces))
            request(baseUrl, "POST", tunnelId, organizationId, adminApiKey, body)
        }

        val verified = request(baseUrl, "GET", tunnelId, organizationId, runtimeApiKey, null)
        val verifiedOrganizations = readIds(verified.optJSONArray("organization_ids"))
        val verifiedWorkspaces = readIds(verified.optJSONArray("workspace_ids"))
        check(organizationId in verifiedOrganizations) {
            "OpenAI did not confirm the Platform organization association."
        }
        check(effectiveWorkspaceId in verifiedWorkspaces) {
            "OpenAI did not confirm the ChatGPT workspace association."
        }
        return Result(verifiedOrganizations, verifiedWorkspaces, changed)
    }

    private fun readIds(values: JSONArray?): List<String> {
        if (values == null) return emptyList()
        return buildList {
            for (index in 0 until values.length()) {
                val value = values.optString(index).trim()
                if (value.isNotEmpty()) add(value)
            }
        }.distinct()
    }

    private fun request(
        baseUrl: String,
        method: String,
        tunnelId: String,
        organizationId: String,
        apiKey: String,
        body: JSONObject?
    ): JSONObject {
        val connection = (URL(baseUrl.trimEnd('/') + "/v1/tunnels/$tunnelId").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $apiKey")
            connection.setRequestProperty("OpenAI-Organization", organizationId)
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(StandardCharsets.UTF_8))
                }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val payload = stream?.use { readBounded(it) }.orEmpty()
            val json = runCatching { JSONObject(payload) }.getOrElse { JSONObject() }
            if (status !in 200..299) {
                val error = json.optJSONObject("error") ?: json
                val code = error.optString("code").takeIf { it.isNotBlank() }
                val message = error.optString("message").takeIf { it.isNotBlank() }
                    ?: "OpenAI tunnel management request failed (HTTP $status)."
                val detail = listOfNotNull(code, message).joinToString(": ")
                    .replace(apiKey, "[redacted]")
                    .take(MAX_ERROR_LENGTH)
                throw IllegalStateException(detail)
            }
            return json
        } finally {
            connection.disconnect()
        }
    }

    private fun readBounded(input: java.io.InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            check(output.size() + count <= MAX_RESPONSE_BYTES) {
                "OpenAI tunnel management response exceeded its size limit."
            }
            output.write(buffer, 0, count)
        }
        return output.toString(StandardCharsets.UTF_8.name())
    }

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_RESPONSE_BYTES = 64 * 1024
    private const val MAX_ERROR_LENGTH = 600
}
