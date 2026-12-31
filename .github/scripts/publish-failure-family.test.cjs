"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { publishFailureFamily, isEligibleFailedRun } = require("./publish-failure-family.cjs");

function fakeGitHub({ jobs = [], artifacts = [], issues = [] } = {}) {
  const state = { issues: [...issues], created: [] };
  const listJobs = async () => ({ data: jobs });
  const listIssues = async () => ({ data: state.issues });
  const github = {
    rest: {
      actions: {
        listJobsForWorkflowRun: listJobs,
        listWorkflowRunArtifacts: async () => ({ data: { artifacts } })
      },
      issues: {
        listForRepo: listIssues,
        create: async input => {
          const issue = { number: state.issues.length + 100, state: "open", body: input.body, title: input.title };
          state.issues.push(issue);
          state.created.push(input);
          return { data: issue };
        }
      }
    },
    paginate: async (method, args = {}) => {
      if (method === listJobs) return jobs;
      if (method === listIssues) {
        return state.issues.filter(issue =>
          !args.state || args.state === "all" || issue.state === args.state
        );
      }
      throw new Error("unexpected_pagination_method");
    }
  };
  return { github, state };
}

const run = {
  id: 1234,
  path: ".github/workflows/build.yml",
  name: "build",
  conclusion: "failure",
  head_sha: "a".repeat(40),
  head_branch: "feature-`@everyone`\nbranch",
  event: "pull_request",
  run_attempt: 1,
  html_url: "https://github.com/example/repo/actions/runs/1234"
};

test("publishes one metadata-only issue with exact run provenance", async () => {
  const { github, state } = fakeGitHub({
    jobs: [{
      name: "Android emulator",
      conclusion: "failure",
      html_url: "https://github.com/example/repo/actions/runs/1234/job/1",
      steps: [{ name: "Run tests", conclusion: "failure" }]
    }],
    artifacts: [{ name: "junit-report", size_in_bytes: 123, expired: false }]
  });

  const result = await publishFailureFamily({
    github, owner: "example", repo: "repo", serverUrl: "https://github.com", run
  });

  assert.equal(result.status, "created");
  assert.equal(state.created.length, 1);
  const body = state.created[0].body;
  assert.match(body, /First observed commit/);
  assert.match(body, /junit\\-report \(123 bytes; expired: false\)/);
  assert.match(body, /feature-@everyone branch/);
  assert.ok(body.includes("**Ref:** `feature-@everyone branch`"));
  assert.doesNotMatch(body, /raw private log content/);
});

test("repeated identical failures correlate without a duplicate issue or comment", async () => {
  const first = fakeGitHub({
    jobs: [{ name: "Lint", conclusion: "failure", steps: [{ name: "Run actionlint", conclusion: "failure" }] }]
  });
  const created = await publishFailureFamily({
    github: first.github, owner: "example", repo: "repo", serverUrl: "https://github.com", run
  });
  const issue = first.state.issues[0];

  const second = fakeGitHub({
    jobs: [{ name: "Lint", conclusion: "failure", steps: [{ name: "Run actionlint", conclusion: "failure" }] }],
    issues: [issue]
  });
  const correlated = await publishFailureFamily({
    github: second.github,
    owner: "example",
    repo: "repo",
    serverUrl: "https://github.com",
    run: { ...run, id: 1235, head_sha: "b".repeat(40) }
  });

  assert.equal(correlated.status, "correlated");
  assert.equal(correlated.fingerprint, created.fingerprint);
  assert.equal(second.state.created.length, 0);
});

test("untrusted branch and workflow names are escaped before issue publication", async () => {
  const { github, state } = fakeGitHub();
  await publishFailureFamily({
    github,
    owner: "example",
    repo: "repo",
    serverUrl: "https://github.com",
    run: { ...run, name: "<script>@owner</script>", head_branch: "branch\n**alert**" }
  });
  const body = state.created[0].body;
  assert.doesNotMatch(body, /<script>/);
  assert.doesNotMatch(body, /@owner/);
  assert.doesNotMatch(body, /\n\*\*alert\*\*/);
});

