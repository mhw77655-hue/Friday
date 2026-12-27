package ai.friday.assistant.github.reporting

import java.util.Base64
import ai.friday.assistant.bootstrap.plan.requirePublicRepositoryForCloud
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import okio.Buffer
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubDevelopmentRepositoryClientTest {
    private val token = "github_pat_" + "x".repeat(40)
    private val sha1 = "1".repeat(40)
    private val sha2 = "2".repeat(40)
    private val sha3 = "3".repeat(40)
    private val sha4 = "4".repeat(40)
    private val sha5 = "5".repeat(40)

    @Test fun `owner reviewed patch dispatch sends only bounded workflow inputs`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val patch = "diff --git a/docs/a.md b/docs/a.md\\n"
            val encoded = Base64.getEncoder().encodeToString(patch.toByteArray())
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .dispatchOwnerReviewedPatch("patch-task-01", "Patch test title", "Patch test body", "main", "claude-patch/test-patch", encoded)
            assertEquals("dispatch_accepted", result.optString("status"))
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/repos/mhw77655-hue/Friday/actions/workflows/apply-owner-patch.yml/dispatches", request.path)
            assertEquals("Bearer " + token, request.getHeader("Authorization"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("main", payload.optString("ref"))
            val inputs = payload.getJSONObject("inputs")
            assertEquals("patch-task-01", inputs.optString("task_id"))
            assertEquals("Patch test title", inputs.optString("pull_request_title"))
            assertEquals("Patch test body", inputs.optString("pull_request_body"))
            assertEquals("main", inputs.optString("base_ref"))
            assertEquals("claude-patch/test-patch", inputs.optString("target_branch"))
            assertEquals(encoded, inputs.optString("patch_base64"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `owner reviewed patch dispatch rejects main and oversized patches before network`() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val oversized = Base64.getEncoder().encodeToString(ByteArray(32 * 1024 + 1))
            assertTrue(runCatching {
                client.dispatchOwnerReviewedPatch("patch-task-01", "Patch title", "Patch body", "../main", "claude-patch/test-patch", "ZGlmZg==")
            }.isFailure)
            assertTrue(runCatching {
                client.dispatchOwnerReviewedPatch("patch-task-01", "Patch title", "Patch body", "feature/work", "claude-patch/test-patch", oversized)
            }.isFailure)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `approved repository target derives its own API root and pull request owner`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"full_name":"mhw77655-hue/sites","private":true,"default_branch":"main","permissions":{"push":true}}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/sites").toString().trimEnd('/')
            val metadata = GitHubDevelopmentRepositoryClient(
                token, OkHttpClient(), apiRoot, "mhw77655-hue/sites"
            ).readRepositoryMetadata()
            assertEquals("mhw77655-hue/sites", metadata.getString("full_name"))
            assertTrue(metadata.getBoolean("private"))
            assertEquals("/repos/mhw77655-hue/sites", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate is committed to an isolated branch and opened as a pull request`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"object":{"sha":"$sha1"}}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"tree":{"sha":"$sha2"}}"""
        ))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"sha":"$sha3"}"""
        ))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"sha":"$sha4"}"""
        ))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"sha":"$sha1"}"""
        ))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"ref":"refs/heads/friday/candidate/phase0-test"}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"html_url":"https://github.com/mhw77655-hue/Friday/pull/123","number":123}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val result = client.publishCandidate(
                taskId = "phase0-test",
                title = "Friday candidate: phase 0 evidence",
                body = "Evidence and acceptance criteria.",
                changes = mapOf(
                    "mobile/app/src/main/java/ai/friday/assistant/Example.kt" to "package ai.friday.assistant\\n"
                )
            )
            assertEquals("friday/candidate/phase0-test", result.branch)
            assertEquals(sha1, result.commitSha)
            assertEquals(123, result.number)
            assertEquals("https://github.com/mhw77655-hue/Friday/pull/123", result.url)

            val observed = (0 until 9).map { server.takeRequest() }
            assertEquals(
                listOf("GET", "GET", "GET", "POST", "POST", "POST", "POST", "GET", "POST"),
                observed.map { it.method }
            )
            assertTrue(observed.all { it.getHeader("Authorization") == "Bearer " + token })
            assertTrue(observed[6].body.readUtf8().contains("refs/heads/friday/candidate/phase0-test"))
            assertTrue(observed[7].path.orEmpty().startsWith("/repos/mhw77655-hue/Friday/pulls?state=open"))
            assertTrue(observed[8].body.readUtf8().contains("mhw77655-hue:friday/candidate/phase0-test"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `retry appends changes to an existing candidate branch instead of dropping them`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"object":{"sha":"$sha3"}}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"tree":{"sha":"$sha2"}}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha4"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha1"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha5"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ref":"refs/heads/friday/candidate/phase0-test"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """[{"html_url":"https://github.com/mhw77655-hue/Friday/pull/123","number":123}]"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val result = client.publishCandidate(
                taskId = "phase0-test", title = "Friday candidate update", body = "Append evidence.",
                changes = mapOf("README.md" to "new content")
            )
            assertEquals(sha5, result.commitSha)
            assertEquals(123, result.number)
            assertEquals(7, server.requestCount)
            val requests = (0 until 7).map { server.takeRequest() }
            assertEquals(listOf("GET", "GET", "POST", "POST", "POST", "PATCH", "GET"), requests.map { it.method })
            assertTrue(requests[5].body.readUtf8().contains(sha5))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `recovery reuses immutable branch commit and opens missing pull request`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"object":{"sha":"$sha3"}}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"html_url":"https://github.com/mhw77655-hue/Friday/pull/124","number":124}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val recovered = client.recoverExistingCandidate(
                taskId = "phase0-test",
                title = "Recovered Friday candidate",
                recoveryBody = "Recovered after process death."
            )
            assertEquals(sha3, recovered?.commitSha)
            assertEquals(124, recovered?.number)
            assertEquals(3, server.requestCount)
            assertEquals("GET", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
            assertEquals("POST", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `read preflight verifies repository branch and canonical plan only`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"object":{"sha":"$sha1"}}"""
        ))
        val plan = "# Friday canonical plan"
        val planBody = JSONObject()
            .put("encoding", "base64")
            .put("content", Base64.getEncoder().encodeToString(plan.toByteArray()))
            .toString()
        server.enqueue(MockResponse().setResponseCode(200).setBody(planBody))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val message = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .verifyDevelopmentAccess()
            assertTrue(message.contains(sha1.take(12)))
            assertEquals(2, server.requestCount)
            assertEquals("GET", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `external Seat gate refuses private repositories before sharing source`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"private":true}"""))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val failure = runCatching {
                client.validateExternalShareableCandidate(
                    mapOf("mobile/app/src/main/java/ai/friday/assistant/Example.kt" to "class Example")
                )
            }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `cloud Builder refuses private repository before source retrieval`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"private":true}"""))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val failure = runCatching { requirePublicRepositoryForCloud(client) }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            // Only the authenticated repository metadata lookup occurred. No source
            // file, task projection, or candidate content was requested.
            assertEquals(1, server.requestCount)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `external Seat gate secret scans before source can leave the app`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"private":false}"""))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val failure = runCatching {
                client.validateExternalShareableCandidate(
                    mapOf(
                        "mobile/app/src/main/java/ai/friday/assistant/Example.kt" to
                            "val token = github_pat_" + "z".repeat(40)
                    )
                )
            }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `exact commit diff is fetched read only with diff accept header`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("diff --git a/A.kt b/A.kt"))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertTrue(client.readCommitDiff(sha1).contains("diff --git"))
            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("application/vnd.github.v3.diff", request.getHeader("Accept"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate remains pending while a legacy commit status context is pending with Actions workflow runs`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"total_count":1,"workflow_runs":[{"name":"Android emulator","status":"completed","conclusion":"success"}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"state":"pending","statuses":[{"context":"required-external-check","state":"pending"}]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val checks = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .inspectCandidateChecks(sha1)
            assertEquals("/repos/mhw77655-hue/Friday/actions/runs?head_sha=$sha1&per_page=100", server.takeRequest().path)
            assertEquals("PENDING", checks.state)
            assertEquals(1, checks.total)
            assertEquals(1, checks.completed)
            assertEquals(0, checks.failed)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `completed Actions workflow runs can pass when GitHub has no legacy status contexts`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"total_count":1,"workflow_runs":[{"name":"Android emulator","status":"completed","conclusion":"success"}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"state":"pending","statuses":[]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val checks = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .inspectCandidateChecks(sha1)
            assertEquals("/repos/mhw77655-hue/Friday/actions/runs?head_sha=$sha1&per_page=100", server.takeRequest().path)
            assertEquals("SUCCESS", checks.state)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `failed Actions workflow run blocks candidate promotion even if combined status is green`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"total_count":1,"workflow_runs":[{"id":321,"name":"build","status":"completed","conclusion":"failure"}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"jobs":[{"name":"Disposable Android phone twin (instrumented)","conclusion":"failure","steps":[{"name":"Run exact candidate on a disposable Android phone","conclusion":"failure"}]}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"state":"success","statuses":[]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val checks = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .inspectCandidateChecks(sha1)
            assertEquals("/repos/mhw77655-hue/Friday/actions/runs?head_sha=$sha1&per_page=100", server.takeRequest().path)
            assertEquals("FAILURE", checks.state)
            assertEquals(1, checks.failed)
            assertTrue(checks.details.any { it.contains("failed-job:Disposable Android phone twin (instrumented):failure") })
            assertTrue(checks.details.any { it.contains("failed-step:Run exact candidate on a disposable Android phone:failure") })
        } finally {
            server.shutdown()
        }
    }

    @Test fun `publisher refuses unsafe paths and credential-like source before network access`() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val unsafePath = runCatching {
                client.publishCandidate(
                    "phase0-test", "Title", "Body",
                    mapOf("../../.github/workflows/build.yml" to "name: injected")
                )
            }.exceptionOrNull()
            assertTrue(unsafePath is IllegalArgumentException)

            val secret = runCatching {
                client.publishCandidate(
                    "phase0-test", "Title", "Body",
                    mapOf(
                        "mobile/app/src/main/java/ai/friday/assistant/Example.kt" to
                            "val token = github_pat_" + "z".repeat(40)
                    )
                )
            }.exceptionOrNull()
            assertTrue(secret is IllegalArgumentException)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `OpenCode dispatch creates a durable task request without Actions write scope`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"workflow_runs":[]}"""))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"commit":{"sha":"$sha1"}}"""))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertEquals(null, client.dispatchOpenCodeBuilder(
                "task-abc123", "Fix bounded issue", "Only edit the proxy and tests.", "Diff stays in scope."
            ))
            val lookup = server.takeRequest()
            assertEquals("GET", lookup.method)
            assertTrue(lookup.path!!.endsWith("/actions/workflows/opencode-builder.yml/runs?branch=main&per_page=100"))
            val preflight = server.takeRequest()
            assertEquals("GET", preflight.method)
            assertEquals("/repos/mhw77655-hue/Friday/contents/builder-requests/task-abc123.json", preflight.path)
            val create = server.takeRequest()
            assertEquals("PUT", create.method)
            assertEquals(preflight.path, create.path)
            val payload = JSONObject(create.body.readUtf8())
            assertEquals("main", payload.getString("branch"))
            assertEquals("Friday OpenCode task task-abc123", payload.getString("message"))
            val request = JSONObject(String(Base64.getDecoder().decode(payload.getString("content")), Charsets.UTF_8))
            assertEquals("Fix bounded issue", request.getString("goal"))
            assertEquals("Only edit the proxy and tests.", request.getString("instructions"))
            assertEquals("Diff stays in scope.", request.getString("acceptance_criteria"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `OpenCode dispatch reuses an identical durable request after an ambiguous prior response`() {
        val taskDocument = JSONObject()
            .put("goal", "Fix bounded issue")
            .put("instructions", "Only edit the proxy and tests.")
            .put("acceptance_criteria", "Diff stays in scope.")
            .toString(2) + "\n"
        val encoded = Base64.getEncoder().encodeToString(taskDocument.toByteArray(Charsets.UTF_8))
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"workflow_runs":[]}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            JSONObject().put("content", encoded).toString()
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertEquals(null, client.dispatchOpenCodeBuilder(
                "task-abc123", "Fix bounded issue", "Only edit the proxy and tests.", "Diff stays in scope."
            ))
            assertEquals(2, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `OpenCode task run lookup includes push-triggered request commits`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"workflow_runs":[{"name":"Friday OpenCode task task-abc123","display_title":"Friday OpenCode task task-abc123","id":654,"status":"in_progress","html_url":"https://github.com/mhw77655-hue/Friday/actions/runs/654","head_sha":"$sha1"}]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val run = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .findOpenCodeBuilderRun("task-abc123")
            assertEquals(654L, run?.id)
            assertEquals("in_progress", run?.status)
            assertEquals(sha1, run?.headSha)
            assertTrue(server.takeRequest().path!!.endsWith(
                "/actions/workflows/opencode-builder.yml/runs?branch=main&per_page=100"
            ))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox dispatch sends only typed task sha and fixed profile`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"workflow_run_id":654,"html_url":"https://github.com/mhw77655-hue/Friday/actions/runs/654"}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val runId = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .dispatchCandidateSandbox("task-abc123", sha1)
            assertEquals(654L, runId)
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertTrue(request.path!!.endsWith("/actions/workflows/candidate-sandbox.yml/dispatches"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("main", payload.getString("ref"))
            val inputs = payload.getJSONObject("inputs")
            assertEquals("task-abc123", inputs.getString("task_id"))
            assertEquals(sha1, inputs.getString("candidate_sha"))
            assertEquals("android-debug", inputs.getString("test_profile"))
            assertFalse(inputs.getBoolean("ci_failed"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox dispatch accepts the fixed instrumented profile`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            client.dispatchCandidateSandbox("task-abc123", sha1, ciFailed = true, testProfile = "android-instrumented")
            val request = server.takeRequest()
            val inputs = JSONObject(request.body.readUtf8()).getJSONObject("inputs")
            assertEquals("android-instrumented", inputs.getString("test_profile"))
            assertTrue(inputs.getBoolean("ci_failed"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox selects instrumentation only for failed emulator evidence`() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertEquals("android-debug", client.selectCandidateSandboxProfile(listOf("JVM unit tests:completed:failure")))
            assertEquals("android-instrumented", client.selectCandidateSandboxProfile(
                listOf("failed-job:Disposable Android phone twin (instrumented):failure")
            ))
            assertEquals("android-instrumented", client.selectCandidateSandboxProfile(
                listOf("failed-step:Run exact candidate on a disposable Android phone:failure")
            ))
            assertEquals("android-debug", client.selectCandidateSandboxProfile(
                listOf("failed-job:Disposable Android phone twin (instrumented):success")
            ))
            assertEquals("android-debug", client.selectCandidateSandboxProfile(
                listOf("failed-job:Gradle build:failure", "failed-step:Run JVM unit tests:failure")
            ))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox dispatch rejects unknown profile before network access`() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertTrue(runCatching {
                client.dispatchCandidateSandbox("task-abc123", sha1, testProfile = "arbitrary-shell")
            }.isFailure)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox dispatch carries CI failure to REA trigger`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .dispatchCandidateSandbox("task-abc123", sha1, ciFailed = true)
            val payload = JSONObject(server.takeRequest().body.readUtf8())
            assertTrue(payload.getJSONObject("inputs").getBoolean("ci_failed"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox dispatch rejects malformed task and sha before network access`() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertTrue(runCatching { client.dispatchCandidateSandbox("../bad", sha1) }.isFailure)
            assertTrue(runCatching { client.dispatchCandidateSandbox("task-abc123", "not-a-sha") }.isFailure)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox run lookup matches exact Friday task run name`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"workflow_runs":[{"id":654,"display_title":"Friday sandbox task task-abc123","status":"completed","conclusion":"success","html_url":"https://github.com/mhw77655-hue/Friday/actions/runs/654","head_sha":"$sha1"}]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val run = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .findCandidateSandboxRun("task-abc123")
            assertEquals(654L, run?.id)
            assertEquals("completed", run?.status)
            assertEquals("success", run?.conclusion)
            assertEquals(sha1, run?.headSha)
            assertTrue(server.takeRequest().path!!.contains("candidate-sandbox.yml"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `candidate sandbox evidence reads bounded exact root summary json`() {
        val summary = """{"schema_version":1,"task_id":"task-abc123","expected_commit_sha":"$sha1","checked_out_commit_sha":"$sha1","test_profile":"android-debug","status":"PASS","apk_sha256":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"""
        val archiveBytes = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("summary.json"))
                zip.write(summary.toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"artifacts":[{"id":790,"name":"friday-candidate-sandbox-654","expired":false}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(archiveBytes)))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .downloadCandidateSandboxSummary(654L)
            assertEquals(summary, result)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `REA dispatch is pinned to Friday workflow and protected main ref`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            client.dispatchReaInvestigation("friday-rea-abc12345")
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertTrue(request.path!!.endsWith("/actions/workflows/rea-investigation.yml/dispatches"))
            assertEquals("Bearer " + token, request.getHeader("Authorization"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("main", payload.getString("ref"))
            assertEquals("friday-rea-abc12345", payload.getJSONObject("inputs").getString("investigation_id"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `REA dispatch accepts current GitHub 200 response and captures run id`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"workflow_run_id":987,"run_url":"https://api.github.com/repos/mhw77655-hue/Friday/actions/runs/987","html_url":"https://github.com/mhw77655-hue/Friday/actions/runs/987"}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val runId = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .dispatchReaInvestigation("friday-rea-abc12345")
            assertEquals(987L, runId)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `REA dispatch rejects arbitrary refs and malformed identifiers before network access`() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertTrue(runCatching { client.dispatchReaInvestigation("bad", "feature/unsafe") }.isFailure)
            assertTrue(runCatching { client.dispatchReaInvestigation("bad") }.isFailure)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `REA run lookup matches the exact Friday generated investigation id`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"workflow_runs":[{"id":456,"display_title":"Friday REA investigation friday-rea-abc12345","status":"completed","conclusion":"success","html_url":"https://github.com/mhw77655-hue/Friday/actions/runs/456","head_sha":"$sha1"}]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val run = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .findReaInvestigationRun("friday-rea-abc12345")
            assertEquals(456L, run?.id)
            assertEquals("completed", run?.status)
            assertEquals("success", run?.conclusion)
            assertEquals(sha1, run?.headSha)
            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertTrue(request.path!!.contains("workflow_dispatch"))
            assertTrue(request.path!!.contains("rea-investigation.yml"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `REA evidence download reads only bounded root summary JSON from the artifact`() {
        val summary = """{"schema_version":1,"targets":[{"name":"friday","sha256":"$sha1"}]}"""
        val archiveBytes = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("investigation-summary.json"))
                zip.write(summary.toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("friday.rea.json"))
                zip.write("{}".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"artifacts":[{"id":789,"name":"friday-rea-android-evidence-456","expired":false}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(archiveBytes)))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .downloadReaInvestigationSummary(456L)
            assertEquals(summary, result)
            val metadataRequest = server.takeRequest()
            val downloadRequest = server.takeRequest()
            assertEquals("GET", metadataRequest.method)
            assertEquals("GET", downloadRequest.method)
            assertTrue(downloadRequest.path!!.endsWith("/actions/artifacts/789/zip"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `REA evidence download refuses path prefixed summary entries`() {
        val archiveBytes = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("../investigation-summary.json"))
                zip.write("""{"schema_version":1}""".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"artifacts":[{"id":790,"name":"friday-rea-android-evidence-457","expired":false}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(archiveBytes)))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val failure = runCatching {
                GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                    .downloadReaInvestigationSummary(457L)
            }.exceptionOrNull()
            assertTrue(failure is java.io.IOException)
        } finally {
            server.shutdown()
        }
    }

    @Test fun dispatchNeomasInvestigationUsesOnlyApprovedWorkflowInputs() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertTrue(client.dispatchNeomasInvestigation("friday-rea-abc12345") == null)
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertTrue(request.path!!.endsWith("/actions/workflows/rea-neomas-investigation.yml/dispatches"))
            val payload = JSONObject(request.body.readUtf8())
            assertEquals("main", payload.getString("ref"))
            val inputs = payload.getJSONObject("inputs")
            assertEquals("friday-rea-abc12345", inputs.getString("investigation_id"))
            assertEquals("https://neomas.app/", inputs.getString("target_url"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun dispatchNeomasRejectsUnapprovedOriginsBeforeNetworkAccess() {
        val server = MockWebServer()
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            assertTrue(runCatching {
                client.dispatchNeomasInvestigation("friday-rea-abc12345", "https://example.com/")
            }.isFailure)
            assertTrue(runCatching {
                client.dispatchNeomasInvestigation("bad", "https://neomas.app/")
            }.isFailure)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun findNeomasInvestigationRunMatchesTheFridayInvestigationId() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"workflow_runs":[{"id":987,"display_title":"Friday REA Neomas investigation friday-rea-abc12345","status":"completed","conclusion":"success","html_url":"https://github.com/mhw77655-hue/Friday/actions/runs/987","head_sha":"$sha1"}]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val run = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .findNeomasInvestigationRun("friday-rea-abc12345")
            assertEquals(987L, run?.id)
            assertEquals("success", run?.conclusion)
            assertTrue(server.takeRequest().path!!.contains("rea-neomas-investigation.yml"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun downloadNeomasAssimilationPacketReadsOnlyValidatedRootPacket() {
        val evidenceId = "ev_" + "a".repeat(64)
        val packet = JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", "rea_packet_" + "b".repeat(32))
            .put("target", JSONObject().put("kind", "website").put("locator", "https://neomas.app/"))
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false))
            .put("assimilation", JSONObject().put("execution_allowed", false))
            .put("evidence_records", org.json.JSONArray().put(JSONObject().put("evidence_id", evidenceId)))
            .put("evidence_refs", org.json.JSONArray().put(evidenceId))
            .put("findings", org.json.JSONArray())
            .put("capability_candidates", org.json.JSONArray().put(JSONObject()
                .put("candidate_id", "friday_memory_resurface_review")
                .put("execution_allowed", false)))
            .put("adaptation_plan", JSONObject()
                .put("owner_review_required", true)
                .put("execution_allowed", false)
                .put("proposal_ids", org.json.JSONArray().put("friday_memory_resurface_review")))
            .put("raw_results", org.json.JSONArray().put(JSONObject().put("tool", "inspect_web_page")))
            .toString()
        val archiveBytes = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("neomas-friday-assimilation.json"))
                zip.write(packet.toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("neomas-rea-raw-evidence.json"))
                zip.write("{}".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"artifacts":[{"id":991,"name":"friday-rea-neomas","expired":false}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(archiveBytes)))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .downloadNeomasAssimilationPacket(987L)
            assertEquals(packet, result)
            assertEquals(2, server.requestCount)
            assertTrue(server.takeRequest().path!!.contains("/actions/runs/987/artifacts"))
            assertTrue(server.takeRequest().path!!.endsWith("/actions/artifacts/991/zip"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun downloadNeomasAssimilationPacketRejectsUnsafeEvidence() {
        val packet = JSONObject()
            .put("schema", "friday.rea-assimilation/v1")
            .put("packet_id", "rea_packet_" + "b".repeat(32))
            .put("target", JSONObject().put("kind", "website").put("locator", "https://neomas.app/"))
            .put("trust", JSONObject()
                .put("source_content", "untrusted")
                .put("model_or_tool_output_is_authority", false)
                .put("executable_instructions", false))
            .put("assimilation", JSONObject().put("execution_allowed", true))
            .put("evidence_records", org.json.JSONArray().put(JSONObject().put("evidence_id", "ev_" + "a".repeat(64))))
            .put("evidence_refs", org.json.JSONArray().put("ev_" + "a".repeat(64)))
            .put("findings", org.json.JSONArray())
            .put("raw_results", org.json.JSONArray().put(JSONObject()))
            .toString()
        val archiveBytes = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("neomas-friday-assimilation.json"))
                zip.write(packet.toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"artifacts":[{"id":992,"name":"friday-rea-neomas","expired":false}]}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(archiveBytes)))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val failure = runCatching {
                GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                    .downloadNeomasAssimilationPacket(988L)
            }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException || failure is java.io.IOException)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `Claude repository metadata and tree reads return bounded safe fields`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"full_name":"mhw77655-hue/Friday","private":false,"visibility":"public","default_branch":"main","size":12345,"language":"Kotlin","license":{"key":"apache-2.0","name":"Apache License 2.0","spdx_id":"Apache-2.0","url":"https://api.github.com/licenses/apache-2.0"},"archived":false,"disabled":false,"fork":false,"open_issues_count":17,"stargazers_count":2,"watchers_count":2,"subscribers_count":1,"created_at":"2020-01-01T00:00:00Z","updated_at":"2026-12-21T00:00:00Z","pushed_at":"2026-12-21T00:00:00Z","topics":["android","assistant"],"permissions":{"pull":true,"push":true,"admin":false},"owner":{"email":"must-not-return"}}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"truncated":false,"tree":[{"path":"CLAUDE.md","type":"blob","sha":"$sha1","size":120},{"path":"docs/CLAUDE_COMPANION.md","type":"blob","sha":"$sha2","size":500}]}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val metadata = client.readRepositoryMetadata()
            assertEquals("mhw77655-hue/Friday", metadata.getString("full_name"))
            assertEquals("main", metadata.getString("default_branch"))
            assertEquals(12345L, metadata.getLong("size_kb"))
            assertEquals("Apache-2.0", metadata.getJSONObject("license").getString("spdx_id"))
            assertEquals("Kotlin", metadata.getString("language"))
            assertEquals("android", metadata.getJSONArray("topics").getString(0))
            assertEquals(17, metadata.getInt("open_issues_count"))
            assertTrue(metadata.getJSONObject("permissions").getBoolean("push"))
            assertFalse(metadata.has("owner"))
            val tree = client.readRepositoryTree(ref = "main", path = "docs", limit = 10)
            assertEquals(1, tree.getInt("count"))
            assertEquals("docs/CLAUDE_COMPANION.md", tree.getJSONArray("entries").getJSONObject(0).getString("path"))
            assertEquals("GET", server.takeRequest().method)
            assertEquals("GET", server.takeRequest().method)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `Claude repository tree and source file reads paginate with line metadata`() {
        val server = MockWebServer()
        val treeBody = """{"truncated":false,"tree":[
            {"path":"a.kt","type":"blob","sha":"$sha1","size":10},
            {"path":"b.kt","type":"blob","sha":"$sha2","size":20},
            {"path":"c.kt","type":"blob","sha":"$sha3","size":30}
        ]}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(treeBody))
        server.enqueue(MockResponse().setResponseCode(200).setBody(treeBody))
        val source = "one\ntwo\nthree\nfour"
        val encoded = Base64.getEncoder().encodeToString(source.toByteArray(Charsets.UTF_8))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"encoding":"base64","content":"$encoded"}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val first = client.readRepositoryTree(ref = "main", limit = 2, page = 1)
            assertEquals(3, first.getInt("total_count"))
            assertEquals(2, first.getInt("count"))
            assertTrue(first.getBoolean("has_more"))
            val second = client.readRepositoryTree(ref = "main", limit = 2, page = 2)
            assertEquals(1, second.getInt("count"))
            assertFalse(second.getBoolean("has_more"))

            val range = client.readSourceFileRange(
                path = "docs/FRIDAY_DELIVERY_PLAN.md",
                ref = "main",
                startLine = 2,
                endLine = 3
            )
            assertEquals("two\nthree", range.getString("content"))
            assertEquals(4, range.getInt("total_lines"))
            assertEquals(2, range.getInt("start_line"))
            assertEquals(3, range.getInt("end_line"))
            assertTrue(range.getBoolean("has_more"))

            val requests = (0 until 3).map { server.takeRequest() }
            assertEquals("/repos/mhw77655-hue/Friday/git/trees/main?recursive=1", requests[0].path)
            assertEquals("/repos/mhw77655-hue/Friday/git/trees/main?recursive=1", requests[1].path)
            assertEquals("/repos/mhw77655-hue/Friday/contents/docs/FRIDAY_DELIVERY_PLAN.md?ref=main", requests[2].path)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `Claude GitHub inventory paginates every repository audit resource and redacts comments`() {
        val historySha = "5".repeat(40)
        val server = MockWebServer()
        val secret = "github_pat_" + "x".repeat(40)
        val responses = listOf(
            """[{"name":"main","protected":true,"commit":{"sha":"$sha1","url":"https://api.github.com/commits/$sha1"}}]""",
            """[]""",
            """[{"number":1,"title":"Issue","state":"open","html_url":"https://github.com/mhw77655-hue/Friday/issues/1","created_at":"2026-12-21T00:00:00Z","updated_at":"2026-12-21T00:00:00Z","comments":1,"body":"issue body","labels":[{"name":"bug"}]},{"number":2,"title":"A PR, not an issue","state":"open","pull_request":{"url":"https://api.github.com/pulls/2"}}]""",
            """[{"number":43,"title":"PR","state":"closed","draft":false,"merged":true,"merged_at":"2026-12-21T00:00:00Z","html_url":"https://github.com/mhw77655-hue/Friday/pull/43","head":{"sha":"$sha2","ref":"feature/test"},"base":{"ref":"main"},"updated_at":"2026-12-21T00:00:00Z","comments":2,"review_comments":1}]""",
            """[{"id":1,"user":{"login":"reviewer"},"body":"$secret","created_at":"2026-12-21T00:00:00Z","html_url":"https://github.com/comment/1"}]""",
            """[{"id":2,"user":{"login":"reviewer"},"body":"approved","state":"APPROVED","submitted_at":"2026-12-21T00:00:00Z"}]""",
            """[{"id":3,"user":{"login":"reviewer"},"body":"inline note","path":"src/A.kt","line":10,"commit_id":"$sha2"}]""",
            """[{"id":4,"tag_name":"v1.2.3","name":"Friday release","draft":false,"prerelease":false,"published_at":"2026-12-21T00:00:00Z","html_url":"https://github.com/release/4","assets":[{"id":5,"name":"Friday.apk","size":1234,"state":"uploaded","download_count":2}]}]""",
            """{"total_count":1,"workflows":[{"id":6,"name":"Android CI","path":".github/workflows/android.yml","state":"active"}]}""",
            """{"total_count":1,"workflow_runs":[{"id":7,"name":"Android CI","display_title":"CI run","event":"push","status":"completed","conclusion":"success","head_branch":"main","head_sha":"$sha3","workflow_id":6,"run_number":7,"run_attempt":1,"created_at":"2026-12-21T00:00:00Z","updated_at":"2026-12-21T00:00:00Z","html_url":"https://github.com/run/7"}]}""",
            """{"total_count":1,"artifacts":[{"id":8,"name":"junit","size_in_bytes":100,"expired":false,"created_at":"2026-12-21T00:00:00Z","expires_at":"2026-12-22T00:00:00Z","workflow_run":{"id":7,"head_branch":"main","head_sha":"$sha3"}}]}""",
            """{"total_count":1,"artifacts":[{"id":9,"name":"phone-twin","size_in_bytes":200,"expired":false,"workflow_run":{"id":77,"head_branch":"feature/test","head_sha":"$sha2"}}]}""",
            """[{"filename":"src/A.kt","status":"modified","additions":1,"deletions":2,"changes":3,"patch":"@@ -1 +1 @@\n-old\n+new"}]""",
            """[{"sha":"$sha4","commit":{"message":"Fix audit wiring","author":{"name":"Developer","date":"2026-12-20T12:00:00Z"},"committer":{"date":"2026-12-20T12:00:00Z"}},"author":{"login":"developer"},"parents":[{"sha":"$sha3"}],"html_url":"https://github.com/commit/$sha4"}]""",
            """[{"id":10,"user":{"login":"developer"},"body":"commit comment","created_at":"2026-12-21T00:00:00Z","path":"src/A.kt","line":12,"commit_id":"$sha4"}]""",
            """[{"sha":"$historySha","commit":{"message":"Historical commit","author":{"name":"Developer","date":"2026-12-19T10:00:00Z"},"committer":{"date":"2026-12-19T10:05:00Z"}},"author":{"login":"developer"},"parents":[{"sha":"$sha4"},{"sha":"$sha3"}],"html_url":"https://github.com/commit/$historySha"}]"""
        )
        responses.forEach { server.enqueue(MockResponse().setResponseCode(200).setBody(it)) }
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val branches = client.readRepositoryInventory("branches", page = 1, perPage = 1)
            val branchesNext = client.readRepositoryInventory("branches", page = 2, perPage = 1)
            val issues = client.readRepositoryInventory("issues", state = "all")
            val pulls = client.readRepositoryInventory("pulls", state = "closed")
            val issueComments = client.readRepositoryInventory("issue_comments", number = 1)
            val reviews = client.readRepositoryInventory("pull_reviews", number = 43)
            val reviewComments = client.readRepositoryInventory("pull_review_comments", number = 43)
            val releases = client.readRepositoryInventory("releases")
            val workflows = client.readRepositoryInventory("workflows")
            val runs = client.readRepositoryInventory("workflow_runs", headSha = sha3, status = "completed")
            val artifacts = client.readRepositoryInventory("artifacts")
            val runArtifacts = client.readRepositoryInventory("run_artifacts", runId = 77L)
            val files = client.readRepositoryInventory("pull_files", number = 43)
            val commits = client.readRepositoryInventory("pull_commits", number = 43)
            val commitComments = client.readRepositoryInventory("commit_comments", sha = sha4)
            val history = client.readRepositoryInventory("commits")

            assertEquals("main", branches.getJSONArray("items").getJSONObject(0).getString("name"))
            assertEquals(1, branches.getInt("page"))
            assertTrue(branches.getBoolean("has_more"))
            assertFalse(branchesNext.getBoolean("has_more"))
            assertEquals(2, branchesNext.getInt("page"))
            assertEquals(1, issues.getJSONArray("items").length())
            assertEquals("Issue", issues.getJSONArray("items").getJSONObject(0).getString("title"))
            assertEquals(43, pulls.getJSONArray("items").getJSONObject(0).getInt("number"))
            val safeComment = issueComments.getJSONArray("items").getJSONObject(0).getString("body")
            assertTrue(safeComment.contains("[REDACTED]"))
            assertFalse(safeComment.contains("github_pat_"))
            assertEquals("APPROVED", reviews.getJSONArray("items").getJSONObject(0).getString("state"))
            assertEquals("src/A.kt", reviewComments.getJSONArray("items").getJSONObject(0).getString("path"))
            assertEquals("Friday.apk", releases.getJSONArray("items").getJSONObject(0)
                .getJSONArray("assets").getJSONObject(0).getString("name"))
            assertEquals(".github/workflows/android.yml", workflows.getJSONArray("items").getJSONObject(0).getString("path"))
            assertEquals("success", runs.getJSONArray("items").getJSONObject(0).getString("conclusion"))
            assertEquals(7L, artifacts.getJSONArray("items").getJSONObject(0).getLong("workflow_run_id"))
            assertEquals(77L, runArtifacts.getJSONArray("items").getJSONObject(0).getLong("workflow_run_id"))
            assertEquals("src/A.kt", files.getJSONArray("items").getJSONObject(0).getString("filename"))
            assertEquals(sha4, commits.getJSONArray("items").getJSONObject(0).getString("sha"))
            assertEquals("commit comment", commitComments.getJSONArray("items").getJSONObject(0).getString("body"))
            assertEquals(historySha, history.getJSONArray("items").getJSONObject(0).getString("sha"))
            assertEquals("Historical commit", history.getJSONArray("items").getJSONObject(0).getString("message"))
            assertEquals("developer", history.getJSONArray("items").getJSONObject(0).getString("author"))
            assertEquals("2026-12-19T10:00:00Z", history.getJSONArray("items").getJSONObject(0).getString("author_date"))
            assertEquals(2, history.getJSONArray("items").getJSONObject(0).getInt("parent_count"))
            assertEquals(2, history.getJSONArray("items").getJSONObject(0).getJSONArray("parents").length())

            val expectedPaths = listOf(
                "/repos/mhw77655-hue/Friday/branches?per_page=1&page=1",
                "/repos/mhw77655-hue/Friday/branches?per_page=1&page=2",
                "/repos/mhw77655-hue/Friday/issues?state=all&per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/pulls?state=closed&per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/issues/1/comments?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/pulls/43/reviews?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/pulls/43/comments?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/releases?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/actions/workflows?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/actions/runs?per_page=20&page=1&head_sha=$sha3&status=completed",
                "/repos/mhw77655-hue/Friday/actions/artifacts?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/actions/runs/77/artifacts?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/pulls/43/files?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/pulls/43/commits?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/commits/$sha4/comments?per_page=20&page=1",
                "/repos/mhw77655-hue/Friday/commits?per_page=20&page=1"
            )
            val requests = (0 until expectedPaths.size).map { server.takeRequest() }
            assertEquals(expectedPaths, requests.map { it.path })
            assertTrue(requests.all { it.getHeader("Authorization") == "Bearer " + token })
        } finally {
            server.shutdown()
        }
    }

    @Test fun `Claude issue listing excludes pull requests and caps issue bodies`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """[
              {"number":1,"title":"Issue","state":"open","html_url":"https://github.com/mhw77655-hue/Friday/issues/1","updated_at":"2026-12-21T00:00:00Z","body":"${"x".repeat(1500)}"},
              {"number":2,"title":"Pull request","state":"open","pull_request":{"url":"https://api.github.com/repos/mhw77655-hue/Friday/pulls/2"}}
            ]"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val issues = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .listRepositoryIssues(limit = 2)
            assertEquals(1, issues.length())
            assertEquals(1000, issues.getJSONObject(0).getString("body").length)
            assertEquals("/repos/mhw77655-hue/Friday/issues?state=open&per_page=2", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `Claude workflow job logs are extracted from a bounded zip and secret-redacted`() {
        val archive = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("job.txt"))
                zip.write("Build started\n".toByteArray())
                zip.write(("github_pat_" + "x".repeat(40)).toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(archive)))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .readRepositoryWorkflowJobLogs(456L)
            assertTrue(result.getString("logs").contains("Build started"))
            assertFalse(result.getString("logs").contains("github_pat_"))
            assertEquals("/repos/mhw77655-hue/Friday/actions/jobs/456/logs", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `copy file reads bytes by repository reference and commits them without Claude payload`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"encoding":"base64","content":"AAECAwQ="}"""
        ))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"object":{"sha":"$sha1"}}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha3"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"tree":{"sha":"$sha2"}}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha4"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha5"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"ref":"refs/heads/friday/candidate/copy-task-01"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"html_url":"https://github.com/mhw77655-hue/Friday/pull/237","number":237}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .copyFileToCandidate(
                    "copy-task-01", "Copy logo", "Copy exact bytes.",
                    "mhw77655-hue/Friday", "main", "assets/logo.png", "sites/demo/logo.png"
                )
            assertEquals(237, result.number)
            val requests = (0 until 10).map { server.takeRequest() }
            assertEquals("/repos/mhw77655-hue/Friday/contents/assets/logo.png?ref=main", requests[0].path)
            assertTrue(requests[3].body.readUtf8().contains("AAECAwQ="))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `reference-based append fetches source in Friday and commits only the small edit instruction`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"encoding":"base64","content":"aGVsbG8K"}"""
        ))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"object":{"sha":"$sha1"}}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"tree":{"sha":"$sha2"}}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha3"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha4"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha5"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"ref":"refs/heads/friday/candidate/edit-task-01"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"html_url":"https://github.com/mhw77655-hue/Friday/pull/236","number":236}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .publishCandidateEdits(
                    "edit-task-01", "Append README", "Reference-based change.",
                    listOf(GitHubDevelopmentRepositoryClient.FileEdit(
                        operation = "append", path = "README.md", content = "appended"
                    ))
                )
            assertEquals(236, result.number)
            assertEquals(11, server.requestCount)
            val requests = (0 until 11).map { server.takeRequest() }
            assertEquals("/repos/mhw77655-hue/Friday/contents/README.md?ref=main", requests[1].path)
            assertTrue(requests[5].body.readUtf8().contains("hello\\nappended"))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `shared binary assets are uploaded as base64 Git blobs without text conversion`() {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    request.method == "GET" && path.endsWith("/git/ref/heads/friday/candidate/binary-task-01") ->
                        MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}""")
                    request.method == "GET" && path.endsWith("/git/ref/heads/main") ->
                        MockResponse().setResponseCode(200).setBody("""{"object":{"sha":"$sha1"}}""")
                    request.method == "GET" && path.endsWith("/git/commits/$sha1") ->
                        MockResponse().setResponseCode(200).setBody("""{"tree":{"sha":"$sha2"}}""")
                    request.method == "POST" && path.endsWith("/git/blobs") ->
                        MockResponse().setResponseCode(201).setBody("""{"sha":"$sha3"}""")
                    request.method == "POST" && path.endsWith("/git/trees") ->
                        MockResponse().setResponseCode(201).setBody("""{"sha":"$sha4"}""")
                    request.method == "POST" && path.endsWith("/git/commits") ->
                        MockResponse().setResponseCode(201).setBody("""{"sha":"$sha5"}""")
                    request.method == "POST" && path.endsWith("/git/refs") ->
                        MockResponse().setResponseCode(201).setBody("""{"ref":"refs/heads/friday/candidate/binary-task-01"}""")
                    request.method == "GET" && path.contains("/pulls?state=open") ->
                        MockResponse().setResponseCode(200).setBody("[]")
                    request.method == "POST" && path.endsWith("/pulls") ->
                        MockResponse().setResponseCode(201).setBody(
                            """{"html_url":"https://github.com/mhw77655-hue/Friday/pull/235","number":235}"""
                        )
                    else -> MockResponse().setResponseCode(500).setBody("Unexpected request: ${request.method} $path")
                }
            }
        }
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val bytes = byteArrayOf(0, 1, 2, 127, -1)
            val result = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
                .publishCandidateBinaryFiles(
                    "binary-task-01", "Add shared logo", "Owner-shared binary asset.",
                    mapOf("sites/demo/logo.png" to bytes)
                )
            assertEquals(235, result.number)
            val requests = (0 until 9).map { server.takeRequest() }
            assertEquals(listOf("GET", "GET", "POST", "GET", "POST", "POST", "POST", "GET", "POST"),
                requests.map { it.method })
            val blob = requests[2].body.readUtf8()
            assertTrue(blob.contains("\"encoding\":\"base64\""))
            assertTrue(blob.contains(java.util.Base64.getEncoder().encodeToString(bytes)))
        } finally {
            server.shutdown()
        }
    }

    @Test fun `Claude candidate publisher appends new root and workflow changes to an existing branch`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"object":{"sha":"$sha3"}}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"tree":{"sha":"$sha2"}}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha4"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha1"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha2"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"sha":"$sha5"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ref":"refs/heads/friday/candidate/claude-task-0001"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """[{"html_url":"https://github.com/mhw77655-hue/Friday/pull/234","number":234}]"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val result = client.publishCandidate(
                taskId = "claude-task-0001", title = "Claude proposal", body = "Review",
                changes = mapOf(
                    "README.md" to "new root content",
                    ".github/workflows/build.yml" to "name: changed"
                ),
                allowWorkflowChanges = true
            )
            assertEquals(sha5, result.commitSha)
            assertEquals(234, result.number)
            assertEquals(8, server.requestCount)
            val requests = (0 until 8).map { server.takeRequest() }
            assertEquals(listOf("GET", "GET", "POST", "POST", "POST", "POST", "PATCH", "GET"), requests.map { it.method })
            assertTrue(requests[6].body.readUtf8().contains(sha5))
        } finally {
            server.shutdown()
        }
    }


    @Test fun `custom repository owner is used when creating a durable task issue`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"number":12,"html_url":"https://github.com/venodev/sites/issues/12","state":"open","title":"[Friday Task owner-scope-01] Research","user":{"login":"venodev"}}"""
        ))
        server.start()
        try {
            val apiRoot = server.url("/repos/venodev/sites").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot, "venodev/sites")
            val issue = client.createOrFindAgentTaskIssue("owner-scope-01", "Research", "Reviewed task envelope")
            assertEquals(12, issue.number)
            assertEquals("/repos/venodev/sites/issues?state=all&per_page=100&page=1", server.takeRequest().path)
            assertEquals("/repos/venodev/sites/issues", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `repository REST bridge rejects oversized response while streaming`() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("x".repeat(256 * 1024 + 1))
        )
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val failure = runCatching {
                client.executeRepositoryApi("GET", "contents/README.md")
            }.exceptionOrNull()
            assertEquals("github_api_response_too_large", failure?.message)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test fun `repository REST bridge stays inside approved repo and never returns credential`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"name":"README.md","path":"README.md"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"number":42,"html_url":"https://github.com/mhw77655-hue/Friday/issues/42"}"""))
        server.start()
        try {
            val apiRoot = server.url("/repos/mhw77655-hue/Friday").toString().trimEnd('/')
            val client = GitHubDevelopmentRepositoryClient(token, OkHttpClient(), apiRoot)
            val read = client.executeRepositoryApi(
                "GET", "contents/README.md", JSONObject().put("ref", "main")
            )
            val write = client.executeRepositoryApi(
                "POST", "issues", body = JSONObject().put("title", "Audit").put("body", "Review safely.")
            )

            assertEquals(200, read.optInt("http_status"))
            assertTrue(read.optBoolean("success"))
            assertFalse(read.optBoolean("credential_exposed"))
            assertEquals("README.md", read.getJSONObject("body").optString("name"))
            assertEquals(201, write.optInt("http_status"))
            assertEquals(42, write.getJSONObject("body").optInt("number"))
            assertFalse(write.optBoolean("credential_exposed"))

            val getRequest = server.takeRequest()
            assertEquals("GET", getRequest.method)
            assertEquals("/repos/mhw77655-hue/Friday/contents/README.md?ref=main", getRequest.path)
            assertEquals("Bearer $token", getRequest.getHeader("Authorization"))
            val postRequest = server.takeRequest()
            assertEquals("POST", postRequest.method)
            assertEquals("/repos/mhw77655-hue/Friday/issues", postRequest.path)
            assertEquals("Audit", JSONObject(postRequest.body.readUtf8()).optString("title"))

            assertTrue(runCatching {
                client.executeRepositoryApi("PUT", "contents/README.md")
            }.isFailure)
            assertTrue(runCatching {
                client.executeRepositoryApi("GET", "../secrets")
            }.isFailure)
            assertTrue(runCatching {
                client.executeRepositoryApi("GET", "contents", JSONObject().put("list", org.json.JSONArray().put("x")))
            }.isFailure)
            assertEquals(2, server.requestCount)
        } finally {
            server.shutdown()
        }
    }


}
