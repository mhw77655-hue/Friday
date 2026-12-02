package ai.friday.assistant.cloud

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class StrataConnectionConfig(
    val endpoint: String,
    val model: String,
    val apiKey: String
)

fun interface StrataConnectionSource {
    fun read(): StrataConnectionConfig?
}

/**
 * Friday's adapter for a Strata server exposed through its documented
 * OpenAI-compatible /v1/chat/completions endpoint. Strata runs on the cloud
 * host; Android is only the authenticated client and never hosts its engine.
 */
class StrataCloudProvider(
    private val configSource: StrataConnectionSource,
    override val id: String = "strata-self-hosted",
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .callTimeout(195, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
) : CloudProvider {

    private val validatedHosts = ConcurrentHashMap<String, Long>()

    val isConfigured: Boolean get() = configSource.read() != null

    /** Returns null only after the configured endpoint proves it is a Strata worker. */
    fun verifyConnection(): String? {
        val config = configSource.read()
            ?: return "Strata endpoint, model and access key are not configured."
        val endpoint = validateEndpoint(config.endpoint)
            ?: return "Strata endpoint must be HTTPS (HTTP is allowed only for localhost testing)."
        if (config.model.isBlank() || config.apiKey.isBlank()) {
            return "Strata model ID or access key is missing."
        }
        return verifyStrataIdentity(endpoint, config.apiKey)
    }

    override fun generate(prompt: String): CloudResult {
        if (prompt.isBlank() || prompt.length > MAX_PROMPT_CHARS) {
            return CloudResult.Failure(id, "Strata request is empty or exceeds Friday's prompt limit.", false, false)
        }
        val config = configSource.read()
            ?: return CloudResult.Failure(id, "Strata endpoint, model and access key are not configured.", false, false)
        val endpoint = validateEndpoint(config.endpoint)
            ?: return CloudResult.Failure(id, "Strata endpoint must be HTTPS (HTTP is allowed only for private/local hosts).", false, false)
        if (config.model.isBlank() || config.model.length > 160 || config.apiKey.isBlank()) {
            return CloudResult.Failure(id, "Strata model ID or access key is missing.", false, false)
        }
        val hostFailure = verifyConnection()
        if (hostFailure != null) return CloudResult.Failure(id, hostFailure, false, false)

        val payload = JSONObject()
            .put("model", config.model)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", SYSTEM_INSTRUCTIONS))
                .put(JSONObject().put("role", "user").put("content", prompt))
            )
            .put("max_tokens", 2_048)
            .put("stream", false)

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            http.newCall(request).execute().use { response ->
                when {
                    response.code == 401 || response.code == 403 ->
                        return@use CloudResult.Failure(id, "Strata rejected the configured access key (HTTP ${response.code}).", false, false)
                    response.code == 429 ->
                        return@use CloudResult.Failure(id, "Strata server is rate-limiting requests (HTTP 429).", true, false)
                    !response.isSuccessful ->
                        return@use CloudResult.Failure(id, "Strata server returned HTTP ${response.code}.", false, false)
                }
                val body = response.body?.string()
                    ?: return@use CloudResult.Failure(id, "Strata returned an empty response.", false, false)
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@use CloudResult.Failure(id, "Strata returned invalid JSON.", false, false)
                val content = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                if (content.isBlank()) {
                    CloudResult.Failure(id, "Strata completed without a usable text response.", false, false)
                } else {
                    CloudResult.Success(
                        text = content.trim(),
                        providerId = id,
                        requestId = response.header("x-request-id"),
                        model = json.optString("model").takeIf { it.isNotBlank() } ?: config.model
                    )
                }
            }
        } catch (failure: Exception) {
            CloudResult.Failure(id, "Strata request failed: ${failure.javaClass.simpleName}.", false, false)
        }
    }

    /**
     * A generic OpenAI-compatible listener is not sufficient. Strata's own
     * worker identifies itself at /v1/status; verify that before sending user
     * context so a wrong endpoint cannot silently become Friday's brain.
     */
    private fun verifyStrataIdentity(completionEndpoint: String, apiKey: String): String? {
        val now = System.currentTimeMillis()
        val validatedAt = validatedHosts[completionEndpoint] ?: 0L
        if (now - validatedAt < HOST_VALIDATION_TTL_MS) return null
        val base = completionEndpoint.removeSuffix("/chat/completions")
        val statusUrl = base.removeSuffix("/v1") + "/v1/status"
        val request = Request.Builder()
            .url(statusUrl)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .get()
            .build()
        return try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use "Strata identity check failed with HTTP ${response.code}."
                }
                val body = response.body?.string()
                    ?: return@use "Strata identity check returned an empty response."
                val status = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@use "Strata identity check returned invalid JSON."
                if (status.optString("service") != "strata") {
                    return@use "The configured endpoint did not identify itself as a Strata server."
                }
                validatedHosts[completionEndpoint] = now
                null
            }
        } catch (failure: Exception) {
            "Could not verify the Strata host: ${failure.javaClass.simpleName}."
        }
    }

    private fun validateEndpoint(value: String): String? {
        return runCatching {
            val uri = URI(value.trim().trimEnd('/'))
            val host = uri.host?.lowercase() ?: return@runCatching null
            // Android's network security config permits cleartext only for loopback.
            // Public/cloud and LAN hosts must use TLS rather than widening cleartext access.
            val localOrPrivate = host == "localhost" || host == "127.0.0.1"
            if (uri.scheme != "https" && !(uri.scheme == "http" && localOrPrivate)) return@runCatching null
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) return@runCatching null
            val base = uri.toString()
            when {
                base.endsWith("/v1") -> "$base/chat/completions"
                base.endsWith("/v1/chat/completions") -> base
                else -> "$base/v1/chat/completions"
            }
        }.getOrNull()
    }

    companion object {
        const val MAX_PROMPT_CHARS = 24_000
        private const val HOST_VALIDATION_TTL_MS = 300_000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val SYSTEM_INSTRUCTIONS =
            "You are Friday's Strata inference engine. Provide reasoning text only. Friday owns identity, memory, permissions and all actions. Do not claim access to data not in the prompt. You cannot execute phone actions or mutate Friday's memory."
    }
}