test("scheduled reconciliation does not reopen a failure run resolved by a later issue close", async () => {
  const first = fakeGitHub({
    jobs: [{ name: "Lint", conclusion: "failure", steps: [{ name: "Run actionlint", conclusion: "failure" }] }]
  });
  const created = await publishFailureFamily({
    github: first.github, owner: "example", repo: "repo", serverUrl: "https://github.com",
    run: { ...run, created_at: "2026-12-27T09:00:00Z" }
  });
  const resolvedIssue = {
    number: 99,
    state: "closed",
    closed_at: "2026-12-27T10:00:00Z",
    body: `<!-- friday-failure-family:${created.fingerprint} -->`
  };
  const resolved = fakeGitHub({
    jobs: [{ name: "Lint", conclusion: "failure", steps: [{ name: "Run actionlint", conclusion: "failure" }] }],
    issues: [resolvedIssue]
  });
  const result = await publishFailureFamily({
    github: resolved.github, owner: "example", repo: "repo", serverUrl: "https://github.com",
    run: { ...run, created_at: "2026-12-27T09:00:00Z" }
  });
  assert.equal(result.status, "already_resolved");
  assert.equal(resolved.state.created.length, 0);
});

test("a new failure after a prior family was closed creates a fresh case", async () => {
  const first = fakeGitHub({
    jobs: [{ name: "Lint", conclusion: "failure", steps: [{ name: "Run actionlint", conclusion: "failure" }] }]
  });
  const created = await publishFailureFamily({
    github: first.github, owner: "example", repo: "repo", serverUrl: "https://github.com",
    run: { ...run, created_at: "2026-12-27T09:00:00Z" }
  });
  const closedIssue = {
    number: 99,
    state: "closed",
    closed_at: "2026-12-27T10:00:00Z",
    body: `<!-- friday-failure-family:${created.fingerprint} -->`
  };
  const later = fakeGitHub({
    jobs: [{ name: "Lint", conclusion: "failure", steps: [{ name: "Run actionlint", conclusion: "failure" }] }],
    issues: [closedIssue]
  });
  const result = await publishFailureFamily({
    github: later.github, owner: "example", repo: "repo", serverUrl: "https://github.com",
    run: { ...run, id: 1235, created_at: "2026-12-27T11:00:00Z" }
  });
  assert.equal(result.status, "created");
  assert.equal(later.state.created.length, 1);
});

test("null job and step entries from GitHub metadata are ignored safely", async () => {
  const { github, state } = fakeGitHub({
    jobs: [
      null,
      {
        name: "Android emulator",
        conclusion: "failure",
        html_url: "https://github.com/example/repo/actions/runs/1234/job/1",
        steps: [null, undefined, { name: "Compile", conclusion: "failure" }]
      }
    ]
  });

  const result = await publishFailureFamily({
    github, owner: "example", repo: "repo", serverUrl: "https://github.com", run
  });

  assert.equal(result.status, "created");
  assert.equal(state.created.length, 1);
  assert.match(state.created[0].body, /Android emulator/);
  assert.match(state.created[0].body, /Compile/);
});

test("missing job metadata still creates a deterministic diagnostic packet", async () => {
  const { github, state } = fakeGitHub();
  const result = await publishFailureFamily({
    github, owner: "example", repo: "repo", serverUrl: "https://github.com", run
  });
  assert.equal(result.status, "created");
  assert.match(state.created[0].body, /No failed job metadata was returned/);
});


test("malformed workflow run records are rejected without dereferencing conclusion", async () => {
  assert.equal(isEligibleFailedRun(undefined), false);
  assert.equal(isEligibleFailedRun(null), false);
  assert.equal(isEligibleFailedRun({ id: 1234 }), false);
  assert.equal(isEligibleFailedRun({ id: 1234, conclusion: "success" }), false);
  assert.equal(isEligibleFailedRun({ id: 1234, conclusion: "failure" }), true);

  const { github, state } = fakeGitHub();
  const result = await publishFailureFamily({
    github, owner: "example", repo: "repo", serverUrl: "https://github.com", run: undefined
  });
  assert.equal(result.status, "skipped_invalid_run");
  assert.equal(state.created.length, 0);
});


test("scheduled reconciliation imports the failed-run eligibility guard it invokes", () => {
  const fs = require("node:fs");
  const path = require("node:path");
  const workflow = fs.readFileSync(path.join(__dirname, "../workflows/agent-repair-loop.yml"), "utf8");
  const scheduledJob = workflow.split("  reconcile-missed-failure-cases:", 2)[1];
  assert.ok(scheduledJob, "scheduled reconciliation job must exist");
  assert.match(scheduledJob, /const \\{ publishFailureFamily, isEligibleFailedRun \\} = require\\(helperPath\\);/);
  assert.match(scheduledJob, /if \\(\\!isEligibleFailedRun\\(run\\)\\) continue;/);
});
