package ai.friday.assistant.env

import ai.friday.assistant.approval.ApprovalGate
import ai.friday.assistant.approval.GateConfig
import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.runtime.RuntimeBinder
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LiquidEnvironmentManagerInstrumentedTest {
    private data class Fixture(
        val manager: LiquidEnvironmentManager,
        val scope: CoroutineScope,
        val profile: EnvironmentProfile
    )

    private fun fixture(): Fixture {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val storage = FileStorage(
            File(context.cacheDir, "environment-manager-audit-${System.nanoTime()}")
        )
        val models = ModelManager(context = null, scope = scope)
        val runtime = RuntimeBinder(models, scope)
        val manager = LiquidEnvironmentManager(context, storage, models, runtime, scope)
        val profile = EnvironmentProfile.BUILT_IN_PROFILES
            .first { it.id == "offline-persona" }
            .copy(
                id = "audit-safe-profile",
                label = "Audit Safe Profile",
                isBuiltIn = false,
                permissionPolicy = PermissionPolicy.RESTRICTED,
                safetyRestrictions = SafetyRestrictions.READ_ONLY
            )
        return Fixture(manager, scope, profile)
    }

    @Test
    fun successfulActivationAppliesTheProfileAuthorizationPolicy() = runBlocking {
        val fixture = fixture()
        val previous = ApprovalGate.configured()
        try {
            assertTrue(fixture.manager.register(fixture.profile).isSuccess)
            val result = fixture.manager.activate(fixture.profile)

            assertTrue("registered heuristic profile should activate", result.isSuccess)
            assertEquals(fixture.profile.id, fixture.manager.activeEnvironment.value?.id)
            assertEquals(
                GateConfig(fixture.profile.permissionPolicy, fixture.profile.safetyRestrictions),
                ApprovalGate.configured()
            )
        } finally {
            ApprovalGate.configure(previous)
            fixture.scope.cancel()
        }
    }

    @Test
    fun unregisteredActivationFailsWithoutDeactivatingTheCurrentEnvironment() = runBlocking {
        val fixture = fixture()
        val previous = ApprovalGate.configured()
        try {
            assertTrue(fixture.manager.register(fixture.profile).isSuccess)
            assertTrue(fixture.manager.activate(fixture.profile).isSuccess)

            val missing = fixture.profile.copy(id = "not-registered", label = "Missing")
            val result = fixture.manager.activate(missing)

            assertTrue("unregistered profile must not report success", result.isFailure)
            assertEquals(fixture.profile.id, fixture.manager.activeEnvironment.value?.id)
            assertEquals(
                GateConfig(fixture.profile.permissionPolicy, fixture.profile.safetyRestrictions),
                ApprovalGate.configured()
            )
        } finally {
            ApprovalGate.configure(previous)
            fixture.scope.cancel()
        }
    }

    @Test
    fun unsupportedProviderFailsAndRestoresThePreviousEnvironment() = runBlocking {
        val fixture = fixture()
        val previous = ApprovalGate.configured()
        try {
            assertTrue(fixture.manager.register(fixture.profile).isSuccess)
            assertTrue(fixture.manager.activate(fixture.profile).isSuccess)

            val unsupported = EnvironmentProfile.BUILT_IN_PROFILES
                .first { it.id == "local-on-device" }
                .copy(id = "unsupported-legacy-local", isBuiltIn = false)
            assertTrue(fixture.manager.register(unsupported).isSuccess)

            val result = fixture.manager.activate(unsupported)

            assertTrue("unsupported legacy provider must fail activation", result.isFailure)
            assertEquals(fixture.profile.id, fixture.manager.activeEnvironment.value?.id)
            assertEquals(
                GateConfig(fixture.profile.permissionPolicy, fixture.profile.safetyRestrictions),
                ApprovalGate.configured()
            )
        } finally {
            ApprovalGate.configure(previous)
            fixture.scope.cancel()
        }
    }

    @Test
    fun initializeFallsBackToSafeWhenThePersistedDefaultProviderIsUnsupported() = runBlocking {
        val fixture = fixture()
        val previous = ApprovalGate.configured()
        try {
            fixture.manager.initialize()

            assertEquals("safe", fixture.manager.activeEnvironment.value?.id)
            assertEquals(GateConfig(), ApprovalGate.configured())
        } finally {
            ApprovalGate.configure(previous)
            fixture.scope.cancel()
        }
    }

    @Test
    fun deactivationResetsAuthorizationToFailClosedDefaults() = runBlocking {
        val fixture = fixture()
        val previous = ApprovalGate.configured()
        try {
            assertTrue(fixture.manager.register(fixture.profile).isSuccess)
            assertTrue(fixture.manager.activate(fixture.profile).isSuccess)

            fixture.manager.deactivate()

            assertEquals(null, fixture.manager.activeEnvironment.value)
            assertEquals(GateConfig(), ApprovalGate.configured())
        } finally {
            ApprovalGate.configure(previous)
            fixture.scope.cancel()
        }
    }
}