/** Endpoint/model are preferences; the access key is encrypted with Android Keystore AES-GCM. */
class StrataConnectionStore(context: Context) : StrataConnectionSource {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun endpoint(): String = prefs.getString(KEY_ENDPOINT, "").orEmpty()

    fun modelId(): String = prefs.getString(KEY_MODEL, "").orEmpty()

    @Synchronized
    override fun read(): StrataConnectionConfig? {
        val endpoint = prefs.getString(KEY_ENDPOINT, null)?.trim().orEmpty()
        val model = prefs.getString(KEY_MODEL, null)?.trim().orEmpty()
        val key = readKey().orEmpty()
        if (endpoint.isBlank() || model.isBlank() || key.isBlank()) return null
        return StrataConnectionConfig(endpoint, model, key)
    }

    @Synchronized
    fun save(endpoint: String, model: String, apiKey: String) {
        val cleanEndpoint = endpoint.trim().trimEnd('/')
        val cleanModel = model.trim()
        val cleanKey = apiKey.trim()
        require(cleanEndpoint.length in 8..512 && cleanModel.length in 1..160) {
            "Strata endpoint or model ID is invalid."
        }
        require(cleanKey.length in 8..512 && !cleanKey.contains('\n') && !cleanKey.contains('\r')) {
            "Strata access key is empty or malformed."
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(cleanKey.toByteArray(Charsets.UTF_8))
        check(prefs.edit()
            .putString(KEY_ENDPOINT, cleanEndpoint)
            .putString(KEY_MODEL, cleanModel)
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit()) { "Could not save Strata connection settings." }
    }

    @Synchronized
    fun clear() {
        check(prefs.edit().clear().commit()) { "Could not clear Strata settings." }
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
        }
    }

    private fun readKey(): String? = runCatching {
        val ciphertext = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        val iv = prefs.getString(KEY_IV, null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)), Charsets.UTF_8).takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val PREFS = "friday_strata_secure"
        private const val KEY_ALIAS = "friday.strata.api.key"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_MODEL = "model"
        private const val KEY_CIPHERTEXT = "api_key_ciphertext"
        private const val KEY_IV = "api_key_iv"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
