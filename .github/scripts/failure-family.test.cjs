"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { failureFamilyFingerprint, safeBranchName, escapeMarkdownText } = require("./failure-family.cjs");

test("same workflow and failed job/step remain one family across commit SHAs", () => {
  const first = failureFamilyFingerprint({
    workflow: ".github/workflows/build.yml",
    failedJobs: [{ name: "Android emulator", failedSteps: [{ name: "Run instrumented tests" }] }]
  });
  const later = failureFamilyFingerprint({
    workflow: ".github/workflows/build.yml",
    failedJobs: [{ name: "Android emulator", failedSteps: [{ name: "Run instrumented tests" }] }]
  });
  assert.equal(first, later);
});

test("different failed steps create different failure families", () => {
  const first = failureFamilyFingerprint({
    workflow: "build",
    failedJobs: [{ name: "Android emulator", failedSteps: [{ name: "Run instrumented tests" }] }]
  });
  const second = failureFamilyFingerprint({
    workflow: "build",
    failedJobs: [{ name: "Android emulator", failedSteps: [{ name: "Package APK" }] }]
  });
  assert.notEqual(first, second);
});

test("job and step ordering does not change the family fingerprint", () => {
  const first = failureFamilyFingerprint({
    workflow: "build",
    failedJobs: [
      { name: "B", failedSteps: [{ name: "z" }, { name: "a" }] },
      { name: "A", failedSteps: [{ name: "x" }] }
    ]
  });
  const second = failureFamilyFingerprint({
    workflow: "build",
    failedJobs: [
      { name: "A", failedSteps: [{ name: "x" }] },
      { name: "B", failedSteps: [{ name: "a" }, { name: "z" }] }
    ]
  });
  assert.equal(first, second);
});

test("missing job metadata has a deterministic fallback family", () => {
  assert.equal(
    failureFamilyFingerprint({ workflow: "build", failedJobs: [] }),
    failureFamilyFingerprint({ workflow: "build", failedJobs: null })
  );
});

test("branch names cannot inject markdown code fences or new lines", () => {
  assert.equal(safeBranchName("feature-`@everyone`\nnext"), "feature-@everyone next");
});

test("untrusted diagnostic names cannot inject Markdown or notify mentioned users", () => {
  assert.equal(
    escapeMarkdownText("**alert** [link](x)\n@owner"),
    "\\*\\*alert\\*\\* \\[link\\]\\(x\\) &#64;owner"
  );
});

test("untrusted diagnostic names cannot inject raw HTML", () => {
  assert.equal(
    escapeMarkdownText("<img src=x onerror=alert(1)> &"),
    "&lt;img src=x onerror=alert\\(1\\)&gt; &amp;"
  );
});
