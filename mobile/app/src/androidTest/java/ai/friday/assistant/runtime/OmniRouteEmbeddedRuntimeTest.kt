package ai.friday.assistant.runtime

import ai.friday.assistant.cloud.OmniRouteCredentialStore
import ai.friday.assistant.cloud.OmniRouteManagementClient
import ai.friday.assistant.cloud.OmniRouteManagementLoginResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OmniRouteEmbeddedRuntimeTest {
    @Test
    fun embeddedOmniRouteStartsFromFridayAssetsAndServesOnlyItsLocalEndpoint() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        try {
            assertTrue(
                "Friday should start its bundled OmniRoute service",
                OmniRouteRuntimeService.start(context)
            )
            val runtimeReady = OmniRouteRuntimeService.awaitReady(context, 180_000L)
            assertTrue(
                "The embedded Node/OmniRoute server should become healthy. Runtime error: ${OmniRouteRuntimeService.lastError(context)}",
                runtimeReady
            )

            val runtimeDirectory = File(context.noBackupFilesDir, "omniroute-runtime")
            assertTrue(File(runtimeDirectory, "server.js").isFile)
            assertTrue(File(context.noBackupFilesDir, "omniroute-data").isDirectory)

            val connection = URL("http://127.0.0.1:20128/api/health/ping").openConnection() as HttpURLConnection
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            try {
                assertTrue(connection.responseCode in 200..399)
            } finally {
                connection.disconnect()
            }
            assertTrue(OmniRouteRuntimeService.isReady(context))

            // Exercise the same local management path Friday Settings uses:
            // Keystore-backed bootstrap password -> local login -> CSRF ->
            // restricted auto/subscription inference key -> revoke.
            val manager = OmniRouteManagementClient()
            try {
                val login = manager.login(
                    OmniRouteCredentialStore.DEFAULT_BASE_URL,
                    OmniRouteRuntimeService.managementPassword(context)
                )
                assertTrue("Friday's generated local management credential should authenticate",
                    login is OmniRouteManagementLoginResult.Authenticated)

                val anonymousInference = URL(
                    "http://127.0.0.1:20128/v1/chat/completions"
                ).openConnection() as HttpURLConnection
                anonymousInference.connectTimeout = 3_000
                anonymousInference.readTimeout = 3_000
                anonymousInference.requestMethod = "POST"
                anonymousInference.doOutput = true
                anonymousInference.setRequestProperty("Content-Type", "application/json")
                try {
                    anonymousInference.outputStream.use { output ->
                        output.write(
                            """{"model":"auto/subscription","messages":[{"role":"user","content":"ping"}]}"""
                                .toByteArray()
                        )
                    }
                    assertEquals(
                        "Other apps on the device must not get anonymous inference access",
                        401,
                        anonymousInference.responseCode
                    )
                } finally {
                    anonymousInference.disconnect()
                }

                val provisioned = manager.createBuilderInferenceKey().getOrThrow()
                assertTrue(provisioned.id.isNotBlank())
                assertTrue(provisioned.secret.length in 20..512)

                // Record the restricted key's visible model catalogue before
                // the inference probe. OmniRoute 3.8.56 only advertises an auto
                // combo when its live candidate pool is non-empty. A clean
                // emulator has no connected providers, so an empty data array is
                // valid; unrelated models must never leak through this key.
                val visibleModels = URL("http://127.0.0.1:20128/v1/models")
                    .openConnection() as HttpURLConnection
                visibleModels.connectTimeout = 5_000
                visibleModels.readTimeout = 5_000
                visibleModels.setRequestProperty("Authorization", "Bearer ${provisioned.secret}")
                try {
                    val status = visibleModels.responseCode
                    val body = (if (status in 200..299) visibleModels.inputStream else visibleModels.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    android.util.Log.i(
                        "FridayOmniRouteAcceptance",
                        "restrictedModelsStatus=$status body=${body.take(12_000)}"
                    )
                    assertEquals(
                        "The restricted Builder key must be able to query the model catalogue; response=$body",
                        200,
                        status
                    )
                    val catalogue = org.json.JSONObject(body).optJSONArray("data")
                    assertTrue(
                        "The restricted Builder key must receive an OpenAI-compatible data array; response=$body",
                        catalogue != null
                    )
                    val visibleIds = (0 until (catalogue?.length() ?: 0)).mapNotNull { index ->
                        catalogue?.optJSONObject(index)?.optString("id")?.takeIf { it.isNotBlank() }
                    }
                    assertTrue(
                        "The clean emulator may have an empty subscription pool, but must never expose unrelated models; visible=$visibleIds",
                        visibleIds.isEmpty() || visibleIds.all { it == "auto/subscription" }
                    )
                } finally {
                    visibleModels.disconnect()
                }

                // Exercise the real upstream auto/subscription route using the
                // restricted inference key. The clean emulator has no provider
                // connections, so upstream reports model_not_found (HTTP 404)
                // with no_executable_targets, never a fallback to a metered or unknown provider.
                val subscriptionInference = URL(
                    "http://127.0.0.1:20128/v1/chat/completions"
                ).openConnection() as HttpURLConnection
                subscriptionInference.connectTimeout = 5_000
                subscriptionInference.readTimeout = 30_000
                subscriptionInference.instanceFollowRedirects = false
                subscriptionInference.requestMethod = "POST"
                subscriptionInference.doOutput = true
                subscriptionInference.setRequestProperty("Authorization", "Bearer ${provisioned.secret}")
                subscriptionInference.setRequestProperty("Content-Type", "application/json")
                try {
                    subscriptionInference.outputStream.use { output ->
                        output.write(
                            """{"model":"auto/subscription","messages":[{"role":"user","content":"Friday fail-closed acceptance probe"}]}"""
                                .toByteArray()
                        )
                    }
                    val status = subscriptionInference.responseCode
                    val body = (if (status in 200..299) subscriptionInference.inputStream else subscriptionInference.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    android.util.Log.i(
                        "FridayOmniRouteAcceptance",
                        "subscriptionInferenceStatus=$status body=${body.take(12_000)}"
                    )
                    assertEquals(
                        "An empty subscription-only pool must fail closed as model_not_found; response=$body",
                        404,
                        status
                    )
                    assertTrue(
                        "No provider target may be selected when the subscription pool is empty; response=$body",
                        body.contains("\"code\":\"model_not_found\"") &&
                            body.contains("\"terminalReason\":\"no_executable_targets\"")
                    )
                } finally {
                    subscriptionInference.disconnect()
                }

                assertTrue(
                    "Friday should be able to revoke the temporary test inference key",
                    manager.revokeBuilderInferenceKey(provisioned.id)
                )
            } finally {
                manager.clearSession()
            }
        } finally {
            OmniRouteRuntimeService.stop(context)
        }
    }
}
