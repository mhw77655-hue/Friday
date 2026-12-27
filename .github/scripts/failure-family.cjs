"use strict";

const { createHash } = require("node:crypto");

/**
 * A failure family intentionally excludes commit SHA. A persistent failing
 * job/step across pushes remains one open diagnostic case while each exact
 * workflow run and SHA stays available in GitHub Actions.
 */
function failureFamilyFingerprint({ workflow, failedJobs }) {
  const failures = Array.isArray(failedJobs) && failedJobs.length > 0
    ? failedJobs.map(job => ({
        name: String(job.name || "unnamed-job"),
        failedSteps: (Array.isArray(job.failedSteps) ? job.failedSteps : [])
          .map(step => String(step.name || "unnamed-step"))
          .sort()
      })).sort((a, b) => a.name.localeCompare(b.name))
    : [{ name: "no-failed-job-metadata", failedSteps: [] }];

  const input = JSON.stringify({
    workflow: String(workflow || "unknown-workflow"),
    failures
  });
  return createHash("sha256").update(input).digest("hex").slice(0, 24);
}

/** Keep untrusted branch names on one safe inline-code line in issue markdown. */
function safeBranchName(value) {
  return String(value || "")
    .replaceAll(String.fromCharCode(96), "")
    .replaceAll(String.fromCharCode(10), " ")
    .replaceAll(String.fromCharCode(13), " ");
}

/** Escape untrusted run/job/step/artifact names before placing them in Markdown. */
function escapeMarkdownText(value) {
  const punctuation = new Set([
    92, 96, 42, 95, 123, 125, 91, 93, 40, 41,
    35, 43, 45, 46, 33, 124, 126
  ]);
  return [...String(value ?? "")]
    .map(char => {
      const code = char.charCodeAt(0);
      if (code === 38) return "&amp;";
      if (code === 60) return "&lt;";
      if (code === 62) return "&gt;";
      if (code === 64) return "&#64;";
      return punctuation.has(code) ? "\\" + char : char;
    })
    .join("")
    .replaceAll(String.fromCharCode(10), " ")
    .replaceAll(String.fromCharCode(13), " ");
}

module.exports = { failureFamilyFingerprint, safeBranchName, escapeMarkdownText };
