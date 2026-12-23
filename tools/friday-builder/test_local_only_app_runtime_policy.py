#!/usr/bin/env python3
"""Regression guard for Friday's no-cloud/no-vendor app runtime policy."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "mobile" / "app"


class LocalOnlyAppRuntimePolicyTest(unittest.TestCase):
    def read(self, relative):
        path = ROOT / relative
        self.assertTrue(path.is_file(), f"Expected source file is missing: {relative}")
        return path.read_text(encoding="utf-8", errors="replace")

    def test_application_does_not_start_embedded_omniroute(self):
        source = self.read("mobile/app/src/main/java/ai/friday/assistant/FridayApplication.kt")
        self.assertNotIn("OmniRouteRuntimeService.start", source)

    def test_manifest_does_not_register_remote_provider_gateway_service(self):
        manifest = self.read("mobile/app/src/main/AndroidManifest.xml")
        self.assertNotIn("OmniRouteRuntimeService", manifest)
        self.assertNotIn('android:process=":omniroute"', manifest)

    def test_single_runtime_policy_disables_every_remote_ai_path(self):
        policy = self.read("mobile/app/src/main/java/ai/friday/assistant/policy/FridayLocalOnlyPolicy.kt")
        for name in (
            "externalInferenceEnabled",
            "builderCloudEnabled",
            "remotePhoneDecisionEnabled",
            "embeddedOmniRouteEnabled",
        ):
            self.assertRegex(policy, rf"const val {name}: Boolean = false")

        source = self.read("mobile/app/src/main/java/ai/friday/assistant/onefriday/TurnPathAssembly.kt")
        self.assertIn("FridayLocalOnlyPolicy.externalInferenceEnabled", source)
        self.assertIn("FridayLocalOnlyPolicy.builderCloudEnabled", source)

        ports = self.read("mobile/app/src/main/java/ai/friday/assistant/onefriday/AndroidPlatformPorts.kt")
        self.assertIn("override fun cloudProviders(): List<CloudProvider> = emptyList()", ports)
        self.assertIn("override fun builderCloudProviders()", ports)
        self.assertNotIn("OmniRouteCloudProvider", ports)

    def test_phone_action_decision_path_never_constructs_jev_client(self):
        engine = self.read("mobile/app/src/main/java/ai/friday/assistant/FridayEngine.kt")
        body = self.read("mobile/app/src/main/java/ai/friday/assistant/body/BodyCoordinator.kt")
        self.assertNotIn("JevDecisionClient(", engine)
        self.assertNotIn("JevDecisionClient(", body)
        self.assertNotIn("JevApiKeyStore(context).read()", body)

    def test_settings_do_not_offer_cloud_provider_accounts_or_gateway(self):
        source = self.read("mobile/app/src/main/java/ai/friday/assistant/ui/screens/SettingsScreen.kt")
        forbidden_ui = (
            'SettingsGroup("OpenAI external reasoning"',
            'SettingsGroup("Friday Builder — OmniRoute"',
            'SettingsGroup("Anthropic external reasoning"',
            "JevCredentialSection(context)",
        )
        for marker in forbidden_ui:
            self.assertNotIn(marker, source, f"Cloud account UI remains reachable: {marker}")

    def test_android_build_does_not_prepare_or_package_node_omniroute_runtime(self):
        workflow = self.read(".github/workflows/build.yml")
        cmake = self.read("mobile/app/src/main/cpp/CMakeLists.txt")
        self.assertNotIn("prepare_omniroute_android.sh", workflow)
        self.assertNotIn("friday-omniroute-android-runtime", workflow)
        self.assertNotIn("NODE_MOBILE_ROOT", cmake)
        self.assertNotIn("libnode.so", cmake)
        self.assertNotIn("friday_omniroute_runtime", cmake)
        release = self.read(".github/workflows/release.yml")
        self.assertNotIn("friday-omniroute-android-runtime", release)
        self.assertNotIn("prepare_omniroute_android.sh", release)
        self.assertNotIn("libnode.so", release)

    def test_node_gateway_sources_are_not_shipped(self):
        self.assertFalse((APP / "src/main/cpp/omniroute_node_jni.cpp").exists())
        self.assertFalse((ROOT / "scripts/prepare_omniroute_android.sh").exists())

    def test_builder_never_dispatches_source_to_remote_ai_or_self_approves(self):
        worker = self.read("mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveExecutionWorker.kt")
        for forbidden in ("OmniRoute", "CloudModelRouter", "ObjectiveCloudDecompositionWorker.enqueue",
                          "ObjectiveBuilderCandidateExecutor", "BuilderCloudRateLimitedException"):
            self.assertNotIn(forbidden, worker)

        ledger = self.read("mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveExecutionLedgerStore.kt")
        self.assertIn("nextOwnerApprovalTask()", ledger)
        self.assertIn("WORK_BREAKDOWN_READY_AWAITING_OWNER_APPROVAL", ledger)
        self.assertIn("WORK_BREAKDOWN_READY_LOCAL_BUILDER_AND_OWNER_APPROVAL_PENDING", ledger)
        self.assertNotIn("FridayLocalOnlyPolicy.builderRequiresOwnerApproval", ledger)

        decomposer = self.read("mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveTaskDecomposer.kt")
        self.assertIn("parseModelResponse", decomposer)
        self.assertIn("ObjectiveTaskAuthorizationPolicy.requiresOwnerApproval", decomposer)
        self.assertNotIn("FridayLocalOnlyPolicy.builderRequiresOwnerApproval", decomposer)
        self.assertNotIn("OmniRoute", decomposer)

        authorization = self.read("mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveTaskAuthorizationPolicy.kt")
        for protected in ("MERGE_MAIN", "INSTALL_BUILD", "SPEND_MONEY", "CHANGE_SECRETS", "UNKNOWN"):
            self.assertIn(f'"{protected}"', authorization)
        self.assertIn('resourceOrigin != "FRIDAY_CREATED"', authorization)

        retired_workers = (
            "mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/BuilderCloudTaskWorker.kt",
            "mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveBuilderCandidateExecutor.kt",
        )
        for relative in retired_workers:
            self.assertFalse((ROOT / relative).exists(), f"Cloud-only Builder worker remains: {relative}")

        legacy_worker = self.read("mobile/app/src/main/java/ai/friday/assistant/bootstrap/plan/ObjectiveCloudDecompositionWorker.kt")
        self.assertIn("LEGACY_CLOUD_WORK_DISABLED", legacy_worker)
        self.assertNotIn("CloudModelRouter", legacy_worker)
        self.assertNotIn("OmniRoute", legacy_worker)

    def test_builder_diagnostics_do_not_reference_removed_chatgpt_seat_auth(self):
        bridge = self.read("mobile/app/src/main/java/ai/friday/assistant/livecontrol/FridayEngineeringCommandBridge.kt")
        self.assertNotIn("ChatGPTPlanAuth", bridge)
        self.assertNotIn("ChatGPTPlanBackgroundConsentStore", bridge)
        self.assertIn("val consentEnabled = false", bridge)
        self.assertIn("val chatGptConnected = false", bridge)

    def test_external_ai_provider_implementations_are_not_shipped(self):
        retired = (
            "mobile/app/src/main/java/ai/friday/assistant/aiworkforce/table/ChatGPTPlanAuth.kt",
            "mobile/app/src/main/java/ai/friday/assistant/aiworkforce/table/ChatGPTPlanSeat.kt",
            "mobile/app/src/main/java/ai/friday/assistant/aiworkforce/table/ChatGPTTaskWorker.kt",
            "mobile/app/src/main/java/ai/friday/assistant/cloud/ChatGPTPlanCloudProvider.kt",
            "mobile/app/src/main/java/ai/friday/assistant/cloud/AnthropicMessagesProvider.kt",
            "mobile/app/src/main/java/ai/friday/assistant/cloud/AnthropicTaskWorker.kt",
            "mobile/app/src/main/java/ai/friday/assistant/cloud/BuilderCloudProviderPolicy.kt",
            "mobile/app/src/main/java/ai/friday/assistant/cloud/OvhAnonymousCloudProvider.kt",
            "mobile/app/src/main/java/ai/friday/assistant/voice/JevDecisionClient.kt",
            "mobile/app/src/main/java/ai/friday/assistant/voice/JevApiKeyStore.kt",
        )
        for relative in retired:
            self.assertFalse((ROOT / relative).exists(), f"Retired remote AI implementation remains: {relative}")
        table = self.read("mobile/app/src/main/java/ai/friday/assistant/aiworkforce/table/FridayTable.kt")
        self.assertNotIn("OvhAnonymousSeat", table)
        self.assertNotIn("SeatWalletStore", table)
        self.assertNotIn("kepler.ai.cloud.ovh.net", table)


if __name__ == "__main__":
    unittest.main(verbosity=2)
