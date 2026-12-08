import unittest
from pathlib import Path


RELEASE_WORKFLOW = (
    Path(__file__).resolve().parents[2]
    / ".github"
    / "workflows"
    / "release.yml"
)


class SignedCandidateWorkflowContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.workflow = RELEASE_WORKFLOW.read_text(encoding="utf-8")

    def test_only_successful_main_push_builds_trigger_automatic_candidate(self):
        self.assertIn('workflows: ["build"]', self.workflow)
        self.assertIn("types: [completed]", self.workflow)
        self.assertIn("branches: [main]", self.workflow)
        self.assertIn("github.event.workflow_run.event == 'push'", self.workflow)
        self.assertIn("github.event.workflow_run.conclusion == 'success'", self.workflow)
        self.assertIn("github.event.workflow_run.head_branch == 'main'", self.workflow)

    def test_pull_request_builds_cannot_enter_signed_release_job(self):
        self.assertIn("github.event_name == 'workflow_run'", self.workflow)
        self.assertIn("github.event.workflow_run.event == 'push'", self.workflow)
        self.assertIn("github.event_name == 'workflow_dispatch'", self.workflow)
        self.assertIn("github.actor == github.repository_owner", self.workflow)
        self.assertIn("github.ref == 'refs/heads/main'", self.workflow)

    def test_workflow_run_cannot_enable_publication_or_force_release(self):
        self.assertIn(
            "FORCE_RELEASE: ${{ github.event_name == 'workflow_dispatch' && github.event.inputs.force_release || 'false' }}",
            self.workflow,
        )
        self.assertIn(
            "PUBLISH_RELEASE: ${{ github.event_name == 'workflow_dispatch' && github.event.inputs.publish_release || 'false' }}",
            self.workflow,
        )

    def test_phone_dispatched_release_is_pinned_to_exact_checked_main_sha(self):
        self.assertIn("target_sha:", self.workflow)
        self.assertIn("github.event.inputs.target_sha", self.workflow)
        self.assertIn("ref: ${{ env.TARGET_SHA }}", self.workflow)
        self.assertIn("REQUESTED_SHA", self.workflow)
        self.assertIn('REQUESTED_SHA" != "$GITHUB_SHA"', self.workflow)
        self.assertIn('TARGET_SHA" != "$REQUESTED_SHA"', self.workflow)

    def test_only_merged_phone_owned_bootstrap_pr_gets_one_time_publication(self):
        self.assertIn("number == 386", self.workflow)
        self.assertIn("merged_at != null", self.workflow)
        self.assertIn("bootstrap_publication.outputs.publish", self.workflow)
        self.assertIn("pull-requests: read", self.workflow)

    def test_signed_candidate_is_preserved_as_artifact_without_publication(self):
        self.assertIn("Preserve verified signed APK even if release publication is blocked", self.workflow)
        self.assertIn("env.PUBLISH_RELEASE != 'true'", self.workflow)
        self.assertIn("name: friday-signed-release-${{ github.run_number }}", self.workflow)


if __name__ == "__main__":
    unittest.main()
