"use strict";

const {
  failureFamilyFingerprint,
  safeBranchName,
  escapeMarkdownText
} = require("./failure-family.cjs");

/**
 * Publish metadata-only diagnostics for one completed failed run.
 * Repeated failures with the same workflow/job/step signature correlate to
 * one open issue. Owner presence is deliberately absent from this contract.
 */
function isEligibleFailedRun(run) {
  return Boolean(
    run &&
    typeof run === "object" &&
    Number.isInteger(run.id) &&
    ["failure", "timed_out", "startup_failure"].includes(run.conclusion)
  );
}

async function publishFailureFamily({ github, owner, repo, serverUrl, run }) {
  if (!isEligibleFailedRun(run)) {
    return { status: "skipped_invalid_run" };
  }

  const runUrl = run.html_url || `${serverUrl}/${owner}/${repo}/actions/runs/${run.id}`;

  // Never check out or execute failed source, download untrusted artifacts,
  // or copy raw device logs into this privileged issue-writing job.
  const jobs = await github.paginate(
    github.rest.actions.listJobsForWorkflowRun,
    { owner, repo, run_id: run.id, per_page: 100 },
    response => response.data.jobs
  );
  const failedJobs = jobs
    .filter(job => job && ["failure", "timed_out", "action_required"].includes(job.conclusion))
    .map(job => ({
      name: job.name,
      conclusion: job.conclusion,
      url: job.html_url,
      failedSteps: (Array.isArray(job.steps) ? job.steps : [])
        .filter(step => step && ["failure", "timed_out", "action_required"].includes(step.conclusion))
        .map(step => ({
          name: typeof step.name === "string" ? step.name : "Unknown step",
          conclusion: step.conclusion
        }))
        .sort((a, b) => a.name.localeCompare(b.name))
    }))
    .sort((a, b) => a.name.localeCompare(b.name));

  const artifactResponse = await github.rest.actions.listWorkflowRunArtifacts({
    owner, repo, run_id: run.id, per_page: 100
  });
  const artifacts = (artifactResponse.data.artifacts || []).map(item => ({
    name: item.name,
    sizeBytes: item.size_in_bytes,
    expired: item.expired
  }));

  const fingerprint = failureFamilyFingerprint({
    workflow: run.path || run.name,
    failedJobs
  });
  const marker = `<!-- friday-failure-family:${fingerprint} -->`;
  const title = `Friday failure family: ${escapeMarkdownText(run.name)} ${String(run.head_sha || "").slice(0, 12)}`;

  const openIssues = await github.paginate(github.rest.issues.listForRepo, {
    owner, repo, state: "open", per_page: 100
  });
  const openMatch = openIssues.find(issue =>
    !issue.pull_request && (issue.body || "").includes(marker)
  );
  if (openMatch) {
    return { status: "correlated", issueNumber: openMatch.number, fingerprint };
  }
  const runCreatedAt = Date.parse(run.created_at || "");
  const closedIssues = Number.isFinite(runCreatedAt)
    ? await github.paginate(github.rest.issues.listForRepo, {
        owner, repo, state: "closed", since: new Date(runCreatedAt).toISOString(), per_page: 100
      })
    : [];
  const alreadyResolved = closedIssues.some(issue =>
    !issue.pull_request &&
    (issue.body || "").includes(marker) &&
    issue.closed_at &&
    Date.parse(issue.closed_at) >= runCreatedAt
  );
  if (alreadyResolved) {
    return { status: "already_resolved", fingerprint };
  }

  const failedJobText = failedJobs.length ? failedJobs.map(job =>
    "- **" + escapeMarkdownText(job.name) + "** — " + job.conclusion +
    (job.url ? " ([job log](" + job.url + "))" : "") +
    (job.failedSteps.length ? "\n" + job.failedSteps.map(step =>
      "  - " + escapeMarkdownText(step.name) + " — " + step.conclusion
    ).join("\n") : "")
  ).join("\n") : "No failed job metadata was returned; inspect the run directly.";

  const artifactText = artifacts.length ? artifacts.map(item =>
    "- " + escapeMarkdownText(item.name) + " (" + item.sizeBytes + " bytes; expired: " + item.expired + ")"
  ).join("\n") : "- No workflow artifacts were retained.";

  const safeBranch = safeBranchName(run.head_branch);
  const body = [
    marker,
    "## Reproducible failure packet",
    "",
    "- **Workflow:** " + escapeMarkdownText(run.name),
    "- **Conclusion:** " + run.conclusion,
    "- **First observed commit:** `" + run.head_sha + "`",
    "- **Ref:** `" + safeBranch + "`",
    "- **Event:** " + run.event,
    "- **First observed run:** " + runUrl,
    "- **Run attempt:** " + run.run_attempt,
    "",
    "### Failed jobs and steps",
    failedJobText,
    "",
    "### Retained artifacts",
    artifactText,
    "",
    "### Owner availability and quiet operation",
    "- This case is a durable engineering record, not an emergency page.",
    "- No owner heartbeat, online check, acknowledgement deadline, or absence-based failure is used.",
    "- Owner unavailability never triggers a retry, repair, escalation, permission change, merge, or release.",
    "- Repeated identical failures are correlated to this case; separate run logs/artifacts remain in Actions.",
    "- Work requiring owner approval remains queued until approval is available; it is not treated as a failed worker.",
    "",
    "### Independent agent review",
    "Authorized reviewers may add evidence-based comments using [the repair protocol](https://github.com/" + owner + "/" + repo + "/blob/main/docs/cooperation/FAILURE_REPAIR_PROTOCOL.md).",
    "",
    "Each reviewer must distinguish observed facts from hypotheses, inspect this exact SHA, and propose a regression test before a fix.",
    "",
    "### Safety and completion rules",
    "- This issue is a diagnostic mailbox, not permission to change protected files, secrets, permissions, release settings, or production data.",
    "- Never paste credentials, raw private device logs, screenshots containing personal data, or conversation history here.",
    "- A model recommendation, green unit test, or successful build alone is not proof that the app works.",
    "- Do not close this case until the failure is reproduced or explained with evidence, the fix is independently verified, and required runtime/device checks are recorded."
  ].join("\n");

  const created = await github.rest.issues.create({ owner, repo, title, body });
  return { status: "created", issueNumber: created.data.number, fingerprint };
}

module.exports = { publishFailureFamily, isEligibleFailedRun };
