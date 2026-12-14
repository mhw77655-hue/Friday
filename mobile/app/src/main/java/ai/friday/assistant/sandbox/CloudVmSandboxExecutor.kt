package ai.friday.assistant.sandbox

import ai.friday.assistant.selfrepair.SourcePatch

/**
 * Retired cloud-VM sandbox adapter.
 *
 * Friday's installed Builder is not permitted to depend on a separately
 * provisioned AWS/GCP/VM host. Candidate verification must use Friday-owned,
 * app-managed or repository CI execution with explicit host provenance.
 *
 * This compatibility adapter is deliberately not wired into FridayEngine and
 * always fails closed. Do not add cloud-VM provisioning here without a new
 * owner-approved architecture decision.
 */
@Deprecated("Cloud VM execution is retired; use Friday-owned Builder verification.")
class CloudVmSandboxExecutor : SandboxExecutor {

    override suspend fun stressTest(
        patch: SourcePatch,
        candidateDescription: String
    ): SandboxExecutor.StressResult = SandboxExecutor.StressResult(
        passed = false,
        failures = listOf(
            SandboxExecutor.StressFailure(
                input = emptyMap(),
                expected = "configured isolated cloud VM execution",
                actual = "cloud VM sandbox is not implemented",
                description = "cloud VM sandbox unavailable; candidate must not be promoted"
            )
        ),
        log = listOf("cloud VM sandbox unavailable; failing closed")
    )
}
