package ai.friday.assistant.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelRuntimeDiagnosticSummaryTest {
    @Test
    fun residentTierAvailabilityIsReportedFromTheLocalBackend() {
        assertEquals(
            "offline GGUF resident tier loaded",
            ModelRuntimeDiagnosticSummary.summarize(
                residentLoaded = true,
                residentAvailable = true,
                reasoningLoaded = false,
                reasoningAvailable = false,
                selectedLocalModel = true
            )
        )
    }

    @Test
    fun reasoningTierAvailabilityIsNotHiddenByTheLegacyHeuristicProvider() {
        assertEquals(
            "offline GGUF reasoning tier loaded",
            ModelRuntimeDiagnosticSummary.summarize(
                residentLoaded = false,
                residentAvailable = false,
                reasoningLoaded = true,
                reasoningAvailable = true,
                selectedLocalModel = true
            )
        )
    }

    @Test
    fun staleCachedHandleIsNotReportedAsWorkingInference() {
        assertEquals(
            "offline GGUF handle cached; isolated inference service unavailable; next wake will revalidate it",
            ModelRuntimeDiagnosticSummary.summarize(
                residentLoaded = false,
                residentAvailable = false,
                reasoningLoaded = true,
                reasoningAvailable = false,
                selectedLocalModel = true
            )
        )
    }

    @Test
    fun selectedButUnloadedModelIsDistinguishedFromMissingModel() {
        assertEquals(
            "offline GGUF selected; lazy load is waiting for a request and safe resource admission; model-free fallback remains available",
            ModelRuntimeDiagnosticSummary.summarize(
                residentLoaded = false,
                residentAvailable = false,
                reasoningLoaded = false,
                reasoningAvailable = false,
                selectedLocalModel = true
            )
        )
        assertEquals(
            "no offline GGUF selected; model-free fallback active",
            ModelRuntimeDiagnosticSummary.summarize(
                residentLoaded = false,
                residentAvailable = false,
                reasoningLoaded = false,
                reasoningAvailable = false,
                selectedLocalModel = false
            )
        )
    }
}
