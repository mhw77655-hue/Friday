from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[2]
BUILDER_WORKFLOW = ROOT / ".github" / "workflows" / "opencode-builder.yml"


class ZeroCloudBuilderPolicyTest(unittest.TestCase):
    def test_hosted_coding_agent_is_hard_disabled(self):
        source = BUILDER_WORKFLOW.read_text(encoding="utf-8")
        agent = re.search(
            r"(?ms)^  agent:\s*\n(.*?)(?=^  [A-Za-z0-9_-]+:|\Z)",
            source,
        )
        self.assertIsNotNone(agent, "the legacy agent job remains as a visible, disabled compatibility gate")
        self.assertRegex(
            agent.group(1),
            r"(?m)^\s*if:\s*\$\{\{\s*false\s*\}\}\s*$",
            "the hosted coding-agent job must remain hard-disabled",
        )

    def test_workflow_is_only_a_local_only_policy_notice(self):
        source = BUILDER_WORKFLOW.read_text(encoding="utf-8")
        self.assertIn("policy_notice:", source)
        self.assertIn("on-device-only policy", source)
        self.assertIn("no hosted model endpoint is called", source.lower())
        for forbidden in (
            "oai.endpoints.kepler.ai.cloud.ovh.net",
            "ovh_paced_proxy.py",
            "opencode run",
            "OPENROUTER_API_KEY",
            "OPENAI_API_KEY",
            "ANTHROPIC_API_KEY",
            "https://api.openai.com",
            "https://api.anthropic.com",
        ):
            self.assertNotIn(forbidden.lower(), source.lower())

    def test_workflow_has_no_repository_write_authority(self):
        source = BUILDER_WORKFLOW.read_text(encoding="utf-8")
        self.assertNotRegex(
            source,
            r"(?m)^\s*(contents|pull-requests|actions):\s*write\s*$",
            "the retired hosted Builder must not retain a write token",
        )

    def test_hosted_proxy_and_its_test_are_absent(self):
        self.assertFalse((ROOT / "tools" / "friday-builder" / "ovh_paced_proxy.py").exists())
        self.assertFalse((ROOT / "tools" / "friday-builder" / "test_ovh_paced_proxy.py").exists())


if __name__ == "__main__":
    unittest.main()
