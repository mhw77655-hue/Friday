package ai.friday.assistant.launchsurvival

import ai.friday.assistant.env.ModelSource
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.model.OllamaModelBackend
import ai.friday.assistant.model.OrganRole
import ai.friday.assistant.model.ResourceGovernor
import ai.friday.assistant.model.adapters.OllamaAdapter
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * LAUNCH-SURVIVAL AC1(b): reproduce CRASH B before touching production code.
 *
 * The phone's real situation, rebuilt on the production model-loading path:
 * the active provider carries no modelId (the phone's environment switch and
 * the manager's own heuristic default both leave ProviderConfig.Default), so
 * loading the RESIDENT tier falls through ModelManager.defaultModelId's
 * "resident" literal against an Ollama that registers
 * friday-reasoning:latest and friday-resident:latest.
 *
 * The production path under test is the same one the anchor launch takes:
 * ModelManager.request(RESIDENT) -> loadOnce -> the ONE ModelBackend
 * (OllamaModelBackend over real HTTP to the fake server's /api/tags).
 * Loading the resident tier must RESOLVE to friday-resident:latest.
 */
class ResidentTierLoadTest {

    @Test
    fun `loading the resident tier resolves to friday-resident-latest against the real registry shape`(): Unit =
        runBlocking {
            FakeOllama().use { fake ->
                val adapter = OllamaAdapter(null).apply {
                    configure(ModelSource.Local(fake.host), ProviderConfig.Default)
                }
                val backend = OllamaModelBackend(adapter)
                val modelManager = ModelManager(
                    context = null,
                    scope = CoroutineScope(Dispatchers.IO),
                    backend = backend,
                    resourceGovernor = ResourceGovernor(),
                    autoSweep = false
                )

                // The exact call the anchor launch makes at boot.
                // Explicitly request the legacy tier alias so the backend's
                // registry resolver is tested independently of the canonical
                // built-in resident ID used by normal startup.
                val resident = modelManager.wake(
                    OrganRole.RESIDENT,
                    task = "launch-survival.ac1b",
                    modelId = "resident"
                )

                assertEquals(
                    "the resident tier resolves to the registered resident model",
                    "friday-resident:latest",
                    resident.modelId
                )
                val resolution = backend.lastResolution
                assertEquals(
                    "the requested bare tier name 'resident' degraded to a registered model",
                    true,
                    resolution?.degraded
                )
                assertEquals(
                    "the degraded resolution names a model the server actually registers",
                    true,
                    resolution?.resolvedId in (resolution?.registered ?: emptyList())
                )
            }
        }
}
