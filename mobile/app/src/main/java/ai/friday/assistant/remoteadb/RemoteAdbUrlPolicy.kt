package ai.friday.assistant.remoteadb

import java.net.URI
import java.util.Locale

/** HTTPS navigation policy for the owner-approved Chrome app. */
internal object RemoteAdbUrlPolicy {
    private const val BLOCKED_HOST = "aistudio.google.com"

    fun validateHttps(value: String): URI {
        val uri = runCatching { URI(value) }.getOrNull()
            ?: throw IllegalArgumentException("remote_adb_url_invalid")
        val host = uri.host?.lowercase(Locale.ROOT)
        require(uri.scheme.equals("https", ignoreCase = true) &&
            !host.isNullOrBlank() && uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443)) {
            "remote_adb_url_not_approved"
        }
        require(!isBlockedHost(host)) { "remote_adb_site_automation_not_authorized" }
        return uri
    }

    fun isBlockedHost(host: String): Boolean {
        val normalized = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        return normalized == BLOCKED_HOST || normalized.endsWith(".$BLOCKED_HOST")
    }
}
