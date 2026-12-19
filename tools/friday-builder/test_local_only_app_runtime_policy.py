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


if __name__ == "__main__":
    unittest.main(verbosity=2)
