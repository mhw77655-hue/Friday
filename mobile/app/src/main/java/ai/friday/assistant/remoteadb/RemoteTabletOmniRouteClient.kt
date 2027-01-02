package ai.friday.assistant.remoteadb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Authenticated client for the tablet's own OpenAI-compatible OmniRoute API.
 * It never reads the phone's OmniRouteCredentialStore.
 */
internal class RemoteTabletOmniRouteClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
) {
    suspend fun listModels(endpoint: RemoteTabletOmniRouteEndpoint, apiKey: String): List<String> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            require(key.length in 20..512 && !key.contains('\n') && !key.contains('\r')) {
                "remote_tablet_omniroute_api_key_invalid"
            }
            val baseUrl = normalizeLoopbackBaseUrl(endpoint.baseUrl)
            val request = Request.Builder()
                .url("$baseUrl/v1/models")
                .header("Authorization", "Bearer $key")
                .header("Accept", "application/json")
                .header("User-Agent", "Friday-Tablet-OmniRoute")
                .get()
                .build()
            http.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    throw SecurityException("remote_tablet_omniroute_auth_rejected_http_${response.code}")
                }
                if (!response.isSuccessful) {
                    throw IOException("remote_tablet_omniroute_models_http_${response.code}")
                }
                val responseBody = response.body
                    ?: throw IOException("remote_tablet_omniroute_models_empty_response")
                val source = responseBody.source()
                source.request(MAX_RESPONSE_BYTES + 1L)
                if (source.buffer.size > MAX_RESPONSE_BYTES) {
                    throw IOException("remote_tablet_omniroute_models_response_too_large")
                }
                val body = source.readUtf8()
                val data = JSONObject(body).optJSONArray("data")
                    ?: throw IOException("remote_tablet_omniroute_models_invalid_response")
                buildList {
                    for (index in 0 until minOf(data.length(), MAX_MODELS)) {
                        val id = data.optJSONObject(index)?.optString("id")
                            ?.takeIf { it.isNotBlank() && it != "null" }
                        if (id != null) add(id.take(160))
                    }
                }
            }
        }

    private fun normalizeLoopbackBaseUrl(raw: String): String {
        val value = raw.trim().trimEnd('/')
        val uri = runCatching { URI(value) }.getOrNull()
            ?: throw IllegalArgumentException("remote_tablet_omniroute_endpoint_invalid")
        require(
            uri.scheme == "http" &&
                uri.host == "127.0.0.1" &&
                uri.port in 1..65535 &&
                uri.rawUserInfo == null &&
                uri.rawQuery == null &&
                uri.rawFragment == null &&
                uri.rawPath in setOf("", "/")
        ) { "remote_tablet_omniroute_endpoint_must_be_phone_loopback" }
        return "http://${uri.rawAuthority}"
    }

    companion object {
        private const val MAX_MODELS = 50
        private const val MAX_RESPONSE_BYTES = 1_048_576L
    }
}
