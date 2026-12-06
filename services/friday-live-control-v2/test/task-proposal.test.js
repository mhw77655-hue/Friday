import test from "node:test";
import assert from "node:assert/strict";
import { validateTaskProposal } from "../src/task-proposal.js";

const now = 1_800_000_000_000;
const valid = () => ({
  task_id: "chatgpt-" + "a".repeat(32),
  task_key: "objective-186-phase-1",
  goal: "Implement a typed task proposal path",
  instructions: "Create a durable owner-reviewed task proposal; do not execute it.",
  acceptance_criteria: ["The phone stores the proposal durably", "The proposal waits for owner review"],
  source_revision: "b".repeat(40),
  created_at_epoch_ms: now,
  expires_at_epoch_ms: now + 60 * 60 * 1000
});

test("accepts a bounded task proposal and normalizes surrounding whitespace", () => {
  const input = valid();
  input.goal = "  " + input.goal + "  ";
  const result = validateTaskProposal(input, now);
  assert.equal(result.goal, valid().goal);
  assert.equal(result.task_id, input.task_id);
  assert.equal(result.acceptance_criteria.length, 2);
});

test("rejects unknown fields and any attempt to smuggle executable instructions", () => {
  assert.throws(() => validateTaskProposal({ ...valid(), shell: "rm -rf /" }, now), /fields_invalid/);
  assert.throws(() => validateTaskProposal({ ...valid(), arbitrary_payload: { private: true } }, now), /fields_invalid/);
});

test("rejects malformed identifiers, source revisions and oversized fields", () => {
  assert.throws(() => validateTaskProposal({ ...valid(), task_id: "task-1" }, now), /content_invalid/);
  assert.throws(() => validateTaskProposal({ ...valid(), source_revision: "main" }, now), /content_invalid/);
  assert.throws(() => validateTaskProposal({ ...valid(), instructions: "x".repeat(4_001) }, now), /content_invalid/);
  assert.throws(() => validateTaskProposal({ ...valid(), acceptance_criteria: [] }, now), /content_invalid/);
});

test("rejects expired, far-future and clock-skewed proposals", () => {
  assert.throws(() => validateTaskProposal({
    ...valid(), expires_at_epoch_ms: now
  }, now), /expiry_invalid/);
  assert.throws(() => validateTaskProposal({
    ...valid(), expires_at_epoch_ms: now + 24 * 60 * 60 * 1000 + 1
  }, now), /expiry_invalid/);
  assert.throws(() => validateTaskProposal({
    ...valid(), created_at_epoch_ms: now + 30_001
  }, now), /expiry_invalid/);
});

test("rejects proposals exceeding the total payload bound", () => {
  assert.throws(() => validateTaskProposal({
    ...valid(),
    instructions: "i".repeat(4_000),
    acceptance_criteria: Array.from({ length: 12 }, () => "c".repeat(500))
  }, now), /too_large/);
});

test("rejects obvious credentials before a public task crosses the phone relay", () => {
  assert.throws(() => validateTaskProposal({
    ...valid(), instructions: "Use Bearer " + "a".repeat(32) + " to authenticate."
  }, now), /credential_like_content_rejected/);
  assert.throws(() => validateTaskProposal({
    ...valid(), goal: "Inspect key sk_" + "a".repeat(24)
  }, now), /credential_like_content_rejected/);
});
