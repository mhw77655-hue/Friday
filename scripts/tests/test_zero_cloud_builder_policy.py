from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[2]
BUILDER_WORKFLOW = ROOT / ".github" / "workflows" / "opencode-builder.yml"


class ZeroCloudBuilderPolicyTest(unittest.TestCase):
    def test_github_builder_workflow_cannot_call_external_inference(self):
        source = BUILDER_WORKFLOW.read_text(encoding="utf-8")
        self.assertRegex(
            source,
            r"(?m)^  agent:\s*\n    if:\s*\$\{\{\s*false\s*\}\}",
            "the cloud coding-agent job must remain hard-disabled under the on-device-only policy",
        )
        for forbidden in (
            "oai.endpoints.kepler.ai.cloud.ovh.net",
            "ovh_paced_proxy.py",
            "opencode run",
        ):
            self.assertNotIn(forbidden, source)
        self.assertFalse((ROOT / "tools" / "friday-builder" / "ovh_paced_proxy.py").exists())
        self.assertFalse((ROOT / "tools" / "friday-builder" / "test_ovh_paced_proxy.py").exists())


if __name__ == "__main__":
    unittest.main()
