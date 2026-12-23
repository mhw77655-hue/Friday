from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[2]
BUILDER_WORKFLOW = ROOT / ".github" / "workflows" / "opencode-builder.yml"


class ZeroCloudBuilderPolicyTest(unittest.TestCase):
    def test_github_builder_workflow_cannot_call_external_inference(self):
        source = BUILDER_WORKFLOW.read_text(encoding="utf-8")
        agent = re.search(
            r"(?ms)^  agent:\\n(.*?)(?=^  [a-zA-Z0-9_-]+:\\n|\\Z)",
            source,
        )
        self.assertIsNotNone(agent, "the legacy hosted-agent job must remain present as a disabled policy tombstone")
        self.assertRegex(
            agent.group(1),
            r"(?m)^    if:\\s*\\$\\{\\{\\s*false\\s*\\}\\}\\s*$",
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
