package ai.friday.assistant.cloud

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class OmniRouteManagementLoginResult {
    data object Authenticated : OmniRouteManagementLoginResult()
    data object MfaRequired : OmniRouteManagementLoginResult()
    data class Failed(val message: String) : OmniRouteManagementLoginResult()
}

data class OmniRouteProvisionedKey(val id: String, val secret: String)

/**
 * Short-lived, in-memory management session used only to provision Friday's
 * inference-only key and let the owner connect a subscription provider in the
 * embedded Friday setup view. The management password is never persisted;
 * session cookies stay in memory for the active setup flow and are cleared on
 * exit. The generated inference key is stored separately by the
 * Android Keystore-backed OmniRouteCredentialStore.
 */
class OmniRouteManagementClient(
    private val baseHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
) {
    private var baseUrl: String? = null
    private var cookieJar: MemoryCookieJar? = null
    private var sessionHttp: OkHttpClient? = null
    private var mfaPending = false
    private var authenticated = false

    @Synchronized
    fun login(endpoint: String, managementPassword: String): OmniRouteManagementLoginResult {
        clearSession()
        val normalized = OmniRouteCredentialStore.normalizeBaseUrl(endpoint)
            ?: return OmniRouteManagementLoginResult.Failed("OmniRoute must use Friday's embedded loopback endpoint.")
        if (managementPassword.isBlank() || managementPassword.length > 1024) {
            return OmniRouteManagementLoginResult.Failed("Enter the OmniRoute management password.")
        }
        beginSession(normalized)
        val result = request(
            path = "/api/auth/login",
            method = "POST",
            payload = JSONObject().put("password", managementPassword)
        ) ?: return failAndClear("OmniRoute sign-in could not reach the server.")
        if (result.code !in 200..299) {
            return failAndClear(loginFailure(result.code, result.body))
        }
        val json = parseJson(result.body)
            ?: return failAndClear("OmniRoute returned an invalid sign-in response.")
        if (json.optBoolean("needsSetup")) {
            return failAndClear("OmniRoute requires its initial management-password setup before Friday can connect.")
        }
        if (json.optBoolean("mfaRequired")) {
            mfaPending = true
            return OmniRouteManagementLoginResult.MfaRequired
        }
        if (!json.optBoolean("success") || !hasSessionCookie()) {
            return failAndClear(loginFailure(result.code, result.body))
        }
        authenticated = true
        return OmniRouteManagementLoginResult.Authenticated
    }

    @Synchronized
    fun completeMfa(code: String): OmniRouteManagementLoginResult {
        if (!mfaPending || code.isBlank() || code.length > 64) {
            return OmniRouteManagementLoginResult.Failed("Enter the current OmniRoute verification code.")
        }
        val result = request(
            path = "/api/auth/mfa/verify",
            method = "POST",
            payload = JSONObject().put("code", code.trim())
        ) ?: return failAndClear("OmniRoute verification could not reach the server.")
        val json = parseJson(result.body)
        if (result.code !in 200..299 || json?.optBoolean("success") != true || !hasSessionCookie()) {
            return failAndClear(
                if (result.code == 401) "OmniRoute verification code was rejected or expired."
                else "OmniRoute verification failed (HTTP ${result.code})."
            )
        }
        mfaPending = false
        authenticated = true
        return OmniRouteManagementLoginResult.Authenticated
    }

    @Synchronized
    fun createBuilderInferenceKey(): Result<OmniRouteProvisionedKey> {
        if (!authenticated) return Result.failure(IllegalStateException("Sign in to OmniRoute first."))
        return runCatching {
            val csrfResponse = request("/api/auth/csrf", "GET")
                ?: error("OmniRoute security check could not reach the server.")
            check(csrfResponse.code in 200..299) { "OmniRoute rejected the management session (HTTP ${csrfResponse.code})." }
            val csrf = parseJson(csrfResponse.body)?.optString("token").orEmpty()
            check(csrf.isNotBlank()) { "OmniRoute did not issue a security token for this session." }

            val payload = JSONObject()
                .put("name", "Friday Android Builder")
                .put("modelAccessMode", "restricted")
                .put("allowedModels", JSONArray().put(OmniRouteCloudProvider.SUBSCRIPTION_ONLY_MODEL))
                .put("noLog", true)
                .put("scopes", JSONArray())
            val created = request("/api/keys", "POST", payload, csrf)
                ?: error("OmniRoute key creation could not reach the server.")
            check(created.code == 201) {
                when (created.code) {
                    401, 403 -> "OmniRoute refused key creation for this management session."
                    else -> "OmniRoute could not create Friday's inference key (HTTP ${created.code})."
                }
            }
            val json = parseJson(created.body) ?: error("OmniRoute returned an invalid API-key response.")
            val secret = json.optString("key").trim()
            val id = json.optString("id").trim()
            check(secret.length in 20..512 && id.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
                "OmniRoute did not return a valid one-time inference key."
            }

            // Never persist a key unless the server confirms the exact
            // subscription-only ACL and no-log setting Friday requested.
            val allowedModels = json.optJSONArray("allowedModels")
            val policyMatches =
                json.optString("modelAccessMode") == "restricted" &&
                allowedModels != null &&
                allowedModels.length() == 1 &&
                allowedModels.optString(0) == OmniRouteCloudProvider.SUBSCRIPTION_ONLY_MODEL &&
                json.optBoolean("noLog")
            if (!policyMatches) {
                val revoked = revokeBuilderInferenceKey(id)
                error(
                    if (revoked) {
                        "OmniRoute did not confirm Friday's subscription-only, no-log key policy; the unexpected key was revoked."
                    } else {
                        "OmniRoute did not confirm Friday's subscription-only, no-log key policy; revoke the unexpected key from the local management panel before continuing."
                    }
                )
            }
            OmniRouteProvisionedKey(id, secret)
        }
    }

    @Synchronized
    fun isAuthenticated(): Boolean = authenticated

    @Synchronized
    fun revokeBuilderInferenceKey(id: String): Boolean {
        if (!authenticated || !id.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return false
        val csrfResponse = request("/api/auth/csrf", "GET") ?: return false
        if (csrfResponse.code !in 200..299) return false
        val csrf = parseJson(csrfResponse.body)?.optString("token").orEmpty()
        if (csrf.isBlank()) return false
        val response = request("/api/keys/$id", "DELETE", csrf = csrf) ?: return false
        return response.code in 200..299 || response.code == 404
    }

    /** Cookie attributes are retained for a same-origin embedded WebView only. */
    @Synchronized
    fun webViewCookies(): List<String> {
        val origin = baseUrl ?: return emptyList()
        val url = runCatching { origin.toHttpUrl() }.getOrNull() ?: return emptyList()
        return cookieJar?.loadForRequest(url).orEmpty().map { cookie ->
            buildString {
                append(cookie.name).append('=').append(cookie.value)
                append("; Path=").append(cookie.path)
                if (cookie.secure) append("; Secure")
                if (cookie.httpOnly) append("; HttpOnly")
                append("; SameSite=Lax")
            }
        }
    }

    @Synchronized
    fun clearSession() {
        cookieJar?.clear()
        cookieJar = null
        sessionHttp = null
        baseUrl = null
        mfaPending = false
        authenticated = false
    }

    private fun beginSession(origin: String) {
        val jar = MemoryCookieJar()
        baseUrl = origin
        cookieJar = jar
        sessionHttp = baseHttp.newBuilder().cookieJar(jar).build()
    }

    private fun hasSessionCookie(): Boolean {
        val origin = baseUrl ?: return false
        val url = runCatching { origin.toHttpUrl() }.getOrNull() ?: return false
        return cookieJar?.loadForRequest(url)?.any { it.name == "auth_token" } == true
    }

    private fun request(
        path: String,
        method: String,
        payload: JSONObject? = null,
        csrf: String? = null
    ): HttpResult? {
        val origin = baseUrl ?: return null
        val client = sessionHttp ?: return null
        val builder = Request.Builder()
            .url("$origin$path")
            .header("Accept", "application/json")
            .header("User-Agent", "Friday-Android-Builder")
        if (!csrf.isNullOrBlank()) builder.header("x-omniroute-csrf", csrf)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            else -> builder.post(
                (payload ?: JSONObject()).toString().toRequestBody(JSON_MEDIA_TYPE.toMediaType())
            ).header("Content-Type", "application/json")
        }
        return try {
            client.newCall(builder.build()).execute().use { response ->
                HttpResult(response.code, response.body?.string().orEmpty())
            }
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun loginFailure(code: Int, body: String): String {
        val json = parseJson(body)
        if (json?.optBoolean("passkeyOnly") == true) {
            return "OmniRoute requires passkey sign-in; password sign-in is disabled on this server."
        }
        return when (code) {
            401 -> "OmniRoute rejected the management password."
            403 -> "OmniRoute password sign-in is disabled or not permitted for this account."
            429 -> "OmniRoute temporarily rate-limited sign-in. Wait before trying again."
            else -> "OmniRoute sign-in failed (HTTP $code)."
        }
    }

    private fun failAndClear(message: String): OmniRouteManagementLoginResult.Failed {
        clearSession()
        return OmniRouteManagementLoginResult.Failed(message)
    }

    private fun parseJson(body: String): JSONObject? =
        runCatching { JSONObject(body) }.getOrNull()

    private data class HttpResult(val code: Int, val body: String)

    private class MemoryCookieJar : CookieJar {
        private var saved = emptyList<Cookie>()

        @Synchronized
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val now = System.currentTimeMillis()
            val incoming = cookies.filter { it.expiresAt > now }
            saved = saved.filter { old ->
                old.expiresAt > now && cookies.none {
                    it.name == old.name && it.domain == old.domain && it.path == old.path
                }
            } + incoming
        }

        @Synchronized
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            saved = saved.filter { it.expiresAt > now }
            return saved.filter { it.matches(url) }
        }

        @Synchronized
        fun clear() {
            saved = emptyList()
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8"
    }
}
