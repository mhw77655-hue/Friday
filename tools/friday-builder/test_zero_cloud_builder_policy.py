from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
WORKFLOW = ROOT / ".github" / "workflows" / "opencode-builder.yml"
PROXY = ROOT / "tools" / "friday-builder" / "ovh_paced_proxy.py"
PROXY_TEST = ROOT / "tools" / "friday-builder" / "test_ovh_paced_proxy.py"


class ZeroCloudBuilderPolicyTests(unittest.TestCase):
    def test_hosted_agent_is_hard_disabled(self):
        source = WORKFLOW.read_text(encoding="utf-8")
        self.assertIn("if: $" + "{{ false }}", source)
        self.assertIn("policy_notice:", source)
        self.assertIn("BLOCKED", source)

    def test_workflow_has_no_hosted_inference_endpoint_or_runner(self):
        source = WORKFLOW.read_text(encoding="utf-8").lower()
        for forbidden in (
            "opencode run",
            "opencode --version",
            "oai.endpoints.kepler.ai.cloud.ovh.net",
            "ovh_paced_proxy",
            "friday_opencode_base_url",
            "friday_opencode_model_id",
        ):
            self.assertNotIn(forbidden, source)

    def test_unused_hosted_proxy_implementation_is_removed(self):
        self.assertFalse(PROXY.exists())
        self.assertFalse(PROXY_TEST.exists())


if __name__ == "__main__":
    unittest.main()
