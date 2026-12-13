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
