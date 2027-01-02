package ai.friday.assistant.runtime

import ai.friday.assistant.terminal.FridayTerminalEnvironment

import ai.friday.assistant.cloud.OmniRouteCredentialStore
import ai.friday.assistant.cloud.OmniRouteManagementClient
import ai.friday.assistant.cloud.OmniRouteManagementLoginResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OmniRouteEmbeddedRuntimeTest {
    @Test
    fun embeddedRuntimeStartsLocallyAndRequiresAuthenticationForInference() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        try {
            assertFalse(
                "The obsolete JNI-hosted Node runtime must not be packaged beside Friday's supervised CLI.",
                File(context.applicationInfo.nativeLibraryDir, "libfriday_omniroute_runtime.so").exists()
            )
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
            val runtimeState = JSONObject(
                File(context.noBackupFilesDir, "omniroute-runtime-state.json").readText()
            )
            assertTrue(
                "The production OmniRoute server must run through Friday's supervised Android Node CLI, not nodejs-mobile JNI.",
                runtimeState.optString("message").contains("Android Node CLI")
            )
            assertNodeCliChildProcessesWork(context)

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

    private fun assertNodeCliChildProcessesWork(context: android.content.Context) {
        val terminal = FridayTerminalEnvironment.forContext(context)
        val node = File(terminal.binDirectory, "node")
        assertTrue("Friday's private terminal must contain the standalone Node executable.", node.isFile && node.canExecute())

        val forkChild = File(terminal.workspaceDirectory, "friday-node-fork-child.js")
        forkChild.writeText(
            """
            if (typeof process.send === "function") {
              process.send("FRIDAY_FORK_OK", () => process.disconnect());
            } else {
              process.exit(1);
            }
            """.trimIndent()
        )

        val script = """
            const cp = require("node:child_process");
            const assert = (ok, message) => { if (!ok) throw new Error(message); };
            const sync = cp.spawnSync("/system/bin/sh", ["-c", "printf sync-ok"], { encoding: "utf8" });
            assert(!sync.error && sync.status === 0 && sync.stdout === "sync-ok", "spawnSync failed: " + JSON.stringify({ error: sync.error && sync.error.message, status: sync.status, stdout: sync.stdout }));
            const exec = cp.execSync("printf exec-ok", { encoding: "utf8" });
            assert(exec === "exec-ok", "execSync failed: " + exec);
            const execFile = cp.execFileSync("/system/bin/sh", ["-c", "printf exec-file-ok"], { encoding: "utf8" });
            assert(execFile === "exec-file-ok", "execFileSync failed: " + execFile);
            async function main() {
              await new Promise((resolve, reject) => {
                const child = cp.spawn("/system/bin/sh", ["-c", "printf spawn-ok"], { stdio: ["ignore", "pipe", "pipe"] });
                let output = "";
                child.stdout.setEncoding("utf8");
                child.stdout.on("data", chunk => output += chunk);
                child.on("error", reject);
                child.on("close", code => code === 0 && output === "spawn-ok" ? resolve() : reject(new Error("spawn failed: " + code + " " + output)));
              });
              await new Promise((resolve, reject) => {
                const child = cp.fork(process.argv[1], [], { silent: true });
                let done = false;
                const timer = setTimeout(() => {
                  if (!done) {
                    child.kill("SIGKILL");
                    reject(new Error("fork timed out"));
                  }
                }, 5000);
                timer.unref();
                child.on("message", message => {
                  if (message === "FRIDAY_FORK_OK" && !done) {
                    done = true;
                    clearTimeout(timer);
                    child.disconnect();
                    resolve();
                  }
                });
                child.on("error", reject);
                child.on("close", code => {
                  if (!done && code !== 0) reject(new Error("fork exited with " + code));
                });
              });
              console.log("FRIDAY_NODE_CHILD_PROCESS_OK");
            }
            main().catch(error => { console.error(error); process.exitCode = 1; });
        """.trimIndent()
        assertTrue("The shell-quoted Node smoke script must not contain a single quote.", !script.contains("'"))
        val command = "node -e '$script' '${forkChild.absolutePath}'"
        val result = terminal.execute(command, timeoutMs = 30_000L, maxOutputBytes = 32 * 1024)
        assertTrue("Standalone Node child_process smoke failed: ${result.output}", result.succeeded)
        assertTrue("Node child_process smoke did not reach its success marker: ${result.output}", result.output.contains("FRIDAY_NODE_CHILD_PROCESS_OK"))
    }
}
