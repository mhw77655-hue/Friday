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
    fun embeddedRuntimeStartsLocallyAndRequiresAuthenticationForInference() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        try {
            val runtimeReady = OmniRouteRuntimeService.ensureStarted(context, 180_000L)
            assertTrue(
                "The embedded Node/OmniRoute server should become healthy. Runtime error: ${OmniRouteRuntimeService.lastError(context)}",
                runtimeReady
            )

            val runtimeDirectory = File(context.noBackupFilesDir, "omniroute-runtime")
            assertTrue(File(runtimeDirectory, "server.js").isFile)
            assertTrue(File(context.noBackupFilesDir, "omniroute-data").isDirectory)

            val health = URL("http://127.0.0.1:20128/api/health/ping")
                .openConnection() as HttpURLConnection
            health.connectTimeout = 5_000
            health.readTimeout = 5_000
            health.instanceFollowRedirects = false
            try {
                assertTrue(health.responseCode in 200..399)
            } finally {
                health.disconnect()
            }
            assertTrue(OmniRouteRuntimeService.isReady(context))

            val manager = OmniRouteManagementClient()
            try {
                val login = manager.login(
                    OmniRouteCredentialStore.DEFAULT_BASE_URL,
                    OmniRouteRuntimeService.managementPassword(context)
                )
                assertTrue(
                    "Friday's local management credential should authenticate",
                    login is OmniRouteManagementLoginResult.Authenticated
                )

                val anonymousModels = URL("http://127.0.0.1:20128/v1/models")
                    .openConnection() as HttpURLConnection
                anonymousModels.connectTimeout = 3_000
                anonymousModels.readTimeout = 3_000
                try {
                    assertEquals(
                        "The model catalogue must not be exposed to unauthenticated local apps",
                        401,
                        anonymousModels.responseCode
                    )
                } finally {
                    anonymousModels.disconnect()
                }

                val anonymousInference = URL("http://127.0.0.1:20128/v1/chat/completions")
                    .openConnection() as HttpURLConnection
                anonymousInference.connectTimeout = 3_000
                anonymousInference.readTimeout = 3_000
                anonymousInference.requestMethod = "POST"
                anonymousInference.doOutput = true
                anonymousInference.setRequestProperty("Content-Type", "application/json")
                try {
                    anonymousInference.outputStream.use { output ->
                        output.write(
                            """{"model":"local","messages":[{"role":"user","content":"auth boundary probe"}]}"""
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
            } finally {
                manager.clearSession()
            }
        } finally {
            OmniRouteRuntimeService.stop(context)
        }
    }
}
