package ai.friday.assistant.ui.screens

import ai.friday.assistant.approval.ApprovalGate
import ai.friday.assistant.approval.GateConfig
import ai.friday.assistant.env.EnvironmentProfile
import ai.friday.assistant.env.LiquidEnvironmentManager
import ai.friday.assistant.env.PermissionPolicy
import ai.friday.assistant.env.SafetyRestrictions
import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.runtime.RuntimeBinder
import ai.friday.assistant.ui.theme.FridayTheme
import android.content.Context
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class EnvironmentScreenInteractionInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun customEnvironmentCanBeActivatedFromItsCardAndSurvivesRestart() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = FileStorage(File(context.cacheDir, "environment-screen-${System.nanoTime()}"))
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val previousPolicy = ApprovalGate.configured()
        try {
            val firstModels = ModelManager(context = null, scope = firstScope)
            val firstManager = LiquidEnvironmentManager(
                context,
                storage,
                firstModels,
                RuntimeBinder(firstModels, firstScope),
                firstScope
            )
            val safe = EnvironmentProfile.BUILT_IN_PROFILES.first { it.id == "safe" }
            val custom = EnvironmentProfile.BUILT_IN_PROFILES
                .first { it.id == "offline-persona" }
                .copy(
                    id = "screen-custom-offline",
                    label = "Screen Custom Offline",
                    isBuiltIn = false,
                    permissionPolicy = PermissionPolicy.RESTRICTED,
                    safetyRestrictions = SafetyRestrictions.READ_ONLY
                )

            assertTrue(firstManager.register(safe).isSuccess)
            assertTrue(firstManager.activate(safe).isSuccess)
            assertTrue(firstManager.register(custom).isSuccess)

            compose.setContent {
                FridayTheme {
                    EnvironmentScreen(environmentManager = firstManager, onNavigate = {})
                }
            }
            compose.onNodeWithText("Activate")
                .assertHasClickAction()
                .performClick()

            compose.waitUntil(timeoutMillis = 5_000) {
                firstManager.activeEnvironment.value?.id == custom.id
            }
            assertEquals(custom.id, firstManager.activeEnvironment.value?.id)
            assertEquals(
                GateConfig(custom.permissionPolicy, custom.safetyRestrictions),
                ApprovalGate.configured()
            )

            val secondModels = ModelManager(context = null, scope = secondScope)
            val restored = LiquidEnvironmentManager(
                context,
                storage,
                secondModels,
                RuntimeBinder(secondModels, secondScope),
                secondScope
            )
            restored.initialize()
            assertEquals("restart restores the selected custom profile", custom.id, restored.activeEnvironment.value?.id)
        } finally {
            ApprovalGate.configure(previousPolicy)
            firstScope.cancel()
            secondScope.cancel()
        }
    }
}
